package com.dvd.screen;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.util.Random;

public final class DvdBounceView extends View {
    public interface OnSkinSelectedListener {
        void onSkinSelected(int skin);
    }

    public static final int SKIN_DVD_VIDEO = 0;
    public static final int SKIN_CLASSIC = 1;
    public static final int SKIN_DVD_VIDEO_ALT = 2;
    private static final int SKIN_COUNT = 3;

    private static final float LOGO_ASPECT_RATIO = 263f / 117f;
    private static final float ALT_ASPECT_RATIO = 263f / 145f;
    private static final float SPEED_DP_PER_SECOND = 125f;
    private static final double FIXED_STEP_SECONDS = 1.0 / 120.0;
    private static final double MAX_FRAME_DELTA_SECONDS = 1.0 / 30.0;

    private static final int DVD_BLUE = Color.rgb(22, 139, 255);
    private static final int BAR_COLOR = Color.rgb(7, 10, 15);
    private static final int BUTTON_COLOR = Color.rgb(16, 25, 37);
    private static final int PANEL_COLOR = Color.rgb(15, 21, 30);
    private static final int ROW_COLOR = Color.rgb(23, 31, 43);

    private static final String[] SKIN_NAMES = {
            "DVD Video",
            "DVD Classico",
            "DVD Video (Alt)"
    };
    private static final String[] SKIN_DESCRIPTIONS = {
            "Logotipo completo com VIDEO",
            "DVD com disco e furo central, sem VIDEO",
            "VIDEO separado abaixo do disco"
    };

    private final Random random = new Random();
    private final Paint logoTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint uiPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF variablesButtonBounds = new RectF();
    private final RectF panelBounds = new RectF();
    private final RectF closeBounds = new RectF();
    private final RectF[] optionBounds = {
            new RectF(), new RectF(), new RectF()
    };

    private Drawable logo;
    private int skin = SKIN_DVD_VIDEO;
    private int logoColor = Color.WHITE;

    private float x;
    private float y;
    private float velocityX;
    private float velocityY;
    private float logoWidth;
    private float logoHeight;
    private float animationAreaHeight;
    private float controlBarHeight;
    private long previousFrameNanos;
    private double frameAccumulator;
    private boolean initialized;
    private boolean animationUnlocked;
    private boolean variablesPanelOpen;

    private OnSkinSelectedListener skinSelectedListener;

    public DvdBounceView(Context context) {
        this(context, null);
    }

    public DvdBounceView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setBackgroundColor(Color.BLACK);
        setLayerType(View.LAYER_TYPE_HARDWARE, null);
        setClickable(true);
        setFocusable(true);

        logoTextPaint.setColor(logoColor);
        logoTextPaint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        logoTextPaint.setTextAlign(Paint.Align.CENTER);

