package com.dvd.screen;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.AudioManager;
import android.media.ToneGenerator;

import java.util.ArrayList;
import java.util.Comparator;

/**
 * Native 2D side-view CD/DVD stacking game.
 *
 * Media are intentionally rendered only as thin horizontal side profiles.
 * Rotation is clamped to a small angle so no disc can ever stand upright or
 * turn into a front-facing circular sprite.
 */
final class CdDvdTowerGame {
    static final int ACTION_NONE = 0;
    static final int ACTION_BACK = 1;

    private static final int TYPE_CD = 0;
    private static final int TYPE_DVD = 1;
    private static final float MAX_ANGLE_RADIANS = 0.22f;
    private static final double FIXED_STEP = 1.0 / 120.0;
    private static final float GRAVITY_DP = 4400f;

    private final Context context;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path profilePath = new Path();
    private final RectF backBounds = new RectF();
    private final RectF restartBounds = new RectF();
    private final RectF dropBounds = new RectF();
    private final ArrayList<Disc> discs = new ArrayList<>();

    private ToneGenerator toneGenerator;
    private float density = 1f;
    private float viewWidth;
    private float viewHeight;
    private float floorY;
    private float cameraOffset;
    private float cameraTarget;
    private float platformLeft;
    private float platformRight;
    private float horizontalSpeed;
    private float movingDirection = 1f;
    private float accumulator;
    private long previousFrameNanos;
    private int score;
    private int bestScore;
    private int placedCount;
    private int spawnSequence;
    private int cdLives = 2;
    private int dvdLives = 2;
    private boolean started;
    private boolean gameOver;
    private Disc movingDisc;
    private Disc fallingDisc;

    CdDvdTowerGame(Context context) {
        this.context = context.getApplicationContext();
        textPaint.setColor(Color.WHITE);
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTypeface(android.graphics.Typeface.create(
                "sans-serif-medium", android.graphics.Typeface.NORMAL));
    }

    void start(int width, int height, float screenDensity) {
        density = Math.max(0.75f, screenDensity);
        viewWidth = Math.max(1f, width);
        viewHeight = Math.max(1f, height);
        floorY = viewHeight - dp(48f);
        float platformWidth = Math.min(dp(190f), Math.max(dp(138f), viewWidth * 0.50f));
        platformWidth = Math.min(platformWidth, Math.max(dp(80f), viewWidth - dp(24f)));
        platformLeft = (viewWidth - platformWidth) * 0.5f;
        platformRight = platformLeft + platformWidth;
        cameraOffset = 0f;
        cameraTarget = 0f;
        accumulator = 0f;
        previousFrameNanos = 0L;
        score = 0;
        placedCount = 0;
        spawnSequence = 0;
        cdLives = 2;
        dvdLives = 2;
        gameOver = false;
        discs.clear();
        fallingDisc = null;
        bestScore = context.getSharedPreferences(
                "dvd_screen_settings", Context.MODE_PRIVATE)
                .getInt("cd_dvd_tower_best", 0);
        spawnMovingDisc();
        started = true;
    }

    boolean isGameOver() {
        return gameOver;
    }

    int handleTap(float x, float y) {
        if (backBounds.contains(x, y)) {
            return ACTION_BACK;
        }
        if (gameOver) {
            if (restartBounds.contains(x, y)) {
                restart();
            }
            return ACTION_NONE;
        }
        if (movingDisc != null && fallingDisc == null) {
            dropMovingDisc();
        }
        return ACTION_NONE;
    }

    void dropOrRestart() {
        if (!started) {
            return;
        }
        if (gameOver) {
            restart();
        } else if (movingDisc != null && fallingDisc == null) {
            dropMovingDisc();
        }
    }

    private void restart() {
        start(Math.round(viewWidth), Math.round(viewHeight), density);
    }

