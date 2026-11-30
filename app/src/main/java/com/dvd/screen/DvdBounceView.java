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

    private final Drawable logo;
    private final Random random = new Random();

    private float x;
    private float y;
    private float velocityX;
    private float velocityY;
    private float logoWidth;
    private float logoHeight;
    private long previousFrameNanos;
    private boolean initialized;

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
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        initialized = false;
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

        float availableX = Math.max(0f, width - logoWidth);
        float availableY = Math.max(0f, height - logoHeight);
        x = availableX == 0f ? 0f : random.nextFloat() * availableX;
        y = availableY == 0f ? 0f : random.nextFloat() * availableY;

        float speed = SPEED_DP_PER_SECOND * density;
        velocityX = speed;
        velocityY = speed;
        previousFrameNanos = 0L;
        initialized = true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(Color.BLACK);

        if (!initialized) {
            initializePosition(getWidth(), getHeight());
        }
        if (!initialized) {
            postInvalidateOnAnimation();
            return;
        }

        long now = System.nanoTime();
        if (previousFrameNanos != 0L) {
            float deltaSeconds = (now - previousFrameNanos) / 1_000_000_000f;
            deltaSeconds = Math.max(0f, Math.min(deltaSeconds, 0.05f));
            updatePosition(deltaSeconds);
        }
        previousFrameNanos = now;

        int left = Math.round(x);
        int top = Math.round(y);
        logo.setBounds(left, top,
                left + Math.round(logoWidth),
                top + Math.round(logoHeight));
        logo.draw(canvas);

        postInvalidateOnAnimation();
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
