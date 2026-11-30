package com.dvd.screen;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;

import java.util.Random;

public final class DvdBounceView extends View {
    private static final float LOGO_ASPECT_RATIO = 263f / 117f;
    private static final float SPEED_DP_PER_SECOND = 125f;
    private static final double FIXED_STEP_SECONDS = 1.0 / 120.0;
    private static final double MAX_FRAME_DELTA_SECONDS = 1.0 / 30.0;

    private final Drawable logo;
    private final Random random = new Random();

    private float x;
    private float y;
    private float velocityX;
    private float velocityY;
    private float logoWidth;
    private float logoHeight;
    private long previousFrameNanos;
    private double frameAccumulator;
    private boolean initialized;
    private boolean animationUnlocked;

    public DvdBounceView(Context context) {
        this(context, null);
    }

    public DvdBounceView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setBackgroundColor(Color.BLACK);
        setLayerType(View.LAYER_TYPE_HARDWARE, null);

        Drawable source = context.getDrawable(R.drawable.dvd_logo);
        if (source == null) {
            throw new IllegalStateException("DVD logo drawable is missing");
        }
        logo = source.mutate();
        logo.setTint(Color.WHITE);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        initialized = false;
        previousFrameNanos = 0L;
        frameAccumulator = 0.0;
        initializePosition(width, height);
    }

    private void initializePosition(int width, int height) {
        if (width <= 0 || height <= 0) {
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        float desiredWidth = Math.min(width * 0.22f, 280f * density);
        float minimumWidth = Math.min(145f * density, width * 0.55f);
        logoWidth = Math.max(minimumWidth, desiredWidth);
        logoHeight = logoWidth / LOGO_ASPECT_RATIO;

        if (logoHeight > height * 0.55f) {
            logoHeight = height * 0.55f;
            logoWidth = logoHeight * LOGO_ASPECT_RATIO;
        }

        // Start at a natural random position, as in the classic screensaver.
        float availableX = Math.max(0f, width - logoWidth);
        float availableY = Math.max(0f, height - logoHeight);
        x = availableX == 0f ? 0f : random.nextFloat() * availableX;
        y = availableY == 0f ? 0f : random.nextFloat() * availableY;

        // Match the original simulator: 2 px per 16 ms (about 125 px/s)
        // on both axes, rather than the intentionally slowed-down test speed.
        float speed = SPEED_DP_PER_SECOND * density;
        velocityX = speed;
        velocityY = speed;
        previousFrameNanos = 0L;
        frameAccumulator = 0.0;
        initialized = true;
    }

    public void lockAnimation() {
        animationUnlocked = false;
        previousFrameNanos = 0L;
        frameAccumulator = 0.0;
        invalidate();
    }

    public void unlockAnimation() {
        if (animationUnlocked || !initialized || getWidth() <= 0 || getHeight() <= 0) {
            return;
        }
        animationUnlocked = true;
        // A fresh clock origin prevents startup/resume time from becoming a jump.
        previousFrameNanos = 0L;
        frameAccumulator = 0.0;
        postInvalidateOnAnimation();
    }

    public boolean isAnimationUnlocked() {
        return animationUnlocked;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(Color.BLACK);

        if (!initialized) {
            initializePosition(getWidth(), getHeight());
        }
        if (!initialized) {
            return;
        }

        if (animationUnlocked) {
            updateFromFrameClock();
        } else {
            // No frame loop while frozen: the launch image is truly static.
            previousFrameNanos = 0L;
            frameAccumulator = 0.0;
        }

        int left = Math.round(x);
        int top = Math.round(y);
        logo.setBounds(left, top,
                left + Math.round(logoWidth),
                top + Math.round(logoHeight));
        logo.draw(canvas);

        if (animationUnlocked) {
            postInvalidateOnAnimation();
        }
    }

    private void updateFromFrameClock() {
        long now = System.nanoTime();

        if (previousFrameNanos == 0L) {
            previousFrameNanos = now;
            return;
        }

        long elapsedNanos = now - previousFrameNanos;
        previousFrameNanos = now;

        // Ignore long stalls (opening animations, app switching, missed frames).
        // They must not be converted into a burst of logo movement.
        if (elapsedNanos <= 0L || elapsedNanos > 100_000_000L) {
            frameAccumulator = 0.0;
            return;
        }

        double deltaSeconds = Math.min(
                elapsedNanos / 1_000_000_000.0,
                MAX_FRAME_DELTA_SECONDS
        );
        frameAccumulator += deltaSeconds;

        while (frameAccumulator >= FIXED_STEP_SECONDS) {
            updatePosition((float) FIXED_STEP_SECONDS);
            frameAccumulator -= FIXED_STEP_SECONDS;
        }
    }

    private void updatePosition(float deltaSeconds) {
        x += velocityX * deltaSeconds;
        y += velocityY * deltaSeconds;

        boolean bounced = false;
        float maxX = Math.max(0f, getWidth() - logoWidth);
        float maxY = Math.max(0f, getHeight() - logoHeight);

        if (x <= 0f) {
            x = 0f;
            velocityX = Math.abs(velocityX);
            bounced = true;
        } else if (x >= maxX) {
            x = maxX;
            velocityX = -Math.abs(velocityX);
            bounced = true;
        }

        if (y <= 0f) {
            y = 0f;
            velocityY = Math.abs(velocityY);
            bounced = true;
        } else if (y >= maxY) {
            y = maxY;
            velocityY = -Math.abs(velocityY);
            bounced = true;
        }

        if (bounced) {
            changeLogoColor();
        }
    }

    private void changeLogoColor() {
        float[] hsv = new float[] {
                random.nextFloat() * 360f,
                0.88f,
                1f
        };
        logo.setTint(Color.HSVToColor(hsv));
    }
}
