package com.dvd.screen;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.Random;

/**
 * Native Breakout/Arkanoid minigame. Rendering is performed only with Android Canvas;
 * the simulation is independent from the Activity and advances on a fixed 120 Hz step.
 */
public final class BrickBreakerView extends View implements Choreographer.FrameCallback {
    public interface OnExitListener {
        void onExit();
    }

    public enum GameState {
        MENU_SELECTION,
        READY_TO_LAUNCH,
        PLAYING,
        PAUSED,
        NEXT_LEVEL,
        GAME_OVER
    }

    private static final String PREFS_NAME = "dvd_screen_settings";
    private static final String PREF_BALL_SKIN = "brick_breaker_ball_skin";
    private static final String PREF_HIGH_SCORE = "brick_breaker_high_score";
    private static final String PREF_TOTAL_BLOCKS = "brick_breaker_total_blocks";
    private static final String PREF_TOTAL_DEATHS = "brick_breaker_total_deaths";

    private static final double FIXED_STEP_SECONDS = 1.0 / 120.0;
    private static final double MAX_FRAME_DELTA_SECONDS = 0.05;
    private static final int MAX_PHYSICS_STEPS_PER_FRAME = 8;
    private static final float MAX_PADDLE_ANGLE_DEGREES = 55f;
    // Keep a useful vertical component after wall/brick rebounds. This prevents
    // near-horizontal trajectories from ricocheting across the screen indefinitely.
    private static final float MIN_VERTICAL_SPEED_RATIO = 0.58f;
    private static final float BASE_BALL_SPEED_DP = 390f;
    private static final float MAX_BALL_SPEED_DP = 1150f;
    private static final int[] BRICK_COLORS = {
            Color.rgb(255, 92, 110),
            Color.rgb(255, 161, 72),
            Color.rgb(255, 211, 83),
            Color.rgb(101, 215, 156),
            Color.rgb(75, 187, 239),
            Color.rgb(151, 135, 255),
            Color.rgb(226, 123, 220)
    };
    private static final String[] LIFE_EMOJIS = {"📀", "📀", "💿", "💿"};

    private final SharedPreferences preferences;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF paddleBounds = new RectF();
    private final RectF dvdSkinBounds = new RectF();
    private final RectF cdSkinBounds = new RectF();
    private final RectF playBounds = new RectF();
    private final RectF menuBackBounds = new RectF();
    private final RectF pauseBounds = new RectF();
    private final RectF resumeBounds = new RectF();
    private final RectF pauseExitBounds = new RectF();
    private final RectF restartBounds = new RectF();
    private final RectF gameOverExitBounds = new RectF();
    private final RectF menuStatsBounds = new RectF();
    private final ArrayList<Brick> bricks = new ArrayList<>();
    private final ArrayList<Particle> particles = new ArrayList<>();
    private final Random random = new Random();

    private GameState state = GameState.MENU_SELECTION;
    private OnExitListener exitListener;
    private int selectedBallSkin;
    private int score;
    private int level = 1;
    private int livesRemaining = 4;
    private int blocksBrokenThisGame;
    private int highScore;
    private int totalBlocksBroken;
    private int totalDeaths;

    private float density;
    private float arenaWidth;
    private float arenaHeight;
    private float ballX;
    private float ballY;
    private float ballRadius;
    private float ballVelocityX;
    private float ballVelocityY;
    private float ballSpeed;
    private float paddleCenterX;
    private float paddleWidth;
    private float paddleHeight;
    private float paddleTop;
    private float brickTop;
    private float brickWidth;
    private float brickHeight;
    private float brickGap;
    private int brickColumns;
    private long lastFrameNanos;
    private double frameAccumulator;
    private float nextLevelTimer;
    private boolean active;
    private boolean frameCallbackPosted;
    private boolean soundEnabled = true;
    private SoundPool soundPool;
    private int soundSampleId;
    private boolean soundLoaded;

