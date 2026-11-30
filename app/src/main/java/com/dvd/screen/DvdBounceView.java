package com.dvd.screen;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.RadialGradient;
import android.graphics.SweepGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;

import java.util.Random;

public final class DvdBounceView extends View {
    public interface OnSkinSelectedListener {
        void onSkinSelected(int skin);
    }
    public interface OnVariableSkinSelectedListener {
        void onVariableSkinSelected(String skinId);
    }

    public interface OnScoreChangedListener {
        void onScoreChanged(int score);
    }

    public interface OnSoundEnabledChangedListener {
        void onSoundEnabledChanged(boolean enabled);
    }

    public interface OnInteractiveScoreChangedListener {
        void onInteractiveScoreChanged(int score);
    }

    public interface OnInteractiveOptionChangedListener {
        void onInteractiveOptionChanged(int option, boolean enabled);
    }

    public interface OnModuleSelectedListener {
        void onModuleSelected(int moduleId);
    }

    public static final int MODULE_STANDARD = DvdModuleRegistry.STANDARD;
    public static final int MODULE_MISTER_DVD = DvdModuleRegistry.MISTER_DVD;
    public static final int MODULE_DVD_ENGINE = DvdModuleRegistry.DVD_ENGINE;

    public static final int INTERACTIVE_OPTION_MODE = 0;
    public static final int INTERACTIVE_OPTION_GRAVITY_THROW = 1;
    public static final int INTERACTIVE_OPTION_FLOATING = 2;
    public static final int INTERACTIVE_OPTION_TOUCH_COLOR = 3;
    public static final int INTERACTIVE_OPTION_AUTO_COLORS = 4;

    public static final int SKIN_DVD_VIDEO = 0;
    public static final int SKIN_CLASSIC = 1;
    public static final int SKIN_DVD_VIDEO_ALT = 2;
    public static final int SKIN_DVD_DISC = 3;
    public static final int SKIN_CD_DISC = 4;
    private static final int SKIN_COUNT = 5;

    private static final float LOGO_ASPECT_RATIO = 263f / 117f;
    private static final float ALT_ASPECT_RATIO = 263f / 145f;
    private static final float DISC_ASPECT_RATIO = 1f;
    private static final float MISTER_LOGO_ASPECT_RATIO = 201f / 58f;
    private static final float SPEED_DP_PER_SECOND = 125f;
    private static final float GRAVITY_DP_PER_SECOND_SQUARED = 2050f;
    private static final float WALL_RESTITUTION = 0.82f;
    private static final float FLOOR_RESTITUTION = 0.70f;
    private static final float MAX_THROW_DP_PER_SECOND = 3600f;
    // Keep generated color changes below two per second to avoid rapid flashing.
    private static final long MIN_COLOR_CHANGE_INTERVAL_MS = 600L;
    private static final double FIXED_STEP_SECONDS = 1.0 / 120.0;
    private static final double MAX_FRAME_DELTA_SECONDS = 1.0 / 30.0;

    private static final int DVD_BLUE = Color.rgb(22, 139, 255);
    private static final int BUTTON_COLOR = Color.rgb(16, 25, 37);
    private static final int PANEL_COLOR = Color.rgb(15, 21, 30);
    private static final int ROW_COLOR = Color.rgb(23, 31, 43);

    private static final String[] SKIN_NAMES = {
            "DVD Video",
            "DVD Classico",
            "DVD Video (Alt)",
            "Disco DVD",
            "Disco CD"
    };
    private static final String[] SKIN_DESCRIPTIONS = {
            "Logotipo completo com VIDEO",
            "DVD com disco e furo central, sem VIDEO",
            "VIDEO separado abaixo do disco",
            "Disco DVD prateado com reflexos",
            "Disco CD prateado com arco-iris"
    };

    private final Random random = new Random();
    private final Paint logoTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint uiPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint discPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint discRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint discAccentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint discLabelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Shader discSurfaceShader;
    private Shader discSweepShader;
    private Shader discHubShader;
    private float discShaderSize = -1f;
    private int discShaderSkin = -1;
    private final RectF settingsButtonBounds = new RectF();
    private final RectF panelBounds = new RectF();
    private final RectF closeBounds = new RectF();
    private final RectF[] optionBounds = {
            new RectF(), new RectF(), new RectF(), new RectF(), new RectF()
    };
    private final RectF[] variableCategoryBounds = createRects(VariableSkinCatalog.categoryCount());
    private final RectF[] variableItemBounds = createRects(8);
    private final RectF variableBackBounds = new RectF();
    private final RectF[] settingsOptionBounds = {
            new RectF(), new RectF(), new RectF(), new RectF(), new RectF()
    };
    private final RectF[] interactiveOptionBounds = {
            new RectF(), new RectF(), new RectF(),
            new RectF(), new RectF(), new RectF()
    };
    private final RectF[] moduleOptionBounds = {
            new RectF(), new RectF(), new RectF()
    };

    private Drawable logo;
    private int skin = SKIN_DVD_VIDEO;
    private int selectedModule = MODULE_STANDARD;
    private int logoColor = Color.WHITE;
    private final MisterDvdModule misterModule = new MisterDvdModule();

    private float x;
    private float y;
    private float previousX;
    private float previousY;
    private float renderX;
    private float renderY;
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
    private boolean modulesPanelOpen;
    private boolean interactivePanelOpen;
    private boolean variablesPanelOpen;
    private boolean scorePanelOpen;
    private int variablesPage;
    private int variableCategoryIndex = -1;
    private int variableScrollOffset;
    private int variableVisibleItemCount;
    private float variableLastTouchY;
    private float variableScrollRemainder;
    private boolean variableScrollGesture;
    private String selectedVariableSkinId = "";
    private boolean interactiveScorePanelOpen;
    private boolean soundEnabled = true;
    private boolean interactiveModeEnabled;
    private boolean gravityThrowEnabled;
    private boolean floatingModeEnabled;
    private boolean touchColorEnabled;
    private boolean autoColorsEnabled = true;
    private boolean pendingLogoPress;
    private boolean draggingLogo;
    private boolean interactivePhysicsActive;
    private boolean touchColorCandidate;
    private boolean touchMoved;
    private float dragOffsetX;
    private float dragOffsetY;
    private float pointerDownX;
    private float pointerDownY;
    private long pointerDownTime;
    private float lastDragX;
    private float lastDragY;
    private float lastDragDirectionX;
    private float lastDragDirectionY;
    private float dragPathDistance;
    private float shakePeakSpeed;
    private float shakePeakVelocityX;
    private float shakePeakVelocityY;
    private int shakeDirectionChanges;
    private long lastDragEventTime;
    private final int touchSlop;
    private VelocityTracker velocityTracker;
    private Cie1931ColorGenerator cieColorGenerator;

    private int score;
    private int interactiveScore;
    private OnSkinSelectedListener skinSelectedListener;
    private OnVariableSkinSelectedListener variableSkinSelectedListener;
    private OnScoreChangedListener scoreChangedListener;
    private OnSoundEnabledChangedListener soundEnabledChangedListener;
    private OnInteractiveScoreChangedListener interactiveScoreChangedListener;
    private OnInteractiveOptionChangedListener interactiveOptionChangedListener;
    private OnModuleSelectedListener moduleSelectedListener;

    private SoundPool bounceSoundPool;
    private int bounceSoundId;
    private volatile boolean bounceSoundLoaded;
    private float lastLogoHue = -1f;
    private long lastColorChangeUptimeMs;
    private boolean pendingLogoColorChange;

    public DvdBounceView(Context context) {
        this(context, null);
    }

    public DvdBounceView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setBackgroundColor(Color.BLACK);
        setLayerType(View.LAYER_TYPE_HARDWARE, null);
        setClickable(true);
        setFocusable(true);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        cieColorGenerator = new Cie1931ColorGenerator(context);

        logoTextPaint.setColor(logoColor);
        logoTextPaint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        logoTextPaint.setTextAlign(Paint.Align.CENTER);

