package com.dvd.screen;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;

import java.util.Random;

/**
 * Android implementation of the documented MiSTer DVD idle-logo behaviour.
 * Behaviour reference: owenb321/MiSTer_DVD, dvd/idle_logo.sv and docs/idle_screen.md.
 * The FPGA RTL, ROM and DVD player core are not bundled or executed here.
 */
final class MisterDvdModule {
    private static final int[] PALETTE = {
            Color.rgb(255, 59, 48),
            Color.rgb(255, 149, 0),
            Color.rgb(255, 214, 10),
            Color.rgb(52, 199, 89),
            Color.rgb(0, 199, 190),
            Color.rgb(10, 132, 255),
            Color.rgb(175, 82, 222),
            Color.rgb(255, 45, 85)
    };
    private static final long COLOR_INTERVAL_MS = 600L;
    private static final long CORNER_FLASH_MS = 750L;
    private static final float FRAMES_PER_SECOND = 60f;
    // Match the classic DVD Screen pace (about 125 dp/s horizontally).
    private static final float SPEED_SCALE = 2.4f;

    private final Random random = new Random();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float velocityX;
    private float velocityY;
    private float density = 1f;
    private int paletteIndex;
    private int manualColor = Color.WHITE;
    private boolean manualColorEnabled;
    private long lastPaletteChangeMs;
    private long cornerFlashUntilMs;
    private boolean pendingPaletteChange;

    MisterDvdModule() {
        paint.setAntiAlias(false);
        reset(1f, 1f, 1f);
    }

    void reset(float requestedDensity, float directionX, float directionY) {
        density = Math.max(0.5f, requestedDensity);
        float sx = (14f / 16f) * FRAMES_PER_SECOND * SPEED_SCALE * density;
        float sy = (9f / 16f) * FRAMES_PER_SECOND * SPEED_SCALE * density;
        velocityX = directionX < 0f ? -sx : sx;
        velocityY = directionY < 0f ? -sy : sy;
        paletteIndex = 0;
        manualColorEnabled = false;
        pendingPaletteChange = false;
        lastPaletteChangeMs = 0L;
        cornerFlashUntilMs = 0L;
    }

    DvdMotionState step(float x, float y, float maxX, float maxY, float top,
                        float deltaSeconds, long nowMs) {
        float nextX = x + velocityX * deltaSeconds;
        float nextY = y + velocityY * deltaSeconds;
        boolean hitX = false;
        boolean hitY = false;

        if (maxX > 0f && nextX <= 0f && velocityX < 0f) {
            x = 0f;
            velocityX = randomHorizontalSpeed(false);
            hitX = true;
        } else if (maxX > 0f && nextX >= maxX && velocityX > 0f) {
            x = maxX;
            velocityX = randomHorizontalSpeed(true);
            hitX = true;
        } else {
            x = clamp(nextX, 0f, maxX);
        }

        if (maxY > top && nextY <= top && velocityY < 0f) {
            y = top;
            velocityY = randomVerticalSpeed(false);
            hitY = true;
        } else if (maxY > top && nextY >= maxY && velocityY > 0f) {
            y = maxY;
            velocityY = randomVerticalSpeed(true);
            hitY = true;
        } else {
            y = clamp(nextY, top, maxY);
        }

        if (hitX || hitY) {
            pendingPaletteChange = true;
            manualColorEnabled = false;
            if (hitX && hitY) {
                cornerFlashUntilMs = nowMs + CORNER_FLASH_MS;
            }
        }
        applyPendingPalette(nowMs);
        return new DvdMotionState(x, y, velocityX, velocityY, hitX, hitY, false);
    }

    int currentColor(long nowMs) {
        applyPendingPalette(nowMs);
        if (nowMs < cornerFlashUntilMs) {
            return Color.WHITE;
        }
        return manualColorEnabled ? manualColor : PALETTE[paletteIndex];
    }

    void setManualColor(int color) {
        manualColor = color;
        manualColorEnabled = true;
    }

    private void applyPendingPalette(long nowMs) {
        if (!pendingPaletteChange) {
            return;
        }
        if (lastPaletteChangeMs != 0L && nowMs - lastPaletteChangeMs < COLOR_INTERVAL_MS) {
            return;
        }
        paletteIndex = (paletteIndex + 3) & 7;
        pendingPaletteChange = false;
        lastPaletteChangeMs = nowMs;
    }

    private float randomHorizontalSpeed(boolean movingLeftAfterRightWall) {
        float speed = (12f + random.nextInt(4)) / 16f
                * FRAMES_PER_SECOND * SPEED_SCALE * density;
        return movingLeftAfterRightWall ? -speed : speed;
    }

    private float randomVerticalSpeed(boolean movingUpAfterBottomWall) {
        float speed = (8f + random.nextInt(4)) / 16f
                * FRAMES_PER_SECOND * SPEED_SCALE * density;
        return movingUpAfterBottomWall ? -speed : speed;
    }

    void drawLogo(Canvas canvas, float left, float top, float width, float height, int color) {
        int save = canvas.save();
        float discCenterX = left + height * 0.49f;
        float centerY = top + height * 0.5f;
        float radius = height * 0.44f;

        paint.setColor(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, height * 0.10f));
        canvas.drawCircle(discCenterX, centerY, radius * 0.77f, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(discCenterX, centerY, radius * 0.22f, paint);
        paint.setColor(Color.BLACK);
        canvas.drawCircle(discCenterX, centerY, radius * 0.105f, paint);

        paint.setColor(color);
        paint.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(height * 0.43f);
        canvas.drawText("MiSTer", left + height * 1.12f, top + height * 0.43f, paint);
        paint.setTextSize(height * 0.40f);
        canvas.drawText("DVD", left + height * 1.12f, top + height * 0.92f, paint);
        canvas.restoreToCount(save);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(value, max));
    }
}