    void draw(Canvas canvas, int width, int height, float screenDensity) {
        if (!started || Math.abs(viewWidth - width) > 1f
                || Math.abs(viewHeight - height) > 1f
                || Math.abs(density - screenDensity) > 0.01f) {
            start(width, height, screenDensity);
        }

        long now = System.nanoTime();
        if (previousFrameNanos == 0L) {
            previousFrameNanos = now;
        } else if (!gameOver) {
            double delta = Math.min(0.05,
                    Math.max(0.0, (now - previousFrameNanos) / 1_000_000_000.0));
            previousFrameNanos = now;
            accumulator += delta;
            while (accumulator >= FIXED_STEP) {
                step((float) FIXED_STEP);
                accumulator -= FIXED_STEP;
            }
        } else {
            previousFrameNanos = now;
        }

        updateCamera();
        drawBackground(canvas);
        drawPlatform(canvas);

        for (Disc disc : discs) {
            drawDisc(canvas, disc, disc.y + cameraOffset, false);
        }
        if (movingDisc != null) {
            drawDisc(canvas, movingDisc, movingDisc.y + cameraOffset, true);
            drawMovingGuide(canvas);
        }

        drawHud(canvas);
        if (gameOver) {
            drawGameOver(canvas);
        }
    }

    private void step(float dt) {
        if (movingDisc != null && fallingDisc == null) {
            float top = getTowerTop();
            movingDisc.y = top - dp(64f);
            horizontalSpeed = dp(165f + Math.min(255f, placedCount * 9f));
            float half = movingDisc.width * 0.5f;
            movingDisc.x += movingDirection * horizontalSpeed * dt;
            if (movingDisc.x < half + dp(12f)) {
                movingDisc.x = half + dp(12f);
                movingDirection = 1f;
            } else if (movingDisc.x > viewWidth - half - dp(12f)) {
                movingDisc.x = viewWidth - half - dp(12f);
                movingDirection = -1f;
            }
        }
        if (discs.isEmpty()) return;
        for (Disc disc : discs) {
            disc.previousY = disc.y;
            disc.velocityY = Math.min(dp(1900f), disc.velocityY + dp(GRAVITY_DP) * dt);
            disc.x += disc.velocityX * dt;
            disc.y += disc.velocityY * dt;
            disc.angle += disc.angularVelocity * dt;
            if (disc.angle > MAX_ANGLE_RADIANS) {
                disc.angle = MAX_ANGLE_RADIANS;
                disc.angularVelocity = 0f;
            } else if (disc.angle < -MAX_ANGLE_RADIANS) {
                disc.angle = -MAX_ANGLE_RADIANS;
                disc.angularVelocity = 0f;
            }
            disc.angularVelocity *= Math.pow(0.72f, dt * 60f);
            disc.velocityX *= Math.pow(0.998f, dt * 60f);
        }
        discs.sort(Comparator.comparingDouble((Disc item) -> item.y).reversed());
        for (int i = 0; i < discs.size();) {
            Disc disc = discs.get(i);
            resolveSupport(disc, dt);
            if (hasFallenOut(disc)) {
                discs.remove(i);
                loseLifeFor(disc);
                if (gameOver) return;
            } else {
                i++;
            }
        }
        if (!gameOver && movingDisc == null && fallingDisc == null) spawnMovingDisc();
    }

