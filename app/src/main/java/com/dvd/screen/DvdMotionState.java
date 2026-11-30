package com.dvd.screen;

/** Immutable result of one fixed-step physics update. */
final class DvdMotionState {
    final float x;
    final float y;
    final float velocityX;
    final float velocityY;
    final boolean hitHorizontal;
    final boolean hitVertical;
    final boolean stopped;

    DvdMotionState(float x, float y, float velocityX, float velocityY,
                   boolean hitHorizontal, boolean hitVertical, boolean stopped) {
        this.x = x;
        this.y = y;
        this.velocityX = velocityX;
        this.velocityY = velocityY;
        this.hitHorizontal = hitHorizontal;
        this.hitVertical = hitVertical;
        this.stopped = stopped;
    }

    boolean collided() {
        return hitHorizontal || hitVertical;
    }
}
