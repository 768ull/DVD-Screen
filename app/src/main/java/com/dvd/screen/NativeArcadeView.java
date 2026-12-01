package com.dvd.screen;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Point;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.Random;

/**
 * Original DVD Arcade implementation.
 *
 * The game rules are independently implemented here with Android Canvas and
 * Java collections. No external mini-game source, framework or game assets are
 * imported at build time.
 */
public final class NativeArcadeView extends View {
    private static final int COLS = 10;
    private static final int ROWS = 20;
    private static final int LEFT = 0;
    private static final int RIGHT = 1;
    private static final int UP = 2;
    private static final int DOWN = 3;
    private static final int ACTION = 4;

    private static final String[] GAME_NAMES = {
            "TANQUES", "REBATEDOR", "REBATEDOR DUPLO", "PASSAGEM",
            "CORRIDA", "CORRIDA 3 PISTAS", "TUNEL", "CHUVA DE BLOCOS",
            "LINHAS", "CONTRA-ATAQUE", "COBRA", "TRAVESSIA",
            "COMBINACAO", "BLOCOS"
    };
    private static final String[] GAME_HINTS = {
            "Mova o tanque e atire nos blindados.",
            "Rebata a bola e destrua todos os blocos.",
            "Controle os rebatedores de cima e de baixo.",
            "Passe pelo bloqueador e alcance o topo.",
            "Desvie dos carros na pista.",
            "Troque de faixa para evitar os veiculos.",
            "Fique dentro da abertura do tunel.",
            "Atire nos blocos antes que cheguem ao chao.",
            "Encaixe pecas e complete linhas inteiras.",
            "Derrube os invasores antes do contra-ataque.",
            "Coma os pontos sem tocar nas paredes ou em si.",
            "Atravesse as pistas e chegue ao outro lado.",
            "Combine as pecas que caem com os tres alvos.",
            "Gire as pecas e complete linhas."
    };

    private static final int[] LANE_X_TWO = {3, 6};
    private static final int[] LANE_X_THREE = {2, 5, 8};
    private static final int[][][] TETROMINOES = {
            {{1, 1, 1, 1}},
            {{1, 0, 0}, {1, 1, 1}},
            {{0, 0, 1}, {1, 1, 1}},
            {{1, 1}, {1, 1}},
            {{0, 1, 1}, {1, 1, 0}},
            {{0, 1, 0}, {1, 1, 1}},
            {{1, 1, 0}, {0, 1, 1}}
    };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random = new Random();
    private float renderAlpha = 1f;
    private float previousBallX = 5f;
    private float previousBallY = 15f;
    private float previousBlockerX = 5f;
    private final Runnable frameTask = new Runnable() {
        @Override public void run() {
            if (!active) return;
            final long now = SystemClock.uptimeMillis();
            if (running && !paused && !gameOver) {
                final long delay = tickDelay();
                final long elapsed = Math.max(0L, now - lastTick);
                if (elapsed >= delay) {
                    int steps = (int) Math.min(3L, Math.max(1L, elapsed / delay));
                    for (int i = 0; i < steps && running && !gameOver; i++) {
                        snapshotRenderState();
                        updateGame();
                        lastTick += delay;
                    }
                    // Never spend several frames catching up after the app was
                    // backgrounded or the device was heavily loaded.
                    if (now - lastTick > delay * 2L) lastTick = now;
                }
                renderAlpha = Math.max(0f, Math.min(1f,
                        (now - lastTick) / (float) Math.max(1L, tickDelay())));
            } else {
                renderAlpha = 1f;
                lastTick = now;
            }
            if (heldControl >= 0 && heldControl != ACTION
                    && running && !paused && !gameOver && now - lastHeld >= 135L) {
                handleCommand(heldControl);
                lastHeld = now;
            }
            invalidate();
            NativeArcadeView.this.postDelayed(this, nextFrameDelayMillis());
        }
    };

    private final RectF prevButton = new RectF();
    private final RectF nextButton = new RectF();
    private final RectF startButton = new RectF();
    private final RectF exitButton = new RectF();
    private final RectF leftButton = new RectF();
    private final RectF rightButton = new RectF();
    private final RectF upButton = new RectF();
    private final RectF downButton = new RectF();
    private final RectF actionButton = new RectF();

    private final int[][] board = new int[ROWS][COLS];
    private final ArrayList<Sprite> sprites = new ArrayList<>();
    private final ArrayList<Point> snake = new ArrayList<>();
    private final SharedPreferences preferences;
    private final Runnable exitAction;

    private int selectedGame;
    private boolean running;
    private boolean paused;
    private boolean gameOver;
    private boolean active;
    private int score;
    private int bestScore;
    private int lives = 3;
    private int level = 1;
    private int speed = 1;
    private int tickNumber;
    private long lastTick;
    private long lastHeld;
    private int heldControl = -1;

    private float cellSize;
    private float fieldLeft;
    private float fieldTop;
    private float fieldWidth;
    private float fieldHeight;
    private float density;

    private int playerX = 5;
    private int playerY = 18;
    private int playerLane = 1;
    private int directionX = 1;
    private int directionY;
    private float ballX = 5f;
    private float ballY = 15f;
    private float ballDx = 0.35f;
    private float ballDy = -0.45f;
    private float paddleX = 5f;
    private float topPaddleX = 5f;
    private float blockerX = 5f;
    private int enemyDirection = 1;
    private int tunnelCenter = 5;
    private int foodX = 5;
    private int foodY = 8;
    private int matchingLane = 1;
    private final int[] matchingTargets = new int[3];
    private int[][] activeShape;
    private int shapeX;
    private int shapeY;
    private int fireCooldown;

    private static final class Sprite {
        float x;
        float y;
        float vx;
        float vy;
        int type;
        int value;
        boolean alive = true;
        float previousX;
        float previousY;

        Sprite(float x, float y, float vx, float vy, int type) {
            this.x = x;
            this.y = y;
            this.previousX = x;
            this.previousY = y;
            this.vx = vx;
            this.vy = vy;
            this.type = type;
        }
    }

    public NativeArcadeView(Context context, Runnable exitAction) {
        super(context);
        this.exitAction = exitAction;
        this.density = getResources().getDisplayMetrics().density;
        this.preferences = context.getSharedPreferences("dvd_arcade_scores", Context.MODE_PRIVATE);
        setFocusable(true);
        setFocusableInTouchMode(true);
        setLayerType(View.LAYER_TYPE_HARDWARE, null);
        setBackgroundColor(Color.BLACK);
        resetPreview();
    }