    private void resolveSupport(Disc disc, float dt) {
        float halfWidth = extentX(disc);
        float halfHeight = extentY(disc);
        float oldBottom = disc.previousY + halfHeight;
        float bottom = disc.y + halfHeight;
        float supportTop = Float.POSITIVE_INFINITY;
        float supportCenter = (platformLeft + platformRight) * 0.5f;
        float scoreCenter = supportCenter;
        float supportVelocity = 0f;
        float supportMass = 1f;
        Disc supportingDisc = null;
        float overlapLeft = Math.max(disc.x - halfWidth, platformLeft);
        float overlapRight = Math.min(disc.x + halfWidth, platformRight);
        boolean platformCrossing = oldBottom <= floorY + dp(5f) && bottom >= floorY - dp(3f);
        boolean platformResting = disc.supported && Math.abs(bottom - floorY) <= dp(5f)
                && disc.velocityY >= -dp(5f);
        if (overlapRight - overlapLeft > dp(2f) && (platformCrossing || platformResting)) {
            supportTop = floorY;
            supportCenter = (platformLeft + platformRight) * 0.5f;
            scoreCenter = supportCenter;
        }
        for (Disc lower : discs) {
            if (lower == disc || lower.y <= disc.y + dp(2f)) continue;
            float lowerHalfWidth = extentX(lower);
            float lowerHalfHeight = extentY(lower);
            float left = Math.max(disc.x - halfWidth, lower.x - lowerHalfWidth);
            float right = Math.min(disc.x + halfWidth, lower.x + lowerHalfWidth);
            float overlap = right - left;
            if (overlap <= dp(2f)) continue;
            float top = lower.y - lowerHalfHeight;
            boolean crossing = oldBottom <= top + dp(5f) && bottom >= top - dp(3f);
            boolean resting = disc.supported && Math.abs(bottom - top) <= dp(5f)
                    && disc.velocityY >= -dp(5f);
            if ((crossing || resting) && top < supportTop && top >= disc.y - dp(2f)) {
                supportTop = top;
                overlapLeft = left;
                overlapRight = right;
                supportCenter = lower.x;
                scoreCenter = lower.x;
                supportVelocity = lower.velocityX;
                supportMass = lower.mass;
                supportingDisc = lower;
            }
        }
        if (supportTop == Float.POSITIVE_INFINITY) {
            disc.supported = false;
            return;
        }
        boolean firstContact = !disc.supported;
        float impactSpeed = Math.max(0f, disc.velocityY);
        disc.supported = true;
        disc.y = supportTop - halfHeight;
        disc.velocityY = 0f;
        float offset = disc.x - supportCenter;
        float normalizedOffset = clamp(offset / Math.max(dp(1f), disc.width * 0.5f), -1f, 1f);
        float overlap = Math.max(0f, overlapRight - overlapLeft);
        float supportRatio = clamp(overlap / Math.max(dp(1f), disc.width), 0f, 1f);
        if (firstContact) {
            disc.angularVelocity += normalizedOffset * Math.min(impactSpeed, dp(900f)) * 0.0028f;
            if (supportingDisc != null && impactSpeed > dp(80f)) {
                supportingDisc.velocityX += normalizedOffset * impactSpeed
                        * (disc.mass / Math.max(0.5f, supportMass)) * 0.006f;
                supportingDisc.angularVelocity += normalizedOffset * impactSpeed * 0.0007f;
            }
        }
        if (supportRatio < 0.88f) {
            float unstable = (0.88f - supportRatio) / 0.88f;
            disc.velocityX += Math.signum(offset) * dp(GRAVITY_DP) * dt * unstable * 0.025f;
            disc.angularVelocity += Math.signum(offset) * unstable * dt * 0.70f;
        }
        disc.velocityX += (float) Math.sin(disc.angle) * dp(GRAVITY_DP) * dt * 0.18f;
        float relativeVelocity = disc.velocityX - supportVelocity;
        relativeVelocity *= Math.pow(0.72f, dt * 60f);
        if (Math.abs(relativeVelocity) < dp(3f)) relativeVelocity = 0f;
        disc.velocityX = supportVelocity + relativeVelocity;
        if (!disc.landed) {
            disc.landed = true;
            if (disc == fallingDisc) {
                recordSuccessfulStack(disc, scoreCenter);
                fallingDisc = null;
                if (!gameOver) spawnMovingDisc();
                playTone(ToneGenerator.TONE_PROP_ACK, 80);
            }
        }
    }