    public BrickBreakerView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_HARDWARE, null);
        setFocusable(true);
        setClickable(true);
        density = getResources().getDisplayMetrics().density;
        preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        selectedBallSkin = clamp(preferences.getInt(PREF_BALL_SKIN, 0), 0, 1);
        highScore = Math.max(0, preferences.getInt(PREF_HIGH_SCORE, 0));
        totalBlocksBroken = Math.max(0, preferences.getInt(PREF_TOTAL_BLOCKS, 0));
        totalDeaths = Math.max(0, preferences.getInt(PREF_TOTAL_DEATHS, 0));
        textPaint.setTypeface(android.graphics.Typeface.create(
                "sans-serif-medium", android.graphics.Typeface.NORMAL));
        updateGeometry();
        setBackgroundColor(Color.rgb(5, 10, 20));
    }

    public void setOnExitListener(OnExitListener listener) {
        exitListener = listener;
    }

    /** Reopen the selection screen when the user chooses this minigame from the catalog. */
    public void prepareForEntry() {
        stopFrameLoop();
        active = false;
        state = GameState.MENU_SELECTION;
        score = 0;
        level = 1;
        livesRemaining = 4;
        blocksBrokenThisGame = 0;
        particles.clear();
        highScore = Math.max(0, preferences.getInt(PREF_HIGH_SCORE, 0));
        totalBlocksBroken = Math.max(0, preferences.getInt(PREF_TOTAL_BLOCKS, 0));
        totalDeaths = Math.max(0, preferences.getInt(PREF_TOTAL_DEATHS, 0));
        invalidate();
    }

    public GameState getGameState() {
        return state;
    }

    public void setSoundEnabled(boolean enabled) {
        soundEnabled = enabled;
    }

    /** Start or stop the independent animation loop when this screen becomes visible. */
    public void setActive(boolean enabled) {
        if (active == enabled) {
            if (enabled) {
                scheduleFrame();
            }
            return;
        }
        active = enabled;
        lastFrameNanos = 0L;
        frameAccumulator = 0.0;
        if (active) {
            scheduleFrame();
            invalidate();
        } else {
            stopFrameLoop();
        }
    }

    public void exitToCatalog() {
        stopFrameLoop();
        active = false;
        if (exitListener != null) {
            exitListener.onExit();
        }
    }

    private float dp(float value) {
        return value * density;
    }

    private static float clamp(float value, float minimum, float maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static int clamp(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private void updateGeometry() {
        arenaWidth = getWidth();
        arenaHeight = getHeight();
        if (arenaWidth <= 0f || arenaHeight <= 0f) {
            return;
        }

        ballRadius = dp(8.5f);
        paddleWidth = clamp(arenaWidth * 0.22f, dp(72f), dp(118f));
        paddleHeight = dp(9f);
        paddleTop = arenaHeight - dp(37f);
        paddleCenterX = clamp(paddleCenterX == 0f ? arenaWidth * 0.5f : paddleCenterX,
                paddleWidth * 0.5f, arenaWidth - paddleWidth * 0.5f);
        paddleBounds.set(paddleCenterX - paddleWidth * 0.5f, paddleTop,
                paddleCenterX + paddleWidth * 0.5f, paddleTop + paddleHeight);

        brickColumns = clamp((int) (arenaWidth / dp(38f)), 7, 12);
        brickGap = dp(3.5f);
        float sidePadding = dp(12f);
        brickWidth = (arenaWidth - sidePadding * 2f
                - brickGap * (brickColumns - 1)) / brickColumns;
        brickHeight = dp(12.5f);
        brickTop = dp(72f);

        float button = dp(30f);
        menuBackBounds.set(dp(10f), dp(9f), dp(78f), dp(9f) + button);
        pauseBounds.set(arenaWidth - dp(42f), dp(9f),
                arenaWidth - dp(10f), dp(9f) + button);
        float skinWidth = Math.min(dp(132f), arenaWidth * 0.36f);
        float skinHeight = Math.min(dp(58f), arenaHeight * 0.18f);
        float skinGap = dp(12f);
        float skinTop = arenaHeight * 0.42f;
        float skinLeft = arenaWidth * 0.5f - skinWidth - skinGap * 0.5f;
        dvdSkinBounds.set(skinLeft, skinTop, skinLeft + skinWidth, skinTop + skinHeight);
        skinLeft = arenaWidth * 0.5f + skinGap * 0.5f;
        cdSkinBounds.set(skinLeft, skinTop, skinLeft + skinWidth, skinTop + skinHeight);
        float actionWidth = Math.min(dp(220f), arenaWidth - dp(36f));
        float actionHeight = dp(40f);
        playBounds.set(arenaWidth * 0.5f - actionWidth * 0.5f,
                arenaHeight * 0.66f,
                arenaWidth * 0.5f + actionWidth * 0.5f,
                arenaHeight * 0.66f + actionHeight);
        menuStatsBounds.set(dp(12f), arenaHeight * 0.82f,
                arenaWidth - dp(12f), arenaHeight - dp(8f));

        float overlayWidth = Math.min(dp(310f), arenaWidth - dp(32f));
        float overlayHeight = Math.min(dp(190f), arenaHeight - dp(28f));
        float overlayTop = (arenaHeight - overlayHeight) * 0.5f;
        float overlayLeft = (arenaWidth - overlayWidth) * 0.5f;
        float actionButtonWidth = Math.min(dp(124f), (overlayWidth - dp(34f)) * 0.5f);
        float actionButtonHeight = dp(34f);
        resumeBounds.set(arenaWidth * 0.5f - actionButtonWidth - dp(5f),
                overlayTop + overlayHeight - dp(52f),
                arenaWidth * 0.5f - dp(5f),
                overlayTop + overlayHeight - dp(52f) + actionButtonHeight);
        pauseExitBounds.set(arenaWidth * 0.5f + dp(5f),
                overlayTop + overlayHeight - dp(52f),
                arenaWidth * 0.5f + dp(5f) + actionButtonWidth,
                overlayTop + overlayHeight - dp(52f) + actionButtonHeight);
        restartBounds.set(arenaWidth * 0.5f - actionButtonWidth - dp(5f),
                overlayTop + overlayHeight - dp(50f),
                arenaWidth * 0.5f - dp(5f),
                overlayTop + overlayHeight - dp(50f) + actionButtonHeight);
        gameOverExitBounds.set(arenaWidth * 0.5f + dp(5f),
                overlayTop + overlayHeight - dp(50f),
                arenaWidth * 0.5f + dp(5f) + actionButtonWidth,
                overlayTop + overlayHeight - dp(50f) + actionButtonHeight);

        if (state == GameState.READY_TO_LAUNCH) {
            attachBallToPaddle();
        }
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        updateGeometry();
        if (state != GameState.MENU_SELECTION && width > 0 && height > 0) {
            buildLevel();
            attachBallToPaddle();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        initializeSound();
        if (active) {
            scheduleFrame();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        stopFrameLoop();
        releaseSound();
        super.onDetachedFromWindow();
    }

    private void initializeSound() {
        if (soundPool != null) {
            return;
        }
        try {
            AudioAttributes attributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            soundPool = new SoundPool.Builder()
                    .setMaxStreams(4)
                    .setAudioAttributes(attributes)
                    .build();
            soundPool.setOnLoadCompleteListener((pool, sampleId, status) -> {
                if (sampleId == soundSampleId && status == 0) {
                    soundLoaded = true;
                }
            });
            soundSampleId = soundPool.load(getContext(), R.raw.dvd_bounce, 1);
        } catch (RuntimeException ignored) {
            soundLoaded = false;
        }
    }

    private void releaseSound() {
        soundLoaded = false;
        soundSampleId = 0;
        if (soundPool != null) {
            soundPool.release();
            soundPool = null;
        }
    }

    private void playEffect(float rate, float volume) {
        if (!soundEnabled || soundPool == null || !soundLoaded || soundSampleId == 0) {
            return;
        }
        soundPool.play(soundSampleId, volume, volume, 1, 0, clamp(rate, 0.65f, 1.5f));
    }

    private boolean needsFrameUpdates() {
        return active && (state == GameState.PLAYING || state == GameState.NEXT_LEVEL);
    }

    private void scheduleFrame() {
        if (!needsFrameUpdates() || frameCallbackPosted) {
            return;
        }
        frameCallbackPosted = true;
        Choreographer.getInstance().postFrameCallback(this);
    }

    private void stopFrameLoop() {
        if (frameCallbackPosted) {
            Choreographer.getInstance().removeFrameCallback(this);
            frameCallbackPosted = false;
        }
        lastFrameNanos = 0L;
        frameAccumulator = 0.0;
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        frameCallbackPosted = false;
        if (!needsFrameUpdates()) {
            return;
        }

        if (lastFrameNanos != 0L) {
            double delta = (frameTimeNanos - lastFrameNanos) / 1_000_000_000.0;
            delta = Math.max(0.0, Math.min(MAX_FRAME_DELTA_SECONDS, delta));
            frameAccumulator += delta;
            int steps = 0;
            while (frameAccumulator >= FIXED_STEP_SECONDS
                    && steps < MAX_PHYSICS_STEPS_PER_FRAME) {
                updateSimulation((float) FIXED_STEP_SECONDS);
                frameAccumulator -= FIXED_STEP_SECONDS;
                steps++;
                if (!needsFrameUpdates()) {
                    frameAccumulator = 0.0;
                    break;
                }
            }
            if (steps == MAX_PHYSICS_STEPS_PER_FRAME) {
                frameAccumulator = Math.min(frameAccumulator, FIXED_STEP_SECONDS);
            }
        }
        lastFrameNanos = frameTimeNanos;
        postInvalidateOnAnimation();
        scheduleFrame();
    }

    private void startGame() {
        score = 0;
        level = 1;
        livesRemaining = 4;
        blocksBrokenThisGame = 0;
        particles.clear();
        ballSpeed = dp(BASE_BALL_SPEED_DP);
        paddleCenterX = arenaWidth * 0.5f;
        buildLevel();
        attachBallToPaddle();
        state = GameState.READY_TO_LAUNCH;
        stopFrameLoop();
        invalidate();
    }

    private void buildLevel() {
        bricks.clear();
        if (arenaWidth <= 0f || arenaHeight <= 0f || brickWidth <= 0f) {
            return;
        }
        int rows = Math.min(7, 4 + (level - 1) / 2);
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < brickColumns; column++) {
                // A deterministic row rhythm mixed with a small random chance gives
                // each level a fresh but always solvable procedural brick layout.
                boolean patternedGap = ((row * 3 + column + level) % 11) == 0;
                if (patternedGap && random.nextFloat() < 0.72f) {
                    continue;
                }
                float left = dp(12f) + column * (brickWidth + brickGap);
                float top = brickTop + row * (brickHeight + brickGap);
                RectF bounds = new RectF(left, top, left + brickWidth, top + brickHeight);
                bricks.add(new Brick(bounds, BRICK_COLORS[(row + level - 1) % BRICK_COLORS.length]));
            }
        }
        if (bricks.isEmpty()) {
            float left = (arenaWidth - brickWidth) * 0.5f;
            bricks.add(new Brick(new RectF(left, brickTop, left + brickWidth,
                    brickTop + brickHeight), BRICK_COLORS[0]));
        }
    }

    private void attachBallToPaddle() {
        ballX = paddleCenterX;
        ballY = paddleTop - ballRadius - dp(1f);
        ballVelocityX = 0f;
        ballVelocityY = 0f;
    }

    private void launchBall() {
        if (state != GameState.READY_TO_LAUNCH) {
            return;
        }
        attachBallToPaddle();
        ballVelocityX = 0f;
        ballVelocityY = -ballSpeed;
        state = GameState.PLAYING;
        lastFrameNanos = 0L;
        frameAccumulator = 0.0;
        scheduleFrame();
        invalidate();
    }

    private void setPaddleCenter(float requestedX) {
        paddleCenterX = clamp(requestedX, paddleWidth * 0.5f,
                arenaWidth - paddleWidth * 0.5f);
        paddleBounds.set(paddleCenterX - paddleWidth * 0.5f, paddleTop,
                paddleCenterX + paddleWidth * 0.5f, paddleTop + paddleHeight);
        if (state == GameState.READY_TO_LAUNCH) {
            attachBallToPaddle();
        }
        invalidate();
    }

    private void updateSimulation(float deltaSeconds) {
        if (state == GameState.NEXT_LEVEL) {
            nextLevelTimer -= deltaSeconds;
            updateParticles(deltaSeconds);
            if (nextLevelTimer <= 0f) {
                level++;
                ballSpeed = Math.min(dp(MAX_BALL_SPEED_DP),
                        dp(BASE_BALL_SPEED_DP) * (float) Math.pow(1.045, level - 1));
                buildLevel();
                attachBallToPaddle();
                state = GameState.READY_TO_LAUNCH;
                lastFrameNanos = 0L;
                frameAccumulator = 0.0;
            }
            invalidate();
            return;
        }
        if (state != GameState.PLAYING) {
            return;
        }

        float travel = (float) Math.hypot(ballVelocityX, ballVelocityY) * deltaSeconds;
        int subSteps = clamp((int) Math.ceil(travel / Math.max(dp(2f), ballRadius * 0.58f)),
                1, 24);
        float subDelta = deltaSeconds / subSteps;
        for (int step = 0; step < subSteps && state == GameState.PLAYING; step++) {
            updateBallSubstep(subDelta);
        }
        updateParticles(deltaSeconds);
        invalidate();
    }

    private void updateBallSubstep(float deltaSeconds) {
        // Normalize overly flat trajectories without changing their total speed.
        // Apply before movement so a side collision can never trap the ball in a
        // long wall-to-wall path with almost no vertical progress.
        constrainBallTrajectory();
        float previousX = ballX;
        float previousY = ballY;
        ballX += ballVelocityX * deltaSeconds;
        ballY += ballVelocityY * deltaSeconds;

        if (ballX - ballRadius < 0f) {
            ballX = ballRadius;
            ballVelocityX = Math.abs(ballVelocityX);
        } else if (ballX + ballRadius > arenaWidth) {
            ballX = arenaWidth - ballRadius;
            ballVelocityX = -Math.abs(ballVelocityX);
        }
        if (ballY - ballRadius < dp(58f)) {
            ballY = dp(58f) + ballRadius;
            ballVelocityY = Math.abs(ballVelocityY);
        }

        // Paddle has a dedicated angle response: contact near an edge sends the
        // ball outward; a center hit keeps it almost vertical at constant speed.
        if (ballVelocityY > 0f
                && previousY + ballRadius <= paddleTop + dp(2f)
                && ballY + ballRadius >= paddleTop
                && ballX + ballRadius >= paddleBounds.left
                && ballX - ballRadius <= paddleBounds.right) {
            ballY = paddleTop - ballRadius - dp(0.2f);
            float offset = clamp((ballX - paddleCenterX) / (paddleWidth * 0.5f),
                    -1f, 1f);
            float angle = (float) Math.toRadians(offset * MAX_PADDLE_ANGLE_DEGREES);
            ballVelocityX = ballSpeed * (float) Math.sin(angle);
            ballVelocityY = -ballSpeed * (float) Math.cos(angle);
            playEffect(0.86f, 0.62f);
        } else {
            // Circle-vs-AABB collision uses the closest point and the contact normal.
            // A mostly horizontal normal identifies a side face (invert vx); a mostly
            // vertical normal identifies top/bottom (invert vy); corners reflect both.
            for (int i = 0; i < bricks.size(); i++) {
                Brick brick = bricks.get(i);
                if (!brick.active || !resolveCircleRect(brick.bounds)) {
                    continue;
                }
                brick.active = false;
                score += 10;
                blocksBrokenThisGame++;
                recordBlockBreak();
                spawnParticles(brick.bounds.centerX(), brick.bounds.centerY(), brick.color);
                playEffect(1.08f + (level % 3) * 0.08f, 0.78f);
                if (countActiveBricks() == 0) {
                    state = GameState.NEXT_LEVEL;
                    nextLevelTimer = 0.82f;
                    playEffect(1.28f, 0.82f);
                }
                break;
            }
        }

        if (ballY - ballRadius > arenaHeight + dp(2f)) {
            loseLife();
        }
    }

    /**
     * Resolves a circle against an axis-aligned rectangle. The closest point gives
     * the face/corner normal; penetration is removed before reflecting the velocity.
     */
    private void constrainBallTrajectory() {
        float speed = (float) Math.hypot(ballVelocityX, ballVelocityY);
        if (speed <= 0.001f) {
            return;
        }
        float minimumVertical = speed * MIN_VERTICAL_SPEED_RATIO;
        if (Math.abs(ballVelocityY) >= minimumVertical) {
            return;
        }
        float verticalDirection = ballVelocityY < 0f ? -1f : 1f;
        if (Math.abs(ballVelocityY) < 0.001f) {
            verticalDirection = -1f;
        }
        float horizontalDirection = ballVelocityX < 0f ? -1f : 1f;
        ballVelocityY = verticalDirection * minimumVertical;
        ballVelocityX = horizontalDirection
                * (float) Math.sqrt(Math.max(0f, speed * speed
                - minimumVertical * minimumVertical));
    }

    private boolean resolveCircleRect(RectF rectangle) {
        float closestX = clamp(ballX, rectangle.left, rectangle.right);
        float closestY = clamp(ballY, rectangle.top, rectangle.bottom);
        float dx = ballX - closestX;
        float dy = ballY - closestY;
        float distanceSquared = dx * dx + dy * dy;
        float radiusSquared = ballRadius * ballRadius;
        if (distanceSquared > radiusSquared) {
            return false;
        }

        float normalX;
        float normalY;
        float distance;
        if (distanceSquared < 0.0001f) {
            float toLeft = Math.abs(ballX - rectangle.left);
            float toRight = Math.abs(rectangle.right - ballX);
            float toTop = Math.abs(ballY - rectangle.top);
            float toBottom = Math.abs(rectangle.bottom - ballY);
            float minimum = Math.min(Math.min(toLeft, toRight), Math.min(toTop, toBottom));
            if (minimum == toLeft) {
                normalX = -1f;
                normalY = 0f;
            } else if (minimum == toRight) {
                normalX = 1f;
                normalY = 0f;
            } else if (minimum == toTop) {
                normalX = 0f;
                normalY = -1f;
            } else {
                normalX = 0f;
                normalY = 1f;
            }
            distance = 0f;
        } else {
            distance = (float) Math.sqrt(distanceSquared);
            normalX = dx / distance;
            normalY = dy / distance;
        }

        float penetration = Math.max(0f, ballRadius - distance) + dp(0.18f);
        ballX += normalX * penetration;
        ballY += normalY * penetration;

        float approachSpeed = ballVelocityX * normalX + ballVelocityY * normalY;
        if (approachSpeed >= 0f) {
            return false;
        }
        if (Math.abs(normalX) > Math.abs(normalY) * 1.18f) {
            ballVelocityX = -ballVelocityX;
        } else if (Math.abs(normalY) > Math.abs(normalX) * 1.18f) {
            ballVelocityY = -ballVelocityY;
        } else {
            ballVelocityX -= 2f * approachSpeed * normalX;
            ballVelocityY -= 2f * approachSpeed * normalY;
        }
        return true;
    }

    private int countActiveBricks() {
        int activeCount = 0;
        for (Brick brick : bricks) {
            if (brick.active) {
                activeCount++;
            }
        }
        return activeCount;
    }

    private void loseLife() {
        livesRemaining = Math.max(0, livesRemaining - 1);
        totalDeaths++;
        preferences.edit().putInt(PREF_TOTAL_DEATHS, totalDeaths).apply();
        playEffect(0.68f, 0.82f);
        if (livesRemaining <= 0) {
            state = GameState.GAME_OVER;
            stopFrameLoop();
        } else {
            state = GameState.READY_TO_LAUNCH;
            attachBallToPaddle();
            stopFrameLoop();
        }
        invalidate();
    }

    private void recordBlockBreak() {
        totalBlocksBroken++;
        highScore = Math.max(highScore, score);
        preferences.edit()
                .putInt(PREF_HIGH_SCORE, highScore)
                .putInt(PREF_TOTAL_BLOCKS, totalBlocksBroken)
                .apply();
    }

    private void spawnParticles(float x, float y, int color) {
        for (int i = 0; i < 6; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            float speed = dp(34f) + random.nextFloat() * dp(72f);
            particles.add(new Particle(x, y,
                    (float) Math.cos(angle) * speed,
                    (float) Math.sin(angle) * speed,
                    color));
        }
    }

    private void updateParticles(float deltaSeconds) {
        Iterator<Particle> iterator = particles.iterator();
        while (iterator.hasNext()) {
            Particle particle = iterator.next();
            particle.x += particle.velocityX * deltaSeconds;
            particle.y += particle.velocityY * deltaSeconds;
            particle.velocityY += dp(150f) * deltaSeconds;
            particle.life -= deltaSeconds;
            if (particle.life <= 0f) {
                iterator.remove();
            }
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (arenaWidth != getWidth() || arenaHeight != getHeight()) {
            updateGeometry();
        }
        drawBackground(canvas);
        if (state == GameState.MENU_SELECTION) {
            drawSelectionMenu(canvas);
            return;
        }

        drawBricks(canvas);
        drawParticles(canvas);
        drawPaddle(canvas);
        drawBall(canvas);
        drawHud(canvas);

        if (state == GameState.READY_TO_LAUNCH) {
            drawPill(canvas, arenaWidth * 0.5f, paddleTop - dp(37f),
                    "TOQUE PARA LANÇAR", Color.rgb(28, 108, 169));
        } else if (state == GameState.PAUSED) {
            drawPauseOverlay(canvas);
        } else if (state == GameState.NEXT_LEVEL) {
            drawCenterMessage(canvas, "FASE CONCLUÍDA",
                    "Preparando a fase " + (level + 1));
        } else if (state == GameState.GAME_OVER) {
            drawGameOver(canvas);
        }
    }

    private void drawBackground(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0f, 0f, arenaWidth, arenaHeight,
                new int[]{Color.rgb(7, 14, 28), Color.rgb(12, 27, 49),
                        Color.rgb(6, 12, 25)}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0f, 0f, arenaWidth, arenaHeight, paint);
        paint.setShader(null);
        paint.setColor(Color.argb(26, 100, 166, 221));
        paint.setStrokeWidth(dp(0.7f));
        for (int y = (int) dp(64f); y < arenaHeight; y += (int) dp(32f)) {
            canvas.drawLine(dp(10f), y, arenaWidth - dp(10f), y, paint);
        }
        paint.setColor(Color.argb(42, 92, 156, 211));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1f));
        canvas.drawRoundRect(dp(5f), dp(5f), arenaWidth - dp(5f),
                arenaHeight - dp(5f), dp(13f), dp(13f), paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawSelectionMenu(Canvas canvas) {
        drawButton(canvas, menuBackBounds, "‹ DVD", false);
        drawCenteredText(canvas, "BRICK BREAKER", arenaWidth * 0.5f,
                arenaHeight * 0.20f, dp(25f), Color.WHITE);
        drawCenteredText(canvas, "ESCOLHA A BOLINHA", arenaWidth * 0.5f,
                arenaHeight * 0.31f, dp(10f), Color.rgb(171, 195, 221));
        drawSkinChoice(canvas, dvdSkinBounds, "📀", "DVD", selectedBallSkin == 0);
        drawSkinChoice(canvas, cdSkinBounds, "💿", "CD", selectedBallSkin == 1);
        drawButton(canvas, playBounds, "JOGAR", true);
        drawStatsLine(canvas, menuStatsBounds.centerY(),
                "RECORDE " + highScore + "   •   BLOCOS " + totalBlocksBroken
                        + "   •   MORTES " + totalDeaths);
        drawCenteredText(canvas, "Toque na plataforma para controlar e lançar",
                arenaWidth * 0.5f, arenaHeight - dp(3f),
                dp(7.5f), Color.rgb(111, 140, 173));
    }

    private void drawSkinChoice(Canvas canvas, RectF bounds, String emoji,
                                String label, boolean selected) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(selected ? Color.rgb(25, 83, 122) : Color.rgb(17, 31, 50));
        canvas.drawRoundRect(bounds, dp(10f), dp(10f), paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(selected ? dp(2f) : dp(0.9f));
        paint.setColor(selected ? Color.rgb(79, 190, 255) : Color.rgb(55, 79, 108));
        canvas.drawRoundRect(bounds, dp(10f), dp(10f), paint);
        drawCenteredText(canvas, emoji, bounds.centerX(),
                bounds.top + bounds.height() * 0.48f, dp(27f), Color.WHITE);
        drawCenteredText(canvas, label, bounds.centerX(),
                bounds.bottom - dp(8f), dp(9f), Color.WHITE);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawStatsLine(Canvas canvas, float centerY, String text) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(180, 9, 21, 37));
        canvas.drawRoundRect(menuStatsBounds, dp(7f), dp(7f), paint);
        drawCenteredText(canvas, text, arenaWidth * 0.5f, centerY + dp(3f),
                dp(8f), Color.rgb(198, 216, 235));
    }

    private void drawBricks(Canvas canvas) {
        for (Brick brick : bricks) {
            if (!brick.active) {
                continue;
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(brick.color);
            canvas.drawRoundRect(brick.bounds, dp(3f), dp(3f), paint);
            paint.setColor(Color.argb(90, 255, 255, 255));
            canvas.drawRoundRect(brick.bounds.left + dp(1f), brick.bounds.top + dp(1f),
                    brick.bounds.right - dp(1f), brick.bounds.top + dp(3f),
                    dp(1.2f), dp(1.2f), paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(0.6f));
            paint.setColor(Color.argb(110, 0, 0, 0));
            canvas.drawRoundRect(brick.bounds, dp(3f), dp(3f), paint);
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawParticles(Canvas canvas) {
        for (Particle particle : particles) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(particle.color);
            paint.setAlpha((int) (255f * clamp(particle.life / 0.25f, 0f, 1f)));
            canvas.drawCircle(particle.x, particle.y,
                    dp(1.3f) + dp(1.4f) * clamp(particle.life / 0.25f, 0f, 1f), paint);
        }
        paint.setAlpha(255);
    }

    private void drawPaddle(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(paddleBounds.left, paddleBounds.top,
                paddleBounds.left, paddleBounds.bottom,
                Color.rgb(128, 221, 255), Color.rgb(24, 111, 184),
                Shader.TileMode.CLAMP));
        canvas.drawRoundRect(paddleBounds, dp(5f), dp(5f), paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(0.8f));
        paint.setColor(Color.rgb(201, 242, 255));
        canvas.drawRoundRect(paddleBounds, dp(5f), dp(5f), paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawBall(Canvas canvas) {
        String emoji = selectedBallSkin == 0 ? "📀" : "💿";
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(ballRadius * 2.55f);
        textPaint.setColor(Color.WHITE);
        Paint.FontMetrics metrics = textPaint.getFontMetrics();
        float baseline = ballY - (metrics.ascent + metrics.descent) * 0.5f;
        canvas.drawText(emoji, ballX, baseline, textPaint);
    }

    private void drawHud(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(210, 7, 16, 29));
        canvas.drawRoundRect(dp(8f), dp(7f), arenaWidth - dp(8f),
                dp(51f), dp(9f), dp(9f), paint);
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTextSize(dp(10f));
        textPaint.setColor(Color.WHITE);
        canvas.drawText("PONTOS  " + score, dp(16f), dp(24f), textPaint);
        textPaint.setTextSize(dp(8f));
        textPaint.setColor(Color.rgb(170, 195, 221));
        canvas.drawText("FASE " + level + "   •   BLOCOS " + blocksBrokenThisGame,
                dp(16f), dp(40f), textPaint);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(dp(13f));
        int firstRemainingLife = 4 - livesRemaining;
        for (int i = firstRemainingLife; i < LIFE_EMOJIS.length; i++) {
            float x = arenaWidth - dp(55f) - (LIFE_EMOJIS.length - 1 - i) * dp(17f);
            canvas.drawText(LIFE_EMOJIS[i], x, dp(31f), textPaint);
        }
        if (state == GameState.PLAYING) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.rgb(29, 48, 70));
            canvas.drawRoundRect(pauseBounds, dp(7f), dp(7f), paint);
            paint.setColor(Color.WHITE);
            float barTop = pauseBounds.top + dp(8f);
            canvas.drawRoundRect(pauseBounds.centerX() - dp(5f), barTop,
                    pauseBounds.centerX() - dp(2f), barTop + dp(13f), dp(1f), dp(1f), paint);
            canvas.drawRoundRect(pauseBounds.centerX() + dp(2f), barTop,
                    pauseBounds.centerX() + dp(5f), barTop + dp(13f), dp(1f), dp(1f), paint);
        }
    }

    private void drawPill(Canvas canvas, float centerX, float centerY,
                          String label, int color) {
        float width = Math.min(dp(190f), textWidth(label, dp(9f)) + dp(24f));
        RectF bounds = new RectF(centerX - width * 0.5f, centerY - dp(12f),
                centerX + width * 0.5f, centerY + dp(12f));
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(220, 8, 17, 31));
        canvas.drawRoundRect(bounds, dp(8f), dp(8f), paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1f));
        paint.setColor(color);
        canvas.drawRoundRect(bounds, dp(8f), dp(8f), paint);
        drawCenteredText(canvas, label, centerX, centerY + dp(3f), dp(9f), Color.WHITE);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawPauseOverlay(Canvas canvas) {
        drawOverlayScrim(canvas);
        RectF card = overlayCard();
        drawOverlayCard(canvas, card, "JOGO PAUSADO",
                "A partida continua de onde parou");
        drawButton(canvas, resumeBounds, "CONTINUAR", true);
        drawButton(canvas, pauseExitBounds, "SAIR", false);
    }

    private void drawGameOver(Canvas canvas) {
        drawOverlayScrim(canvas);
        RectF card = overlayCard();
        drawOverlayCard(canvas, card, "GAME OVER",
                "Pontos " + score + "   •   Fase " + level);
        drawCenteredText(canvas, "Recorde " + highScore + "   Blocos " + totalBlocksBroken
                        + "   Mortes " + totalDeaths,
                arenaWidth * 0.5f, card.centerY() + dp(10f),
                dp(8f), Color.rgb(179, 203, 227));
        drawButton(canvas, restartBounds, "JOGAR NOVAMENTE", true);
        drawButton(canvas, gameOverExitBounds, "SAIR", false);
    }

    private void drawOverlayScrim(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(196, 0, 3, 10));
        canvas.drawRect(0f, 0f, arenaWidth, arenaHeight, paint);
    }

    private RectF overlayCard() {
        float width = Math.min(dp(310f), arenaWidth - dp(32f));
        float height = Math.min(dp(190f), arenaHeight - dp(28f));
        float left = (arenaWidth - width) * 0.5f;
        float top = (arenaHeight - height) * 0.5f;
        return new RectF(left, top, left + width, top + height);
    }

    private void drawOverlayCard(Canvas canvas, RectF card,
                                 String title, String subtitle) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(13, 26, 44));
        canvas.drawRoundRect(card, dp(14f), dp(14f), paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.2f));
        paint.setColor(Color.rgb(56, 119, 166));
        canvas.drawRoundRect(card, dp(14f), dp(14f), paint);
        drawCenteredText(canvas, title, card.centerX(), card.top + dp(35f),
                dp(17f), Color.WHITE);
        drawCenteredText(canvas, subtitle, card.centerX(), card.top + dp(61f),
                dp(9f), Color.rgb(194, 211, 229));
    }

    private void drawCenterMessage(Canvas canvas, String title, String subtitle) {
        drawOverlayScrim(canvas);
        drawCenteredText(canvas, title, arenaWidth * 0.5f, arenaHeight * 0.47f,
                dp(19f), Color.WHITE);
        drawCenteredText(canvas, subtitle, arenaWidth * 0.5f, arenaHeight * 0.57f,
                dp(10f), Color.rgb(190, 216, 240));
    }

    private void drawButton(Canvas canvas, RectF bounds, String label, boolean primary) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(primary ? Color.rgb(23, 119, 190) : Color.rgb(29, 47, 68));
        canvas.drawRoundRect(bounds, dp(8f), dp(8f), paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(0.8f));
        paint.setColor(primary ? Color.rgb(111, 207, 255) : Color.rgb(74, 101, 132));
        canvas.drawRoundRect(bounds, dp(8f), dp(8f), paint);
        drawCenteredText(canvas, label, bounds.centerX(),
                bounds.centerY() + dp(3f), dp(9f), Color.WHITE);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawCenteredText(Canvas canvas, String value, float centerX,
                                  float baseline, float size, int color) {
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(size);
        textPaint.setColor(color);
        canvas.drawText(value, centerX, baseline, textPaint);
    }

    private float textWidth(String value, float size) {
        textPaint.setTextSize(size);
        return textPaint.measureText(value);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float touchX = event.getX();
        float touchY = event.getY();
        int action = event.getActionMasked();

        if (action == MotionEvent.ACTION_DOWN) {
            if (state == GameState.PLAYING) {
                if (pauseBounds.contains(touchX, touchY)) {
                    state = GameState.PAUSED;
                    stopFrameLoop();
                    invalidate();
                    performClick();
                    return true;
                }
                setPaddleCenter(touchX);
            } else if (state == GameState.READY_TO_LAUNCH) {
                setPaddleCenter(touchX);
                launchBall();
            }
            return true;
        }

        if (action == MotionEvent.ACTION_MOVE) {
            if (state == GameState.PLAYING || state == GameState.READY_TO_LAUNCH) {
                setPaddleCenter(touchX);
                return true;
            }
        }

        if (action == MotionEvent.ACTION_UP) {
            if (state == GameState.MENU_SELECTION) {
                if (menuBackBounds.contains(touchX, touchY)) {
                    exitToCatalog();
                    return true;
                } else if (dvdSkinBounds.contains(touchX, touchY)) {
                    selectedBallSkin = 0;
                    preferences.edit().putInt(PREF_BALL_SKIN, selectedBallSkin).apply();
                } else if (cdSkinBounds.contains(touchX, touchY)) {
                    selectedBallSkin = 1;
                    preferences.edit().putInt(PREF_BALL_SKIN, selectedBallSkin).apply();
                } else if (playBounds.contains(touchX, touchY)) {
                    startGame();
                } else {
                    performClick();
                    return true;
                }
            } else if (state == GameState.PAUSED) {
                if (resumeBounds.contains(touchX, touchY)) {
                    state = GameState.PLAYING;
                    lastFrameNanos = 0L;
                    frameAccumulator = 0.0;
                    scheduleFrame();
                } else if (pauseExitBounds.contains(touchX, touchY)) {
                    exitToCatalog();
                }
            } else if (state == GameState.GAME_OVER) {
                if (restartBounds.contains(touchX, touchY)) {
                    startGame();
                } else if (gameOverExitBounds.contains(touchX, touchY)) {
                    exitToCatalog();
                }
            }
            invalidate();
            performClick();
            return true;
        }
        if (action == MotionEvent.ACTION_CANCEL) {
            return true;
        }
        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility != VISIBLE) {
            stopFrameLoop();
        } else if (active) {
            scheduleFrame();
        }
    }

    private static final class Brick {
        final RectF bounds;
        final int color;
        boolean active = true;

        Brick(RectF bounds, int color) {
            this.bounds = bounds;
            this.color = color;
        }
    }

    private static final class Particle {
        float x;
        float y;
        final float velocityX;
        float velocityY;
        final int color;
        float life = 0.25f;

        Particle(float x, float y, float velocityX, float velocityY, int color) {
            this.x = x;
            this.y = y;
            this.velocityX = velocityX;
            this.velocityY = velocityY;
            this.color = color;
        }
    }
}