    public void setActive(boolean enabled) {
        if (active == enabled) return;
        active = enabled;
        if (enabled) {
            lastTick = SystemClock.uptimeMillis();
            renderAlpha = 1f;
            postOnAnimation(frameTask);
        } else {
            removeCallbacks(frameTask);
            heldControl = -1;
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        setActive(true);
    }

    @Override protected void onDetachedFromWindow() {
        setActive(false);
        super.onDetachedFromWindow();
    }

    private long tickDelay() {
        return Math.max(48L, 190L - speed * 15L);
    }

    // Cap normal drawing at roughly 60 fps and lower it when Android reports
    // thermal pressure. The game simulation keeps its own clock and the
    // interpolated renderer prevents the slower cadence from changing physics.
    private long nextFrameDelayMillis() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            PowerManager power = (PowerManager) getContext()
                    .getSystemService(Context.POWER_SERVICE);
            if (power != null) {
                int thermal = power.getCurrentThermalStatus();
                if (thermal >= PowerManager.THERMAL_STATUS_SEVERE) return 33L;
                if (thermal >= PowerManager.THERMAL_STATUS_MODERATE) return 24L;
            }
        }
        return 16L;
    }

    private void snapshotRenderState() {
        previousBallX = ballX;
        previousBallY = ballY;
        previousBlockerX = blockerX;
        for (int i = 0; i < sprites.size(); i++) {
            Sprite sprite = sprites.get(i);
            sprite.previousX = sprite.x;
            sprite.previousY = sprite.y;
        }
    }

    private void switchGame(int direction) {
        selectedGame = (selectedGame + direction + GAME_NAMES.length) % GAME_NAMES.length;
        running = false;
        paused = false;
        gameOver = false;
        heldControl = -1;
        score = 0;
        lives = 3;
        level = 1;
        speed = 1;
        activeShape = null;
        bestScore = preferences.getInt("best_" + selectedGame, 0);
        lastTick = SystemClock.uptimeMillis();
        renderAlpha = 1f;
        resetPreview();
        invalidate();
    }

    private void resetPreview() {
        clearBoard();
        sprites.clear();
        if (selectedGame == 1 || selectedGame == 2 || selectedGame == 3) {
            int first = selectedGame == 3 ? 1 : (selectedGame == 2 ? 6 : 2);
            int last = selectedGame == 3 ? 6 : (selectedGame == 2 ? 12 : 7);
            for (int y = first; y <= last; y++) {
                for (int x = 1; x < COLS - 1; x++) {
                    if (selectedGame != 3 || x != 5 || y % 2 == 0) board[y][x] = 1;
                }
            }
        } else if (selectedGame == 9) {
            for (int y = 2; y < 6; y++) for (int x = 1; x < 9; x++) board[y][x] = 1;
        } else if (selectedGame == 13) {
            for (int x = 0; x < COLS; x++) if (x != 3 && x != 7) board[19][x] = 1;
        }
        invalidate();
    }

    private void clearBoard() {
        for (int y = 0; y < ROWS; y++) {
            for (int x = 0; x < COLS; x++) board[y][x] = 0;
        }
    }

    private void startGame() {
        clearBoard();
        sprites.clear();
        snake.clear();
        score = 0;
        lives = 3;
        level = 1;
        speed = 1;
        tickNumber = 0;
        fireCooldown = 0;
        playerX = 5;
        playerY = 18;
        playerLane = selectedGame == 4 ? 0 : 1;
        paddleX = 5f;
        topPaddleX = 5f;
        blockerX = 5f;
        ballX = 5f;
        ballY = 15f;
        ballDx = random.nextBoolean() ? 0.35f : -0.35f;
        ballDy = -0.45f;
        directionX = 1;
        directionY = 0;
        tunnelCenter = 5;
        matchingLane = 1;
        enemyDirection = 1;
        running = true;
        paused = false;
        gameOver = false;
        if (selectedGame == 1) fillBricks(2, 7, false);
        if (selectedGame == 2) fillBricks(6, 12, false);
        if (selectedGame == 3) fillBricks(1, 6, true);
        if (selectedGame == 6) makeTunnelRow(0);
        if (selectedGame == 8) {
            for (int y = 13; y < 19; y++) {
                for (int x = 0; x < COLS; x++) {
                    if (random.nextInt(100) < 67) board[y][x] = 1;
                }
            }
        }
        if (selectedGame == 9) {
            for (int y = 2; y < 6; y++) for (int x = 1; x < 9; x++) board[y][x] = 1;
        }
        if (selectedGame == 10) {
            snake.add(new Point(5, 15));
            snake.add(new Point(4, 15));
            snake.add(new Point(3, 15));
            directionX = 1;
            directionY = 0;
            placeFood();
        }
        if (selectedGame == 12) {
            for (int i = 0; i < 3; i++) matchingTargets[i] = random.nextInt(3);
        }
        if (selectedGame == 13) newTetromino();
        lastTick = SystemClock.uptimeMillis();
        invalidate();
    }

    private void fillBricks(int fromRow, int toRow, boolean gaps) {
        for (int y = fromRow; y <= toRow; y++) {
            for (int x = 1; x < COLS - 1; x++) {
                if (!gaps || random.nextInt(4) != 0) board[y][x] = 1 + ((x + y) % 3);
            }
        }
    }

    private void updateGame() {
        tickNumber++;
        if (fireCooldown > 0) fireCooldown--;
        switch (selectedGame) {
            case 0: updateTankBattle(); break;
            case 1:
            case 2:
            case 3: updateBallGame(); break;
            case 4:
            case 5: updateRace(); break;
            case 6: updateTunnel(); break;
            case 7: updateFallingBlocks(); break;
            case 8: updateLineShooter(); break;
            case 9: updateInvaders(); break;
            case 10: updateSnake(); break;
            case 11: updateFrogger(); break;
            case 12: updateMatching(); break;
            case 13: updateTetris(); break;
            default: break;
        }
        if (score > bestScore) {
            bestScore = score;
            preferences.edit().putInt("best_" + selectedGame, bestScore).apply();
        }
    }

    private void addScore(int amount) {
        score += amount;
        int newLevel = Math.min(9, 1 + score / 20);
        if (newLevel > level) {
            level = newLevel;
            speed = Math.min(9, level);
        }
    }

    private void loseLife() {
        if (gameOver) return;
        lives--;
        if (lives <= 0) {
            lives = 0;
            running = false;
            gameOver = true;
        }
    }

    private void updateTankBattle() {
        if (tickNumber % Math.max(3, 9 - speed) == 0) {
            if (countSprites(1) < 4) {
                Sprite enemy = new Sprite(1 + random.nextInt(8), 1, random.nextBoolean() ? 0.22f : -0.22f,
                        0.10f + level * 0.015f, 1);
                sprites.add(enemy);
            }
        }
        for (int i = sprites.size() - 1; i >= 0; i--) {
            Sprite s = sprites.get(i);
            if (s.type == 1) {
                s.x += s.vx;
                if (s.x < 0.5f || s.x > COLS - 1.5f) s.vx = -s.vx;
                s.y += s.vy;
                if (tickNumber % 11 == 0 && Math.abs(s.x - playerX) < 2.8f) {
                    sprites.add(new Sprite(s.x, s.y + 0.5f, 0f, 0.55f, 3));
                }
                if (s.y >= 17.5f) {
                    sprites.remove(i);
                    loseLife();
                }
            } else if (s.type == 2) {
                s.y -= 0.9f;
                if (s.y < 0) s.alive = false;
            } else if (s.type == 3) {
                s.y += 0.65f;
                if (s.y >= 18 && Math.abs(s.x - playerX) < 0.75f) {
                    s.alive = false;
                    loseLife();
                }
                if (s.y > ROWS) s.alive = false;
            }
        }
        removeDeadSprites();
        for (int i = sprites.size() - 1; i >= 0; i--) {
            Sprite bullet = sprites.get(i);
            if (bullet.type != 2) continue;
            for (int j = sprites.size() - 1; j >= 0; j--) {
                Sprite enemy = sprites.get(j);
                if (enemy.type == 1 && Math.abs(bullet.x - enemy.x) < 0.8f
                        && Math.abs(bullet.y - enemy.y) < 0.9f) {
                    enemy.alive = false;
                    bullet.alive = false;
                    addScore(2);
                    break;
                }
            }
        }
        removeDeadSprites();
    }

    private int countSprites(int type) {
        int count = 0;
        for (Sprite sprite : sprites) if (sprite.alive && sprite.type == type) count++;
        return count;
    }

    private void updateBallGame() {
        if (selectedGame == 3) {
            blockerX += (tickNumber % 2 == 0 ? 0.35f : -0.35f) * (1f + level * 0.04f);
            if (blockerX < 1.2f || blockerX > 8.8f) blockerX = Math.max(1.2f, Math.min(8.8f, blockerX));
        }
        ballX += ballDx;
        ballY += ballDy;
        if (ballX < 0.35f) { ballX = 0.35f; ballDx = Math.abs(ballDx); }
        if (ballX > COLS - 0.35f) { ballX = COLS - 0.35f; ballDx = -Math.abs(ballDx); }
        if (ballY < 0.4f) { ballY = 0.4f; ballDy = Math.abs(ballDy); }

        if (selectedGame == 2 && ballDy < 0 && ballY <= 2.6f) {
            if (Math.abs(ballX - topPaddleX) <= 1.45f) {
                ballY = 2.8f;
                ballDy = Math.abs(ballDy);
                ballDx += (ballX - topPaddleX) * 0.035f;
            } else {
                loseLife();
                resetBall();
                return;
            }
        }

        if (selectedGame == 3 && ballDy > 0
                && Math.abs(ballY - 10f) < 0.55f
                && Math.abs(ballX - blockerX) < 1.2f) {
            ballDy = -Math.abs(ballDy);
            addScore(1);
        }

        if (ballDy > 0 && ballY >= 17.4f) {
            if (Math.abs(ballX - paddleX) <= 1.55f) {
                ballY = 17.1f;
                ballDy = -Math.abs(ballDy);
                ballDx += (ballX - paddleX) * 0.055f;
            } else {
                loseLife();
                resetBall();
                return;
            }
        }

        int bx = clamp(Math.round(ballX), 0, COLS - 1);
        int by = clamp(Math.round(ballY), 0, ROWS - 1);
        if (board[by][bx] > 0) {
            board[by][bx] = 0;
            ballDy = -ballDy;
            addScore(1);
            if (!hasBricks()) {
                fillBricks(selectedGame == 1 ? 2 : (selectedGame == 2 ? 6 : 1),
                        selectedGame == 1 ? 7 : (selectedGame == 2 ? 12 : 6),
                        selectedGame == 3);
                ballDy *= 1.04f;
            }
        }
        if (Math.abs(ballDx) > 0.72f) ballDx = Math.signum(ballDx) * 0.72f;
    }

    private boolean hasBricks() {
        for (int y = 0; y < ROWS; y++) for (int x = 0; x < COLS; x++)
            if (board[y][x] > 0) return true;
        return false;
    }

    private void resetBall() {
        ballX = 5f;
        ballY = 15f;
        ballDx = random.nextBoolean() ? 0.32f : -0.32f;
        ballDy = -0.45f;
    }

    private void updateRace() {
        int laneCount = selectedGame == 4 ? 2 : 3;
        if (tickNumber % Math.max(3, 8 - speed) == 0) {
            int lane = random.nextInt(laneCount);
            int x = laneCount == 2 ? LANE_X_TWO[lane] : LANE_X_THREE[lane];
            sprites.add(new Sprite(x, -1f, 0f, 0.45f + level * 0.045f, 1));
        }
        for (int i = sprites.size() - 1; i >= 0; i--) {
            Sprite obstacle = sprites.get(i);
            obstacle.y += obstacle.vy;
            int playerXNow = laneCount == 2 ? LANE_X_TWO[playerLane] : LANE_X_THREE[playerLane];
            if (obstacle.y >= 17f && obstacle.y <= 19.2f
                    && Math.round(obstacle.x) == playerXNow) {
                obstacle.alive = false;
                loseLife();
            } else if (obstacle.y > ROWS) {
                obstacle.alive = false;
                addScore(1);
            }
        }
        removeDeadSprites();
    }

    private void updateTunnel() {
        if (tickNumber % 3 != 0) return;
        for (int y = ROWS - 1; y > 0; y--) {
            System.arraycopy(board[y - 1], 0, board[y], 0, COLS);
        }
        tunnelCenter = clamp(tunnelCenter + random.nextInt(3) - 1, 2, 7);
        makeTunnelRow(0);
        if (board[18][playerX] != 0) loseLife();
        else addScore(1);
    }

    private void makeTunnelRow(int row) {
        for (int x = 0; x < COLS; x++) {
            board[row][x] = Math.abs(x - tunnelCenter) > 1 ? 1 : 0;
        }
    }

    private void updateFallingBlocks() {
        if (tickNumber % Math.max(3, 8 - speed) == 0) {
            sprites.add(new Sprite(random.nextInt(COLS), -0.5f, 0f,
                    0.35f + level * 0.045f, 1));
        }
        for (int i = sprites.size() - 1; i >= 0; i--) {
            Sprite block = sprites.get(i);
            if (block.type == 1) {
                block.y += block.vy;
                if (block.y >= 18f) {
                    block.alive = false;
                    loseLife();
                }
            } else if (block.type == 2) {
                block.y -= 0.9f;
                if (block.y < 0) block.alive = false;
            }
        }
        for (Sprite shot : sprites) {
            if (shot.type != 2) continue;
            for (Sprite target : sprites) {
                if (target.type == 1 && target.alive
                        && Math.abs(shot.x - target.x) < 0.7f
                        && Math.abs(shot.y - target.y) < 0.9f) {
                    shot.alive = false;
                    target.alive = false;
                    addScore(1);
                    break;
                }
            }
        }
        removeDeadSprites();
    }

    private void updateLineShooter() {
        for (int i = sprites.size() - 1; i >= 0; i--) {
            Sprite shot = sprites.get(i);
            if (shot.type != 2) continue;
            shot.y -= 0.85f;
            int x = clamp(Math.round(shot.x), 0, COLS - 1);
            int y = clamp(Math.round(shot.y), 0, ROWS - 1);
            if (y <= 0 || (board[y][x] != 0)) {
                int placeY = y;
                while (placeY < ROWS - 1 && board[placeY + 1][x] == 0) placeY++;
                board[placeY][x] = 1 + random.nextInt(3);
                shot.alive = false;
                clearCompleteRows();
            }
        }
        removeDeadSprites();
        if (tickNumber % Math.max(5, 13 - speed) == 0) {
            int x = random.nextInt(COLS);
            if (board[0][x] == 0) board[0][x] = 1 + random.nextInt(3);
        }
        for (int x = 0; x < COLS; x++) {
            if (board[18][x] != 0) {
                loseLife();
                board[18][x] = 0;
            }
        }
    }

    private void clearCompleteRows() {
        for (int y = ROWS - 1; y >= 0; y--) {
            boolean full = true;
            for (int x = 0; x < COLS; x++) if (board[y][x] == 0) full = false;
            if (full) {
                for (int row = y; row > 0; row--) {
                    System.arraycopy(board[row - 1], 0, board[row], 0, COLS);
                }
                clearRow(0);
                addScore(5);
                y++;
            }
        }
    }

    private void clearRow(int y) {
        for (int x = 0; x < COLS; x++) board[y][x] = 0;
    }

    private void updateInvaders() {
        if (tickNumber % Math.max(2, 6 - speed / 2) == 0) {
            boolean edge = false;
            for (int y = 0; y < ROWS; y++) {
                for (int x = 0; x < COLS; x++) {
                    if (board[y][x] == 1 && ((enemyDirection > 0 && x >= COLS - 2)
                            || (enemyDirection < 0 && x <= 1))) edge = true;
                }
            }
            if (edge) {
                enemyDirection = -enemyDirection;
                for (int y = ROWS - 1; y >= 0; y--) {
                    for (int x = 0; x < COLS; x++) {
                        if (board[y][x] == 1) {
                            board[y][x] = 0;
                            if (y + 1 < ROWS) board[y + 1][x] = 1;
                            else loseLife();
                        }
                    }
                }
            } else {
                int[][] moved = new int[ROWS][COLS];
                for (int y = 0; y < ROWS; y++) for (int x = 0; x < COLS; x++)
                    if (board[y][x] == 1) moved[y][clamp(x + enemyDirection, 0, COLS - 1)] = 1;
                for (int y = 0; y < ROWS; y++) System.arraycopy(moved[y], 0, board[y], 0, COLS);
            }
        }
        if (tickNumber % Math.max(4, 10 - speed) == 0) {
            int x = random.nextInt(COLS);
            for (int y = ROWS - 1; y >= 0; y--) {
                if (board[y][x] == 1) {
                    sprites.add(new Sprite(x, y + 1, 0f, 0.55f, 3));
                    break;
                }
            }
        }
        for (int i = sprites.size() - 1; i >= 0; i--) {
            Sprite shot = sprites.get(i);
            shot.y += shot.type == 2 ? -0.9f : 0.6f;
            if (shot.type == 3 && shot.y >= 18f && Math.abs(shot.x - playerX) < 0.7f) {
                shot.alive = false;
                loseLife();
            }
            if (shot.y < 0 || shot.y >= ROWS) shot.alive = false;
        }
        for (Sprite shot : sprites) {
            if (shot.type != 2) continue;
            int x = clamp(Math.round(shot.x), 0, COLS - 1);
            int y = clamp(Math.round(shot.y), 0, ROWS - 1);
            if (board[y][x] == 1) {
                board[y][x] = 0;
                shot.alive = false;
                addScore(2);
            }
        }
        removeDeadSprites();
        if (!hasBricks()) {
            for (int y = 2; y < 6; y++) for (int x = 1; x < 9; x++) board[y][x] = 1;
            addScore(4);
        }
        for (int x = 0; x < COLS; x++) if (board[17][x] == 1) loseLife();
    }

    private void updateSnake() {
        if (tickNumber % Math.max(2, 7 - speed / 2) != 0 || snake.isEmpty()) return;
        Point head = snake.get(0);
        int nx = head.x + directionX;
        int ny = head.y + directionY;
        if (nx < 0 || nx >= COLS || ny < 0 || ny >= ROWS) {
            loseLife();
            resetSnake();
            return;
        }
        for (Point part : snake) {
            if (part.x == nx && part.y == ny) {
                loseLife();
                resetSnake();
                return;
            }
        }
        snake.add(0, new Point(nx, ny));
        if (nx == foodX && ny == foodY) {
            addScore(2);
            placeFood();
        } else {
            snake.remove(snake.size() - 1);
        }
    }

    private void resetSnake() {
        snake.clear();
        snake.add(new Point(5, 15));
        snake.add(new Point(4, 15));
        snake.add(new Point(3, 15));
        directionX = 1;
        directionY = 0;
    }

    private void placeFood() {
        for (int tries = 0; tries < 80; tries++) {
            int x = random.nextInt(COLS);
            int y = random.nextInt(ROWS);
            boolean occupied = false;
            for (Point part : snake) if (part.x == x && part.y == y) occupied = true;
            if (!occupied) {
                foodX = x;
                foodY = y;
                return;
            }
        }
        foodX = random.nextInt(COLS);
        foodY = random.nextInt(ROWS);
    }

    private void updateFrogger() {
        if (tickNumber % 3 == 0) {
            for (Sprite car : sprites) {
                car.x += car.vx;
                if (car.x < -1 || car.x > COLS) car.alive = false;
            }
            removeDeadSprites();
            for (int lane = 0; lane < 5; lane++) {
                int row = 4 + lane * 3;
                if (random.nextInt(10) < 2) {
                    float direction = (lane % 2 == 0) ? 0.45f : -0.45f;
                    float x = direction > 0 ? -1 : COLS;
                    sprites.add(new Sprite(x, row, direction, 0f, 1));
                }
            }
        }
        for (Sprite car : sprites) {
            if (Math.round(car.y) == playerY && Math.abs(car.x - playerX) < 0.8f) {
                loseLife();
                playerX = 5;
                playerY = 18;
            }
        }
        if (playerY <= 1) {
            addScore(5);
            playerX = 5;
            playerY = 18;
        }
    }

    private void updateMatching() {
        if (tickNumber % Math.max(3, 8 - speed) == 0) {
            int lane = random.nextInt(3);
            Sprite falling = new Sprite(lane, -0.5f, 0f, 0.35f + level * 0.035f, 4);
            falling.value = random.nextInt(3);
            sprites.add(falling);
        }
        for (int i = sprites.size() - 1; i >= 0; i--) {
            Sprite token = sprites.get(i);
            if (token.type != 4) continue;
            token.y += token.vy;
            if (token.y >= 17.5f) {
                int lane = clamp(Math.round(token.x), 0, 2);
                if (token.value == matchingTargets[lane]) addScore(2);
                else loseLife();
                token.alive = false;
            }
        }
        removeDeadSprites();
    }

    private void updateTetris() {
        if (activeShape == null) newTetromino();
        if (tickNumber % Math.max(1, 8 - speed / 2) != 0) return;
        if (canPlace(activeShape, shapeX, shapeY + 1)) {
            shapeY++;
        } else {
            lockTetromino();
        }
    }

    private void newTetromino() {
        activeShape = copyShape(TETROMINOES[random.nextInt(TETROMINOES.length)]);
        shapeX = COLS / 2 - activeShape[0].length / 2;
        shapeY = 0;
        if (!canPlace(activeShape, shapeX, shapeY)) {
            running = false;
            gameOver = true;
        }
    }

    private int[][] copyShape(int[][] shape) {
        int[][] copy = new int[shape.length][];
        for (int i = 0; i < shape.length; i++) copy[i] = shape[i].clone();
        return copy;
    }

    private boolean canPlace(int[][] shape, int x, int y) {
        if (shape == null) return false;
        for (int row = 0; row < shape.length; row++) {
            for (int col = 0; col < shape[row].length; col++) {
                if (shape[row][col] == 0) continue;
                int bx = x + col;
                int by = y + row;
                if (bx < 0 || bx >= COLS || by >= ROWS) return false;
                if (by >= 0 && board[by][bx] != 0) return false;
            }
        }
        return true;
    }

    private void rotateTetromino() {
        if (activeShape == null) return;
        int rows = activeShape.length;
        int cols = activeShape[0].length;
        int[][] rotated = new int[cols][rows];
        for (int y = 0; y < rows; y++) {
            for (int x = 0; x < cols; x++) rotated[x][rows - 1 - y] = activeShape[y][x];
        }
        if (canPlace(rotated, shapeX, shapeY)) activeShape = rotated;
    }

    private void lockTetromino() {
        for (int y = 0; y < activeShape.length; y++) {
            for (int x = 0; x < activeShape[y].length; x++) {
                if (activeShape[y][x] != 0) {
                    int bx = shapeX + x;
                    int by = shapeY + y;
                    if (by >= 0 && by < ROWS && bx >= 0 && bx < COLS) board[by][bx] = 1 + (level % 3);
                }
            }
        }
        clearTetrisRows();
        newTetromino();
    }

    private void clearTetrisRows() {
        int rowsCleared = 0;
        for (int y = ROWS - 1; y >= 0; y--) {
            boolean full = true;
            for (int x = 0; x < COLS; x++) if (board[y][x] == 0) full = false;
            if (full) {
                for (int row = y; row > 0; row--) {
                    System.arraycopy(board[row - 1], 0, board[row], 0, COLS);
                }
                clearRow(0);
                rowsCleared++;
                y++;
            }
        }
        if (rowsCleared > 0) addScore(rowsCleared * rowsCleared * 5);
    }

    private void handleCommand(int command) {
        if (!running) {
            if (command == LEFT) {
                selectedGame = (selectedGame + GAME_NAMES.length - 1) % GAME_NAMES.length;
                resetPreview();
            } else if (command == RIGHT) {
                selectedGame = (selectedGame + 1) % GAME_NAMES.length;
                resetPreview();
            } else if (command == ACTION) {
                startGame();
            }
            return;
        }
        if (gameOver) {
            if (command == ACTION) startGame();
            return;
        }
        if (paused) {
            if (command == ACTION) paused = false;
            return;
        }

        switch (selectedGame) {
            case 0:
            case 7:
            case 8:
            case 9:
                if (command == LEFT) playerX = clamp(playerX - 1, 0, COLS - 1);
                if (command == RIGHT) playerX = clamp(playerX + 1, 0, COLS - 1);
                if (command == ACTION) fire();
                break;
            case 1:
            case 2:
            case 3:
                if (command == LEFT) paddleX = Math.max(1.2f, paddleX - 0.8f);
                if (command == RIGHT) paddleX = Math.min(8.8f, paddleX + 0.8f);
                if (selectedGame == 2 && command == UP) topPaddleX = Math.max(1.2f, topPaddleX - 0.8f);
                if (selectedGame == 2 && command == DOWN) topPaddleX = Math.min(8.8f, topPaddleX + 0.8f);
                if (command == ACTION) ballDy = -Math.abs(ballDy);
                break;
            case 4:
            case 5:
                int laneCount = selectedGame == 4 ? 2 : 3;
                if (command == LEFT) playerLane = clamp(playerLane - 1, 0, laneCount - 1);
                if (command == RIGHT) playerLane = clamp(playerLane + 1, 0, laneCount - 1);
                break;
            case 6:
                if (command == LEFT) playerX = clamp(playerX - 1, 1, COLS - 2);
                if (command == RIGHT) playerX = clamp(playerX + 1, 1, COLS - 2);
                break;
            case 10:
                if (command == LEFT && directionX != 1) { directionX = -1; directionY = 0; }
                if (command == RIGHT && directionX != -1) { directionX = 1; directionY = 0; }
                if (command == UP && directionY != 1) { directionX = 0; directionY = -1; }
                if (command == DOWN && directionY != -1) { directionX = 0; directionY = 1; }
                break;
            case 11:
                if (command == LEFT) playerX = clamp(playerX - 1, 0, COLS - 1);
                if (command == RIGHT) playerX = clamp(playerX + 1, 0, COLS - 1);
                if (command == UP) playerY = clamp(playerY - 1, 1, ROWS - 1);
                if (command == DOWN) playerY = clamp(playerY + 1, 1, ROWS - 1);
                break;
            case 12:
                if (command == LEFT) matchingLane = clamp(matchingLane - 1, 0, 2);
                if (command == RIGHT) matchingLane = clamp(matchingLane + 1, 0, 2);
                if (command == ACTION) matchingTargets[matchingLane] =
                        (matchingTargets[matchingLane] + 1) % 3;
                break;
            case 13:
                if (command == LEFT && canPlace(activeShape, shapeX - 1, shapeY)) shapeX--;
                if (command == RIGHT && canPlace(activeShape, shapeX + 1, shapeY)) shapeX++;
                if (command == DOWN && canPlace(activeShape, shapeX, shapeY + 1)) shapeY++;
                if (command == UP || command == ACTION) rotateTetromino();
                break;
            default: break;
        }
        invalidate();
    }

    private void fire() {
        if (fireCooldown > 0) return;
        sprites.add(new Sprite(playerX, 17.5f, 0f, -0.95f, 2));
        fireCooldown = Math.max(3, 8 - speed / 2);
    }

    private void removeDeadSprites() {
        for (Iterator<Sprite> it = sprites.iterator(); it.hasNext();) {
            if (!it.next().alive) it.remove();
        }
    }

    private void updateLayout() {
        float w = getWidth();
        float h = getHeight();
        float header = 47f * density;
        float footer = 78f * density;
        float usableH = Math.max(80f * density, h - header - footer - 12f * density);
        cellSize = Math.min(usableH / ROWS, (w * 0.50f) / COLS);
        cellSize = Math.max(2f, cellSize);
        fieldWidth = cellSize * COLS;
        fieldHeight = cellSize * ROWS;
        fieldLeft = (w - fieldWidth) / 2f;
        fieldTop = header + Math.max(0f, (usableH - fieldHeight) / 2f);

        float pad = 8f * density;
        // Larger header hit targets make the previous/next selectors reliable
        // on touch screens without changing the central title area.
        float buttonW = Math.max(34f * density, 46f * density);
        float buttonH = 40f * density;
        prevButton.set(pad, pad, pad + buttonW, pad + buttonH);
        nextButton.set(pad + buttonW + 5f * density, pad,
                pad + buttonW * 2 + 5f * density, pad + buttonH);
        exitButton.set(w - pad - buttonW, pad, w - pad, pad + buttonH);
        startButton.set(w - pad * 2 - buttonW * 2 - 5f * density, pad,
                w - pad * 2 - buttonW - 5f * density, pad + buttonH);

        float size = Math.min(48f * density, w * 0.12f);
        float y = h - 10f * density - size;
        leftButton.set(w * 0.13f - size / 2, y, w * 0.13f + size / 2, y + size);
        upButton.set(w * 0.25f - size / 2, y, w * 0.25f + size / 2, y + size);
        downButton.set(w * 0.37f - size / 2, y, w * 0.37f + size / 2, y + size);
        rightButton.set(w * 0.49f - size / 2, y, w * 0.49f + size / 2, y + size);
        float actionSize = size * 1.12f;
        actionButton.set(w * 0.80f - actionSize / 2, y - 2f * density,
                w * 0.80f + actionSize / 2, y + actionSize - 2f * density);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        updateLayout();
        float w = getWidth();
        float h = getHeight();
        canvas.drawColor(Color.rgb(3, 7, 13));
        drawHeader(canvas, w);
        drawSideInfo(canvas, w);
        drawField(canvas);
        drawGameObjects(canvas);
        drawControls(canvas, h);
        if (gameOver) drawOverlay(canvas, "FIM DE JOGO", "Ação para jogar novamente");
        else if (paused) drawOverlay(canvas, "PAUSADO", "Toque em RETOMAR para continuar");
        else if (!running) drawMenuOverlay(canvas);
    }

    private void drawHeader(Canvas canvas, float width) {
        paint.setColor(Color.rgb(10, 19, 31));
        canvas.drawRect(0, 0, width, 48f * density, paint);
        drawButton(canvas, prevButton, "‹", true);
        drawButton(canvas, nextButton, "›", true);
        String title = String.format("%02d/14  %s", selectedGame + 1, GAME_NAMES[selectedGame]);
        paint.setColor(Color.WHITE);
        paint.setTextSize(14f * density);
        paint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(title, width * 0.50f, 29f * density, paint);
        String startLabel = !running ? "JOGAR" : (paused ? "RETOMAR" : "PAUSAR");
        drawButton(canvas, startButton, startLabel, true);
        drawButton(canvas, exitButton, "SAIR", false);
    }

    private void drawSideInfo(Canvas canvas, float width) {
        float left = 12f * density;
        float right = width - 12f * density;
        float top = 66f * density;
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(11f * density);
        paint.setColor(Color.rgb(132, 169, 205));
        canvas.drawText("PONTOS", left, top, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(19f * density);
        canvas.drawText(Integer.toString(score), left, top + 23f * density, paint);
        paint.setTextSize(10f * density);
        paint.setColor(Color.rgb(132, 169, 205));
        canvas.drawText("RECORDE", left, top + 50f * density, paint);
        paint.setColor(Color.WHITE);
        canvas.drawText(Integer.toString(Math.max(bestScore,
                preferences.getInt("best_" + selectedGame, 0))), left, top + 66f * density, paint);

        paint.setTextAlign(Paint.Align.RIGHT);
        paint.setColor(Color.rgb(132, 169, 205));
        canvas.drawText("NÍVEL", right, top, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(19f * density);
        canvas.drawText(Integer.toString(level), right, top + 23f * density, paint);
        paint.setTextSize(10f * density);
        paint.setColor(Color.rgb(132, 169, 205));
        canvas.drawText("VIDAS", right, top + 50f * density, paint);
        paint.setColor(Color.WHITE);
        StringBuilder lifeMarks = new StringBuilder();
        for (int i = 0; i < lives; i++) lifeMarks.append("♥ ");
        canvas.drawText(lifeMarks.toString(), right, top + 66f * density, paint);
        paint.setTextAlign(Paint.Align.LEFT);
    }

    private void drawField(Canvas canvas) {
        paint.setColor(Color.rgb(7, 15, 25));
        canvas.drawRoundRect(fieldLeft - 4f * density, fieldTop - 4f * density,
                fieldLeft + fieldWidth + 4f * density, fieldTop + fieldHeight + 4f * density,
                8f * density, 8f * density, paint);
        for (int y = 0; y < ROWS; y++) {
            for (int x = 0; x < COLS; x++) {
                float l = fieldLeft + x * cellSize;
                float t = fieldTop + y * cellSize;
                if (board[y][x] == 0) {
                    paint.setColor(Color.rgb(13, 24, 37));
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(Math.max(0.5f, density * 0.45f));
                    canvas.drawRect(l + 0.5f, t + 0.5f, l + cellSize - 0.5f,
                            t + cellSize - 0.5f, paint);
                    paint.setStyle(Paint.Style.FILL);
                } else {
                    drawBlock(canvas, l, t, cellSize, board[y][x]);
                }
            }
        }
    }

    private void drawBlock(Canvas canvas, float left, float top, float size, int kind) {
        int[] colors = {Color.TRANSPARENT, Color.rgb(22, 139, 255),
                Color.rgb(0, 205, 170), Color.rgb(255, 166, 52),
                Color.rgb(235, 76, 99)};
        paint.setColor(colors[Math.max(1, Math.min(colors.length - 1, kind))]);
        canvas.drawRoundRect(left + 1.2f, top + 1.2f, left + size - 1.2f,
                top + size - 1.2f, size * 0.16f, size * 0.16f, paint);
        paint.setColor(0x557FFFFF);
        canvas.drawLine(left + size * 0.2f, top + size * 0.2f,
                left + size * 0.8f, top + size * 0.2f, paint);
    }

    private void drawGameObjects(Canvas canvas) {
        for (Sprite sprite : sprites) {
            if (!sprite.alive) continue;
            float smoothX = sprite.previousX
                    + (sprite.x - sprite.previousX) * renderAlpha;
            float smoothY = sprite.previousY
                    + (sprite.y - sprite.previousY) * renderAlpha;
            float cx = fieldLeft + (smoothX + 0.5f) * cellSize;
            float cy = fieldTop + (smoothY + 0.5f) * cellSize;
            float r = cellSize * 0.36f;
            if (sprite.type == 1) {
                paint.setColor(selectedGame == 4 || selectedGame == 5 || selectedGame == 11
                        ? Color.rgb(242, 91, 74) : Color.rgb(255, 170, 54));
                canvas.drawRoundRect(cx - r, cy - r, cx + r, cy + r,
                        r * 0.25f, r * 0.25f, paint);
            } else if (sprite.type == 2) {
                paint.setColor(Color.rgb(80, 220, 255));
                canvas.drawRoundRect(cx - r * 0.30f, cy - r, cx + r * 0.30f,
                        cy + r, r * 0.2f, r * 0.2f, paint);
            } else if (sprite.type == 3) {
                paint.setColor(Color.rgb(255, 76, 92));
                canvas.drawCircle(cx, cy, r * 0.7f, paint);
            } else if (sprite.type == 4) {
                int[] palette = {Color.rgb(22, 139, 255), Color.rgb(20, 205, 160),
                        Color.rgb(255, 174, 45)};
                paint.setColor(palette[sprite.value % palette.length]);
                canvas.drawCircle(cx, cy, r * 0.85f, paint);
                paint.setColor(Color.WHITE);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTextSize(cellSize * 0.55f);
                canvas.drawText(new String[]{"●", "◆", "★"}[sprite.value % 3],
                        cx, cy + cellSize * 0.19f, paint);
            }
        }

        if (selectedGame == 1 || selectedGame == 2 || selectedGame == 3) {
            float px = fieldLeft + paddleX * cellSize;
            drawPaddle(canvas, px, fieldTop + 18f * cellSize, false);
            if (selectedGame == 2) {
                float tx = fieldLeft + topPaddleX * cellSize;
                drawPaddle(canvas, tx, fieldTop + 2f * cellSize, true);
            }
            paint.setColor(Color.WHITE);
            float smoothBallX = previousBallX
                    + (ballX - previousBallX) * renderAlpha;
            float smoothBallY = previousBallY
                    + (ballY - previousBallY) * renderAlpha;
            canvas.drawCircle(fieldLeft + smoothBallX * cellSize,
                    fieldTop + smoothBallY * cellSize, cellSize * 0.30f, paint);
            if (selectedGame == 3) {
                float smoothBlockerX = previousBlockerX
                        + (blockerX - previousBlockerX) * renderAlpha;
                paint.setColor(Color.rgb(255, 80, 99));
                canvas.drawRoundRect(fieldLeft + (smoothBlockerX - 1.1f) * cellSize,
                        fieldTop + 9.6f * cellSize,
                        fieldLeft + (smoothBlockerX + 1.1f) * cellSize,
                        fieldTop + 10.3f * cellSize, cellSize * 0.2f,
                        cellSize * 0.2f, paint);
            }
        } else if (selectedGame == 10) {
            paint.setColor(Color.rgb(255, 210, 80));
            canvas.drawCircle(fieldLeft + (foodX + 0.5f) * cellSize,
                    fieldTop + (foodY + 0.5f) * cellSize, cellSize * 0.28f, paint);
            for (int i = 0; i < snake.size(); i++) {
                Point part = snake.get(i);
                paint.setColor(i == 0 ? Color.rgb(0, 220, 168) : Color.rgb(22, 139, 255));
                float l = fieldLeft + part.x * cellSize;
                float t = fieldTop + part.y * cellSize;
                canvas.drawRoundRect(l + 1, t + 1, l + cellSize - 1,
                        t + cellSize - 1, cellSize * 0.2f, cellSize * 0.2f, paint);
            }
        } else if (selectedGame == 13 && activeShape != null && running) {
            for (int y = 0; y < activeShape.length; y++) {
                for (int x = 0; x < activeShape[y].length; x++) {
                    if (activeShape[y][x] != 0) {
                        drawBlock(canvas, fieldLeft + (shapeX + x) * cellSize,
                                fieldTop + (shapeY + y) * cellSize, cellSize, 1 + level % 3);
                    }
                }
            }
        } else if (selectedGame == 12) {
            for (int i = 0; i < 3; i++) {
                float x = fieldLeft + (i * 3 + 1.5f) * cellSize;
                float y = fieldTop + 19.4f * cellSize;
                int[] colors = {Color.rgb(22, 139, 255), Color.rgb(20, 205, 160),
                        Color.rgb(255, 174, 45)};
                paint.setColor(colors[matchingTargets[i]]);
                canvas.drawCircle(x, y, cellSize * 0.34f, paint);
                if (i == matchingLane) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(2f * density);
                    paint.setColor(Color.WHITE);
                    canvas.drawCircle(x, y, cellSize * 0.50f, paint);
                    paint.setStyle(Paint.Style.FILL);
                }
            }
        } else {
            drawPlayer(canvas);
        }
    }

    private void drawPlayer(Canvas canvas) {
        float x = playerX;
        if (selectedGame == 4) x = LANE_X_TWO[playerLane];
        if (selectedGame == 5) x = LANE_X_THREE[playerLane];
        float cx = fieldLeft + (x + 0.5f) * cellSize;
        float cy = fieldTop + (playerY + 0.5f) * cellSize;
        if (selectedGame == 0) {
            paint.setColor(Color.rgb(35, 190, 255));
            canvas.drawRoundRect(cx - cellSize * 0.42f, cy - cellSize * 0.35f,
                    cx + cellSize * 0.42f, cy + cellSize * 0.35f,
                    cellSize * 0.16f, cellSize * 0.16f, paint);
            canvas.drawRect(cx - cellSize * 0.10f, cy - cellSize * 0.55f,
                    cx + cellSize * 0.10f, cy - cellSize * 0.10f, paint);
        } else if (selectedGame >= 4 && selectedGame <= 6) {
            paint.setColor(Color.rgb(0, 214, 172));
            canvas.drawRoundRect(cx - cellSize * 0.38f, cy - cellSize * 0.44f,
                    cx + cellSize * 0.38f, cy + cellSize * 0.44f,
                    cellSize * 0.20f, cellSize * 0.20f, paint);
            paint.setColor(Color.rgb(5, 15, 24));
            canvas.drawRect(cx - cellSize * 0.24f, cy - cellSize * 0.30f,
                    cx + cellSize * 0.24f, cy - cellSize * 0.08f, paint);
        } else if (selectedGame == 7 || selectedGame == 8 || selectedGame == 9) {
            paint.setColor(Color.rgb(22, 190, 255));
            Path gun = new Path();
            gun.moveTo(cx, cy - cellSize * 0.48f);
            gun.lineTo(cx - cellSize * 0.45f, cy + cellSize * 0.40f);
            gun.lineTo(cx + cellSize * 0.45f, cy + cellSize * 0.40f);
            gun.close();
            canvas.drawPath(gun, paint);
        } else if (selectedGame == 11) {
            paint.setColor(Color.rgb(0, 220, 168));
            canvas.drawCircle(cx, cy, cellSize * 0.40f, paint);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(cx - cellSize * 0.12f, cy - cellSize * 0.08f,
                    cellSize * 0.06f, paint);
            canvas.drawCircle(cx + cellSize * 0.12f, cy - cellSize * 0.08f,
                    cellSize * 0.06f, paint);
        }
    }

    private void drawPaddle(Canvas canvas, float centerX, float y, boolean top) {
        paint.setColor(top ? Color.rgb(255, 174, 45) : Color.rgb(22, 139, 255));
        canvas.drawRoundRect(centerX - cellSize * 1.45f, y - cellSize * 0.20f,
                centerX + cellSize * 1.45f, y + cellSize * 0.20f,
                cellSize * 0.18f, cellSize * 0.18f, paint);
    }

    private void drawControls(Canvas canvas, float height) {
        drawButton(canvas, leftButton, "◀", false);
        drawButton(canvas, rightButton, "▶", false);
        drawButton(canvas, upButton, "▲", false);
        drawButton(canvas, downButton, "▼", false);
        drawButton(canvas, actionButton, selectedGame == 13 ? "GIRAR" :
                (selectedGame == 10 || selectedGame == 11 ? "AÇÃO" : "ATIRAR"), true);
    }

    private void drawButton(Canvas canvas, RectF rect, String label, boolean primary) {
        paint.setColor(primary ? Color.rgb(16, 76, 126) : Color.rgb(20, 31, 45));
        canvas.drawRoundRect(rect, 8f * density, 8f * density, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1f * density);
        paint.setColor(primary ? Color.rgb(70, 178, 255) : Color.rgb(55, 77, 100));
        canvas.drawRoundRect(rect, 8f * density, 8f * density, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(label.length() > 4 ? 9f * density : 17f * density);
        canvas.drawText(label, rect.centerX(),
                rect.centerY() + paint.getTextSize() * 0.34f, paint);
    }

    private void drawMenuOverlay(Canvas canvas) {
        float cx = getWidth() / 2f;
        float cy = fieldTop + fieldHeight * 0.47f;
        paint.setColor(0xD9000711);
        canvas.drawRoundRect(cx - 105f * density, cy - 42f * density,
                cx + 105f * density, cy + 42f * density,
                12f * density, 12f * density, paint);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(Color.WHITE);
        paint.setTextSize(18f * density);
        canvas.drawText(GAME_NAMES[selectedGame], cx, cy - 9f * density, paint);
        paint.setColor(Color.rgb(164, 194, 222));
        paint.setTextSize(10f * density);
        canvas.drawText(GAME_HINTS[selectedGame], cx, cy + 12f * density, paint);
        canvas.drawText("Use ‹ e › para escolher; JOGAR para iniciar",
                cx, cy + 28f * density, paint);
    }

    private void drawOverlay(Canvas canvas, String title, String subtitle) {
        float cx = getWidth() / 2f;
        float cy = fieldTop + fieldHeight * 0.50f;
        paint.setColor(0xE8000711);
        canvas.drawRoundRect(cx - 105f * density, cy - 38f * density,
                cx + 105f * density, cy + 38f * density,
                12f * density, 12f * density, paint);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(Color.WHITE);
        paint.setTextSize(19f * density);
        canvas.drawText(title, cx, cy - 6f * density, paint);
        paint.setColor(Color.rgb(162, 197, 228));
        paint.setTextSize(10f * density);
        canvas.drawText(subtitle, cx, cy + 16f * density, paint);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        updateLayout();
        float x = event.getX();
        float y = event.getY();
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            requestFocus();
            if (prevButton.contains(x, y)) {
                switchGame(-1);
                return true;
            }
            if (nextButton.contains(x, y)) {
                switchGame(1);
                return true;
            }
            if (exitButton.contains(x, y)) {
                if (exitAction != null) exitAction.run();
                return true;
            }
            if (startButton.contains(x, y)) {
                if (!running || gameOver) startGame();
                else paused = !paused;
                invalidate();
                return true;
            }
            int command = commandAt(x, y);
            if (command >= 0) {
                handleCommand(command);
                heldControl = command;
                lastHeld = System.currentTimeMillis();
                return true;
            }
            if (!running) startGame();
            return true;
        }
        if (event.getAction() == MotionEvent.ACTION_UP
                || event.getAction() == MotionEvent.ACTION_CANCEL) {
            heldControl = -1;
            return true;
        }
        return true;
    }

    private int commandAt(float x, float y) {
        if (leftButton.contains(x, y)) return LEFT;
        if (rightButton.contains(x, y)) return RIGHT;
        if (upButton.contains(x, y)) return UP;
        if (downButton.contains(x, y)) return DOWN;
        if (actionButton.contains(x, y)) return ACTION;
        return -1;
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT: handleCommand(LEFT); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: handleCommand(RIGHT); return true;
            case KeyEvent.KEYCODE_DPAD_UP: handleCommand(UP); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: handleCommand(DOWN); return true;
            case KeyEvent.KEYCODE_SPACE:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A: handleCommand(ACTION); return true;
            case KeyEvent.KEYCODE_ESCAPE:
            case KeyEvent.KEYCODE_BACK:
                if (exitAction != null) exitAction.run();
                return true;
            default: return super.onKeyDown(keyCode, event);
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