    private void recordSuccessfulStack(Disc disc, float supportCenter) {
        float alignmentError = Math.abs(disc.x - supportCenter);
        float accuracy = 1f - clamp(alignmentError / (disc.width * 0.52f), 0f, 1f);
        int bonus = Math.round(accuracy * 12f);
        score += 10 + bonus;
        placedCount++;
        if (score > bestScore) {
            bestScore = score;
            context.getSharedPreferences(
                    "dvd_screen_settings", Context.MODE_PRIVATE).edit()
                    .putInt("cd_dvd_tower_best", bestScore)
                    .apply();
        }
    }

    private boolean hasFallenOut(Disc disc) {
        float halfWidth = extentX(disc);
        float halfHeight = extentY(disc);
        return disc.x + halfWidth < -dp(24f)
                || disc.x - halfWidth > viewWidth + dp(24f)
                || disc.y - halfHeight > floorY + dp(48f);
    }

    private void loseLifeFor(Disc disc) {
        if (disc == fallingDisc) fallingDisc = null;
        if (disc.type == TYPE_CD) {
            cdLives = Math.max(0, cdLives - 1);
        } else {
            dvdLives = Math.max(0, dvdLives - 1);
        }
        playTone(ToneGenerator.TONE_PROP_NACK, 155);
        if (cdLives + dvdLives == 0) finishGame();
    }

    private void finishGame() {
        if (gameOver) return;
        gameOver = true;
        movingDisc = null;
        fallingDisc = null;
        if (score > bestScore) bestScore = score;
        context.getSharedPreferences("dvd_screen_settings", Context.MODE_PRIVATE).edit()
                .putInt("cd_dvd_tower_best", bestScore).apply();
        playTone(ToneGenerator.TONE_PROP_NACK, 260);
    }

    private void spawnMovingDisc() {
        if (gameOver) return;
        int sequence = spawnSequence++;
        int type = (sequence % 2 == 0) ? TYPE_CD : TYPE_DVD;
        float width = Math.max(dp(76f), Math.min(dp(124f), viewWidth * 0.30f));
        float thickness = dp(type == TYPE_CD ? 9f : 10f);
        float half = width * 0.5f;
        movingDirection = (sequence % 2 == 0) ? 1f : -1f;
        float startX = movingDirection > 0f
                ? half + dp(12f) : viewWidth - half - dp(12f);
        movingDisc = new Disc(type, startX, getTowerTop() - dp(64f),
                width, thickness, type == TYPE_CD ? 0.88f : 1.0f);
    }

    private void dropMovingDisc() {
        if (movingDisc == null || fallingDisc != null || gameOver) {
            return;
        }
        fallingDisc = movingDisc;
        movingDisc = null;
        fallingDisc.velocityX = 0f;
        fallingDisc.velocityY = dp(24f);
        fallingDisc.landed = false;
        fallingDisc.supported = false;
        discs.add(fallingDisc);
    }

    private float getTowerTop() {
        float top = floorY;
        for (Disc disc : discs) {
            top = Math.min(top, disc.y - extentY(disc));
        }
        return top;
    }

    private void updateCamera() {
        float desired = Math.max(0f, viewHeight * 0.30f - getTowerTop());
        cameraTarget = desired;
        cameraOffset += (cameraTarget - cameraOffset) * 0.12f;
        if (Math.abs(cameraTarget - cameraOffset) < dp(0.25f)) {
            cameraOffset = cameraTarget;
        }
    }

    private float extentX(Disc disc) {
        float cosine = (float) Math.abs(Math.cos(disc.angle));
        float sine = (float) Math.abs(Math.sin(disc.angle));
        return (cosine * disc.width + sine * disc.thickness) * 0.5f;
    }

    private float extentY(Disc disc) {
        float cosine = (float) Math.abs(Math.cos(disc.angle));
        float sine = (float) Math.abs(Math.sin(disc.angle));
        return (sine * disc.width + cosine * disc.thickness) * 0.5f;
    }

