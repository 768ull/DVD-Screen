package com.dvd.screen;

/**
 * Native Android physics engine shared by DVD Engine mode and interactive throws.
 * Each method advances one fixed simulation step and returns a new state.
 */
final class DvdEngineModule {
    private DvdEngineModule() { }

    static DvdMotionState stepBounce(float x, float y, float velocityX, float velocityY,
                                     float maxX, float maxY, float top,
                                     float deltaSeconds, float restitution) {
        float nextX = x + velocityX * deltaSeconds;
        float nextY = y + velocityY * deltaSeconds;
        boolean hitX = false;
        boolean hitY = false;

        if (maxX > 0f && nextX <= 0f && velocityX < 0f) {
            x = 0f;
            velocityX = Math.abs(velocityX) * restitution;
            hitX = true;
        } else if (maxX > 0f && nextX >= maxX && velocityX > 0f) {
            x = maxX;
            velocityX = -Math.abs(velocityX) * restitution;
            hitX = true;
        } else {
            x = clamp(nextX, 0f, maxX);
        }

        if (maxY > top && nextY <= top && velocityY < 0f) {
            y = top;
            velocityY = Math.abs(velocityY) * restitution;
            hitY = true;
        } else if (maxY > top && nextY >= maxY && velocityY > 0f) {
            y = maxY;
            velocityY = -Math.abs(velocityY) * restitution;
            hitY = true;
        } else {
            y = clamp(nextY, top, maxY);
        }
        return new DvdMotionState(x, y, velocityX, velocityY, hitX, hitY, false);
    }

    static DvdMotionState stepGravity(float x, float y, float velocityX, float velocityY,
                                      float maxX, float maxY, float top, float deltaSeconds,
                                      float density, float gravityDpPerSecondSquared,
                                      float wallRestitution, float floorRestitution) {
        float floorSpeedThreshold = 72f * density;
        boolean grounded = y >= maxY - 0.5f * density
                && Math.abs(velocityY) < floorSpeedThreshold;

        if (grounded) {
            y = maxY;
            velocityY = 0f;
            velocityX *= (float) Math.pow(0.12, deltaSeconds);
            if (Math.abs(velocityX) < 9f * density) {
                velocityX = 0f;
            }
            if (velocityX == 0f) {
                return new DvdMotionState(x, y, 0f, 0f, false, false, true);
            }
        } else {
            velocityY += gravityDpPerSecondSquared * density * deltaSeconds;
        }

        x += velocityX * deltaSeconds;
        y += velocityY * deltaSeconds;
        boolean hitX = false;
        boolean hitY = false;

        if (maxX > 0f && x <= 0f && velocityX < 0f) {
            x = 0f;
            velocityX = Math.abs(velocityX) * wallRestitution;
            hitX = true;
        } else if (maxX > 0f && x >= maxX && velocityX > 0f) {
            x = maxX;
            velocityX = -Math.abs(velocityX) * wallRestitution;
            hitX = true;
        }
        x = clamp(x, 0f, maxX);

        if (y <= top && velocityY < 0f) {
            y = top;
            velocityY = Math.abs(velocityY) * wallRestitution;
            hitY = true;
        } else if (y >= maxY && velocityY > 0f) {
            y = maxY;
            if (Math.abs(velocityY) >= floorSpeedThreshold) {
                velocityY = -Math.abs(velocityY) * floorRestitution;
            } else {
                velocityY = 0f;
            }
            velocityX *= 0.94f;
            if (Math.abs(velocityX) < 9f * density) {
                velocityX = 0f;
            }
            hitY = true;
        }
        y = clamp(y, top, maxY);
        return new DvdMotionState(x, y, velocityX, velocityY, hitX, hitY, false);
    }

    static DvdMotionState stepFloating(float x, float y, float velocityX, float velocityY,
                                       float maxX, float maxY, float top, float deltaSeconds,
                                       float airDrag, float restitution) {
        float drag = (float) Math.pow(airDrag, deltaSeconds);
        velocityX *= drag;
        velocityY *= drag;
        x += velocityX * deltaSeconds;
        y += velocityY * deltaSeconds;
        boolean hitX = false;
        boolean hitY = false;

        if (maxX > 0f && x <= 0f && velocityX < 0f) {
            x = 0f;
            velocityX = Math.abs(velocityX) * restitution;
            hitX = true;
        } else if (maxX > 0f && x >= maxX && velocityX > 0f) {
            x = maxX;
            velocityX = -Math.abs(velocityX) * restitution;
            hitX = true;
        }

        if (y <= top && velocityY < 0f) {
            y = top;
            velocityY = Math.abs(velocityY) * restitution;
            hitY = true;
        } else if (y >= maxY && velocityY > 0f) {
            y = maxY;
            velocityY = -Math.abs(velocityY) * restitution;
            hitY = true;
        }

        x = clamp(x, 0f, maxX);
        y = clamp(y, top, maxY);
        return new DvdMotionState(x, y, velocityX, velocityY, hitX, hitY, false);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(value, max));
    }
}
