package com.dvd.screen;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.media.ToneGenerator;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.util.Random;

public final class DvdBounceView extends View {
    public interface OnSkinSelectedListener {
        void onSkinSelected(int skin);
    }

    public interface OnScoreChangedListener {
        void onScoreChanged(int score);
    }

    public interface OnSoundEnabledChangedListener {
        void onSoundEnabledChanged(boolean enabled);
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
    private final RectF settingsButtonBounds = new RectF();
    private final RectF panelBounds = new RectF();
    private final RectF closeBounds = new RectF();
    private final RectF[] optionBounds = {
            new RectF(), new RectF(), new RectF()
    };
    private final RectF[] settingsOptionBounds = {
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
    private float animationAreaTop;
    private float animationAreaHeight;
    private long previousFrameNanos;
    private double frameAccumulator;
    private boolean initialized;
    private boolean animationUnlocked;
    private boolean settingsPanelOpen;
    private boolean variablesPanelOpen;
    private boolean scorePanelOpen;
    private boolean soundEnabled = true;

    private int score;
    private OnSkinSelectedListener skinSelectedListener;
    private OnScoreChangedListener scoreChangedListener;
    private OnSoundEnabledChangedListener soundEnabledChangedListener;

    private AudioTrack bounceAudioTrack;
    private ToneGenerator fallbackToneGenerator;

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
        initializeBounceSound();
    }

    public void setOnSkinSelectedListener(OnSkinSelectedListener listener) {
        skinSelectedListener = listener;
    }

    public void setOnScoreChangedListener(OnScoreChangedListener listener) {
        scoreChangedListener = listener;
    }

    public void setScore(int initialScore) {
        score = Math.max(0, initialScore);
        invalidate();
    }

    public int getScore() {
        return score;
    }

    public void setOnSoundEnabledChangedListener(OnSoundEnabledChangedListener listener) {
        soundEnabledChangedListener = listener;
    }

    public void setSoundEnabled(boolean enabled) {
        soundEnabled = enabled;
        invalidate();
    }