        loadSkinDrawable();
    }

    public void setOnSkinSelectedListener(OnSkinSelectedListener listener) {
        skinSelectedListener = listener;
    }

    private int drawableForSkin(int requestedSkin) {
        switch (requestedSkin) {
            case SKIN_CLASSIC:
            case SKIN_DVD_VIDEO_ALT:
                return R.drawable.dvd_logo_classic;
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
        logoTextPaint.setColor(logoColor);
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
            updateControlGeometry();
            updateLogoDimensions(getWidth(), (int) animationAreaHeight);
            x = clamp(x, 0f, Math.max(0f, getWidth() - logoWidth));
            y = clamp(y, 0f, Math.max(0f, animationAreaHeight - logoHeight));
        }
        invalidate();
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        updateControlGeometry();
        initialized = false;
        previousFrameNanos = 0L;
        frameAccumulator = 0.0;
        initializePosition(width, (int) animationAreaHeight);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    private void updateControlGeometry() {
        float width = getWidth();
        float height = getHeight();
        controlBarHeight = Math.min(dp(62f), Math.max(dp(52f), height * 0.18f));
        animationAreaHeight = Math.max(1f, height - controlBarHeight);

        float buttonWidth = Math.min(dp(176f), Math.max(dp(132f), width - dp(40f)));
        float buttonHeight = Math.min(dp(42f), controlBarHeight - dp(12f));
        float centerX = width * 0.5f;
        float centerY = animationAreaHeight + controlBarHeight * 0.5f;
        variablesButtonBounds.set(
                centerX - buttonWidth * 0.5f,
                centerY - buttonHeight * 0.5f,
                centerX + buttonWidth * 0.5f,
                centerY + buttonHeight * 0.5f
        );

        float panelWidth = Math.min(dp(440f), Math.max(dp(260f), width - dp(32f)));
        float panelHeight = Math.min(dp(310f), Math.max(dp(230f), animationAreaHeight - dp(20f)));
        float panelLeft = (width - panelWidth) * 0.5f;
        float panelTop = Math.max(dp(10f), (animationAreaHeight - panelHeight) * 0.5f);
        panelBounds.set(panelLeft, panelTop, panelLeft + panelWidth, panelTop + panelHeight);

        float rowTop = panelTop + dp(82f);
        float footerTop = panelBounds.bottom - dp(48f);
        float gap = dp(7f);
        float availableRows = Math.max(dp(96f), footerTop - rowTop - gap * 2f);
        float rowHeight = Math.min(dp(54f), availableRows / 3f);

        for (int i = 0; i < SKIN_COUNT; i++) {
            float top = rowTop + i * (rowHeight + gap);
            optionBounds[i].set(
                    panelLeft + dp(16f),
                    top,
                    panelBounds.right - dp(16f),
                    top + rowHeight
            );
        }

        float closeWidth = dp(100f);
        float closeHeight = dp(34f);
        closeBounds.set(
                panelBounds.right - closeWidth - dp(16f),
                panelBounds.bottom - closeHeight - dp(10f),
                panelBounds.right - dp(16f),
                panelBounds.bottom - dp(10f)
        );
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

        float availableX = Math.max(0f, width - logoWidth);
        float availableY = Math.max(0f, height - logoHeight);
        x = availableX == 0f ? 0f : random.nextFloat() * availableX;
        y = availableY == 0f ? 0f : random.nextFloat() * availableY;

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
        updateControlGeometry();

        if (!initialized) {
            initializePosition(getWidth(), (int) animationAreaHeight);
        }
        if (initialized) {
            if (animationUnlocked) {
                updateFromFrameClock();
            } else {
                previousFrameNanos = 0L;
                frameAccumulator = 0.0;
            }
            drawDvdLogo(canvas);
        }

        drawVariablesBar(canvas);
        if (variablesPanelOpen) {
            drawVariablesPanel(canvas);
        }

        if (animationUnlocked) {
            postInvalidateOnAnimation();
        }
    }

    private void drawDvdLogo(Canvas canvas) {
        int left = Math.round(x);
        int top = Math.round(y);
        int right = left + Math.round(logoWidth);

        float graphicHeight = logoWidth / LOGO_ASPECT_RATIO;
        int bottom = top + Math.round(graphicHeight);
        logo.setBounds(left, top, right, bottom);
        logo.draw(canvas);

        if (skin == SKIN_DVD_VIDEO_ALT) {
            logoTextPaint.setColor(logoColor);
            logoTextPaint.setTextSize(Math.max(dp(9f), logoWidth * 0.055f));
            float baseline = y + logoHeight - dp(3f);
            canvas.drawText("VIDEO", x + logoWidth * 0.5f, baseline, logoTextPaint);
        }
    }

    private void drawVariablesBar(Canvas canvas) {
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(BAR_COLOR);
        canvas.drawRect(0f, animationAreaHeight, getWidth(), getHeight(), uiPaint);

        uiPaint.setStyle(Paint.Style.STROKE);
        uiPaint.setStrokeWidth(dp(1f));
        uiPaint.setColor(Color.rgb(27, 42, 59));
        canvas.drawLine(0f, animationAreaHeight, getWidth(), animationAreaHeight, uiPaint);

        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(BUTTON_COLOR);
        canvas.drawRoundRect(variablesButtonBounds, dp(9f), dp(9f), uiPaint);

        uiPaint.setStyle(Paint.Style.STROKE);
        uiPaint.setStrokeWidth(dp(1.2f));
        uiPaint.setColor(DVD_BLUE);
        canvas.drawRoundRect(variablesButtonBounds, dp(9f), dp(9f), uiPaint);

        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(dp(15f));
        uiPaint.setTextAlign(Paint.Align.CENTER);
        uiPaint.setColor(DVD_BLUE);
        Paint.FontMetrics metrics = uiPaint.getFontMetrics();
        float textBaseline = variablesButtonBounds.centerY()
                - (metrics.ascent + metrics.descent) * 0.5f;
        canvas.drawText("Variáveis", variablesButtonBounds.centerX(), textBaseline, uiPaint);
    }

    private void drawVariablesPanel(Canvas canvas) {
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(Color.argb(190, 0, 0, 0));
        canvas.drawRect(0f, 0f, getWidth(), getHeight(), uiPaint);

        uiPaint.setColor(PANEL_COLOR);
        canvas.drawRoundRect(panelBounds, dp(16f), dp(16f), uiPaint);

        uiPaint.setStyle(Paint.Style.STROKE);
        uiPaint.setStrokeWidth(dp(1.2f));
        uiPaint.setColor(Color.rgb(38, 69, 100));
        canvas.drawRoundRect(panelBounds, dp(16f), dp(16f), uiPaint);

        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.LEFT);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(dp(20f));
        uiPaint.setColor(Color.WHITE);
        canvas.drawText("Variáveis", panelBounds.left + dp(20f), panelBounds.top + dp(34f), uiPaint);

        uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        uiPaint.setTextSize(dp(12f));
        uiPaint.setColor(Color.rgb(166, 178, 194));
        canvas.drawText("Escolha a aparência do logotipo DVD",
                panelBounds.left + dp(20f), panelBounds.top + dp(56f), uiPaint);

        for (int i = 0; i < SKIN_COUNT; i++) {
            RectF row = optionBounds[i];
            boolean selected = i == skin;

            uiPaint.setStyle(Paint.Style.FILL);
            uiPaint.setColor(selected ? Color.rgb(20, 43, 67) : ROW_COLOR);
            canvas.drawRoundRect(row, dp(9f), dp(9f), uiPaint);

            uiPaint.setStyle(Paint.Style.STROKE);
            uiPaint.setStrokeWidth(selected ? dp(1.5f) : dp(0.8f));
            uiPaint.setColor(selected ? DVD_BLUE : Color.rgb(49, 61, 77));
            canvas.drawRoundRect(row, dp(9f), dp(9f), uiPaint);

            uiPaint.setStyle(Paint.Style.FILL);
            uiPaint.setTextAlign(Paint.Align.LEFT);
            uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            uiPaint.setTextSize(dp(14f));
            uiPaint.setColor(selected ? Color.WHITE : Color.rgb(224, 229, 237));
            canvas.drawText(SKIN_NAMES[i], row.left + dp(13f), row.centerY() - dp(2f), uiPaint);

            uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            uiPaint.setTextSize(dp(10f));
            uiPaint.setColor(Color.rgb(156, 169, 185));
            canvas.drawText(SKIN_DESCRIPTIONS[i],
                    row.left + dp(13f), row.centerY() + dp(14f), uiPaint);

            float markerX = row.right - dp(20f);
            float markerY = row.centerY();
            uiPaint.setStyle(Paint.Style.STROKE);
            uiPaint.setStrokeWidth(dp(1.5f));
            uiPaint.setColor(selected ? DVD_BLUE : Color.rgb(103, 118, 137));
            canvas.drawCircle(markerX, markerY, dp(7f), uiPaint);
            if (selected) {
                uiPaint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(markerX, markerY, dp(3.5f), uiPaint);
            }
        }

        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.CENTER);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(dp(12f));
        uiPaint.setColor(DVD_BLUE);
        Paint.FontMetrics closeMetrics = uiPaint.getFontMetrics();
        float closeBaseline = closeBounds.centerY()
                - (closeMetrics.ascent + closeMetrics.descent) * 0.5f;
        canvas.drawText("FECHAR", closeBounds.centerX(), closeBaseline, uiPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            return true;
        }
        if (event.getAction() != MotionEvent.ACTION_UP) {
            return true;
        }

        updateControlGeometry();
        float touchX = event.getX();
        float touchY = event.getY();

        if (variablesPanelOpen) {
            if (closeBounds.contains(touchX, touchY)
                    || !panelBounds.contains(touchX, touchY)) {
                variablesPanelOpen = false;
                invalidate();
                performClick();
                return true;
            }

            for (int i = 0; i < SKIN_COUNT; i++) {
                if (optionBounds[i].contains(touchX, touchY)) {
                    setSkin(i);
                    variablesPanelOpen = false;
                    if (skinSelectedListener != null) {
                        skinSelectedListener.onSkinSelected(skin);
                    }
                    invalidate();
                    performClick();
                    return true;
                }
            }
            return true;
        }

        if (variablesButtonBounds.contains(touchX, touchY)) {
            variablesPanelOpen = true;
            invalidate();
            performClick();
            return true;
        }
        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private void updateFromFrameClock() {
        long now = System.nanoTime();

        if (previousFrameNanos == 0L) {
            previousFrameNanos = now;
            return;
        }

        long elapsedNanos = now - previousFrameNanos;
        previousFrameNanos = now;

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
        float maxY = Math.max(0f, animationAreaHeight - logoHeight);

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
        logoTextPaint.setColor(logoColor);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(value, max));
    }
}