    private void drawBackground(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0f, 0f, 0f, viewHeight,
                new int[]{Color.rgb(8, 16, 28), Color.rgb(4, 8, 15)},
                null, Shader.TileMode.CLAMP));
        canvas.drawRect(0f, 0f, viewWidth, viewHeight, paint);
        paint.setShader(null);

        paint.setColor(Color.argb(24, 116, 163, 213));
        paint.setStrokeWidth(dp(1f));
        float step = dp(32f);
        float gridOffset = (cameraOffset * 0.25f) % step;
        for (float x = 0f; x <= viewWidth; x += step) {
            canvas.drawLine(x, 0f, x, viewHeight, paint);
        }
        for (float y = gridOffset; y <= viewHeight; y += step) {
            canvas.drawLine(0f, y, viewWidth, y, paint);
        }
    }

    private void drawPlatform(Canvas canvas) {
        float screenY = floorY + cameraOffset;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(22, 35, 50));
        canvas.drawRoundRect(platformLeft, screenY, platformRight,
                screenY + dp(15f), dp(4f), dp(4f), paint);
        paint.setColor(Color.rgb(65, 115, 158));
        canvas.drawRect(platformLeft, screenY, platformRight,
                screenY + dp(2f), paint);
        paint.setColor(Color.argb(65, 142, 187, 225));
        canvas.drawRect(platformLeft + dp(5f), screenY + dp(4f),
                platformRight - dp(5f), screenY + dp(5f), paint);
    }

    private void drawDisc(Canvas canvas, Disc disc, float screenY, boolean moving) {
        int save = canvas.save();
        canvas.translate(disc.x, screenY);
        canvas.rotate((float) Math.toDegrees(disc.angle));

        float halfWidth = disc.width * 0.5f;
        float halfHeight = disc.thickness * 0.5f;
        float notchHalf = dp(5f);
        float notchDepth = dp(2.1f);

        profilePath.reset();
        profilePath.moveTo(-halfWidth, -halfHeight);
        profilePath.lineTo(-notchHalf - dp(2f), -halfHeight);
        profilePath.lineTo(-notchHalf, -halfHeight + notchDepth);
        profilePath.lineTo(notchHalf, -halfHeight + notchDepth);
        profilePath.lineTo(notchHalf + dp(2f), -halfHeight);
        profilePath.lineTo(halfWidth, -halfHeight);
        profilePath.lineTo(halfWidth, halfHeight);
        profilePath.lineTo(-halfWidth, halfHeight);
        profilePath.close();

        int[] colors = disc.type == TYPE_CD
                ? new int[]{Color.rgb(245, 250, 255), Color.rgb(111, 137, 158),
                Color.rgb(228, 237, 244), Color.rgb(91, 111, 132)}
                : new int[]{Color.rgb(255, 228, 160), Color.rgb(148, 111, 83),
                Color.rgb(229, 207, 174), Color.rgb(94, 83, 112)};
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0f, -halfHeight, 0f, halfHeight,
                colors, null, Shader.TileMode.CLAMP));
        canvas.drawPath(profilePath, paint);
        paint.setShader(null);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(0.8f));
        paint.setColor(disc.type == TYPE_CD
                ? Color.rgb(226, 242, 255) : Color.rgb(255, 218, 151));
        canvas.drawPath(profilePath, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.1f));
        if (disc.type == TYPE_CD) {
            paint.setColor(Color.rgb(100, 225, 236));
            canvas.drawLine(-halfWidth + dp(8f), -halfHeight + dp(1.1f),
                    -halfWidth + disc.width * 0.35f, -halfHeight + dp(1.1f), paint);
            paint.setColor(Color.rgb(189, 139, 255));
            canvas.drawLine(-halfWidth + disc.width * 0.40f, -halfHeight + dp(1.1f),
                    halfWidth - dp(8f), -halfHeight + dp(1.1f), paint);
        } else {
            paint.setColor(Color.rgb(255, 236, 174));
            canvas.drawLine(-halfWidth + dp(8f), -halfHeight + dp(1.1f),
                    halfWidth - dp(8f), -halfHeight + dp(1.1f), paint);
            paint.setColor(Color.rgb(173, 143, 218));
            canvas.drawLine(-halfWidth + dp(8f), halfHeight - dp(1.1f),
                    halfWidth - dp(8f), halfHeight - dp(1.1f), paint);
        }

        // The center hole is a small side-profile recess, never a face-on circle.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.2f));
        paint.setColor(Color.argb(220, 28, 36, 48));
        canvas.drawLine(-notchHalf, -halfHeight + notchDepth,
                notchHalf, -halfHeight + notchDepth, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.4f));
        paint.setColor(moving ? Color.WHITE : Color.argb(150, 255, 255, 255));
        canvas.drawLine(-halfWidth + dp(3f), halfHeight - dp(0.8f),
                halfWidth - dp(3f), halfHeight - dp(0.8f), paint);
        canvas.restoreToCount(save);
    }

    private void drawMovingGuide(Canvas canvas) {
        if (movingDisc == null) {
            return;
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1f));
        paint.setColor(Color.argb(65, 189, 218, 246));
        float y = movingDisc.y + cameraOffset + dp(12f);
        canvas.drawLine(movingDisc.x, y, movingDisc.x, y + dp(24f), paint);
    }

    private void drawHud(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(190, 8, 15, 25));
        canvas.drawRoundRect(dp(8f), dp(8f), viewWidth - dp(8f),
                dp(52f), dp(10f), dp(10f), paint);
        backBounds.set(dp(14f), dp(15f), dp(72f), dp(45f));
        paint.setColor(Color.rgb(26, 43, 61));
        canvas.drawRoundRect(backBounds, dp(7f), dp(7f), paint);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(dp(9f));
        textPaint.setColor(Color.rgb(225, 236, 248));
        canvas.drawText("‹ MENU", backBounds.centerX(), backBounds.centerY() + dp(3f), textPaint);
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTextSize(dp(10f));
        textPaint.setColor(Color.WHITE);
        canvas.drawText("TORRE DE DISCOS", dp(84f), dp(25f), textPaint);
        textPaint.setTextSize(dp(8f));
        textPaint.setColor(Color.rgb(179, 198, 218));
        canvas.drawText("Pontos: " + score + "   Recorde: " + bestScore, dp(84f), dp(40f), textPaint);
        textPaint.setTextAlign(Paint.Align.RIGHT);
        textPaint.setTextSize(dp(12f));
        textPaint.setColor(Color.WHITE);
        canvas.drawText(buildLifeSymbols(), viewWidth - dp(14f), dp(28f), textPaint);
        textPaint.setTextSize(dp(7f));
        textPaint.setColor(Color.rgb(170, 192, 216));
        canvas.drawText("DVD       CD", viewWidth - dp(14f), dp(42f), textPaint);
        dropBounds.set(viewWidth * 0.5f - dp(112f), viewHeight - dp(37f),
                viewWidth * 0.5f + dp(112f), viewHeight - dp(10f));
        if (!gameOver) {
            paint.setColor(Color.argb(172, 8, 15, 25));
            canvas.drawRoundRect(dropBounds, dp(9f), dp(9f), paint);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTextSize(dp(9f));
            textPaint.setColor(Color.rgb(226, 237, 249));
            String prompt = fallingDisc == null
                    ? "TOQUE PARA SOLTAR  •  ESPAÇO" : "AGUARDE O DISCO ENCAIXAR";
            canvas.drawText(prompt, dropBounds.centerX(), dropBounds.centerY() + dp(3f), textPaint);
        }
        textPaint.setTextAlign(Paint.Align.RIGHT);
        textPaint.setTextSize(dp(8f));
        textPaint.setColor(Color.argb(170, 210, 225, 240));
        canvas.drawText("Altura: " + placedCount, viewWidth - dp(16f), dp(82f), textPaint);
    }

    private String buildLifeSymbols() {
        StringBuilder symbols = new StringBuilder();
        for (int i = 0; i < dvdLives; i++) symbols.append("📀");
        if (dvdLives > 0 && cdLives > 0) symbols.append("  ");
        for (int i = 0; i < cdLives; i++) symbols.append("💿");
        return symbols.toString();
    }

    private void drawGameOver(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(155, 0, 0, 0));
        canvas.drawRect(0f, 0f, viewWidth, viewHeight, paint);
        float cardWidth = Math.min(viewWidth - dp(32f), dp(330f));
        float cardHeight = dp(176f);
        float left = (viewWidth - cardWidth) * 0.5f;
        float top = (viewHeight - cardHeight) * 0.5f;
        RectF card = new RectF(left, top, left + cardWidth, top + cardHeight);
        paint.setColor(Color.rgb(14, 24, 37));
        canvas.drawRoundRect(card, dp(14f), dp(14f), paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.2f));
        paint.setColor(Color.rgb(61, 113, 158));
        canvas.drawRoundRect(card, dp(14f), dp(14f), paint);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(android.graphics.Typeface.create(
                "sans-serif-medium", android.graphics.Typeface.NORMAL));
        textPaint.setTextSize(dp(16f));
        textPaint.setColor(Color.WHITE);
        canvas.drawText("AS QUATRO VIDAS ACABARAM", card.centerX(), top + dp(32f), textPaint);
        textPaint.setTextSize(dp(11f));
        textPaint.setColor(Color.rgb(215, 227, 241));
        canvas.drawText("Pontuação final: " + score, card.centerX(), top + dp(60f), textPaint);
        textPaint.setTextSize(dp(10f));
        textPaint.setColor(Color.rgb(165, 189, 214));
        canvas.drawText("Recorde local: " + bestScore, card.centerX(), top + dp(80f), textPaint);
        textPaint.setTextSize(dp(13f));
        textPaint.setColor(Color.WHITE);
        canvas.drawText("📀 0   💿 0", card.centerX(), top + dp(103f), textPaint);
        restartBounds.set(card.centerX() - dp(88f), top + dp(123f),
                card.centerX() + dp(88f), top + dp(160f));
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(28, 111, 181));
        canvas.drawRoundRect(restartBounds, dp(9f), dp(9f), paint);
        textPaint.setTextSize(dp(11f));
        textPaint.setColor(Color.WHITE);
        canvas.drawText("JOGAR NOVAMENTE", restartBounds.centerX(),
                restartBounds.centerY() + dp(4f), textPaint);
    }

    private void playTone(int tone, int durationMs) {
        try {
            if (toneGenerator == null) {
                toneGenerator = new ToneGenerator(AudioManager.STREAM_MUSIC, 42);
            }
            toneGenerator.startTone(tone, durationMs);
        } catch (RuntimeException ignored) {
            // Sound is optional on devices without an available tone generator.
        }
    }

    void release() {
        if (toneGenerator != null) {
            toneGenerator.release();
            toneGenerator = null;
        }
    }

    private float dp(float value) {
        return value * density;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static final class Disc {
        final int type;
        final float width;
        final float thickness;
        final float mass;
        float x;
        float y;
        float previousY;
        float velocityX;
        float velocityY;
        float angle;
        float angularVelocity;
        boolean landed;
        boolean supported;

        Disc(int type, float x, float y, float width, float thickness, float mass) {
            this.type = type;
            this.x = x;
            this.y = y;
            previousY = y;
            this.width = width;
            this.thickness = thickness;
            this.mass = mass;
        }
    }
}
