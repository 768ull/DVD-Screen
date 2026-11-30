package com.dvd.screen;

/** The original DVD Screen wall-bounce module, kept as the default. */
final class StandardDvdModule {
    private StandardDvdModule() { }

    static DvdMotionState step(float x, float y, float velocityX, float velocityY,
                               float maxX, float maxY, float top, float deltaSeconds) {
        float nextX = x + velocityX * deltaSeconds;
        float nextY = y + velocityY * deltaSeconds;
        boolean hitX = false;
        boolean hitY = false;

        if (maxX > 0f) {
            if (nextX <= 0f && velocityX < 0f) {
                x = 0f;
                velocityX = Math.abs(velocityX);
                hitX = true;
            } else if (nextX >= maxX && velocityX > 0f) {
                x = maxX;
                velocityX = -Math.abs(velocityX);
                hitX = true;
            } else {
                x = clamp(nextX, 0f, maxX);
            }
        } else {
            x = 0f;
        }

        if (maxY > top) {
            if (nextY <= top && velocityY < 0f) {
                y = top;
                velocityY = Math.abs(velocityY);
                hitY = true;
            } else if (nextY >= maxY && velocityY > 0f) {
                y = maxY;
                velocityY = -Math.abs(velocityY);
                hitY = true;
            } else {
                y = clamp(nextY, top, maxY);
            }
        } else {
            y = top;
        }

        return new DvdMotionState(x, y, velocityX, velocityY, hitX, hitY, false);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(value, max));
    }
}