        loadSkinDrawable();
        initializeBounceSound();
    }

    public void setOnSkinSelectedListener(OnSkinSelectedListener listener) {
        skinSelectedListener = listener;
    }
    public void setOnVariableSkinSelectedListener(OnVariableSkinSelectedListener listener) {
        variableSkinSelectedListener = listener;
    }
    public void setVariableSkin(String id) {
        String safe = id == null ? "" : id;
        if (!safe.isEmpty() && VariableSkinCatalog.find(safe) == null) safe = "";
        if (selectedVariableSkinId.equals(safe)) return;
        selectedVariableSkinId = safe;
        if (getWidth() > 0 && getHeight() > 0) {
            updateControlGeometry();
            updateLogoDimensions(getWidth(), (int)(animationAreaHeight-animationAreaTop));
            x=clamp(x,0f,Math.max(0f,getWidth()-logoWidth));
            y=clamp(y,animationAreaTop,Math.max(animationAreaTop,animationAreaHeight-logoHeight));
            previousX=renderX=x; previousY=renderY=y;
        }
        previousFrameNanos=0L; frameAccumulator=0.0; invalidate();
    }
    public String getVariableSkin() { return selectedVariableSkinId; }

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

    public void setOnInteractiveScoreChangedListener(
            OnInteractiveScoreChangedListener listener) {
        interactiveScoreChangedListener = listener;
    }

    public void setInteractiveScore(int initialScore) {
        interactiveScore = Math.max(0, initialScore);
        invalidate();
    }

    public int getInteractiveScore() {
        return interactiveScore;
    }

    public void setOnInteractiveOptionChangedListener(
            OnInteractiveOptionChangedListener listener) {
        interactiveOptionChangedListener = listener;
    }

    public void setOnModuleSelectedListener(OnModuleSelectedListener listener) {
        moduleSelectedListener = listener;
    }

    public void setSelectedModule(int moduleId) {
        int normalized = DvdModuleRegistry.normalize(moduleId);
        if (selectedModule == normalized) {
            return;
        }
        selectedModule = normalized;
        misterModule.reset(getResources().getDisplayMetrics().density, velocityX, velocityY);
        if (getWidth() > 0 && getHeight() > 0) {
            updateControlGeometry();
            updateLogoDimensions(getWidth(), (int) (animationAreaHeight - animationAreaTop));
            x = clamp(x, 0f, Math.max(0f, getWidth() - logoWidth));
            y = clamp(y, animationAreaTop,
                    Math.max(animationAreaTop, animationAreaHeight - logoHeight));
            previousX = renderX = x;
            previousY = renderY = y;
        }
        previousFrameNanos = 0L;
        frameAccumulator = 0.0;
        interactivePhysicsActive = false;
        if (moduleSelectedListener != null) {
            moduleSelectedListener.onModuleSelected(selectedModule);
        }
        invalidate();
    }

    public int getSelectedModule() {
        return selectedModule;
    }

    public void setInteractiveModeEnabled(boolean enabled) {
        if (interactiveModeEnabled == enabled) {
            return;
        }
        interactiveModeEnabled = enabled;
        if (!enabled) {
            draggingLogo = false;
            interactivePhysicsActive = false;
            recycleVelocityTracker();
            float speed = SPEED_DP_PER_SECOND * getResources().getDisplayMetrics().density;
            velocityX = velocityX < 0f ? -speed : speed;
            velocityY = velocityY < 0f ? -speed : speed;
            previousFrameNanos = 0L;
            frameAccumulator = 0.0;
        }
        invalidate();
    }

    public boolean isInteractiveModeEnabled() {
        return interactiveModeEnabled;
    }

    public void setGravityThrowEnabled(boolean enabled) {
        gravityThrowEnabled = enabled;
        invalidate();
    }

    public boolean isGravityThrowEnabled() {
        return gravityThrowEnabled;
    }

    public void setFloatingModeEnabled(boolean enabled) {
        floatingModeEnabled = enabled;
        invalidate();
    }

    public boolean isFloatingModeEnabled() {
        return floatingModeEnabled;
    }

    public void setTouchColorEnabled(boolean enabled) {
        touchColorEnabled = enabled;
        invalidate();
    }

    public boolean isTouchColorEnabled() {
        return touchColorEnabled;
    }

    public void setAutoColorsEnabled(boolean enabled) {
        autoColorsEnabled = enabled;
        if (!enabled) {
            // Do not apply collision changes requested before colors were disabled.
            pendingLogoColorChange = false;
        }
        // Disabling the color system always restores the classic white DVD logo.
        // Re-enabling starts from white; the next permitted color action changes it.
        logoColor = Color.WHITE;
        lastLogoHue = -1f;
        if (logo != null) {
            logo.setTint(logoColor);
        }
        logoTextPaint.setColor(logoColor);
        invalidate();
    }

    public boolean areAutoColorsEnabled() {
        return autoColorsEnabled;
    }

    private void notifyInteractiveOptionChanged(int option, boolean enabled) {
        if (interactiveOptionChangedListener != null) {
            interactiveOptionChangedListener.onInteractiveOptionChanged(option, enabled);
        }
    }

    private boolean isDiscSkin(int requestedSkin) {
        return requestedSkin == SKIN_DVD_DISC || requestedSkin == SKIN_CD_DISC;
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
        VariableSkinCatalog.Item chosen=VariableSkinCatalog.find(selectedVariableSkinId);
        if(chosen!=null)return VariableSkinCatalog.aspect(chosen);
        if (selectedModule == MODULE_MISTER_DVD) {
            return MISTER_LOGO_ASPECT_RATIO;
        }
        if (isDiscSkin(skin)) {
            return DISC_ASPECT_RATIO;
        }
        return skin == SKIN_DVD_VIDEO_ALT ? ALT_ASPECT_RATIO : LOGO_ASPECT_RATIO;
    }

    private void loadSkinDrawable() {
        if (isDiscSkin(skin)) {
            // Disc skins are drawn directly with metallic gradients and labels.
            logo = null;
            logoTextPaint.setColor(logoColor);
            return;
        }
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
        boolean clearedCustom=!selectedVariableSkinId.isEmpty();
        selectedVariableSkinId="";
        if (skin == safeSkin && !clearedCustom && (logo != null || isDiscSkin(safeSkin))) {
            return;
        }

        skin = safeSkin;
        loadSkinDrawable();

        if (getWidth() > 0 && getHeight() > 0) {
            updateControlGeometry();
            updateLogoDimensions(getWidth(), (int) (animationAreaHeight - animationAreaTop));
            x = clamp(x, 0f, Math.max(0f, getWidth() - logoWidth));
            y = clamp(y, animationAreaTop, Math.max(animationAreaTop, animationAreaHeight - logoHeight));
            previousX = x;
            previousY = y;
            renderX = x;
            renderY = y;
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
        float panelHeight = Math.min(dp(510f), Math.max(dp(230f), animationAreaHeight - dp(20f)));
        float panelLeft = (width - panelWidth) * 0.5f;
        float panelTop = Math.max(dp(10f), (animationAreaHeight - panelHeight) * 0.5f);
        panelBounds.set(panelLeft, panelTop, panelLeft + panelWidth, panelTop + panelHeight);

        float rowTop = panelTop + dp(82f);
        float footerTop = panelBounds.bottom - dp(48f);
        float gap = dp(7f);
        float availableRows = Math.max(dp(90f),
                footerTop - rowTop - gap * (SKIN_COUNT - 1));
        float rowHeight = Math.min(dp(49f), availableRows / SKIN_COUNT);
        float settingsRowTop = panelTop + dp(70f);
        float settingsGap = dp(5f);

        for (int i = 0; i < SKIN_COUNT; i++) {
            float top = rowTop + i * (rowHeight + gap);
            float left = panelLeft + dp(16f);
            float right = panelBounds.right - dp(16f);
            optionBounds[i].set(left, top, right, top + rowHeight);
        }
        layoutSettingsRows(settingsOptionBounds, settingsRowTop, settingsGap, footerTop);
        layoutSettingsRows(interactiveOptionBounds, settingsRowTop, settingsGap, footerTop);
        layoutSettingsRows(moduleOptionBounds, settingsRowTop, settingsGap, footerTop);

        float closeWidth = dp(100f);
        float closeHeight = dp(34f);
        closeBounds.set(
                panelBounds.right - closeWidth - dp(16f),
                panelBounds.bottom - closeHeight - dp(10f),
                panelBounds.right - dp(16f),
                panelBounds.bottom - dp(10f)
        );
        updateVariableGeometry();
    }

    private static RectF[] createRects(int count) {
        RectF[] r=new RectF[count]; for(int i=0;i<count;i++)r[i]=new RectF(); return r;
    }

    private void updateVariableGeometry() {
        float top=panelBounds.top+dp(78f), bottom=closeBounds.top-dp(8f);
        float left=panelBounds.left+dp(16f), right=panelBounds.right-dp(16f);
        variableBackBounds.set(left,panelBounds.top+dp(12f),left+dp(92f),panelBounds.top+dp(62f));
        if(variablesPage==0) {
            int columns=2, rows=(VariableSkinCatalog.categoryCount()+1)/2;
            float gx=dp(8f), gy=dp(7f), cw=(right-left-gx)/2f;
            float ch=Math.min(dp(48f),Math.max(dp(34f),(bottom-top-gy*(rows-1))/rows));
            for(int i=0;i<variableCategoryBounds.length;i++){
                float x1=left+(i%2)*(cw+gx), y1=top+(i/2)*(ch+gy);
                variableCategoryBounds[i].set(x1,y1,x1+cw,y1+ch);
            }
            variableVisibleItemCount=0; return;
        }
        int count=VariableSkinCatalog.itemCount(variableCategoryIndex);
        float avail=Math.max(dp(60f),bottom-top), wanted=dp(37f);
        variableVisibleItemCount=Math.max(1,Math.min(variableItemBounds.length,(int)(avail/wanted)));
        float rh=Math.min(dp(40f),avail/variableVisibleItemCount);
        variableScrollOffset=Math.max(0,Math.min(variableScrollOffset,Math.max(0,count-variableVisibleItemCount)));
        for(int i=0;i<variableItemBounds.length;i++){
            if(i<variableVisibleItemCount){
                float y=top+i*rh; variableItemBounds[i].set(left,y,right,y+rh-dp(3f));
            } else variableItemBounds[i].set(0,0,0,0);
        }
    }

    private void layoutSettingsRows(RectF[] rows, float rowTop, float rowGap,
                                    float footerTop) {
        float available = Math.max(dp(90f),
                footerTop - rowTop - rowGap * (rows.length - 1));
        float rowHeight = Math.min(dp(49f), available / rows.length);
        float left = panelBounds.left + dp(16f);
        float right = panelBounds.right - dp(16f);
        for (int i = 0; i < rows.length; i++) {
            float top = rowTop + i * (rowHeight + rowGap);
            rows[i].set(left, top, right, top + rowHeight);
        }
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
        previousX = x;
        previousY = y;
        renderX = x;
        renderY = y;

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
            initializePosition(getWidth(), (int) animationAreaHeight);
        }
        if (initialized) {
            if (animationUnlocked && !draggingLogo) {
                updateFromFrameClock();
            } else {
                previousFrameNanos = 0L;
                frameAccumulator = 0.0;
                if (draggingLogo) {
                    renderX = x;
                    renderY = y;
                }
            }
            // Apply any collision color change deferred by the flash limiter.
            // The regular animation frame keeps checking until the cooldown ends.
            applyPendingLogoColorChange();
            drawDvdLogo(canvas);
        }

        drawSettingsButton(canvas);
        if (settingsPanelOpen) {
            drawSettingsPanel(canvas);
        } else if (modulesPanelOpen) {
            drawModulesPanel(canvas);
        } else if (interactivePanelOpen) {
            drawInteractiveSettingsPanel(canvas);
        } else if (scorePanelOpen) {
            drawScorePanel(canvas, false);
        } else if (interactiveScorePanelOpen) {
            drawScorePanel(canvas, true);
        } else if (variablesPanelOpen) {
            drawVariablesPanel(canvas);
        }

        if (animationUnlocked) {
            postInvalidateOnAnimation();
        }
    }

    private void drawDvdLogo(Canvas canvas) {
        VariableSkinCatalog.Item chosen=VariableSkinCatalog.find(selectedVariableSkinId);
        if(chosen!=null){
            RectF bounds=new RectF(renderX,renderY,renderX+logoWidth,renderY+logoHeight);
            drawVariableMark(canvas,chosen.kind,chosen.color,chosen.title,bounds,chosen.title);
            return;
        }
        if (selectedModule == MODULE_MISTER_DVD) {
            int misterColor = autoColorsEnabled
                    ? misterModule.currentColor(System.nanoTime() / 1_000_000L)
                    : Color.WHITE;
            misterModule.drawLogo(canvas, renderX, renderY, logoWidth, logoHeight,
                    misterColor);
            return;
        }
        if (isDiscSkin(skin)) {
            drawOpticalDisc(canvas);
            return;
        }

        float graphicHeight = logoWidth / LOGO_ASPECT_RATIO;
        int drawWidth = Math.max(1, Math.round(logoWidth));
        int drawHeight = Math.max(1, Math.round(graphicHeight));

        // Keep the drawable in local integer bounds, but place it on the canvas
        // with fractional coordinates so it moves smoothly between physical pixels.
        int saveCount = canvas.save();
        canvas.translate(renderX, renderY);
        logo.setBounds(0, 0, drawWidth, drawHeight);
        logo.draw(canvas);
        canvas.restoreToCount(saveCount);

        if (skin == SKIN_DVD_VIDEO_ALT) {
            logoTextPaint.setColor(logoColor);
            logoTextPaint.setTextSize(Math.max(dp(9f), logoWidth * 0.055f));
            float baseline = renderY + logoHeight - dp(3f);
            canvas.drawText("VIDEO", renderX + logoWidth * 0.5f, baseline, logoTextPaint);
        }
    }

    private void ensureDiscShaders(float radius) {
        if (discSurfaceShader != null
                && Math.abs(discShaderSize - logoWidth) < 0.5f
                && discShaderSkin == skin) {
            return;
        }

        // DVD: cool silver-blue base, like a blue/purple recordable DVD.
        // CD: warm champagne/gold base, like a gold-tinted CD-R.
        int[] dvdMetalColors = {
                Color.rgb(232, 244, 255),
                Color.rgb(126, 169, 218),
                Color.rgb(224, 238, 252),
                Color.rgb(103, 133, 190),
                Color.rgb(205, 224, 245)
        };
        int[] cdMetalColors = {
                Color.rgb(255, 247, 207),
                Color.rgb(205, 164, 69),
                Color.rgb(255, 235, 158),
                Color.rgb(166, 119, 42),
                Color.rgb(249, 222, 151)
        };
        float[] metalStops = {0f, 0.24f, 0.52f, 0.82f, 1f};
        discSurfaceShader = new RadialGradient(
                radius * 0.42f, radius * 0.34f, radius * 1.35f,
                skin == SKIN_DVD_DISC ? dvdMetalColors : cdMetalColors,
                metalStops, Shader.TileMode.CLAMP
        );

        // Both formats retain a full iridescent spectrum. The DVD spectrum
        // is blue-led; the CD spectrum is gold/yellow-led with other colors
        // appearing as the viewing angle changes.
        int[] dvdSpectrum = {
                Color.rgb(43, 75, 216),
                Color.rgb(54, 166, 255),
                Color.rgb(103, 224, 224),
                Color.rgb(191, 222, 255),
                Color.rgb(126, 92, 223),
                Color.rgb(226, 139, 205),
                Color.rgb(43, 75, 216)
        };
        int[] cdSpectrum = {
                Color.rgb(244, 202, 49),
                Color.rgb(250, 160, 42),
                Color.rgb(231, 104, 71),
                Color.rgb(166, 193, 77),
                Color.rgb(93, 179, 187),
                Color.rgb(201, 148, 66),
                Color.rgb(244, 202, 49)
        };
        discSweepShader = new SweepGradient(
                radius, radius,
                skin == SKIN_DVD_DISC ? dvdSpectrum : cdSpectrum,
                null
        );
        discHubShader = new RadialGradient(
                radius - radius * 0.025f, radius - radius * 0.035f, radius * 0.19f,
                new int[] {Color.WHITE, Color.rgb(165, 176, 190), Color.rgb(232, 237, 244)},
                null, Shader.TileMode.CLAMP
        );
        discShaderSize = logoWidth;
        discShaderSkin = skin;
    }

    private void drawOpticalDisc(Canvas canvas) {
        float radius = logoWidth * 0.5f;
        float center = radius;
        ensureDiscShaders(radius);

        int saveCount = canvas.save();
        canvas.translate(renderX, renderY);

        discPaint.setStyle(Paint.Style.FILL);
        discPaint.setShader(null);
        discPaint.setColor(Color.rgb(46, 55, 67));
        canvas.drawCircle(center, center, radius * 0.985f, discPaint);
        discPaint.setShader(discSurfaceShader);
        canvas.drawCircle(center, center, radius * 0.955f, discPaint);
        discPaint.setShader(null);

        discRingPaint.setStyle(Paint.Style.STROKE);
        discRingPaint.setStrokeWidth(Math.max(dp(0.7f), radius * 0.006f));
        discRingPaint.setColor(Color.argb(72, 65, 78, 96));
        canvas.drawCircle(center, center, radius * 0.88f, discRingPaint);
        canvas.drawCircle(center, center, radius * 0.53f, discRingPaint);
        canvas.drawCircle(center, center, radius * 0.34f, discRingPaint);

        discRingPaint.setStrokeWidth(radius * 0.115f);
        discRingPaint.setShader(discSweepShader);
        canvas.drawCircle(center, center, radius * 0.70f, discRingPaint);
        discRingPaint.setShader(null);

        discAccentPaint.setStyle(Paint.Style.STROKE);
        discAccentPaint.setStrokeWidth(Math.max(dp(1.3f), radius * 0.025f));
        discAccentPaint.setColor(logoColor);
        canvas.drawCircle(center, center, radius * 0.925f, discAccentPaint);

        discLabelPaint.setStyle(Paint.Style.FILL);
        discLabelPaint.setTextAlign(Paint.Align.CENTER);
        discLabelPaint.setColor(Color.rgb(45, 55, 69));
        if (skin == SKIN_DVD_DISC) {
            discLabelPaint.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
            discLabelPaint.setTextSize(radius * 0.285f);
            canvas.drawText("DVD", center, center - radius * 0.13f, discLabelPaint);
            discLabelPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            discLabelPaint.setTextSize(radius * 0.092f);
            canvas.drawText("VIDEO • DIGITAL DISC",
                    center, center + radius * 0.285f, discLabelPaint);
        } else {
            discLabelPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            discLabelPaint.setTextSize(radius * 0.115f);
            canvas.drawText("COMPACT DISC",
                    center, center - radius * 0.13f, discLabelPaint);
            discLabelPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            discLabelPaint.setTextSize(radius * 0.085f);
            canvas.drawText("DIGITAL AUDIO",
                    center, center + radius * 0.285f, discLabelPaint);
        }

        discPaint.setShader(discHubShader);
        canvas.drawCircle(center, center, radius * 0.155f, discPaint);
        discPaint.setShader(null);
        discAccentPaint.setStrokeWidth(Math.max(dp(0.8f), radius * 0.009f));
        discAccentPaint.setColor(Color.argb(190,
                Color.red(logoColor), Color.green(logoColor), Color.blue(logoColor)));
        canvas.drawCircle(center, center, radius * 0.118f, discAccentPaint);
        discPaint.setStyle(Paint.Style.FILL);
        discPaint.setColor(Color.rgb(20, 25, 33));
        canvas.drawCircle(center, center, radius * 0.067f, discPaint);
        discPaint.setColor(Color.rgb(4, 7, 12));
        canvas.drawCircle(center, center, radius * 0.038f, discPaint);

        canvas.restoreToCount(saveCount);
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

        drawSettingsRow(canvas, 0, "Módulos",
                "Escolher Padrão, MiSTer DVD ou DVD Engine", "›");
        drawSettingsRow(canvas, 1, "Variáveis",
                "Escolher a aparência da logo DVD", "›");
        drawSettingsRow(canvas, 2, "Pontuação padrão",
                "Ver os pontos das colisões", String.valueOf(score));
        drawSettingsRow(canvas, 3, "Efeito sonoro",
                soundEnabled ? "Som ativado nas colisões" : "Som desativado", "");
        drawSettingsRow(canvas, 4, "Modo interativo",
                "Controles, física, cores e pontuação", "›");

        drawSettingsToggle(canvas, 3, soundEnabled);
        drawPanelClose(canvas);
    }

    private void drawModulesPanel(Canvas canvas) {
        drawPanelBackground(canvas);
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.LEFT);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(dp(20f));
        uiPaint.setColor(Color.WHITE);
        canvas.drawText("Módulos do DVD Screen",
                panelBounds.left + dp(20f), panelBounds.top + dp(34f), uiPaint);

        uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        uiPaint.setTextSize(dp(11f));
        uiPaint.setColor(Color.rgb(166, 178, 194));
        canvas.drawText("Selecione o motor de animação ativo",
                panelBounds.left + dp(20f), panelBounds.top + dp(56f), uiPaint);

        for (int i = 0; i < DvdModuleRegistry.COUNT; i++) {
            String trailing = selectedModule == i ? "ATIVO" : "";
            drawOptionRow(canvas, moduleOptionBounds[i],
                    DvdModuleRegistry.name(i), DvdModuleRegistry.description(i), trailing);
        }
        drawPanelClose(canvas, "VOLTAR");
    }

    private void drawInteractiveSettingsPanel(Canvas canvas) {
        drawPanelBackground(canvas);
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.LEFT);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(dp(20f));
        uiPaint.setColor(Color.WHITE);
        canvas.drawText("Modo interativo",
                panelBounds.left + dp(20f), panelBounds.top + dp(34f), uiPaint);

        uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        uiPaint.setTextSize(dp(10f));
        uiPaint.setColor(Color.rgb(166, 178, 194));
        canvas.drawText("Flutuação tem prioridade se as duas físicas estiverem ligadas",
                panelBounds.left + dp(20f), panelBounds.top + dp(56f), uiPaint);

        drawInteractiveRow(canvas, 0, "Ativar modo interativo",
                interactiveModeEnabled ? "Permite segurar e mover a logo"
                        : "A logo continua no movimento padrão", "");
        drawInteractiveRow(canvas, 1, "Quicar e cair no chão",
                gravityThrowEnabled ? "Lançamento com gravidade e quique no chão"
                        : "Física de queda desativada", "");
        drawInteractiveRow(canvas, 2, "Flutuação",
                floatingModeEnabled ? "Sem gravidade; rebate em todas as bordas"
                        : "Movimento flutuante desativado", "");
        drawInteractiveRow(canvas, 3, "Pontuação interativa",
                "Ver os pontos dos lançamentos e quiques",
                String.valueOf(interactiveScore));
        drawInteractiveRow(canvas, 4, "Mudar cor ao tocar",
                touchColorEnabled ? "Toque curto muda a cor" : "Troca de cor por toque desativada", "");
        drawInteractiveRow(canvas, 5, "Cores automáticas",
                autoColorsEnabled ? "Cores ativas; desligue para deixar branca"
                        : "Desativadas; logo permanece branca", "");

        drawInteractiveSettingsToggle(canvas, 0, interactiveModeEnabled);
        drawInteractiveSettingsToggle(canvas, 1, gravityThrowEnabled);
        drawInteractiveSettingsToggle(canvas, 2, floatingModeEnabled);
        drawInteractiveSettingsToggle(canvas, 4, touchColorEnabled);
        drawInteractiveSettingsToggle(canvas, 5, autoColorsEnabled);
        drawPanelClose(canvas, "VOLTAR");
    }

    private void drawInteractiveRow(Canvas canvas, int index, String title,
                                    String description, String trailingValue) {
        drawOptionRow(canvas, interactiveOptionBounds[index], title,
                description, trailingValue);
    }

    private void drawOptionRow(Canvas canvas, RectF row, String title,
                               String description, String trailingValue) {
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(ROW_COLOR);
        canvas.drawRoundRect(row, dp(9f), dp(9f), uiPaint);

        uiPaint.setTextAlign(Paint.Align.LEFT);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(dp(12f));
        uiPaint.setColor(Color.rgb(238, 242, 248));
        float titleOffset = Math.min(dp(6f), row.height() * 0.22f);
        float descriptionOffset = Math.min(dp(8f), row.height() * 0.31f);
        canvas.drawText(title, row.left + dp(13f), row.centerY() - titleOffset, uiPaint);

        uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        uiPaint.setTextSize(dp(9f));
        uiPaint.setColor(Color.rgb(156, 169, 185));
        canvas.drawText(description, row.left + dp(13f),
                row.centerY() + descriptionOffset, uiPaint);

        if (trailingValue != null && !trailingValue.isEmpty()) {
            uiPaint.setTextAlign(Paint.Align.RIGHT);
            uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            uiPaint.setTextSize(dp(14f));
            uiPaint.setColor(DVD_BLUE);
            canvas.drawText(trailingValue, row.right - dp(14f),
                    row.centerY() + dp(5f), uiPaint);
        }
    }

    private void drawInteractiveSettingsToggle(Canvas canvas, int index, boolean enabled) {
        RectF row = interactiveOptionBounds[index];
        drawToggle(canvas, row, enabled);
    }

    private void drawSettingsRow(Canvas canvas, int index, String title,
                                 String description, String trailingValue) {
        RectF row = settingsOptionBounds[index];
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(ROW_COLOR);
        canvas.drawRoundRect(row, dp(9f), dp(9f), uiPaint);

        uiPaint.setTextAlign(Paint.Align.LEFT);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(dp(12f));
        uiPaint.setColor(Color.rgb(238, 242, 248));
        float titleOffset = Math.min(dp(6f), row.height() * 0.22f);
        float descriptionOffset = Math.min(dp(8f), row.height() * 0.31f);
        canvas.drawText(title, row.left + dp(13f), row.centerY() - titleOffset, uiPaint);

        uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        uiPaint.setTextSize(dp(9f));
        uiPaint.setColor(Color.rgb(156, 169, 185));
        canvas.drawText(description, row.left + dp(13f),
                row.centerY() + descriptionOffset, uiPaint);

        if (trailingValue != null && !trailingValue.isEmpty()) {
            uiPaint.setTextAlign(Paint.Align.RIGHT);
            uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            uiPaint.setTextSize("›".equals(trailingValue) ? dp(22f) : dp(14f));
            uiPaint.setColor(DVD_BLUE);
            canvas.drawText(trailingValue, row.right - dp(14f), row.centerY() + dp(5f), uiPaint);
        }
    }

    private void drawSettingsToggle(Canvas canvas, int index, boolean enabled) {
        drawToggle(canvas, settingsOptionBounds[index], enabled);
    }

    private void drawToggle(Canvas canvas, RectF row, boolean enabled) {
        float toggleWidth = dp(42f);
        float toggleHeight = dp(22f);
        float toggleRight = row.right - dp(13f);
        float toggleLeft = toggleRight - toggleWidth;
        float toggleTop = row.centerY() - toggleHeight * 0.5f;
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(enabled ? DVD_BLUE : Color.rgb(70, 82, 98));
        canvas.drawRoundRect(toggleLeft, toggleTop, toggleRight,
                toggleTop + toggleHeight, toggleHeight * 0.5f, toggleHeight * 0.5f, uiPaint);
        uiPaint.setColor(Color.WHITE);
        float knobX = enabled ? toggleRight - toggleHeight * 0.5f
                : toggleLeft + toggleHeight * 0.5f;
        canvas.drawCircle(knobX, row.centerY(), dp(8f), uiPaint);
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
        drawPanelClose(canvas, "FECHAR");
    }

    private void drawPanelClose(Canvas canvas, String label) {
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.CENTER);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(dp(12f));
        uiPaint.setColor(DVD_BLUE);
        Paint.FontMetrics closeMetrics = uiPaint.getFontMetrics();
        float closeBaseline = closeBounds.centerY()
                - (closeMetrics.ascent + closeMetrics.descent) * 0.5f;
        canvas.drawText(label, closeBounds.centerX(), closeBaseline, uiPaint);
    }

    private void drawScorePanel(Canvas canvas, boolean interactive) {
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
        canvas.drawText(interactive ? "PONTUAÇÃO INTERATIVA" : "PONTUAÇÃO PADRÃO",
                panelBounds.centerX(), panelBounds.top + dp(48f), uiPaint);

        int displayedScore = interactive ? interactiveScore : score;
        uiPaint.setTextSize(dp(66f));
        uiPaint.setColor(DVD_BLUE);
        Paint.FontMetrics scoreMetrics = uiPaint.getFontMetrics();
        float scoreBaseline = panelBounds.centerY()
                - (scoreMetrics.ascent + scoreMetrics.descent) * 0.5f;
        canvas.drawText(String.valueOf(displayedScore),
                panelBounds.centerX(), scoreBaseline, uiPaint);

        uiPaint.setTextSize(dp(13f));
        uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        uiPaint.setColor(Color.rgb(166, 178, 194));
        canvas.drawText(displayedScore == 1 ? "ponto" : "pontos",
                panelBounds.centerX(), scoreBaseline + dp(33f), uiPaint);
        canvas.drawText(interactive
                        ? "Lançar a logo e fazê-la quicar rende pontos"
                        : "Cada colisão da logo com uma parede vale +1",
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
        uiPaint.setColor(Color.argb(190,0,0,0));
        canvas.drawRect(0,0,getWidth(),getHeight(),uiPaint);
        uiPaint.setColor(PANEL_COLOR);
        canvas.drawRoundRect(panelBounds,dp(16f),dp(16f),uiPaint);
        uiPaint.setStyle(Paint.Style.STROKE); uiPaint.setStrokeWidth(dp(1.2f));
        uiPaint.setColor(Color.rgb(38,69,100));
        canvas.drawRoundRect(panelBounds,dp(16f),dp(16f),uiPaint);
        uiPaint.setStyle(Paint.Style.FILL); uiPaint.setTextAlign(Paint.Align.LEFT);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        uiPaint.setTextSize(dp(19f)); uiPaint.setColor(Color.WHITE);
        String heading=variablesPage==0?"Variáveis":VariableSkinCatalog.category(variableCategoryIndex).title;
        float headingX=panelBounds.left+(variablesPage==0?dp(20f):dp(112f));
        canvas.drawText(heading,headingX,panelBounds.top+dp(33f),uiPaint);
        uiPaint.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
        uiPaint.setTextSize(dp(10f)); uiPaint.setColor(Color.rgb(166,178,194));
        String desc=variablesPage==0?"Escolha uma categoria de logos e skins":
                VariableSkinCatalog.category(variableCategoryIndex).description;
        canvas.drawText(desc,panelBounds.left+dp(20f),panelBounds.top+dp(54f),uiPaint);

        if(variablesPage==0){
            for(int i=0;i<variableCategoryBounds.length;i++){
                VariableSkinCatalog.Category c=VariableSkinCatalog.category(i);
                RectF row=variableCategoryBounds[i];
                uiPaint.setStyle(Paint.Style.FILL);uiPaint.setColor(ROW_COLOR);
                canvas.drawRoundRect(row,dp(9f),dp(9f),uiPaint);
                uiPaint.setStyle(Paint.Style.STROKE);uiPaint.setStrokeWidth(dp(0.8f));
                uiPaint.setColor(Color.rgb(49,61,77));canvas.drawRoundRect(row,dp(9f),dp(9f),uiPaint);
                RectF mark=new RectF(row.left+dp(7f),row.centerY()-dp(13f),
                        row.left+dp(33f),row.centerY()+dp(13f));
                drawVariableMark(canvas,"category",c.color,c.mark,mark,c.title);
                uiPaint.setStyle(Paint.Style.FILL);uiPaint.setTextAlign(Paint.Align.LEFT);
                uiPaint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
                uiPaint.setTextSize(dp(12f));uiPaint.setColor(Color.rgb(236,240,246));
                canvas.drawText(c.title,row.left+dp(39f),row.centerY()+dp(4f),uiPaint);
                uiPaint.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
                uiPaint.setTextSize(dp(9f));uiPaint.setColor(Color.rgb(148,163,181));
                canvas.drawText(c.items.length+" itens",row.right-dp(43f),row.centerY()+dp(4f),uiPaint);
            }
        }else{
            uiPaint.setTextAlign(Paint.Align.LEFT);uiPaint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
            uiPaint.setTextSize(dp(10f));uiPaint.setColor(DVD_BLUE);
            canvas.drawText("‹ CATEGORIAS",variableBackBounds.left+dp(2f),panelBounds.top+dp(35f),uiPaint);
            VariableSkinCatalog.Category category=VariableSkinCatalog.category(variableCategoryIndex);
            for(int i=0;i<variableVisibleItemCount;i++){
                int itemIndex=variableScrollOffset+i;
                VariableSkinCatalog.Item item=VariableSkinCatalog.item(variableCategoryIndex,itemIndex);
                if(item==null)continue;
                RectF row=variableItemBounds[i];
                boolean selected=item.id.equals(selectedVariableSkinId)
                        ||("dvd-cd".equals(category.id)&&selectedVariableSkinId.isEmpty()&&itemIndex==skin);
                uiPaint.setStyle(Paint.Style.FILL);uiPaint.setColor(selected?Color.rgb(20,43,67):ROW_COLOR);
                canvas.drawRoundRect(row,dp(7f),dp(7f),uiPaint);
                uiPaint.setStyle(Paint.Style.STROKE);uiPaint.setStrokeWidth(selected?dp(1.3f):dp(0.7f));
                uiPaint.setColor(selected?DVD_BLUE:Color.rgb(49,61,77));
                canvas.drawRoundRect(row,dp(7f),dp(7f),uiPaint);
                RectF icon=new RectF(row.left+dp(5f),row.centerY()-dp(12f),
                        row.left+dp(29f),row.centerY()+dp(12f));
                drawVariableMark(canvas,item.kind,item.color,item.title,icon,item.title);
                uiPaint.setStyle(Paint.Style.FILL);uiPaint.setTextAlign(Paint.Align.LEFT);
                uiPaint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
                uiPaint.setTextSize(dp(11f));uiPaint.setColor(selected?Color.WHITE:Color.rgb(224,229,237));
                String label=item.title;float max=row.width()-dp(82f);
                if(uiPaint.measureText(label)>max){
                    while(label.length()>5&&uiPaint.measureText(label+"…")>max)label=label.substring(0,label.length()-1);
                    label+="…";
                }
                canvas.drawText(label,row.left+dp(36f),row.centerY()+dp(4f),uiPaint);
                if(selected){
                    uiPaint.setTextAlign(Paint.Align.RIGHT);uiPaint.setTextSize(dp(9f));uiPaint.setColor(DVD_BLUE);
                    canvas.drawText("ATIVO",row.right-dp(8f),row.centerY()+dp(3f),uiPaint);
                }
            }
            int total=category.items.length, first=total==0?0:variableScrollOffset+1;
            int last=Math.min(total,variableScrollOffset+variableVisibleItemCount);
            uiPaint.setStyle(Paint.Style.FILL);uiPaint.setTextAlign(Paint.Align.LEFT);
            uiPaint.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));uiPaint.setTextSize(dp(9f));
            uiPaint.setColor(Color.rgb(133,151,172));
            canvas.drawText(first+"–"+last+" de "+total+" • deslize para navegar",
                    panelBounds.left+dp(18f),closeBounds.centerY()+dp(3f),uiPaint);
        }
        uiPaint.setStyle(Paint.Style.FILL);uiPaint.setTextAlign(Paint.Align.CENTER);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        uiPaint.setTextSize(dp(12f));uiPaint.setColor(DVD_BLUE);
        Paint.FontMetrics fm=uiPaint.getFontMetrics();
        float baseline=closeBounds.centerY()-(fm.ascent+fm.descent)*0.5f;
        canvas.drawText("FECHAR",closeBounds.centerX(),baseline,uiPaint);
    }

    private void drawVariableMark(Canvas canvas,String kind,int color,String title,RectF bounds,String label){
        float radius=Math.min(bounds.width(),bounds.height())*0.2f;
        uiPaint.setStyle(Paint.Style.FILL);uiPaint.setTextAlign(Paint.Align.CENTER);
        uiPaint.setTypeface(Typeface.create("sans-serif-black",Typeface.BOLD));
        if("playstation".equals(kind)){
            uiPaint.setColor(Color.rgb(0,83,159));canvas.drawRoundRect(bounds,dp(5f),dp(5f),uiPaint);
            uiPaint.setColor(Color.WHITE);uiPaint.setTextSize(bounds.height()*0.67f);
            canvas.drawText("PS",bounds.centerX(),bounds.centerY()+bounds.height()*0.22f,uiPaint);return;
        }
        if("nintendo".equals(kind)){
            uiPaint.setColor(Color.rgb(230,0,18));canvas.drawRoundRect(bounds,bounds.height()*0.45f,bounds.height()*0.45f,uiPaint);
            uiPaint.setColor(Color.WHITE);uiPaint.setTextSize(Math.min(bounds.width()*0.62f,bounds.height()*0.42f));
            canvas.drawText("N",bounds.centerX(),bounds.centerY()+bounds.height()*0.15f,uiPaint);return;
        }
        if("sega".equals(kind)){
            uiPaint.setColor(Color.rgb(0,94,184));uiPaint.setTextSize(Math.min(bounds.width()*0.9f,bounds.height()*0.58f));
            canvas.drawText("SEGA",bounds.centerX(),bounds.centerY()+bounds.height()*0.2f,uiPaint);return;
        }
        if("bluray".equals(kind)||"disc".equals(kind)){
            uiPaint.setColor(Color.rgb(28,78,139));canvas.drawCircle(bounds.centerX(),bounds.centerY(),Math.min(bounds.width(),bounds.height())*0.47f,uiPaint);
            uiPaint.setStyle(Paint.Style.STROKE);uiPaint.setStrokeWidth(Math.max(dp(1f),bounds.width()*0.025f));
            uiPaint.setColor(Color.rgb(120,202,255));canvas.drawCircle(bounds.centerX(),bounds.centerY(),Math.min(bounds.width(),bounds.height())*0.36f,uiPaint);
            uiPaint.setStyle(Paint.Style.FILL);uiPaint.setColor(Color.WHITE);
            uiPaint.setTextSize(Math.min(bounds.width()*0.37f,bounds.height()*0.22f));
            canvas.drawText("disc".equals(kind)?(title.toLowerCase().contains("cd")?"CD":"DVD"):"BD",
                    bounds.centerX(),bounds.centerY()+bounds.height()*0.08f,uiPaint);return;
        }
        if("windows".equals(kind)){
            float gap=Math.min(bounds.width(),bounds.height())*0.06f;
            float w=(bounds.width()*0.72f-gap)/2f,h=(bounds.height()*0.60f-gap)/2f;
            float x=bounds.centerX()-w-gap*0.5f,y=bounds.centerY()-h-gap*0.5f;
            int[] cs={Color.rgb(0,164,239),Color.rgb(124,187,0),Color.rgb(255,185,0),Color.rgb(243,83,37)};
            for(int i=0;i<4;i++){float px=x+(i%2)*(w+gap),py=y+(i/2)*(h+gap);uiPaint.setColor(cs[i]);canvas.drawRect(px,py,px+w,py+h,uiPaint);}return;
        }
        if("xbox".equals(kind)){
            uiPaint.setColor(Color.rgb(16,124,16));canvas.drawCircle(bounds.centerX(),bounds.centerY(),Math.min(bounds.width(),bounds.height())*0.47f,uiPaint);
            uiPaint.setColor(Color.WHITE);uiPaint.setStrokeWidth(Math.max(dp(1.6f),bounds.width()*0.06f));uiPaint.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawLine(bounds.left+bounds.width()*0.29f,bounds.top+bounds.height()*0.27f,bounds.right-bounds.width()*0.29f,bounds.bottom-bounds.height()*0.27f,uiPaint);
            canvas.drawLine(bounds.right-bounds.width()*0.29f,bounds.top+bounds.height()*0.27f,bounds.left+bounds.width()*0.29f,bounds.bottom-bounds.height()*0.27f,uiPaint);return;
        }
        uiPaint.setColor(color);canvas.drawRoundRect(bounds,radius,radius,uiPaint);
        uiPaint.setColor(Color.WHITE);uiPaint.setTextSize(Math.min(bounds.width()*0.72f,bounds.height()*0.64f));
        String mark="category".equals(kind)?title:
                "google".equals(kind)?"G":"youtube".equals(kind)?"▶":"chrome".equals(kind)?"◉":
                "gmail".equals(kind)?"M":"maps".equals(kind)?"●":"photos".equals(kind)?"✿":
                "drive".equals(kind)?"△":"calendar".equals(kind)?"31":"meet".equals(kind)?"▣":
                "docs".equals(kind)?"D":"sheets".equals(kind)?"X":"slides".equals(kind)?"P":
                "wallet".equals(kind)?"▤":"gemini".equals(kind)?"✦":"translate".equals(kind)?"文":
                "earth".equals(kind)?"◎":"keep".equals(kind)?"●":"lens".equals(kind)?"⌕":
                "games".equals(kind)?"⌘":"phone".equals(kind)?"☎":"home".equals(kind)?"⌂":
                "clock".equals(kind)?"◷":"calculator".equals(kind)?"÷":"word".equals(kind)?"W":
                "excel".equals(kind)?"X":"powerpoint".equals(kind)?"P":"outlook".equals(kind)?"O":
                "teams".equals(kind)?"T":"onedrive".equals(kind)?"☁":"edge".equals(kind)?"e":
                "copilot".equals(kind)?"✦":"onenote".equals(kind)?"N":"authenticator".equals(kind)?"✓":
                "microsoft-app".equals(kind)?"M":"google-app".equals(kind)?"G":"•";
        uiPaint.setTypeface(Typeface.create("sans-serif-black",Typeface.BOLD));
        canvas.drawText(mark,bounds.centerX(),bounds.centerY()-(uiPaint.ascent()+uiPaint.descent())*0.5f,uiPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        updateControlGeometry();
        int action = event.getActionMasked();
        float touchX = event.getX();
        float touchY = event.getY();

        if (action == MotionEvent.ACTION_DOWN) {
            pointerDownX = touchX;
            pointerDownY = touchY;
            pointerDownTime = event.getEventTime();
            touchMoved = false;
            touchColorCandidate = false;
            pendingLogoPress = false;

            if (variablesPanelOpen) {
                variableLastTouchY=touchY;
                variableScrollRemainder=0f;
                variableScrollGesture=false;
                return true;
            }

            if (settingsPanelOpen || modulesPanelOpen || interactivePanelOpen
                    || scorePanelOpen || interactiveScorePanelOpen || variablesPanelOpen
                    || settingsButtonBounds.contains(touchX, touchY)) {
                return true;
            }

            if (isInsideLogo(touchX, touchY)) {
                // A down event is only a pending press. It must not move or
                // launch the logo until the finger crosses Android's touch slop.
                touchColorCandidate = autoColorsEnabled && touchColorEnabled;
                if (interactiveModeEnabled) {
                    pendingLogoPress = true;
                    velocityTracker = VelocityTracker.obtain();
                    velocityTracker.addMovement(event);
                }
            }
            return true;
        }

        if ((pendingLogoPress || draggingLogo) && velocityTracker != null) {
            velocityTracker.addMovement(event);
        }

        if (action == MotionEvent.ACTION_MOVE) {
            float movement=distance(touchX,touchY,pointerDownX,pointerDownY);
            if(variablesPanelOpen){
                if(variablesPage==1&&movement>touchSlop){
                    variableScrollGesture=true;
                    float delta=touchY-variableLastTouchY;
                    variableScrollRemainder-=delta;
                    float rowHeight=dp(37f);
                    int steps=(int)(variableScrollRemainder/rowHeight);
                    if(steps!=0){
                        int max=Math.max(0,VariableSkinCatalog.itemCount(variableCategoryIndex)-variableVisibleItemCount);
                        variableScrollOffset=Math.max(0,Math.min(max,variableScrollOffset+steps));
                        variableScrollRemainder-=steps*rowHeight;invalidate();
                    }
                }
                variableLastTouchY=touchY;return true;
            }
            if (draggingLogo) {
                moveDraggedLogo(touchX, touchY, event.getEventTime());
            } else if (pendingLogoPress && movement > touchSlop) {
                if (interactiveModeEnabled) {
                    beginLogoDragFromPendingPress();
                    moveDraggedLogo(touchX, touchY, event.getEventTime());
                } else {
                    pendingLogoPress = false;
                    touchColorCandidate = false;
                    touchMoved = true;
                    recycleVelocityTracker();
                }
            } else if (touchColorCandidate && movement > touchSlop) {
                // A swipe is never interpreted as a color tap.
                touchColorCandidate = false;
                touchMoved = true;
            }
            return true;
        }

        if (action == MotionEvent.ACTION_CANCEL) {
            if (draggingLogo) {
                finishLogoDrag(false);
            } else {
                recycleVelocityTracker();
            }
            pendingLogoPress = false;
            touchColorCandidate = false;
            touchMoved = false;
            return true;
        }

        if (action != MotionEvent.ACTION_UP) {
            return true;
        }

        float movement = distance(touchX, touchY, pointerDownX, pointerDownY);
        if (draggingLogo) {
            moveDraggedLogo(touchX, touchY, event.getEventTime());
            finishLogoDrag(true);
            pendingLogoPress = false;
            touchColorCandidate = false;
            performClick();
            return true;
        }

        // This is the only path that changes color from touch: a short tap
        // that never became a drag. It does not touch velocity or bounce state.
        if (pendingLogoPress) {
            pendingLogoPress = false;
            recycleVelocityTracker();
        }
        if (touchColorCandidate && !touchMoved && movement <= touchSlop
                && autoColorsEnabled) {
            changeLogoColor();
            touchColorCandidate = false;
            performClick();
            return true;
        }
        touchColorCandidate = false;

        if (settingsPanelOpen) {
            if (closeBounds.contains(touchX, touchY)
                    || !panelBounds.contains(touchX, touchY)) {
                settingsPanelOpen = false;
            } else if (settingsOptionBounds[0].contains(touchX, touchY)) {
                settingsPanelOpen = false;
                modulesPanelOpen = true;
            } else if (settingsOptionBounds[1].contains(touchX, touchY)) {
                settingsPanelOpen = false;
                variablesPanelOpen = true;
                variablesPage = 0;
                variableCategoryIndex = -1;
                variableScrollOffset = 0;
            } else if (settingsOptionBounds[2].contains(touchX, touchY)) {
                settingsPanelOpen = false;
                scorePanelOpen = true;
            } else if (settingsOptionBounds[3].contains(touchX, touchY)) {
                soundEnabled = !soundEnabled;
                if (soundEnabledChangedListener != null) {
                    soundEnabledChangedListener.onSoundEnabledChanged(soundEnabled);
                }
            } else if (settingsOptionBounds[4].contains(touchX, touchY)) {
                settingsPanelOpen = false;
                interactivePanelOpen = true;
            }
            invalidate();
            performClick();
            return true;
        }

        if (modulesPanelOpen) {
            if (closeBounds.contains(touchX, touchY)
                    || !panelBounds.contains(touchX, touchY)) {
                modulesPanelOpen = false;
                settingsPanelOpen = true;
            } else {
                for (int i = 0; i < DvdModuleRegistry.COUNT; i++) {
                    if (moduleOptionBounds[i].contains(touchX, touchY)) {
                        setSelectedModule(i);
                        modulesPanelOpen = false;
                        settingsPanelOpen = true;
                        break;
                    }
                }
            }
            invalidate();
            performClick();
            return true;
        }

        if (interactivePanelOpen) {
            if (closeBounds.contains(touchX, touchY)
                    || !panelBounds.contains(touchX, touchY)) {
                interactivePanelOpen = false;
                settingsPanelOpen = true;
            } else if (interactiveOptionBounds[0].contains(touchX, touchY)) {
                setInteractiveModeEnabled(!interactiveModeEnabled);
                notifyInteractiveOptionChanged(
                        INTERACTIVE_OPTION_MODE, interactiveModeEnabled);
            } else if (interactiveOptionBounds[1].contains(touchX, touchY)) {
                setGravityThrowEnabled(!gravityThrowEnabled);
                notifyInteractiveOptionChanged(
                        INTERACTIVE_OPTION_GRAVITY_THROW, gravityThrowEnabled);
            } else if (interactiveOptionBounds[2].contains(touchX, touchY)) {
                setFloatingModeEnabled(!floatingModeEnabled);
                notifyInteractiveOptionChanged(
                        INTERACTIVE_OPTION_FLOATING, floatingModeEnabled);
            } else if (interactiveOptionBounds[3].contains(touchX, touchY)) {
                interactivePanelOpen = false;
                interactiveScorePanelOpen = true;
            } else if (interactiveOptionBounds[4].contains(touchX, touchY)) {
                touchColorEnabled = !touchColorEnabled;
                notifyInteractiveOptionChanged(
                        INTERACTIVE_OPTION_TOUCH_COLOR, touchColorEnabled);
            } else if (interactiveOptionBounds[5].contains(touchX, touchY)) {
                setAutoColorsEnabled(!autoColorsEnabled);
                notifyInteractiveOptionChanged(
                        INTERACTIVE_OPTION_AUTO_COLORS, autoColorsEnabled);
            }
            invalidate();
            performClick();
            return true;
        }

        if (scorePanelOpen) {
            if (closeBounds.contains(touchX, touchY)
                    || !panelBounds.contains(touchX, touchY)) {
                scorePanelOpen = false;
                settingsPanelOpen = true;
                invalidate();
                performClick();
            }
            return true;
        }

        if (interactiveScorePanelOpen) {
            if (closeBounds.contains(touchX, touchY)
                    || !panelBounds.contains(touchX, touchY)) {
                interactiveScorePanelOpen = false;
                interactivePanelOpen = true;
                invalidate();
                performClick();
            }
            return true;
        }

        if(variablesPanelOpen){
            if(closeBounds.contains(touchX,touchY)||!panelBounds.contains(touchX,touchY)){
                variablesPanelOpen=false;settingsPanelOpen=true;variablesPage=0;
                invalidate();performClick();return true;
            }
            if(variableScrollGesture){variableScrollGesture=false;invalidate();return true;}
            if(variablesPage==0){
                for(int i=0;i<variableCategoryBounds.length;i++)if(variableCategoryBounds[i].contains(touchX,touchY)){
                    variableCategoryIndex=i;variablesPage=1;variableScrollOffset=0;variableScrollRemainder=0f;
                    updateControlGeometry();invalidate();performClick();return true;
                }
            }else if(variableBackBounds.contains(touchX,touchY)){
                variablesPage=0;variableCategoryIndex=-1;variableScrollOffset=0;
                updateControlGeometry();invalidate();performClick();return true;
            }else{
                for(int i=0;i<variableVisibleItemCount;i++)if(variableItemBounds[i].contains(touchX,touchY)){
                    int index=variableScrollOffset+i;
                    VariableSkinCatalog.Item item=VariableSkinCatalog.item(variableCategoryIndex,index);
                    if(item==null)return true;
                    if("dvd-cd".equals(VariableSkinCatalog.category(variableCategoryIndex).id)){
                        setSkin(index);
                        if(skinSelectedListener!=null)skinSelectedListener.onSkinSelected(skin);
                        if(variableSkinSelectedListener!=null)variableSkinSelectedListener.onVariableSkinSelected("");
                    }else{
                        setVariableSkin(item.id);
                        if(variableSkinSelectedListener!=null)variableSkinSelectedListener.onVariableSkinSelected(item.id);
                    }
                    variablesPanelOpen=false;variablesPage=0;variableCategoryIndex=-1;
                    settingsPanelOpen=true;invalidate();performClick();return true;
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

    private boolean isInsideLogo(float touchX, float touchY) {
        return touchX >= x && touchX <= x + logoWidth
                && touchY >= y && touchY <= y + logoHeight;
    }

    private void beginLogoDragFromPendingPress() {
        draggingLogo = true;
        pendingLogoPress = false;
        touchColorCandidate = false;
        interactivePhysicsActive = false;

        // Preserve the exact point where the finger first touched the logo.
        // This prevents a visual jump when the touch crosses the drag threshold.
        dragOffsetX = pointerDownX - x;
        dragOffsetY = pointerDownY - y;
        lastDragX = pointerDownX;
        lastDragY = pointerDownY;
        lastDragEventTime = pointerDownTime;
        lastDragDirectionX = 0f;
        lastDragDirectionY = 0f;
        dragPathDistance = 0f;
        shakePeakSpeed = 0f;
        shakePeakVelocityX = 0f;
        shakePeakVelocityY = 0f;
        shakeDirectionChanges = 0;
        velocityX = 0f;
        velocityY = 0f;
        previousFrameNanos = 0L;
        frameAccumulator = 0.0;
        previousX = renderX = x;
        previousY = renderY = y;
        invalidate();
    }

    private void moveDraggedLogo(float touchX, float touchY, long eventTime) {
        float deltaX = touchX - lastDragX;
        float deltaY = touchY - lastDragY;
        float moveLength = (float) Math.hypot(deltaX, deltaY);

        if (moveLength > dp(2f)) {
            touchMoved = true;
            dragPathDistance += moveLength;
            float directionX = deltaX / moveLength;
            float directionY = deltaY / moveLength;
            if (lastDragDirectionX != 0f || lastDragDirectionY != 0f) {
                float directionDot = directionX * lastDragDirectionX
                        + directionY * lastDragDirectionY;
                if (directionDot < -0.35f) {
                    shakeDirectionChanges++;
                }
            }
            lastDragDirectionX = directionX;
            lastDragDirectionY = directionY;

            long elapsedMillis = Math.max(1L, eventTime - lastDragEventTime);
            float seconds = elapsedMillis / 1000f;
            float sampleVelocityX = deltaX / seconds;
            float sampleVelocityY = deltaY / seconds;
            float sampleSpeed = (float) Math.hypot(sampleVelocityX, sampleVelocityY);
            if (sampleSpeed > shakePeakSpeed) {
                shakePeakSpeed = sampleSpeed;
                shakePeakVelocityX = sampleVelocityX;
                shakePeakVelocityY = sampleVelocityY;
            }
        }

        x = clamp(touchX - dragOffsetX, 0f, Math.max(0f, getWidth() - logoWidth));
        y = clamp(touchY - dragOffsetY, animationAreaTop,
                Math.max(animationAreaTop, animationAreaHeight - logoHeight));
        previousX = renderX = x;
        previousY = renderY = y;
        lastDragX = touchX;
        lastDragY = touchY;
        lastDragEventTime = eventTime;
        invalidate();
    }

    private void finishLogoDrag(boolean launch) {
        float releaseVelocityX = 0f;
        float releaseVelocityY = 0f;
        if (velocityTracker != null && launch) {
            velocityTracker.computeCurrentVelocity(
                    1000, dp(MAX_THROW_DP_PER_SECOND));
            releaseVelocityX = velocityTracker.getXVelocity();
            releaseVelocityY = velocityTracker.getYVelocity();
        }

        float currentSpeed = (float) Math.hypot(
                releaseVelocityX, releaseVelocityY);
        boolean shookHard = shakeDirectionChanges >= 2
                && dragPathDistance >= logoWidth * 1.15f
                && shakePeakSpeed >= dp(260f);
        if (shookHard && currentSpeed < shakePeakSpeed * 0.58f) {
            releaseVelocityX = shakePeakVelocityX * 0.88f;
            releaseVelocityY = shakePeakVelocityY * 0.88f;
            currentSpeed = (float) Math.hypot(
                    releaseVelocityX, releaseVelocityY);
        }

        float maxSpeed = dp(MAX_THROW_DP_PER_SECOND);
        if (currentSpeed > maxSpeed && currentSpeed > 0f) {
            float scale = maxSpeed / currentSpeed;
            releaseVelocityX *= scale;
            releaseVelocityY *= scale;
        }

        boolean gestureWasThrown = launch
                && (dragPathDistance > touchSlop || shookHard);
        boolean actualThrow = gestureWasThrown
                && (gravityThrowEnabled || floatingModeEnabled);
        interactivePhysicsActive = actualThrow;
        if (actualThrow) {
            velocityX = releaseVelocityX;
            velocityY = releaseVelocityY;
            increaseInteractiveScore();
        } else {
            float speed = SPEED_DP_PER_SECOND
                    * getResources().getDisplayMetrics().density;
            velocityX = speed;
            velocityY = speed;
        }
        draggingLogo = false;
        pendingLogoPress = false;
        recycleVelocityTracker();
        previousX = renderX = x;
        previousY = renderY = y;
        previousFrameNanos = 0L;
        frameAccumulator = 0.0;
        invalidate();
    }

    private void recycleVelocityTracker() {
        if (velocityTracker != null) {
            velocityTracker.recycle();
            velocityTracker = null;
        }
    }

    private static float distance(float x1, float y1, float x2, float y2) {
        return (float) Math.hypot(x1 - x2, y1 - y2);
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

        if (elapsedNanos <= 0L) {
            return;
        }

        // Clamp long frames instead of dropping the entire frame. This avoids
        // a visible pause after a brief Android scheduling hiccup.
        double deltaSeconds = Math.min(
                elapsedNanos / 1_000_000_000.0,
                MAX_FRAME_DELTA_SECONDS
        );
        frameAccumulator += deltaSeconds;

        while (frameAccumulator >= FIXED_STEP_SECONDS) {
            previousX = x;
            previousY = y;
            updatePosition((float) FIXED_STEP_SECONDS);
            frameAccumulator -= FIXED_STEP_SECONDS;
        }

        // Render between the previous and current physics states. This removes
        // uneven motion on screens whose refresh rate is not 120 Hz.
        float alpha = (float) (frameAccumulator / FIXED_STEP_SECONDS);
        renderX = previousX + (x - previousX) * alpha;
        renderY = previousY + (y - previousY) * alpha;
    }

    private void updatePosition(float deltaSeconds) {
        float maxX = Math.max(0f, getWidth() - logoWidth);
        float maxY = Math.max(animationAreaTop, animationAreaHeight - logoHeight);
        long nowMs = System.nanoTime() / 1_000_000L;

        if (interactiveModeEnabled && interactivePhysicsActive && !draggingLogo) {
            if (floatingModeEnabled) {
                applyEngineStep(DvdEngineModule.stepFloating(
                        x, y, velocityX, velocityY, maxX, maxY, animationAreaTop,
                        deltaSeconds, 0.985f, 0.94f), true);
                return;
            }
            if (gravityThrowEnabled) {
                applyEngineStep(DvdEngineModule.stepGravity(
                        x, y, velocityX, velocityY, maxX, maxY, animationAreaTop,
                        deltaSeconds, getResources().getDisplayMetrics().density,
                        GRAVITY_DP_PER_SECOND_SQUARED, WALL_RESTITUTION, FLOOR_RESTITUTION), true);
                return;
            }
            resumeStandardBounce();
        }

        if (selectedModule == MODULE_MISTER_DVD) {
            DvdMotionState step = misterModule.step(
                    x, y, maxX, maxY, animationAreaTop, deltaSeconds, nowMs);
            applyMotionState(step);
            updateLogoTint(misterModule.currentColor(nowMs));
            if (step.collided()) {
                increaseScore();
                playBounceSound();
            }
            return;
        }

        if (selectedModule == MODULE_DVD_ENGINE) {
            DvdMotionState step = DvdEngineModule.stepBounce(
                    x, y, velocityX, velocityY, maxX, maxY, animationAreaTop,
                    deltaSeconds, 1.0f);
            applyEngineStep(step, false);
            return;
        }

        DvdMotionState step = StandardDvdModule.step(
                x, y, velocityX, velocityY, maxX, maxY, animationAreaTop, deltaSeconds);
        applyMotionState(step);
        if (step.collided()) {
            changeLogoColor();
            increaseScore();
            playBounceSound();
        }
    }

    private void applyEngineStep(DvdMotionState step, boolean interactive) {
        applyMotionState(step);
        if (step.collided()) {
            changeLogoColor();
            if (interactive) {
                increaseInteractiveScore();
            } else {
                increaseScore();
            }
            playBounceSound();
        }
    }

    private void applyMotionState(DvdMotionState step) {
        x = step.x;
        y = step.y;
        velocityX = step.velocityX;
        velocityY = step.velocityY;
        previousX = x;
        previousY = y;
    }

    private void updateLogoTint(int color) {
        if (logoColor == color) {
            return;
        }
        logoColor = color;
        if (logo != null) {
            logo.setTint(logoColor);
        }
        logoTextPaint.setColor(logoColor);
        invalidate();
    }

    private void resumeStandardBounce() {
        interactivePhysicsActive = false;
        float speed = dp(SPEED_DP_PER_SECOND);
        velocityX = velocityX < 0f ? -speed : speed;
        velocityY = velocityY < 0f ? -speed : speed;
        previousFrameNanos = 0L;
        frameAccumulator = 0.0;
    }

    /**
     * Floating mode has no downward gravity. The logo drifts freely and
     * rebounds from all four screen edges, so it cannot settle on the floor.
     * If both throw modes are enabled, this mode intentionally takes priority.
     */
    private void updateFloatingPosition(float deltaSeconds) {
        float maxX = Math.max(0f, getWidth() - logoWidth);
        float maxY = Math.max(animationAreaTop, animationAreaHeight - logoHeight);
        applyEngineStep(DvdEngineModule.stepFloating(
                x, y, velocityX, velocityY, maxX, maxY, animationAreaTop,
                deltaSeconds, 0.985f, 0.94f), true);
    }

    private void updateInteractivePosition(float deltaSeconds) {
        float maxX = Math.max(0f, getWidth() - logoWidth);
        float maxY = Math.max(animationAreaTop, animationAreaHeight - logoHeight);
        applyEngineStep(DvdEngineModule.stepGravity(
                x, y, velocityX, velocityY, maxX, maxY, animationAreaTop,
                deltaSeconds, getResources().getDisplayMetrics().density,
                GRAVITY_DP_PER_SECOND_SQUARED, WALL_RESTITUTION, FLOOR_RESTITUTION), true);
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

    private void increaseInteractiveScore() {
        if (interactiveScore < Integer.MAX_VALUE) {
            interactiveScore++;
        }
        if (interactiveScoreChangedListener != null) {
            interactiveScoreChangedListener.onInteractiveScoreChanged(interactiveScore);
        }
        invalidate();
    }

    private void initializeBounceSound() {
        if (bounceSoundPool != null) {
            return;
        }

        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        bounceSoundPool = new SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(attributes)
                .build();
        bounceSoundPool.setOnLoadCompleteListener((pool, sampleId, status) -> {
            if (sampleId == bounceSoundId && status == 0) {
                bounceSoundLoaded = true;
            }
        });
        // SoundPool loads the packaged sound asynchronously. Collision handling
        // only requests playback; it no longer stops/reloads audio on the UI thread.
        bounceSoundId = bounceSoundPool.load(getContext(), R.raw.dvd_bounce, 1);
    }

    private void playBounceSound() {
        SoundPool pool = bounceSoundPool;
        int soundId = bounceSoundId;
        if (!soundEnabled || pool == null || !bounceSoundLoaded || soundId == 0) {
            return;
        }
        pool.play(soundId, 0.78f, 0.78f, 1, 0, 1f);
    }

    private void releaseBounceSound() {
        bounceSoundLoaded = false;
        bounceSoundId = 0;
        if (bounceSoundPool != null) {
            bounceSoundPool.release();
            bounceSoundPool = null;
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (bounceSoundPool == null) {
            initializeBounceSound();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        releaseBounceSound();
        super.onDetachedFromWindow();
    }

    private void changeLogoColor() {
        if (!autoColorsEnabled) {
            return;
        }

        // Keep one pending request instead of dropping collisions during the
        // cooldown. Multiple rapid impacts are coalesced into one next color.
        pendingLogoColorChange = true;
        applyPendingLogoColorChange();
    }

    private void applyPendingLogoColorChange() {
        if (!pendingLogoColorChange || !autoColorsEnabled) {
            return;
        }

        // A shared cooldown covers taps and every collision path:
        // standard bounce, gravity throws and floating mode. Physics,
        // collision counts, sound and scoring keep their normal frequency.
        long now = System.nanoTime() / 1_000_000L;
        if (lastColorChangeUptimeMs != 0L
                && now - lastColorChangeUptimeMs < MIN_COLOR_CHANGE_INTERVAL_MS) {
            return;
        }

        // Consume only when the cooldown permits a visible change.
        pendingLogoColorChange = false;
        lastColorChangeUptimeMs = now;

        int generatedColor = cieColorGenerator == null
                ? Color.HSVToColor(new float[] {random.nextFloat() * 360f, 0.96f, 1f})
                : cieColorGenerator.nextColor();
        float[] hsv = new float[3];
        Color.colorToHSV(generatedColor, hsv);
        float hue = hsv[0];
        int attempts = 0;
        while (lastLogoHue >= 0f && hueDistance(hue, lastLogoHue) < 38f
                && attempts++ < 5) {
            generatedColor = cieColorGenerator == null
                    ? Color.HSVToColor(new float[] {random.nextFloat() * 360f, 0.96f, 1f})
                    : cieColorGenerator.nextColor();
            Color.colorToHSV(generatedColor, hsv);
            hue = hsv[0];
        }

        lastLogoHue = hue;
        logoColor = generatedColor;
        if (selectedModule == MODULE_MISTER_DVD) {
            misterModule.setManualColor(logoColor);
        }
        if (logo != null) {
            logo.setTint(logoColor);
        }
        logoTextPaint.setColor(logoColor);
        invalidate();
    }

    private static float hueDistance(float first, float second) {
        float difference = Math.abs(first - second) % 360f;
        return Math.min(difference, 360f - difference);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(value, max));
    }
}
