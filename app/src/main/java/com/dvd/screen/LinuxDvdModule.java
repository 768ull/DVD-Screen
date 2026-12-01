package com.dvd.screen;

/**
 * Dedicated wall-bounce controller for the Linux option in DVD Screen.
 *
 * Android already runs on the Linux kernel; this is an app-level motion engine,
 * not a second operating system or a shell process. It advances on the View's
 * fixed-step clock and treats each wall impact as a motion event.
 */
final class LinuxDvdModule {
    private long cycleCount;
    private long collisionCount;

    void reset() {
        cycleCount = 0L;
        collisionCount = 0L;
    }

    long getCycleCount() {
        return cycleCount;
    }

    long getCollisionCount() {
        return collisionCount;
    }

    DvdMotionState step(float x, float y, float velocityX, float velocityY,
                        float maxX, float maxY, float top, float deltaSeconds) {
        cycleCount++;

        AxisResult horizontal = advanceAxis(
                x, velocityX, deltaSeconds, 0f, Math.max(0f, maxX));
        AxisResult vertical = advanceAxis(
                y, velocityY, deltaSeconds, top, Math.max(top, maxY));

        if (horizontal.collided || vertical.collided) {
            collisionCount++;
        }

        return new DvdMotionState(horizontal.position, vertical.position,
                horizontal.velocity, vertical.velocity,
                horizontal.collided, vertical.collided, false);
    }

    private static AxisResult advanceAxis(float position, float velocity,
                                          float deltaSeconds, float minimum, float maximum) {
        if (maximum <= minimum) {
            return new AxisResult(minimum, velocity, false);
        }

        float next = position + velocity * deltaSeconds;
        boolean collided = false;

        // Reflect the overshoot instead of snapping to the edge. This preserves
        // motion even when the Android scheduler delivers a slightly late frame.
        for (int reflection = 0; reflection < 8; reflection++) {
            if (next < minimum) {
                next = minimum + (minimum - next);
                velocity = Math.abs(velocity);
                collided = true;
            } else if (next > maximum) {
                next = maximum - (next - maximum);
                velocity = -Math.abs(velocity);
                collided = true;
            } else {
                break;
            }
        }

        next = Math.max(minimum, Math.min(next, maximum));
        return new AxisResult(next, velocity, collided);
    }

    private static final class AxisResult {
        final float position;
        final float velocity;
        final boolean collided;

        AxisResult(float position, float velocity, boolean collided) {
            this.position = position;
            this.velocity = velocity;
            this.collided = collided;
        }
    }
}
