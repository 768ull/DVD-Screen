package com.dvd.screen;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;

import java.util.Random;

public final class DvdBounceView extends View {
    public static final int SKIN_DVD_VIDEO = 0;
    public static final int SKIN_CLASSIC = 1;
    public static final int SKIN_DVD_VIDEO_ALT = 2;
    private static final int SKIN_COUNT = 3;

    private static final float LOGO_ASPECT_RATIO = 263f / 117f;
    private static final float ALT_ASPECT_RATIO = 263f / 150f;
    private static final float SPEED_DP_PER_SECOND = 125f;
    private static final double FIXED_STEP_SECONDS = 1.0 / 120.0;
    private static final double MAX_FRAME_DELTA_SECONDS = 1.0 / 30.0;
    private static final String ALT_VIDEO_TEXT = "V I D E O";

    private final Random random = new Random();
    private final Paint videoAltPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Drawable logo;
    private int skin = SKIN_DVD_VIDEO;
    private int logoColor = Color.WHITE;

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
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        videoAltPaint.setColor(logoColor);
        videoAltPaint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        videoAltPaint.setTextAlign(Paint.Align.LEFT);
        loadSkinDrawable();
    }

    private int drawableForSkin(int requestedSkin) {
        switch (requestedSkin) {
            case SKIN_CLASSIC:
                return R.drawable.dvd_logo_classic;
            case SKIN_DVD_VIDEO_ALT:
                return R.drawable.dvd_logo_classic_alt;
            case SKIN_DVD_VIDEO:
            default:
                return R.drawable.dvd_logo;
        }
    }

    private float aspectRatioForSkin() {
        return skin == SKIN_DVD_VIDEO_ALT ? ALT_ASPECT_RATIO : LOGO_ASPECT_RATIO;
    }

    private void loadSkinDrawable() {
        Drawable source = getContext().getDrawable(drawableForSkin(skin));
        if (source == null) {
            throw new IllegalStateException("DVD logo skin drawable is missing");
        }
        logo = source.mutate();
        logo.setTint(logoColor);
        videoAltPaint.setColor(logoColor);
    }

    public int getSkin() {
        return skin;
    }

    public void setSkin(int requestedSkin) {
        int safeSkin = Math.max(0, Math.min(SKIN_COUNT - 1, requestedSkin));
        if (skin == safeSkin && logo != null) {
            return;
        }

        skin = safeSkin;
        loadSkinDrawable();

        if (getWidth() > 0 && getHeight() > 0) {
            updateLogoDimensions(getWidth(), getHeight());
            x = clamp(x, 0f, Math.max(0f, getWidth() - logoWidth));
            y = clamp(y, 0f, Math.max(0f, getHeight() - logoHeight));
        }
        invalidate();
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        initialized = false;
        previousFrameNanos = 0L;
        frameAccumulator = 0.0;
        initializePosition(width, height);
    }

    private void updateLogoDimensions(int width, int height) {
        float density = getResources().getDisplayMetrics().density;
        float desiredWidth = Math.min(width * 0.22f, 280f * density);
        float minimumWidth = Math.min(145f * density, width * 0.55f);
        logoWidth = Math.max(minimumWidth, desiredWidth);
        logoHeight = logoWidth / aspectRatioForSkin();

        float maxHeight = height * 0.55f;
        if (logoHeight > maxHeight) {
            logoHeight = maxHeight;
            logoWidth = logoHeight * aspectRatioForSkin();
        }
    }

    private void initializePosition(int width, int height) {
        if (width <= 0 || height <= 0) {
            return;
        }

        updateLogoDimensions(width, height);

        // Start at a natural random position, as in the classic screensaver.
        float availableX = Math.max(0f, width - logoWidth);
        float availableY = Math.max(0f, height - logoHeight);
        x = availableX == 0f ? 0f : random.nextFloat() * availableX;
        y = availableY == 0f ? 0f : random.nextFloat() * availableY;

        // Match the original simulator: 2 px per 16 ms (about 125 px/s).
        float speed = SPEED_DP_PER_SECOND * getResources().getDisplayMetrics().density;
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
            previousFrameNanos = 0L;
            frameAccumulator = 0.0;
        }

        int left = Math.round(x);
        int top = Math.round(y);
        int right = left + Math.round(logoWidth);
        int bottom = top + Math.round(logoHeight);
        logo.setBounds(left, top, right, bottom);
        logo.draw(canvas);

        if (skin == SKIN_DVD_VIDEO_ALT) {
            drawAltVideoText(canvas);
        }

        if (animationUnlocked) {
            postInvalidateOnAnimation();
        }
    }

    private void drawAltVideoText(Canvas canvas) {
        videoAltPaint.setColor(logoColor);
        videoAltPaint.setTextSize(logoHeight * 0.105f);
        float textWidth = videoAltPaint.measureText(ALT_VIDEO_TEXT);
        float textX = x + (logoWidth - textWidth) * 0.5f;
        float baseline = y + logoHeight * 0.965f;
        canvas.drawText(ALT_VIDEO_TEXT, textX, baseline, videoAltPaint);
    }

    private void updateFromFrameClock() {
        long now = System.nanoTime();

        if (previousFrameNanos == 0L) {
            previousFrameNanos = now;
            return;
        }

        long elapsedNanos = now - previousFrameNanos;
        previousFrameNanos = now;

        // Long stalls must not become a burst of movement.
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
        logoColor = Color.HSVToColor(hsv);
        logo.setTint(logoColor);
        videoAltPaint.setColor(logoColor);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(value, max));
    }
}