    public boolean isSoundEnabled() {
        return soundEnabled;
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
            updateLogoDimensions(getWidth(), (int) (animationAreaHeight - animationAreaTop));
            x = clamp(x, 0f, Math.max(0f, getWidth() - logoWidth));
            y = clamp(y, animationAreaTop, Math.max(animationAreaTop, animationAreaHeight - logoHeight));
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
        // The logo uses the entire screen as its animation area. The settings
        // control is only a visual overlay and is never treated as a wall.
        animationAreaHeight = Math.max(1f, height);
        animationAreaTop = 0f;

        float buttonDiameter = dp(42f);
        float buttonMargin = dp(12f);
        float buttonLeft = width - buttonMargin - buttonDiameter;
        float buttonTop = buttonMargin;
        settingsButtonBounds.set(
                buttonLeft,
                buttonTop,
                buttonLeft + buttonDiameter,
                buttonTop + buttonDiameter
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
            float left = panelLeft + dp(16f);
            float right = panelBounds.right - dp(16f);
            optionBounds[i].set(left, top, right, top + rowHeight);
            settingsOptionBounds[i].set(left, top, right, top + rowHeight);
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

        updateLogoDimensions(width, (int) Math.max(1f, height - animationAreaTop));

        float availableX = Math.max(0f, width - logoWidth);
        float availableY = Math.max(0f, height - animationAreaTop - logoHeight);
        x = availableX == 0f ? 0f : random.nextFloat() * availableX;
        y = animationAreaTop + (availableY == 0f ? 0f : random.nextFloat() * availableY);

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

        drawSettingsButton(canvas);
        if (settingsPanelOpen) {
            drawSettingsPanel(canvas);
        } else if (scorePanelOpen) {
            drawScorePanel(canvas);
        } else if (variablesPanelOpen) {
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

    private void drawLetterButton(Canvas canvas, RectF bounds, String letter) {
        float radius = bounds.width() * 0.5f;
        float centerX = bounds.centerX();
        float centerY = bounds.centerY();

        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(BUTTON_COLOR);
        canvas.drawCircle(centerX, centerY, radius, uiPaint);

        uiPaint.setStyle(Paint.Style.STROKE);
        uiPaint.setStrokeWidth(dp(1.2f));
        uiPaint.setColor(DVD_BLUE);
        canvas.drawCircle(centerX, centerY, radius, uiPaint);

        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(dp(16f));
        uiPaint.setTextAlign(Paint.Align.CENTER);
        uiPaint.setColor(DVD_BLUE);
        Paint.FontMetrics metrics = uiPaint.getFontMetrics();
        float textBaseline = centerY - (metrics.ascent + metrics.descent) * 0.5f;
        canvas.drawText(letter, centerX, textBaseline, uiPaint);
    }

    private void drawSettingsButton(Canvas canvas) {
        float centerX = settingsButtonBounds.centerX();
        float centerY = settingsButtonBounds.centerY();
        float radius = dp(8f);
        float toothInner = dp(10f);
        float toothOuter = dp(14f);

        // Transparent blue glass: the DVD logo remains visible while
        // moving underneath the settings control.
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(Color.argb(42, 22, 139, 255));
        canvas.drawCircle(centerX, centerY, settingsButtonBounds.width() * 0.5f, uiPaint);

        // Keep the original DVD blue outline and add a faint glass highlight.
        uiPaint.setStyle(Paint.Style.STROKE);
        uiPaint.setStrokeWidth(dp(1.2f));
        uiPaint.setColor(DVD_BLUE);
        canvas.drawCircle(centerX, centerY, settingsButtonBounds.width() * 0.5f, uiPaint);
        uiPaint.setStrokeWidth(dp(0.8f));
        uiPaint.setColor(Color.argb(85, 185, 225, 255));
        canvas.drawCircle(
                centerX,
                centerY,
                settingsButtonBounds.width() * 0.5f - dp(2f),
                uiPaint
        );

        uiPaint.setStrokeWidth(dp(2.6f));
        uiPaint.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * 2.0 * i / 8.0;
            float dx = (float) Math.cos(angle);
            float dy = (float) Math.sin(angle);
            canvas.drawLine(
                    centerX + dx * toothInner,
                    centerY + dy * toothInner,
                    centerX + dx * toothOuter,
                    centerY + dy * toothOuter,
                    uiPaint
            );
        }
        canvas.drawCircle(centerX, centerY, radius, uiPaint);
        // The gear's center is glass too; do not paint an opaque spot over the logo.
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(Color.argb(30, 22, 139, 255));
        canvas.drawCircle(centerX, centerY, dp(3f), uiPaint);
        uiPaint.setStrokeCap(Paint.Cap.BUTT);
    }

    private void drawSettingsPanel(Canvas canvas) {
        drawPanelBackground(canvas);
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.LEFT);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(dp(20f));
        uiPaint.setColor(Color.WHITE);
        canvas.drawText("Configurações",
                panelBounds.left + dp(20f), panelBounds.top + dp(34f), uiPaint);

        uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        uiPaint.setTextSize(dp(12f));
        uiPaint.setColor(Color.rgb(166, 178, 194));
        canvas.drawText("Recursos do DVD Screen",
                panelBounds.left + dp(20f), panelBounds.top + dp(56f), uiPaint);

        drawSettingsRow(canvas, 0, "Variáveis",
                "Escolher a aparência da logo DVD", "›");
        drawSettingsRow(canvas, 1, "Pontuação",
                "Ver seus pontos por colisões", String.valueOf(score));
        drawSettingsRow(canvas, 2, "Efeito sonoro",
                soundEnabled ? "Som ativado nas colisões" : "Som desativado",
                soundEnabled ? "ON" : "OFF");

        if (settingsOptionBounds[2].width() > 0f) {
            RectF row = settingsOptionBounds[2];
            float toggleWidth = dp(42f);
            float toggleHeight = dp(22f);
            float toggleRight = row.right - dp(13f);
            float toggleLeft = toggleRight - toggleWidth;
            float toggleTop = row.centerY() - toggleHeight * 0.5f;
            uiPaint.setStyle(Paint.Style.FILL);
            uiPaint.setColor(soundEnabled ? DVD_BLUE : Color.rgb(70, 82, 98));
            canvas.drawRoundRect(toggleLeft, toggleTop, toggleRight,
                    toggleTop + toggleHeight, toggleHeight * 0.5f, toggleHeight * 0.5f, uiPaint);
            uiPaint.setColor(Color.WHITE);
            float knobX = soundEnabled ? toggleRight - toggleHeight * 0.5f
                    : toggleLeft + toggleHeight * 0.5f;
            canvas.drawCircle(knobX, row.centerY(), dp(8f), uiPaint);
        }

        drawPanelClose(canvas);
    }

    private void drawSettingsRow(Canvas canvas, int index, String title,
                                 String description, String trailingValue) {
        RectF row = settingsOptionBounds[index];
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(ROW_COLOR);
        canvas.drawRoundRect(row, dp(9f), dp(9f), uiPaint);

        uiPaint.setTextAlign(Paint.Align.LEFT);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(dp(14f));
        uiPaint.setColor(Color.rgb(238, 242, 248));
        canvas.drawText(title, row.left + dp(13f), row.centerY() - dp(2f), uiPaint);

        uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        uiPaint.setTextSize(dp(10f));
        uiPaint.setColor(Color.rgb(156, 169, 185));
        canvas.drawText(description, row.left + dp(13f), row.centerY() + dp(14f), uiPaint);

        if (index != 2) {
            uiPaint.setTextAlign(Paint.Align.RIGHT);
            uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            uiPaint.setTextSize(index == 1 ? dp(14f) : dp(22f));
            uiPaint.setColor(DVD_BLUE);
            canvas.drawText(trailingValue, row.right - dp(14f), row.centerY() + dp(5f), uiPaint);
        }
    }

    private void drawPanelBackground(Canvas canvas) {
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(Color.argb(190, 0, 0, 0));
        canvas.drawRect(0f, 0f, getWidth(), getHeight(), uiPaint);

        uiPaint.setColor(PANEL_COLOR);
        canvas.drawRoundRect(panelBounds, dp(16f), dp(16f), uiPaint);

        uiPaint.setStyle(Paint.Style.STROKE);
        uiPaint.setStrokeWidth(dp(1.2f));
        uiPaint.setColor(Color.rgb(38, 69, 100));
        canvas.drawRoundRect(panelBounds, dp(16f), dp(16f), uiPaint);
    }

    private void drawPanelClose(Canvas canvas) {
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

    private void drawScorePanel(Canvas canvas) {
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
        uiPaint.setTextAlign(Paint.Align.CENTER);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(dp(18f));
        uiPaint.setColor(Color.WHITE);
        canvas.drawText("PONTUAÇÃO", panelBounds.centerX(), panelBounds.top + dp(48f), uiPaint);

        uiPaint.setTextSize(dp(66f));
        uiPaint.setColor(DVD_BLUE);
        Paint.FontMetrics scoreMetrics = uiPaint.getFontMetrics();
        float scoreBaseline = panelBounds.centerY()
                - (scoreMetrics.ascent + scoreMetrics.descent) * 0.5f;
        canvas.drawText(String.valueOf(score), panelBounds.centerX(), scoreBaseline, uiPaint);

        uiPaint.setTextSize(dp(13f));
        uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        uiPaint.setColor(Color.rgb(166, 178, 194));
        canvas.drawText(score == 1 ? "ponto" : "pontos",
                panelBounds.centerX(), scoreBaseline + dp(33f), uiPaint);
        canvas.drawText("Cada colisão da logo com uma parede vale +1",
                panelBounds.centerX(), panelBounds.bottom - dp(58f), uiPaint);

        uiPaint.setTextSize(dp(12f));
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setColor(DVD_BLUE);
        Paint.FontMetrics closeMetrics = uiPaint.getFontMetrics();
        float closeBaseline = closeBounds.centerY()
                - (closeMetrics.ascent + closeMetrics.descent) * 0.5f;
        canvas.drawText("FECHAR", closeBounds.centerX(), closeBaseline, uiPaint);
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

        if (settingsPanelOpen) {
            if (closeBounds.contains(touchX, touchY)
                    || !panelBounds.contains(touchX, touchY)) {
                settingsPanelOpen = false;
                invalidate();
                performClick();
                return true;
            }

            if (settingsOptionBounds[0].contains(touchX, touchY)) {
                settingsPanelOpen = false;
                variablesPanelOpen = true;
            } else if (settingsOptionBounds[1].contains(touchX, touchY)) {
                settingsPanelOpen = false;
                scorePanelOpen = true;
            } else if (settingsOptionBounds[2].contains(touchX, touchY)) {
                soundEnabled = !soundEnabled;
                if (soundEnabledChangedListener != null) {
                    soundEnabledChangedListener.onSoundEnabledChanged(soundEnabled);
                }
            }
            invalidate();
            performClick();
            return true;
        }

        if (scorePanelOpen) {
            if (closeBounds.contains(touchX, touchY)
                    || !panelBounds.contains(touchX, touchY)) {
                scorePanelOpen = false;
                invalidate();
                performClick();
            }
            return true;
        }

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

        if (settingsButtonBounds.contains(touchX, touchY)) {
            settingsPanelOpen = true;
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
        float maxY = Math.max(animationAreaTop, animationAreaHeight - logoHeight);

        if (x <= 0f) {
            x = 0f;
            velocityX = Math.abs(velocityX);
            bounced = true;
        } else if (x >= maxX) {
            x = maxX;
            velocityX = -Math.abs(velocityX);
            bounced = true;
        }

        if (y <= animationAreaTop) {
            y = animationAreaTop;
            velocityY = Math.abs(velocityY);
            bounced = true;
        } else if (y >= maxY) {
            y = maxY;
            velocityY = -Math.abs(velocityY);
            bounced = true;
        }

        if (bounced) {
            changeLogoColor();
            increaseScore();
            playBounceSound();
        }
    }

    private void increaseScore() {
        if (score < Integer.MAX_VALUE) {
            score++;
        }
        if (scoreChangedListener != null) {
            scoreChangedListener.onScoreChanged(score);
        }
        invalidate();
    }

    private void initializeBounceSound() {
        final int sampleRate = 22050;
        final float durationSeconds = 0.17f;
        final int sampleCount = (int) (sampleRate * durationSeconds);
        short[] samples = new short[sampleCount];

        // Original synthesized "boing" impact: a descending, rounded arcade tone.
        for (int i = 0; i < sampleCount; i++) {
            float t = i / (float) sampleRate;
            float phase = (float) (2.0 * Math.PI * (560.0 * t - 230.0 * t * t));
            float envelope = (float) Math.exp(-t * 18.0) * Math.min(1f, t / 0.003f);
            float fundamental = (float) Math.sin(phase);
            float harmonic = 0.25f * (float) Math.sin(phase * 2.0 + 0.2);
            float lowResonance = 0.16f * (float) Math.sin(2.0 * Math.PI * 115.0 * t)
                    * (float) Math.exp(-t * 13.0);
            float sample = (0.58f * (fundamental + harmonic) * envelope) + lowResonance;
            sample = Math.max(-0.95f, Math.min(0.95f, sample));
            samples[i] = (short) (sample * 32767f);
        }

        try {
            AudioAttributes attributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            AudioFormat format = new AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build();
            AudioTrack track = new AudioTrack.Builder()
                    .setAudioAttributes(attributes)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(samples.length * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build();
            int written = track.write(samples, 0, samples.length, AudioTrack.WRITE_BLOCKING);
            if (written == samples.length) {
                track.setVolume(0.78f);
                bounceAudioTrack = track;
                return;
            }
            track.release();
        } catch (RuntimeException ignored) {
            if (bounceAudioTrack != null) {
                bounceAudioTrack.release();
                bounceAudioTrack = null;
            }
        }

        try {
            fallbackToneGenerator = new ToneGenerator(AudioManager.STREAM_MUSIC, 60);
        } catch (RuntimeException ignored) {
            fallbackToneGenerator = null;
        }
    }

    private void playBounceSound() {
        if (!soundEnabled) {
            return;
        }
        if (bounceAudioTrack != null) {
            try {
                if (bounceAudioTrack.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) {
                    bounceAudioTrack.stop();
                }
                bounceAudioTrack.reloadStaticData();
                bounceAudioTrack.play();
                return;
            } catch (RuntimeException ignored) {
                // Use the system tone fallback if static PCM playback is unavailable.
            }
        }
        if (fallbackToneGenerator != null) {
            fallbackToneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP2, 115);
        }
    }

    private void releaseBounceSound() {
        if (bounceAudioTrack != null) {
            try {
                if (bounceAudioTrack.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) {
                    bounceAudioTrack.stop();
                }
            } catch (RuntimeException ignored) {
                // The track may already be stopped by Android.
            }
            bounceAudioTrack.release();
            bounceAudioTrack = null;
        }
        if (fallbackToneGenerator != null) {
            fallbackToneGenerator.release();
            fallbackToneGenerator = null;
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (bounceAudioTrack == null && fallbackToneGenerator == null) {
            initializeBounceSound();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        releaseBounceSound();
        super.onDetachedFromWindow();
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
