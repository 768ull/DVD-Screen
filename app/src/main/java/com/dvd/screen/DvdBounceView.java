package com.dvd.screen;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.RadialGradient;
import android.graphics.LinearGradient;
import android.graphics.Path;
import android.graphics.SweepGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.PowerManager;
import android.media.SoundPool;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;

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

    public interface OnInteractiveScoreChangedListener {
        void onInteractiveScoreChanged(int score);
    }

    public interface OnInteractiveOptionChangedListener {
        void onInteractiveOptionChanged(int option, boolean enabled);
    }

    public interface OnModuleSelectedListener {
        void onModuleSelected(int moduleId);
    }

    public interface OnBrickBreakerRequestedListener {
        void onBrickBreakerRequested();
    }

    public interface OnClassicArcadeRequestedListener {
        void onClassicArcadeRequested();
    }

    public interface OnToolRequestedListener {
        void onToolRequested(int toolId);
    }

    public interface OnAiRequestedListener {
        void onAiRequested();
    }

    public static final int MODULE_STANDARD = DvdModuleRegistry.STANDARD;
    public static final int MODULE_MISTER_DVD = DvdModuleRegistry.MISTER_DVD;
    public static final int MODULE_DVD_ENGINE = DvdModuleRegistry.DVD_ENGINE;
    public static final int MODULE_LINUX = DvdModuleRegistry.LINUX;

    public static final int TOOL_FFMPEG = 0;
    public static final int TOOL_LIBARCHIVE = 1;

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
    public static final int SKIN_CD_EMOJI = 5;
    public static final int SKIN_DVD_EMOJI = 6;
    public static final int SKIN_FLOPPY_EMOJI = 7;
    public static final int SKIN_HARD_DRIVE = 8;
    private static final int ORIGINAL_SKIN_COUNT = 9;
    private static final int SKIN_LETTER_BASE = ORIGINAL_SKIN_COUNT;
    private static final int SKIN_LETTER_COUNT = 26;
    private static final int SKIN_NUMBER_BASE = SKIN_LETTER_BASE + SKIN_LETTER_COUNT;
    private static final int SKIN_NUMBER_COUNT = 100;
    private static final String[] VARIABLE_SYMBOLS = {
            "@",
            "#",
            "№",
            "$",
            "_",
            "&",
            "-",
            "—",
            "–",
            "·",
            "+",
            "±",
            "(",
            ")",
            "/",
            "*",
            "★",
            "†",
            "‡",
            "\"",
            "“",
            "„",
            "”",
            "«",
            "»",
            "'",
            "‚",
            "‘",
            "’",
            "‹",
            "›",
            ":",
            ";",
            "!",
            "¡",
            "?",
            "¿",
            "‽",
            ",",
            ".",
            "…",
            "~",
            "`",
            "|",
            "•",
            "♣",
            "♠",
            "♪",
            "♥",
            "♦",
            "√",
            "π",
            "Ω",
            "Π",
            "μ",
            "÷",
            "×",
            "§",
            "¶",
            "∆",
            "£",
            "¢",
            "€",
            "¥",
            "^",
            "←",
            "↑",
            "↓",
            "→",
            "°",
            "′",
            "″",
            "=",
            "∞",
            "≠",
            "≈",
            "{",
            "}",
            "\\",
            "%",
            "‰",
            "℅",
            "©",
            "®",
            "™",
            "✓",
            "[",
            "]"
    };
    private static final int SKIN_DVD_TEXT = SKIN_NUMBER_BASE + SKIN_NUMBER_COUNT;
    private static final int SKIN_CD_TEXT = SKIN_DVD_TEXT + 1;
    private static final int SKIN_SYMBOL_BASE = SKIN_CD_TEXT + 1;
    private static final int SKIN_SYMBOL_COUNT = VARIABLE_SYMBOLS.length;
    private static final int SKIN_COUNT = SKIN_SYMBOL_BASE + SKIN_SYMBOL_COUNT;
    private static final int ORIGINAL_SELECTABLE_SKIN_COUNT = ORIGINAL_SKIN_COUNT + 2;

    private static final int VARIABLES_CATEGORY_ORIGINALS = 0;
    private static final int VARIABLES_CATEGORY_ALPHABET = 1;
    private static final int VARIABLES_CATEGORY_NUMBERS = 2;
    private static final int VARIABLES_CATEGORY_SYMBOLS = 3;

    private static final int MINI_GAME_MEMORY_MAX_LEVEL = 8;
    private static final int MINI_GAME_MEMORY_MAX_PAIRS = 6;
    private static final int MINI_GAME_MEMORY_MAX_CARDS = MINI_GAME_MEMORY_MAX_PAIRS * 2;
    private static final String[] MINI_GAME_MEMORY_SYMBOLS = {
            "💿", "📀", "💾", "★", "†", "‡", "«", "Ω", "π", "♠",
            "♥", "♦", "♣", "♪", "√", "∞", "✓", "©", "™", "€"
    };

    private static final float LOGO_ASPECT_RATIO = 263f / 117f;
    private static final float ALT_ASPECT_RATIO = 263f / 145f;
    private static final float DISC_ASPECT_RATIO = 1f;
    private static final float TEXT_WORD_ASPECT_RATIO = 1.75f;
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
            "Disco CD",
            "CD  💿",
            "DVD  📀",
            "Disquete  💾",
            "Disco rígido [Rígido]",
            "DVD",
            "CD"
    };
    private static final String[] SKIN_DESCRIPTIONS = {
            "Logotipo completo com VIDEO",
            "DVD com disco e furo central, sem VIDEO",
            "VIDEO separado abaixo do disco",
            "Disco DVD prateado com reflexos",
            "Disco CD prateado com arco-iris",
            "Emoji de CD com troca de cores nas colisões",
            "Emoji de DVD com troca de cores nas colisões",
            "Emoji de disquete com troca de cores nas colisões",
            "Prato magnético de HD com um reflexo de luz móvel"
    };

    private final Random random = new Random();
    private final Paint logoTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint uiPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint discPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint discRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint discAccentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint discLabelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mediaEmojiPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private Bitmap mediaEmojiBitmap;
    private int mediaEmojiBitmapSkin = -1;
    private float mediaEmojiFilterHue = Float.NaN;
    private Shader discSurfaceShader;
    private Shader discSweepShader;
    private Shader discHubShader;
    private float discShaderSize = -1f;
    private int discShaderSkin = -1;
    private Shader hardDriveSurfaceShader;
    private Shader hardDriveReflectionShader;
    private float hardDriveShaderSize = -1f;
    private final Path hardDriveClipPath = new Path();
    private final RectF settingsButtonBounds = new RectF();
    private final RectF aiButtonBounds = new RectF();
    private final RectF miniGameButtonBounds = new RectF();
    private final RectF miniGamePanelBounds = new RectF();
    private final RectF miniGameGridBounds = new RectF();
    private final RectF miniGameMenuCloseBounds = new RectF();
    private final RectF miniGameMemoryNewRoundBounds = new RectF();
    private final RectF miniGameMemoryBackBounds = new RectF();
    private final RectF[] miniGameMenuCards = {
            new RectF(), new RectF(), new RectF(),
            new RectF(), new RectF(), new RectF()
    };
    private final RectF[] miniGameMemoryCells =
            createRectArray(MINI_GAME_MEMORY_MAX_CARDS);
    private final RectF miniGameTwoPlayerBounds = new RectF();
    private final RectF miniGameCpuBounds = new RectF();
    private final RectF miniGameNewRoundBounds = new RectF();
    private final RectF miniGameBackBounds = new RectF();
    private final RectF[] miniGameCellBounds = {
            new RectF(), new RectF(), new RectF(),
            new RectF(), new RectF(), new RectF(),
            new RectF(), new RectF(), new RectF()
    };
    private final RectF panelBounds = new RectF();
    private final RectF closeBounds = new RectF();
    private final RectF[] optionBounds = {
            new RectF(), new RectF(), new RectF(), new RectF(),
            new RectF(), new RectF(), new RectF(), new RectF(), new RectF(),
            new RectF(), new RectF()
    };
    private final RectF[] variablesCategoryBounds = {
            new RectF(), new RectF(), new RectF(), new RectF()
    };
    private final RectF variablesGridBounds = new RectF();
    private final RectF[] variableLetterBounds = createRectArray(SKIN_LETTER_COUNT);
    private final RectF[] variableNumberBounds = createRectArray(SKIN_NUMBER_COUNT);
    private final RectF[] variableSymbolBounds = createRectArray(SKIN_SYMBOL_COUNT);
    private final RectF[] settingsOptionBounds = {
            new RectF(), new RectF(), new RectF(),
            new RectF(), new RectF(), new RectF()
    };
    private final RectF[] toolOptionBounds = createRectArray(4);
    private final RectF[] interactiveOptionBounds = {
            new RectF(), new RectF(), new RectF(),
            new RectF(), new RectF(), new RectF()
    };
    private final RectF[] moduleOptionBounds = createRectArray(DvdModuleRegistry.COUNT);

    private Drawable logo;
    private int skin = SKIN_DVD_VIDEO;
    private int selectedModule = MODULE_STANDARD;
    private int logoColor = Color.WHITE;
    private final MisterDvdModule misterModule = new MisterDvdModule();
    private final LinuxDvdModule linuxDvdModule = new LinuxDvdModule();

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
    private static final int MINI_GAME_SCREEN_MENU = 0;
    private static final int MINI_GAME_SCREEN_TIC_TAC_TOE = 1;
    private static final int MINI_GAME_SCREEN_MEMORY = 2;
    private static final int MINI_GAME_SCREEN_STACKING = 3;
    private static final int MINI_GAME_SCREEN_CHECKERS = 4;
    private static final int MINI_GAME_SCREEN_BRICK_BREAKER = 5;
    private final CdDvdTowerGame stackingGame;
    private final CdDvdCheckersGame checkersGame;
    private int miniGameScreen = MINI_GAME_SCREEN_MENU;
    private boolean miniGamePanelOpen;
    private boolean miniGameCpuMode;
    private boolean miniGameOver;
    private boolean miniGameDraw;
    private int miniGameCurrentPlayer = 1;
    private int miniGameWinner;
    private final int[] miniGameBoard = new int[9];
    private final int[] miniGameWinningLine = {-1, -1, -1};
    private int miniGameCdWins;
    private int miniGameDvdWins;
    private final int[] miniGameMemoryBoard =
            new int[MINI_GAME_MEMORY_MAX_CARDS];
    private final boolean[] miniGameMemoryMatched =
            new boolean[MINI_GAME_MEMORY_MAX_CARDS];
    private int miniGameMemoryFirst = -1;
    private int miniGameMemorySecond = -1;
    private int miniGameMemoryMoves;
    private int miniGameMemoryPairs;
    private int miniGameMemoryLevel = 1;
    private int miniGameMemoryBestLevel = 1;
    private int miniGameMemoryTotalPairs = 3;
    private boolean miniGameMemoryLocked;
    private int miniGameMemoryToken;
    private boolean settingsPanelOpen;
    private boolean modulesPanelOpen;
    private boolean interactivePanelOpen;
    private boolean toolsPanelOpen;
    private boolean diagnosticsPanelOpen;
    private String toolsStatusText = "Ferramentas executadas localmente no Android.";
    private boolean variablesPanelOpen;
    private int variablesCategory = VARIABLES_CATEGORY_ORIGINALS;
    private float variablesScrollOffset;
    private boolean variablesScrollTouchActive;
    private boolean variablesScrollMoved;
    private float variablesScrollStartY;
    private float variablesScrollStartOffset;
    private boolean scorePanelOpen;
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
    private OnScoreChangedListener scoreChangedListener;
    private OnSoundEnabledChangedListener soundEnabledChangedListener;
    private OnInteractiveScoreChangedListener interactiveScoreChangedListener;
    private OnInteractiveOptionChangedListener interactiveOptionChangedListener;
    private OnModuleSelectedListener moduleSelectedListener;
    private OnBrickBreakerRequestedListener brickBreakerRequestedListener;
    private OnClassicArcadeRequestedListener classicArcadeRequestedListener;
    private OnToolRequestedListener toolRequestedListener;
    private OnAiRequestedListener aiRequestedListener;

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
        stackingGame = new CdDvdTowerGame(context);
        checkersGame = new CdDvdCheckersGame(context);
        setBackgroundColor(Color.BLACK);
        setLayerType(View.LAYER_TYPE_HARDWARE, null);
        setClickable(true);
        setFocusable(true);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        cieColorGenerator = new Cie1931ColorGenerator(context);
        android.content.SharedPreferences gamePreferences =
                context.getSharedPreferences("dvd_screen_settings", Context.MODE_PRIVATE);
        miniGameCdWins = Math.max(0, gamePreferences.getInt("mini_game_cd_wins", 0));
        miniGameDvdWins = Math.max(0, gamePreferences.getInt("mini_game_dvd_wins", 0));
        miniGameMemoryBestLevel = Math.max(1, Math.min(MINI_GAME_MEMORY_MAX_LEVEL,
                gamePreferences.getInt("mini_game_memory_best_level", 1)));
        miniGameMemoryLevel = miniGameMemoryBestLevel;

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

    public void setOnBrickBreakerRequestedListener(OnBrickBreakerRequestedListener listener) {
        brickBreakerRequestedListener = listener;
    }

    public void setOnClassicArcadeRequestedListener(OnClassicArcadeRequestedListener listener) {
        classicArcadeRequestedListener = listener;
    }

    public void setOnToolRequestedListener(OnToolRequestedListener listener) {
        toolRequestedListener = listener;
    }

    public void setOnAiRequestedListener(OnAiRequestedListener listener) {
        aiRequestedListener = listener;
    }

    public void setToolStatus(String status) {
        toolsStatusText = status == null || status.trim().isEmpty()
                ? "Ferramentas executadas localmente no Android." : status;
        invalidate();
    }

    public void setSelectedModule(int moduleId) {
        int normalized = DvdModuleRegistry.normalize(moduleId);
        if (selectedModule == normalized) {
            return;
        }
        selectedModule = normalized;
        misterModule.reset(getResources().getDisplayMetrics().density, velocityX, velocityY);
        linuxDvdModule.reset();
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

    private boolean isMediaEmojiSkin(int requestedSkin) {
        return requestedSkin == SKIN_CD_EMOJI
                || requestedSkin == SKIN_DVD_EMOJI
                || requestedSkin == SKIN_FLOPPY_EMOJI;
    }

    private boolean isHardDriveSkin(int requestedSkin) {
        return requestedSkin == SKIN_HARD_DRIVE;
    }

    private boolean isLetterSkin(int requestedSkin) {
        return requestedSkin >= SKIN_LETTER_BASE
                && requestedSkin < SKIN_NUMBER_BASE;
    }

    private boolean isNumberSkin(int requestedSkin) {
        return requestedSkin >= SKIN_NUMBER_BASE
                && requestedSkin < SKIN_NUMBER_BASE + SKIN_NUMBER_COUNT;
    }

    private boolean isNamedTextSkin(int requestedSkin) {
        return requestedSkin == SKIN_DVD_TEXT || requestedSkin == SKIN_CD_TEXT;
    }

    private boolean isSymbolSkin(int requestedSkin) {
        return requestedSkin >= SKIN_SYMBOL_BASE
                && requestedSkin < SKIN_SYMBOL_BASE + SKIN_SYMBOL_COUNT;
    }

    private boolean isTextSkin(int requestedSkin) {
        return isLetterSkin(requestedSkin) || isNumberSkin(requestedSkin)
                || isNamedTextSkin(requestedSkin) || isSymbolSkin(requestedSkin);
    }

    private String textSkinValue(int requestedSkin) {
        if (requestedSkin == SKIN_DVD_TEXT) {
            return "DVD";
        }
        if (requestedSkin == SKIN_CD_TEXT) {
            return "CD";
        }
        if (isSymbolSkin(requestedSkin)) {
            return VARIABLE_SYMBOLS[requestedSkin - SKIN_SYMBOL_BASE];
        }
        if (isLetterSkin(requestedSkin)) {
            return String.valueOf((char) ('A' + requestedSkin - SKIN_LETTER_BASE));
        }
        if (isNumberSkin(requestedSkin)) {
            return String.valueOf(requestedSkin - SKIN_NUMBER_BASE + 1);
        }
        return "";
    }

    private int colorForTextSkin(int requestedSkin) {
        if (requestedSkin == SKIN_DVD_TEXT) {
            return Color.rgb(76, 164, 255);
        }
        if (requestedSkin == SKIN_CD_TEXT) {
            return Color.rgb(239, 194, 77);
        }
        int index;
        float hueOffset;
        if (isLetterSkin(requestedSkin)) {
            index = requestedSkin - SKIN_LETTER_BASE;
            hueOffset = 205f;
        } else if (isNumberSkin(requestedSkin)) {
            index = requestedSkin - SKIN_NUMBER_BASE;
            hueOffset = 24f;
        } else {
            index = requestedSkin - SKIN_SYMBOL_BASE;
            hueOffset = 285f;
        }
        float hue = (index * 137.50776f + hueOffset) % 360f;
        return Color.HSVToColor(new float[] {hue, 0.86f, 1f});
    }

    private String mediaEmojiForSkin(int requestedSkin) {
        switch (requestedSkin) {
            case SKIN_CD_EMOJI:
                return "💿";
            case SKIN_DVD_EMOJI:
                return "📀";
            case SKIN_FLOPPY_EMOJI:
                return "💾";
            default:
                return "";
        }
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
        if (selectedModule == MODULE_MISTER_DVD) {
            return MISTER_LOGO_ASPECT_RATIO;
        }
        if (isNamedTextSkin(skin)) {
            return TEXT_WORD_ASPECT_RATIO;
        }
        if (isDiscSkin(skin) || isMediaEmojiSkin(skin)
                || isHardDriveSkin(skin) || isTextSkin(skin)) {
            return DISC_ASPECT_RATIO;
        }
        return skin == SKIN_DVD_VIDEO_ALT ? ALT_ASPECT_RATIO : LOGO_ASPECT_RATIO;
    }

    private void loadSkinDrawable() {
        if (isDiscSkin(skin) || isMediaEmojiSkin(skin)
                || isHardDriveSkin(skin) || isTextSkin(skin)) {
            // Physical media, the hard-drive platter and character skins use Canvas.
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
        if (skin == safeSkin && (logo != null || isDiscSkin(safeSkin)
                || isMediaEmojiSkin(safeSkin) || isHardDriveSkin(safeSkin)
                || isTextSkin(safeSkin))) {
            return;
        }

        skin = safeSkin;
        if (isTextSkin(safeSkin)) {
            logoColor = colorForTextSkin(safeSkin);
            float[] initialHsv = new float[3];
            Color.colorToHSV(logoColor, initialHsv);
            lastLogoHue = initialHsv[0];
        }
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
        float aiLeft = buttonLeft - dp(6f) - buttonDiameter;
        aiButtonBounds.set(
                aiLeft,
                buttonTop,
                aiLeft + buttonDiameter,
                buttonTop + buttonDiameter
        );
        miniGameButtonBounds.set(
                buttonMargin,
                buttonTop,
                buttonMargin + buttonDiameter,
                buttonTop + buttonDiameter
        );

        // Keep every settings screen inside a compact, centered card. The logo
        // remains visible around it instead of being hidden by a near-fullscreen sheet.
        float panelWidth = Math.min(dp(520f), Math.max(dp(210f), width * 0.76f));
        float panelHeight = Math.min(dp(500f),
                Math.max(dp(118f), animationAreaHeight * 0.80f));
        panelWidth = Math.min(panelWidth, Math.max(dp(1f), width - dp(24f)));
        panelHeight = Math.min(panelHeight, Math.max(dp(1f), height - dp(16f)));
        float panelLeft = (width - panelWidth) * 0.5f;
        float panelTop = (animationAreaHeight - panelHeight) * 0.5f;
        panelBounds.set(panelLeft, panelTop, panelLeft + panelWidth, panelTop + panelHeight);

        float contentTop = panelTop + dp(44f);
        float contentBottom = panelBounds.bottom - dp(26f);

        updateMiniGameGeometry(width, height);

        // Nine appearance options fit in a compact three-column grid.
        layoutSettingsDashboard(settingsOptionBounds, contentTop, contentBottom);
        layoutTwoColumnGrid(interactiveOptionBounds, contentTop, contentBottom, 3);
        layoutSettingsRows(moduleOptionBounds, contentTop, dp(5f), contentBottom);
        layoutSettingsRows(toolOptionBounds, contentTop, dp(5f), contentBottom);

        float closeWidth = dp(82f);
        float closeHeight = dp(24f);
        closeBounds.set(
                panelBounds.right - closeWidth - dp(10f),
                panelBounds.bottom - closeHeight - dp(3f),
                panelBounds.right - dp(10f),
                panelBounds.bottom - dp(3f)
        );

        layoutVariablesPanelGeometry();
    }

    private void layoutVariablesPanelGeometry() {
        float left = panelBounds.left + dp(10f);
        float right = panelBounds.right - dp(10f);
        float tabTop = panelBounds.top + dp(48f);
        float tabHeight = dp(23f);
        float tabGap = dp(4f);
        float tabWidth = (right - left - tabGap * 3f) / 4f;

        for (int i = 0; i < variablesCategoryBounds.length; i++) {
            float x1 = left + i * (tabWidth + tabGap);
            variablesCategoryBounds[i].set(x1, tabTop, x1 + tabWidth,
                    tabTop + tabHeight);
        }

        variablesGridBounds.set(left, tabTop + tabHeight + dp(8f),
                right, Math.max(tabTop + tabHeight + dp(12f), closeBounds.top - dp(8f)));

        // The nine original skins and the two plain-text skins share one grid.
        float originalGapX = dp(6f);
        float originalGapY = dp(5f);
        int originalRows = (ORIGINAL_SELECTABLE_SKIN_COUNT + 2) / 3;
        float originalWidth = (variablesGridBounds.width() - originalGapX * 2f) / 3f;
        float originalHeight = Math.min(dp(49f),
                Math.max(dp(23f), (variablesGridBounds.height()
                - originalGapY * (originalRows - 1)) / originalRows));
        float originalTop = variablesGridBounds.top
                + Math.max(0f, (variablesGridBounds.height()
                - (originalHeight * originalRows + originalGapY * (originalRows - 1))) * 0.5f);
        for (int i = 0; i < optionBounds.length; i++) {
            int row = i / 3;
            int column = i % 3;
            float x1 = variablesGridBounds.left + column * (originalWidth + originalGapX);
            float y1 = originalTop + row * (originalHeight + originalGapY);
            optionBounds[i].set(x1, y1, x1 + originalWidth, y1 + originalHeight);
        }

        // Clamp the scroll offset against the active list only.
        if (variablesCategory == VARIABLES_CATEGORY_ALPHABET) {
            variablesScrollOffset = clamp(variablesScrollOffset, 0f,
                    variableGridMaxScroll(SKIN_LETTER_COUNT));
            layoutVariableSymbolCells(variableLetterBounds, SKIN_LETTER_COUNT,
                    variablesScrollOffset);
        } else if (variablesCategory == VARIABLES_CATEGORY_NUMBERS) {
            variablesScrollOffset = clamp(variablesScrollOffset, 0f,
                    variableGridMaxScroll(SKIN_NUMBER_COUNT));
            layoutVariableSymbolCells(variableNumberBounds, SKIN_NUMBER_COUNT,
                    variablesScrollOffset);
        } else if (variablesCategory == VARIABLES_CATEGORY_SYMBOLS) {
            variablesScrollOffset = clamp(variablesScrollOffset, 0f,
                    variableGridMaxScroll(SKIN_SYMBOL_COUNT));
            layoutVariableSymbolCells(variableSymbolBounds, SKIN_SYMBOL_COUNT,
                    variablesScrollOffset);
        } else {
            variablesScrollOffset = 0f;
        }
    }

    private int miniGameMemoryCardCount() {
        return miniGameMemoryTotalPairs * 2;
    }

    private int miniGameMemoryGridColumns() {
        return miniGameMemoryTotalPairs <= 3 ? 3 : 4;
    }

    private void layoutVariableSymbolCells(RectF[] cells, int count, float scrollOffset) {
        float gap = dp(5f);
        int columns = variableGridColumns();
        float cellWidth = (variablesGridBounds.width() - gap * (columns - 1)) / columns;
        float cellHeight = variableGridCellHeight();

        for (int i = 0; i < count; i++) {
            int row = i / columns;
            int column = i % columns;
            float x1 = variablesGridBounds.left + column * (cellWidth + gap);
            float y1 = variablesGridBounds.top + row * (cellHeight + gap)
                    - scrollOffset;
            cells[i].set(x1, y1, x1 + cellWidth, y1 + cellHeight);
        }
    }

    private int variableGridColumns() {
        float gap = dp(5f);
        return Math.max(4, Math.min(8,
                (int) ((variablesGridBounds.width() + gap) / (dp(43f) + gap))));
    }

    private float variableGridCellHeight() {
        return Math.min(dp(42f),
                Math.max(dp(26f), (variablesGridBounds.height() - dp(15f)) / 4f));
    }

    private float variableGridMaxScroll(int count) {
        int columns = variableGridColumns();
        int rows = (count + columns - 1) / columns;
        float cellHeight = variableGridCellHeight();
        float contentHeight = rows * cellHeight + Math.max(0, rows - 1) * dp(5f);
        return Math.max(0f, contentHeight - variablesGridBounds.height());
    }

    private static RectF[] createRectArray(int count) {
        RectF[] bounds = new RectF[count];
        for (int i = 0; i < count; i++) {
            bounds[i] = new RectF();
        }
        return bounds;
    }

    private void updateMiniGameGeometry(float width, float height) {
        // Mini games stay in a smaller floating card, leaving the DVD animation visible.
        float panelWidth = Math.min(dp(480f), Math.max(dp(190f), width * 0.68f));
        float panelHeight = Math.min(dp(320f), Math.max(dp(94f), height * 0.72f));
        panelWidth = Math.min(panelWidth, Math.max(dp(1f), width - dp(20f)));
        panelHeight = Math.min(panelHeight, Math.max(dp(1f), height - dp(16f)));
        float panelLeft = (width - panelWidth) * 0.5f;
        float panelTop = (height - panelHeight) * 0.5f;
        miniGamePanelBounds.set(panelLeft, panelTop,
                panelLeft + panelWidth, panelTop + panelHeight);

        float left = miniGamePanelBounds.left + dp(12f);
        float right = miniGamePanelBounds.right - dp(12f);
        float centerY = miniGamePanelBounds.centerY();

        // Five games use a compact two-column catalog with a third, single card row.
        float cardGap = dp(6f);
        float cardWidth = (right - left - cardGap) * 0.5f;
        float firstCardTop = miniGamePanelBounds.top + dp(44f);
        float availableCardsHeight = miniGamePanelBounds.bottom - dp(24f) - firstCardTop;
        float cardHeight = Math.min(dp(36f),
                Math.max(dp(14f), (availableCardsHeight - cardGap * 2f) / 3f));
        for (int i = 0; i < miniGameMenuCards.length; i++) {
            int row = i / 2;
            int column = i % 2;
            float cardLeft = left + column * (cardWidth + cardGap);
            float cardTop = firstCardTop + row * (cardHeight + cardGap);
            miniGameMenuCards[i].set(cardLeft, cardTop,
                    cardLeft + cardWidth, cardTop + cardHeight);
        }
        miniGameMenuCloseBounds.set(
                miniGamePanelBounds.centerX() - dp(38f),
                miniGamePanelBounds.bottom - dp(20f),
                miniGamePanelBounds.centerX() + dp(38f),
                miniGamePanelBounds.bottom - dp(5f)
        );

        // Tic-tac-toe remains balanced: compact board at left and controls at right.
        float boardAvailable = Math.min(
                miniGamePanelBounds.height() - dp(16f),
                miniGamePanelBounds.width() * 0.42f
        );
        float boardSize = Math.max(dp(40f), Math.min(dp(190f), boardAvailable));
        float boardLeft = left;
        float boardTop = centerY - boardSize * 0.5f;
        miniGameGridBounds.set(boardLeft, boardTop,
                boardLeft + boardSize, boardTop + boardSize);

        float cellGap = dp(3f);
        float cellSize = (boardSize - cellGap * 2f) / 3f;
        for (int i = 0; i < miniGameCellBounds.length; i++) {
            int row = i / 3;
            int column = i % 3;
            float x1 = boardLeft + column * (cellSize + cellGap);
            float y1 = boardTop + row * (cellSize + cellGap);
            miniGameCellBounds[i].set(x1, y1, x1 + cellSize, y1 + cellSize);
        }

        float controlsLeft = miniGameGridBounds.right + dp(10f);
        float controlsRight = right;
        float controlsWidth = Math.max(dp(44f), controlsRight - controlsLeft);
        float modeTop = miniGamePanelBounds.top + dp(39f);
        float modeHeight = Math.min(dp(22f), Math.max(dp(15f),
                miniGamePanelBounds.height() * 0.18f));
        float modeGap = dp(5f);
        float modeWidth = (controlsWidth - modeGap) * 0.5f;
        miniGameTwoPlayerBounds.set(controlsLeft, modeTop,
                controlsLeft + modeWidth, modeTop + modeHeight);
        miniGameCpuBounds.set(controlsLeft + modeWidth + modeGap, modeTop,
                controlsRight, modeTop + modeHeight);

        float actionHeight = Math.min(dp(24f), Math.max(dp(17f),
                miniGamePanelBounds.height() * 0.23f));
        float actionBottom = miniGamePanelBounds.bottom - dp(6f);
        float actionTop = actionBottom - actionHeight;
        float actionGap = dp(5f);
        float actionWidth = Math.max(dp(1f), (controlsWidth - actionGap) * 0.58f);
        miniGameNewRoundBounds.set(controlsLeft, actionTop,
                controlsLeft + actionWidth, actionBottom);
        miniGameBackBounds.set(controlsLeft + actionWidth + actionGap, actionTop,
                controlsRight, actionBottom);

        // Memory has a proportional 3x2 grid and separate action targets.
        float memoryWidth = Math.min(miniGamePanelBounds.width() * 0.48f,
                miniGamePanelBounds.height() * 1.28f);
        float memoryHeight = Math.min(miniGamePanelBounds.height() - dp(16f),
                memoryWidth * 0.82f);
        memoryWidth = Math.min(memoryWidth, memoryHeight * 1.22f);
        float memoryLeft = left;
        float memoryTop = centerY - memoryHeight * 0.5f;
        float memoryGap = dp(4f);
        int memoryColumns = miniGameMemoryGridColumns();
        int memoryRows = (miniGameMemoryCardCount() + memoryColumns - 1) / memoryColumns;
        float memoryCellWidth = (memoryWidth - memoryGap * (memoryColumns - 1))
                / memoryColumns;
        float memoryCellHeight = (memoryHeight - memoryGap * (memoryRows - 1))
                / memoryRows;
        for (int i = 0; i < miniGameMemoryCells.length; i++) {
            int row = i / memoryColumns;
            int column = i % memoryColumns;
            float x1 = memoryLeft + column * (memoryCellWidth + memoryGap);
            float y1 = memoryTop + row * (memoryCellHeight + memoryGap);
            miniGameMemoryCells[i].set(
                    x1, y1, x1 + memoryCellWidth, y1 + memoryCellHeight);
        }

        float memoryControlsLeft = miniGameMemoryCells[memoryColumns - 1].right + dp(10f);
        float memoryControlsRight = right;
        float memoryActionBottom = miniGamePanelBounds.bottom - dp(6f);
        float memoryActionHeight = Math.min(dp(24f), Math.max(dp(17f),
                miniGamePanelBounds.height() * 0.23f));
        float memoryActionTop = memoryActionBottom - memoryActionHeight;
        float memoryActionGap = dp(5f);
        float memoryControlsWidth = Math.max(dp(1f),
                memoryControlsRight - memoryControlsLeft);
        float memoryNewWidth = Math.max(dp(1f),
                (memoryControlsWidth - memoryActionGap) * 0.58f);
        miniGameMemoryNewRoundBounds.set(memoryControlsLeft, memoryActionTop,
                memoryControlsLeft + memoryNewWidth, memoryActionBottom);
        miniGameMemoryBackBounds.set(
                memoryControlsLeft + memoryNewWidth + memoryActionGap,
                memoryActionTop, memoryControlsRight, memoryActionBottom);
    }

    private void layoutSettingsRows(RectF[] rows, float rowTop, float rowGap,
                                     float footerTop) {
        float available = Math.max(dp(24f),
                footerTop - rowTop - rowGap * (rows.length - 1));
        float rowHeight = Math.min(dp(49f), available / rows.length);
        float left = panelBounds.left + dp(16f);
        float right = panelBounds.right - dp(16f);
        for (int i = 0; i < rows.length; i++) {
            float top = rowTop + i * (rowHeight + rowGap);
            rows[i].set(left, top, right, top + rowHeight);
        }
    }

    private void layoutSettingsDashboard(RectF[] rows, float top, float bottom) {
        float horizontalGap = dp(6f);
        float verticalGap = dp(5f);
        float left = panelBounds.left + dp(10f);
        float right = panelBounds.right - dp(10f);
        float columnWidth = (right - left - horizontalGap) * 0.5f;
        float rowHeight = Math.max(dp(18f), (bottom - top - verticalGap * 2f) / 3f);

        for (int i = 0; i < rows.length; i++) {
            int row = i / 2;
            int column = i % 2;
            float rowTop = top + row * (rowHeight + verticalGap);
            if (i == rows.length - 1 && rows.length % 2 == 1) {
                rows[i].set(left, rowTop, right, rowTop + rowHeight);
            } else {
                float cardLeft = left + column * (columnWidth + horizontalGap);
                rows[i].set(cardLeft, rowTop, cardLeft + columnWidth, rowTop + rowHeight);
            }
        }
    }

    private void layoutTwoColumnGrid(RectF[] rows, float top, float bottom, int rowCount) {
        float horizontalGap = dp(6f);
        float verticalGap = dp(5f);
        float left = panelBounds.left + dp(10f);
        float right = panelBounds.right - dp(10f);
        float columnWidth = (right - left - horizontalGap) * 0.5f;
        float rowHeight = Math.max(dp(18f),
                (bottom - top - verticalGap * (rowCount - 1)) / rowCount);

        for (int i = 0; i < rows.length; i++) {
            int row = i / 2;
            int column = i % 2;
            float rowTop = top + row * (rowHeight + verticalGap);
            if (rows.length % 2 == 1 && i == rows.length - 1) {
                rows[i].set(left, rowTop, right, rowTop + rowHeight);
            } else {
                float cardLeft = left + column * (columnWidth + horizontalGap);
                rows[i].set(cardLeft, rowTop, cardLeft + columnWidth, rowTop + rowHeight);
            }
        }
    }

    private void layoutThreeColumnGrid(RectF[] rows, float top, float bottom) {
        float horizontalGap = dp(6f);
        float verticalGap = dp(5f);
        float left = panelBounds.left + dp(10f);
        float right = panelBounds.right - dp(10f);
        float columnWidth = (right - left - horizontalGap * 2f) / 3f;
        float rowHeight = Math.max(dp(18f), (bottom - top - verticalGap * 2f) / 3f);
        for (int i = 0; i < rows.length; i++) {
            int row = i / 3;
            int column = i % 3;
            float cardLeft = left + column * (columnWidth + horizontalGap);
            float cardTop = top + row * (rowHeight + verticalGap);
            rows[i].set(cardLeft, cardTop, cardLeft + columnWidth, cardTop + rowHeight);
        }
    }

    private String ellipsizeText(String value, Paint paint, float maxWidth) {
        if (paint.measureText(value) <= maxWidth) {
            return value;
        }
        String suffix = "…";
        int end = value.length();
        while (end > 0 && paint.measureText(value.substring(0, end) + suffix) > maxWidth) {
            end--;
        }
        return end > 0 ? value.substring(0, end) + suffix : suffix;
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

        // The tower minigame owns the entire surface while it is active.
        // Do not draw or advance the main DVD screensaver underneath it.
        if (miniGamePanelOpen && miniGameScreen == MINI_GAME_SCREEN_STACKING) {
            previousFrameNanos = 0L;
            frameAccumulator = 0.0;
            stackingGame.draw(canvas, getWidth(), getHeight(),
                    getResources().getDisplayMetrics().density);
            if (!stackingGame.isGameOver()) {
                postInvalidateOnAnimation();
            }
            return;
        }
        if (miniGamePanelOpen && miniGameScreen == MINI_GAME_SCREEN_CHECKERS) {
            previousFrameNanos = 0L;
            frameAccumulator = 0.0;
            checkersGame.draw(canvas, getWidth(), getHeight(),
                    getResources().getDisplayMetrics().density);
            return;
        }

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

        drawMiniGameButton(canvas);
        drawAiButton(canvas);
        drawSettingsButton(canvas);
        if (miniGamePanelOpen) {
            drawMiniGamePanel(canvas);
        } else if (settingsPanelOpen) {
            drawSettingsPanel(canvas);
        } else if (modulesPanelOpen) {
            drawModulesPanel(canvas);
        } else if (toolsPanelOpen) {
            drawToolsPanel(canvas);
        } else if (diagnosticsPanelOpen) {
            drawDiagnosticsPanel(canvas);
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
            scheduleAnimationFrame();
        }
    }

    // Keep the screensaver smooth without wasting cycles on high-refresh
    // panels; on thermal pressure, reduce redraws while preserving fixed-step
    // collision physics.
    private void scheduleAnimationFrame() {
        int delay = 16;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            PowerManager power = (PowerManager) getContext()
                    .getSystemService(Context.POWER_SERVICE);
            if (power != null) {
                int thermal = power.getCurrentThermalStatus();
                if (thermal >= PowerManager.THERMAL_STATUS_SEVERE) delay = 33;
                else if (thermal >= PowerManager.THERMAL_STATUS_MODERATE) delay = 24;
            }
        }
        postInvalidateDelayed(delay);
    }

    private void drawDvdLogo(Canvas canvas) {
        if (selectedModule == MODULE_MISTER_DVD) {
            int misterColor = autoColorsEnabled
                    ? misterModule.currentColor(System.nanoTime() / 1_000_000L)
                    : logoColor;
            misterModule.drawLogo(canvas, renderX, renderY, logoWidth, logoHeight,
                    misterColor);
            return;
        }
        if (isTextSkin(skin)) {
            drawTextSkin(canvas);
            return;
        }
        if (isMediaEmojiSkin(skin)) {
            drawMediaEmoji(canvas);
            return;
        }
        if (isHardDriveSkin(skin)) {
            drawHardDrivePlatter(canvas);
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

    private void drawTextSkin(Canvas canvas) {
        String value = textSkinValue(skin);
        if (value.isEmpty()) {
            return;
        }

        logoTextPaint.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        logoTextPaint.setTextAlign(Paint.Align.CENTER);
        if (isNamedTextSkin(skin)) {
            // DVD and CD are rendered as the actual words only—no disc artwork,
            // added icon, shadow or separate logo treatment.
            logoTextPaint.setTextSize(Math.min(logoHeight * 0.78f, logoWidth * 0.40f));
            logoTextPaint.setStyle(Paint.Style.FILL);
            logoTextPaint.setColor(logoColor);
            Paint.FontMetrics wordMetrics = logoTextPaint.getFontMetrics();
            float wordBaseline = renderY + logoHeight * 0.5f
                    - (wordMetrics.ascent + wordMetrics.descent) * 0.5f;
            canvas.drawText(value, renderX + logoWidth * 0.5f, wordBaseline, logoTextPaint);
            return;
        }
        if (isSymbolSkin(skin)) {
            logoTextPaint.setTextSize(100f);
            float measuredWidth = Math.max(1f, logoTextPaint.measureText(value));
            float widthLimitedSize = logoWidth * 0.78f * 100f / measuredWidth;
            logoTextPaint.setTextSize(Math.min(logoHeight * 0.82f, widthLimitedSize));
        } else {
            int characterCount = value.codePointCount(0, value.length());
            float sizeFactor = characterCount >= 3 ? 0.53f
                    : (characterCount == 2 ? 0.70f : 0.88f);
            logoTextPaint.setTextSize(Math.min(logoWidth * sizeFactor,
                    logoHeight * sizeFactor));
        }
        logoTextPaint.setStyle(Paint.Style.FILL);
        logoTextPaint.setColor(logoColor);

        Paint.FontMetrics metrics = logoTextPaint.getFontMetrics();
        float centerX = renderX + logoWidth * 0.5f;
        float centerY = renderY + logoHeight * 0.5f;
        float baseline = centerY - (metrics.ascent + metrics.descent) * 0.5f;

        // A subtle dark outline keeps every glyph readable on bright backgrounds.
        logoTextPaint.setStyle(Paint.Style.STROKE);
        logoTextPaint.setStrokeWidth(Math.max(dp(1f), logoWidth * 0.012f));
        logoTextPaint.setColor(Color.argb(190, 5, 10, 18));
        canvas.drawText(value, centerX, baseline, logoTextPaint);

        logoTextPaint.setStyle(Paint.Style.FILL);
        logoTextPaint.setColor(logoColor);
        logoTextPaint.setShadowLayer(dp(7f), 0f, 0f, logoColor);
        canvas.drawText(value, centerX, baseline, logoTextPaint);
        logoTextPaint.clearShadowLayer();
        logoTextPaint.setColor(logoColor);
    }

    private void ensureMediaEmojiBitmap() {
        if (mediaEmojiBitmap != null && mediaEmojiBitmapSkin == skin) {
            return;
        }
        if (mediaEmojiBitmap != null) {
            mediaEmojiBitmap.recycle();
            mediaEmojiBitmap = null;
        }

        final int size = 512;
        mediaEmojiBitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas emojiCanvas = new Canvas(mediaEmojiBitmap);
        Paint emojiPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        emojiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        emojiPaint.setTextAlign(Paint.Align.CENTER);
        emojiPaint.setTextSize(430f);
        emojiPaint.setColor(Color.WHITE);
        Paint.FontMetrics metrics = emojiPaint.getFontMetrics();
        float baseline = size * 0.5f - (metrics.ascent + metrics.descent) * 0.5f;
        emojiCanvas.drawText(mediaEmojiForSkin(skin), size * 0.5f, baseline, emojiPaint);
        mediaEmojiBitmapSkin = skin;
        mediaEmojiFilterHue = Float.NaN;
    }

    private void drawMediaEmoji(Canvas canvas) {
        ensureMediaEmojiBitmap();

        if (logoColor != Color.WHITE) {
            float[] hsv = new float[3];
            Color.colorToHSV(logoColor, hsv);
            if (Float.isNaN(mediaEmojiFilterHue)
                    || Math.abs(hueDistance(hsv[0], mediaEmojiFilterHue)) > 0.5f) {
                mediaEmojiPaint.setColorFilter(
                        new ColorMatrixColorFilter(createHueRotationMatrix(hsv[0])));
                mediaEmojiFilterHue = hsv[0];
            }
        } else if (!Float.isNaN(mediaEmojiFilterHue)) {
            mediaEmojiPaint.setColorFilter(null);
            mediaEmojiFilterHue = Float.NaN;
        }

        RectF bounds = new RectF(renderX, renderY, renderX + logoWidth, renderY + logoHeight);
        canvas.drawBitmap(mediaEmojiBitmap, null, bounds, mediaEmojiPaint);
    }

    private static ColorMatrix createHueRotationMatrix(float degrees) {
        double radians = Math.toRadians(degrees);
        float cos = (float) Math.cos(radians);
        float sin = (float) Math.sin(radians);
        return new ColorMatrix(new float[] {
                0.213f + cos * 0.787f - sin * 0.213f,
                0.715f - cos * 0.715f - sin * 0.715f,
                0.072f - cos * 0.072f + sin * 0.928f, 0f, 0f,
                0.213f - cos * 0.213f + sin * 0.143f,
                0.715f + cos * 0.285f + sin * 0.140f,
                0.072f - cos * 0.072f - sin * 0.283f, 0f, 0f,
                0.213f - cos * 0.213f - sin * 0.787f,
                0.715f - cos * 0.715f + sin * 0.715f,
                0.072f + cos * 0.928f + sin * 0.072f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
        });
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

    private void ensureHardDriveShaders(float radius) {
        if (hardDriveSurfaceShader != null
                && Math.abs(hardDriveShaderSize - logoWidth) < 0.5f) {
            return;
        }

        int[] brushedSteel = {
                Color.rgb(239, 244, 249),
                Color.rgb(105, 119, 133),
                Color.rgb(222, 229, 236),
                Color.rgb(88, 101, 115),
                Color.rgb(194, 204, 214),
                Color.rgb(72, 84, 97),
                Color.rgb(224, 231, 238)
        };
        float[] steelStops = {0f, 0.18f, 0.37f, 0.56f, 0.73f, 0.88f, 1f};
        hardDriveSurfaceShader = new RadialGradient(
                radius * 0.34f, radius * 0.27f, radius * 1.28f,
                brushedSteel, steelStops, Shader.TileMode.CLAMP);

        float beamHalfWidth = radius * 0.28f;
        hardDriveReflectionShader = new LinearGradient(
                radius - beamHalfWidth, radius,
                radius + beamHalfWidth, radius,
                new int[] {
                        0x00FFFFFF, 0x24FFFFFF, 0xA8FFFFFF,
                        0x24FFFFFF, 0x00FFFFFF
                },
                new float[] {0f, 0.30f, 0.50f, 0.70f, 1f},
                Shader.TileMode.CLAMP);

        hardDriveClipPath.reset();
        hardDriveClipPath.addCircle(radius, radius, radius * 0.955f, Path.Direction.CW);
        hardDriveShaderSize = logoWidth;
    }

    private void drawHardDrivePlatter(Canvas canvas) {
        float radius = logoWidth * 0.5f;
        float center = radius;
        ensureHardDriveShaders(radius);

        int saveCount = canvas.save();
        canvas.translate(renderX, renderY);

        // Dark machined edge under the polished magnetic platter.
        discPaint.setStyle(Paint.Style.FILL);
        discPaint.setShader(null);
        discPaint.setColor(Color.rgb(25, 31, 39));
        canvas.drawCircle(center, center, radius * 0.985f, discPaint);

        // The platter itself is brushed steel, not a colorful optical disc.
        discPaint.setShader(hardDriveSurfaceShader);
        canvas.drawCircle(center, center, radius * 0.955f, discPaint);
        discPaint.setShader(null);

        // Fine concentric machining tracks and the polished outer lip.
        discRingPaint.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 15; i++) {
            float trackRadius = radius * (0.36f + i * 0.039f);
            discRingPaint.setStrokeWidth(Math.max(dp(0.35f), radius * 0.0022f));
            int alpha = (i % 3 == 0) ? 92 : 42;
            discRingPaint.setColor(Color.argb(alpha, 43, 53, 64));
            canvas.drawCircle(center, center, trackRadius, discRingPaint);
        }
        discRingPaint.setStrokeWidth(Math.max(dp(1f), radius * 0.012f));
        discRingPaint.setColor(Color.rgb(213, 222, 231));
        canvas.drawCircle(center, center, radius * 0.946f, discRingPaint);
        discRingPaint.setStrokeWidth(Math.max(dp(0.6f), radius * 0.004f));
        discRingPaint.setColor(Color.argb(180, 62, 73, 85));
        canvas.drawCircle(center, center, radius * 0.925f, discRingPaint);

        // One soft reflector sweeps slowly over the platter. No flashing,
        // spin animation or second light is added.
        float reflectionAngle = (System.nanoTime() / 1_000_000_000f) * 0.42f - 0.7f;
        int reflectionSave = canvas.save();
        canvas.clipPath(hardDriveClipPath);
        canvas.rotate((float) Math.toDegrees(reflectionAngle), center, center);
        discAccentPaint.setStyle(Paint.Style.FILL);
        discAccentPaint.setShader(hardDriveReflectionShader);
        canvas.drawRect(center - radius * 0.28f, center - radius,
                center + radius * 0.28f, center + radius, discAccentPaint);
        discAccentPaint.setShader(null);
        canvas.restoreToCount(reflectionSave);

        // Small printed platter marking; the requested text stays on the metal.
        discLabelPaint.setStyle(Paint.Style.FILL);
        discLabelPaint.setTextAlign(Paint.Align.CENTER);
        discLabelPaint.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        discLabelPaint.setTextSize(radius * 0.118f);
        discLabelPaint.setColor(Color.rgb(43, 52, 62));
        canvas.drawText("[Rígido]", center, center - radius * 0.285f, discLabelPaint);

        // Spindle hub, retaining the visible central shaft opening.
        discPaint.setShader(null);
        discPaint.setColor(Color.rgb(65, 76, 88));
        canvas.drawCircle(center, center, radius * 0.205f, discPaint);
        discRingPaint.setStrokeWidth(Math.max(dp(1.1f), radius * 0.013f));
        discRingPaint.setColor(Color.rgb(225, 231, 237));
        canvas.drawCircle(center, center, radius * 0.188f, discRingPaint);
        discPaint.setShader(new RadialGradient(
                center - radius * 0.035f, center - radius * 0.04f, radius * 0.17f,
                new int[] {
                        Color.rgb(226, 233, 240),
                        Color.rgb(105, 119, 133),
                        Color.rgb(47, 57, 68)
                },
                null, Shader.TileMode.CLAMP));
        canvas.drawCircle(center, center, radius * 0.165f, discPaint);
        discPaint.setShader(null);
        discRingPaint.setStrokeWidth(Math.max(dp(0.8f), radius * 0.006f));
        discRingPaint.setColor(Color.rgb(34, 42, 51));
        canvas.drawCircle(center, center, radius * 0.072f, discRingPaint);
        discPaint.setColor(Color.rgb(17, 22, 29));
        canvas.drawCircle(center, center, radius * 0.055f, discPaint);
        discPaint.setColor(Color.rgb(4, 7, 11));
        canvas.drawCircle(center, center, radius * 0.029f, discPaint);

        canvas.restoreToCount(saveCount);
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

    private void drawMiniGameButton(Canvas canvas) {
        float centerX = miniGameButtonBounds.centerX();
        float centerY = miniGameButtonBounds.centerY();
        float radius = miniGameButtonBounds.width() * 0.5f;

        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(Color.argb(42, 22, 139, 255));
        canvas.drawCircle(centerX, centerY, radius, uiPaint);
        uiPaint.setStyle(Paint.Style.STROKE);
        uiPaint.setStrokeWidth(dp(1.2f));
        uiPaint.setColor(DVD_BLUE);
        canvas.drawCircle(centerX, centerY, radius, uiPaint);
        uiPaint.setStrokeWidth(dp(0.8f));
        uiPaint.setColor(Color.argb(85, 185, 225, 255));
        canvas.drawCircle(centerX, centerY, radius - dp(2f), uiPaint);

        // Native Canvas controller icon, independent of emoji font support.
        RectF body = new RectF(centerX - dp(12f), centerY - dp(6f),
                centerX + dp(12f), centerY + dp(7f));
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(Color.argb(190, 16, 25, 37));
        canvas.drawRoundRect(body, dp(5f), dp(5f), uiPaint);
        uiPaint.setStyle(Paint.Style.STROKE);
        uiPaint.setStrokeWidth(dp(1.1f));
        uiPaint.setColor(Color.WHITE);
        canvas.drawRoundRect(body, dp(5f), dp(5f), uiPaint);
        uiPaint.setStrokeWidth(dp(2f));
        uiPaint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawLine(centerX - dp(7f), centerY, centerX - dp(3f), centerY, uiPaint);
        canvas.drawLine(centerX - dp(5f), centerY - dp(2f),
                centerX - dp(5f), centerY + dp(2f), uiPaint);
        uiPaint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(centerX + dp(4f), centerY - dp(1.5f), dp(1.4f), uiPaint);
        canvas.drawCircle(centerX + dp(7f), centerY + dp(1.5f), dp(1.4f), uiPaint);
        uiPaint.setStrokeCap(Paint.Cap.BUTT);
    }

    private void drawAiButton(Canvas canvas) {
        float centerX = aiButtonBounds.centerX();
        float centerY = aiButtonBounds.centerY();
        float radius = aiButtonBounds.width() * 0.5f;
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(Color.argb(45, 22, 139, 255));
        canvas.drawCircle(centerX, centerY, radius, uiPaint);
        uiPaint.setStyle(Paint.Style.STROKE);
        uiPaint.setStrokeWidth(dp(1.2f));
        uiPaint.setColor(DVD_BLUE);
        canvas.drawCircle(centerX, centerY, radius, uiPaint);
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        uiPaint.setTextAlign(Paint.Align.CENTER);
        uiPaint.setTextSize(dp(13f));
        uiPaint.setColor(Color.WHITE);
        Paint.FontMetrics metrics = uiPaint.getFontMetrics();
        canvas.drawText("IA", centerX,
                centerY - (metrics.ascent + metrics.descent) * 0.5f, uiPaint);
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

    private void drawMiniGamePanel(Canvas canvas) {
        if (miniGameScreen == MINI_GAME_SCREEN_MENU) {
            drawMiniGameMenu(canvas);
        } else if (miniGameScreen == MINI_GAME_SCREEN_MEMORY) {
            drawMemoryGamePanel(canvas);
        } else {
            drawTicTacToePanel(canvas);
        }
    }

    private void drawMiniGamePanelBackground(Canvas canvas) {
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(Color.argb(78, 0, 0, 0));
        canvas.drawRect(0f, 0f, getWidth(), getHeight(), uiPaint);
        uiPaint.setColor(PANEL_COLOR);
        canvas.drawRoundRect(miniGamePanelBounds, dp(12f), dp(12f), uiPaint);
        uiPaint.setStyle(Paint.Style.STROKE);
        uiPaint.setStrokeWidth(dp(1.2f));
        uiPaint.setColor(Color.rgb(38, 69, 100));
        canvas.drawRoundRect(miniGamePanelBounds, dp(12f), dp(12f), uiPaint);
    }

    private void drawMiniGameMenu(Canvas canvas) {
        drawMiniGamePanelBackground(canvas);
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.LEFT);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(dp(16f));
        uiPaint.setColor(Color.WHITE);
        canvas.drawText("MINI GAMES", miniGamePanelBounds.left + dp(14f),
                miniGamePanelBounds.top + dp(22f), uiPaint);

        uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        uiPaint.setTextSize(dp(9f));
        uiPaint.setColor(Color.rgb(166, 178, 194));
        canvas.drawText("Escolha um jogo",
                miniGamePanelBounds.left + dp(14f),
                miniGamePanelBounds.top + dp(35f), uiPaint);

        drawMiniGameCatalogCard(canvas, miniGameMenuCards[0],
                "💿", "Jogo da Velha", "2 pessoas ou CPU");
        drawMiniGameCatalogCard(canvas, miniGameMenuCards[1],
                "💾", "Memória", "8 fases • discos e símbolos");
        drawMiniGameCatalogCard(canvas, miniGameMenuCards[2],
                "▰", "Torre CD/DVD", "Empilhe sem derrubar");
        drawMiniGameCatalogCard(canvas, miniGameMenuCards[3],
                "LAYERED_DISC", "Dama", "P1/P2 ou CPU • 8×8");
        drawMiniGameCatalogCard(canvas, miniGameMenuCards[4],
                "🧱", "Brick Breaker", "Quebre os blocos • Arkanoid");
        drawMiniGameCatalogCard(canvas, miniGameMenuCards[5],
                "📀", "Arcade clássico", "14 jogos retrô • CD / DVD");
        drawMiniGameActionButton(canvas, miniGameMenuCloseBounds, "FECHAR", false);
    }

    private void drawLayeredDiscCatalogIcon(Canvas canvas, float centerX, float centerY) {
        // One compact side-profile disc with two visibly divided material layers:
        // the cool silver/cyan layer represents CD and the warm gold layer DVD.
        RectF disc = new RectF(
                centerX - dp(9f), centerY - dp(5f),
                centerX + dp(9f), centerY + dp(5f));
        Path iconClipPath = new Path();
        iconClipPath.addRoundRect(disc, dp(2.5f), dp(2.5f), Path.Direction.CW);
        int save = canvas.save();
        canvas.clipPath(iconClipPath);

        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(Color.rgb(205, 232, 242));
        canvas.drawRect(disc.left, disc.top, disc.right,
                centerY, uiPaint);
        uiPaint.setColor(Color.rgb(197, 150, 78));
        canvas.drawRect(disc.left, centerY, disc.right,
                disc.bottom, uiPaint);

        // Thin split line keeps the two layers distinct even at small sizes.
        uiPaint.setColor(Color.rgb(65, 83, 101));
        canvas.drawRect(disc.left, centerY - dp(0.45f),
                disc.right, centerY + dp(0.45f), uiPaint);
        canvas.restoreToCount(save);

        uiPaint.setStyle(Paint.Style.STROKE);
        uiPaint.setStrokeWidth(dp(0.9f));
        uiPaint.setColor(Color.rgb(185, 213, 232));
        canvas.drawRoundRect(disc, dp(2.5f), dp(2.5f), uiPaint);

        // A tiny central recess is shown from the side, not as a face-on disc.
        uiPaint.setStrokeWidth(dp(1.2f));
        uiPaint.setStrokeCap(Paint.Cap.ROUND);
        uiPaint.setColor(Color.rgb(35, 48, 62));
        canvas.drawLine(centerX - dp(1.7f), centerY - dp(0.7f),
                centerX + dp(1.7f), centerY - dp(0.7f), uiPaint);
        uiPaint.setStrokeCap(Paint.Cap.BUTT);
        uiPaint.setStyle(Paint.Style.FILL);
    }

    private void drawMiniGameCatalogCard(Canvas canvas, RectF bounds,
                                         String icon, String title, String description) {
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(Color.rgb(24, 37, 53));
        canvas.drawRoundRect(bounds, dp(9f), dp(9f), uiPaint);
        uiPaint.setStyle(Paint.Style.STROKE);
        uiPaint.setStrokeWidth(dp(0.9f));
        uiPaint.setColor(Color.rgb(53, 91, 127));
        canvas.drawRoundRect(bounds, dp(9f), dp(9f), uiPaint);

        float iconCenterX = bounds.left + dp(14f);
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.CENTER);
        uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        uiPaint.setTextSize(Math.min(dp(16f), bounds.height() * 0.40f));
        uiPaint.setColor(Color.WHITE);
        if ("LAYERED_DISC".equals(icon)) {
            drawLayeredDiscCatalogIcon(canvas, iconCenterX, bounds.centerY());
        } else {
            Paint.FontMetrics iconMetrics = uiPaint.getFontMetrics();
            float iconBaseline = bounds.centerY()
                    - (iconMetrics.ascent + iconMetrics.descent) * 0.5f;
            canvas.drawText(icon, iconCenterX, iconBaseline, uiPaint);
        }

        float textLeft = bounds.left + dp(26f);
        float textWidth = Math.max(dp(30f), bounds.right - textLeft - dp(6f));
        uiPaint.setTextAlign(Paint.Align.LEFT);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(Math.min(dp(9f), bounds.height() * 0.25f));
        uiPaint.setColor(Color.WHITE);
        canvas.drawText(fitMiniGameText(title, textWidth),
                textLeft, bounds.centerY() - dp(1f), uiPaint);

        uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        uiPaint.setTextSize(Math.min(dp(8f), bounds.height() * 0.18f));
        uiPaint.setColor(Color.rgb(166, 178, 194));
        canvas.drawText(fitMiniGameText(description, textWidth),
                textLeft, bounds.centerY() + dp(9f), uiPaint);
    }

    private void drawTicTacToePanel(Canvas canvas) {
        drawMiniGamePanelBackground(canvas);
        float controlsLeft = miniGameGridBounds.right + dp(12f);
        float controlsRight = miniGamePanelBounds.right - dp(12f);
        float controlsWidth = Math.max(dp(50f), controlsRight - controlsLeft);

        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.LEFT);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(Math.min(dp(18f), Math.max(dp(12f), controlsWidth * 0.13f)));
        uiPaint.setColor(Color.WHITE);
        canvas.drawText(fitMiniGameText("JOGO DA VELHA", controlsWidth),
                controlsLeft, miniGamePanelBounds.top + dp(20f), uiPaint);

        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(Math.min(dp(10f), Math.max(dp(8f), controlsWidth * 0.075f)));
        uiPaint.setColor(Color.rgb(220, 228, 239));
        String scoreLine = "💿 " + miniGameCdWins + "  |  📀 " + miniGameDvdWins;
        canvas.drawText(fitMiniGameText(scoreLine, controlsWidth),
                controlsLeft, miniGamePanelBounds.top + dp(35f), uiPaint);

        drawMiniGameModeButton(canvas, miniGameTwoPlayerBounds,
                "2P", !miniGameCpuMode);
        drawMiniGameModeButton(canvas, miniGameCpuBounds,
                "CPU", miniGameCpuMode);

        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.LEFT);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(Math.min(dp(12f), Math.max(dp(9f), controlsWidth * 0.09f)));
        uiPaint.setColor(Color.rgb(185, 199, 216));
        String status;
        if (miniGameWinner == 1) {
            status = "💿 CD venceu!";
        } else if (miniGameWinner == 2) {
            status = "📀 DVD venceu!";
        } else if (miniGameDraw) {
            status = "EMPATE!";
        } else if (miniGameCpuMode && miniGameCurrentPlayer == 1) {
            status = "Sua vez: 💿";
        } else if (miniGameCpuMode) {
            status = "CPU: 📀";
        } else {
            status = miniGameCurrentPlayer == 1 ? "Vez do CD: 💿" : "Vez do DVD: 📀";
        }
        canvas.drawText(fitMiniGameText(status, controlsWidth),
                controlsLeft, miniGameNewRoundBounds.top - dp(5f), uiPaint);

        for (int i = 0; i < miniGameCellBounds.length; i++) {
            RectF cell = miniGameCellBounds[i];
            boolean winningCell = isWinningCell(i);
            uiPaint.setStyle(Paint.Style.FILL);
            uiPaint.setColor(winningCell ? Color.rgb(47, 62, 39) : ROW_COLOR);
            canvas.drawRoundRect(cell, dp(7f), dp(7f), uiPaint);
            uiPaint.setStyle(Paint.Style.STROKE);
            uiPaint.setStrokeWidth(winningCell ? dp(1.7f) : dp(0.8f));
            uiPaint.setColor(winningCell
                    ? Color.rgb(255, 202, 82) : Color.rgb(49, 61, 77));
            canvas.drawRoundRect(cell, dp(7f), dp(7f), uiPaint);

            int mark = miniGameBoard[i];
            if (mark != 0) {
                uiPaint.setStyle(Paint.Style.FILL);
                uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
                uiPaint.setTextAlign(Paint.Align.CENTER);
                uiPaint.setTextSize(Math.min(dp(30f), cell.height() * 0.72f));
                uiPaint.setColor(Color.WHITE);
                Paint.FontMetrics metrics = uiPaint.getFontMetrics();
                float baseline = cell.centerY() - (metrics.ascent + metrics.descent) * 0.5f;
                canvas.drawText(mark == 1 ? "💿" : "📀", cell.centerX(), baseline, uiPaint);
            }
        }

        if (miniGameWinner != 0) {
            uiPaint.setStyle(Paint.Style.STROKE);
            uiPaint.setStrokeWidth(dp(3f));
            uiPaint.setStrokeCap(Paint.Cap.ROUND);
            uiPaint.setColor(Color.rgb(255, 202, 82));
            RectF first = miniGameCellBounds[miniGameWinningLine[0]];
            RectF last = miniGameCellBounds[miniGameWinningLine[2]];
            canvas.drawLine(first.centerX(), first.centerY(),
                    last.centerX(), last.centerY(), uiPaint);
            uiPaint.setStrokeCap(Paint.Cap.BUTT);
        }

        drawMiniGameActionButton(canvas, miniGameNewRoundBounds, "NOVA", true);
        drawMiniGameActionButton(canvas, miniGameBackBounds, "MENU", false);
    }

    private void drawMemoryGamePanel(Canvas canvas) {
        drawMiniGamePanelBackground(canvas);
        float controlsLeft = miniGameMemoryCells[miniGameMemoryGridColumns() - 1].right
                + dp(10f);
        float controlsRight = miniGamePanelBounds.right - dp(12f);
        float controlsWidth = Math.max(dp(36f), controlsRight - controlsLeft);

        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.LEFT);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(Math.min(dp(15f), Math.max(dp(10f), controlsWidth * 0.14f)));
        uiPaint.setColor(Color.WHITE);
        canvas.drawText(fitMiniGameText("MEMÓRIA", controlsWidth),
                controlsLeft, miniGamePanelBounds.top + dp(20f), uiPaint);

        uiPaint.setTextSize(dp(8f));
        uiPaint.setColor(Color.rgb(220, 228, 239));
        canvas.drawText(fitMiniGameText("Fase " + miniGameMemoryLevel + "/"
                        + MINI_GAME_MEMORY_MAX_LEVEL, controlsWidth),
                controlsLeft, miniGamePanelBounds.top + dp(35f), uiPaint);
        uiPaint.setColor(Color.rgb(172, 194, 216));
        canvas.drawText(fitMiniGameText("Jogadas: " + miniGameMemoryMoves, controlsWidth),
                controlsLeft, miniGamePanelBounds.top + dp(48f), uiPaint);
        canvas.drawText(fitMiniGameText("Pares: " + miniGameMemoryPairs + "/"
                        + miniGameMemoryTotalPairs, controlsWidth),
                controlsLeft, miniGamePanelBounds.top + dp(61f), uiPaint);

        uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        uiPaint.setTextSize(dp(8f));
        uiPaint.setColor(Color.rgb(166, 178, 194));
        String memoryStatus = miniGameMemoryPairs == miniGameMemoryTotalPairs
                ? (miniGameMemoryLevel == MINI_GAME_MEMORY_MAX_LEVEL
                ? "Todas as fases concluídas!"
                : "Fase concluída! Próximo nível")
                : "Encontre os pares iguais";
        canvas.drawText(fitMiniGameText(memoryStatus, controlsWidth),
                controlsLeft, miniGameMemoryNewRoundBounds.top - dp(5f), uiPaint);

        for (int i = 0; i < miniGameMemoryCardCount(); i++) {
            RectF cell = miniGameMemoryCells[i];
            boolean revealed = miniGameMemoryMatched[i]
                    || i == miniGameMemoryFirst || i == miniGameMemorySecond;
            uiPaint.setStyle(Paint.Style.FILL);
            uiPaint.setColor(revealed ? Color.rgb(25, 48, 68) : ROW_COLOR);
            canvas.drawRoundRect(cell, dp(5f), dp(5f), uiPaint);
            uiPaint.setStyle(Paint.Style.STROKE);
            uiPaint.setStrokeWidth(revealed ? dp(1.2f) : dp(0.8f));
            uiPaint.setColor(revealed ? DVD_BLUE : Color.rgb(49, 61, 77));
            canvas.drawRoundRect(cell, dp(5f), dp(5f), uiPaint);

            String symbol = revealed
                    ? memorySymbolForPair(miniGameMemoryBoard[i]) : "?";
            uiPaint.setStyle(Paint.Style.FILL);
            uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            uiPaint.setTextAlign(Paint.Align.CENTER);
            uiPaint.setTextSize(Math.min(dp(22f), cell.height() * 0.68f));
            uiPaint.setColor(Color.WHITE);
            Paint.FontMetrics metrics = uiPaint.getFontMetrics();
            float baseline = cell.centerY() - (metrics.ascent + metrics.descent) * 0.5f;
            canvas.drawText(symbol, cell.centerX(), baseline, uiPaint);
        }

        String actionLabel = miniGameMemoryPairs == miniGameMemoryTotalPairs
                ? (miniGameMemoryLevel == MINI_GAME_MEMORY_MAX_LEVEL
                ? "INÍCIO" : "PRÓX.")
                : "REIN.";
        drawMiniGameActionButton(canvas, miniGameMemoryNewRoundBounds, actionLabel, true);
        drawMiniGameActionButton(canvas, miniGameMemoryBackBounds, "MENU", false);
    }

    private String fitMiniGameText(String value, float maxWidth) {
        if (maxWidth <= dp(4f)) {
            return "";
        }
        uiPaint.setTextAlign(Paint.Align.LEFT);
        if (uiPaint.measureText(value) <= maxWidth) {
            return value;
        }
        int end = value.length();
        while (end > 0 && uiPaint.measureText(value.substring(0, end) + "…") > maxWidth) {
            end--;
        }
        return end > 0 ? value.substring(0, end) + "…" : "";
    }

    private void drawMiniGameModeButton(Canvas canvas, RectF bounds,
                                        String label, boolean selected) {
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(selected ? Color.rgb(20, 57, 88) : ROW_COLOR);
        canvas.drawRoundRect(bounds, dp(6f), dp(6f), uiPaint);
        uiPaint.setStyle(Paint.Style.STROKE);
        uiPaint.setStrokeWidth(selected ? dp(1.4f) : dp(0.8f));
        uiPaint.setColor(selected ? DVD_BLUE : Color.rgb(65, 78, 95));
        canvas.drawRoundRect(bounds, dp(6f), dp(6f), uiPaint);
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.CENTER);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(Math.min(dp(10f), bounds.height() * 0.43f));
        uiPaint.setColor(selected ? Color.WHITE : Color.rgb(174, 186, 201));
        Paint.FontMetrics metrics = uiPaint.getFontMetrics();
        float baseline = bounds.centerY() - (metrics.ascent + metrics.descent) * 0.5f;
        String fitted = label;
        while (fitted.length() > 3 && uiPaint.measureText(fitted) > bounds.width() - dp(6f)) {
            fitted = fitted.substring(0, fitted.length() - 1);
        }
        canvas.drawText(fitted, bounds.centerX(), baseline, uiPaint);
    }

    private void drawMiniGameActionButton(Canvas canvas, RectF bounds,
                                          String label, boolean primary) {
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(primary ? Color.rgb(20, 57, 88) : ROW_COLOR);
        canvas.drawRoundRect(bounds, dp(6f), dp(6f), uiPaint);
        uiPaint.setStyle(Paint.Style.STROKE);
        uiPaint.setStrokeWidth(dp(0.9f));
        uiPaint.setColor(primary ? DVD_BLUE : Color.rgb(65, 78, 95));
        canvas.drawRoundRect(bounds, dp(6f), dp(6f), uiPaint);
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.CENTER);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(Math.min(dp(10f), bounds.height() * 0.43f));
        uiPaint.setColor(Color.WHITE);
        Paint.FontMetrics metrics = uiPaint.getFontMetrics();
        float baseline = bounds.centerY() - (metrics.ascent + metrics.descent) * 0.5f;
        String fitted = label;
        while (fitted.length() > 3 && uiPaint.measureText(fitted) > bounds.width() - dp(6f)) {
            fitted = fitted.substring(0, fitted.length() - 1);
        }
        canvas.drawText(fitted, bounds.centerX(), baseline, uiPaint);
    }

    private void startNewMemoryGameRound() {
        if (miniGameMemoryPairs == miniGameMemoryTotalPairs) {
            int nextLevel = miniGameMemoryLevel >= MINI_GAME_MEMORY_MAX_LEVEL
                    ? 1 : miniGameMemoryLevel + 1;
            startMemoryLevel(nextLevel);
        } else {
            startMemoryLevel(miniGameMemoryLevel);
        }
    }

    private int memoryPairsForLevel(int level) {
        return Math.min(MINI_GAME_MEMORY_MAX_PAIRS, 3 + (level - 1) / 2);
    }

    private String memorySymbolForPair(int pair) {
        int offset = Math.max(0, miniGameMemoryLevel - 1) * 2;
        return MINI_GAME_MEMORY_SYMBOLS[(offset + pair) % MINI_GAME_MEMORY_SYMBOLS.length];
    }

    private void startMemoryLevel(int level) {
        miniGameMemoryToken++;
        miniGameMemoryLevel = Math.max(1, Math.min(MINI_GAME_MEMORY_MAX_LEVEL, level));
        miniGameMemoryFirst = -1;
        miniGameMemorySecond = -1;
        miniGameMemoryMoves = 0;
        miniGameMemoryPairs = 0;
        miniGameMemoryLocked = false;
        miniGameMemoryTotalPairs = memoryPairsForLevel(miniGameMemoryLevel);
        int cardCount = miniGameMemoryCardCount();
        for (int i = 0; i < miniGameMemoryMatched.length; i++) {
            miniGameMemoryMatched[i] = false;
            miniGameMemoryBoard[i] = i < cardCount ? i / 2 : -1;
        }
        for (int i = cardCount - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int value = miniGameMemoryBoard[i];
            miniGameMemoryBoard[i] = miniGameMemoryBoard[j];
            miniGameMemoryBoard[j] = value;
        }
        updateControlGeometry();
        invalidate();
    }



    private void revealMemoryCard(int index) {
        if (index < 0 || index >= miniGameMemoryCardCount()
                || miniGameMemoryLocked || miniGameMemoryMatched[index]
                || index == miniGameMemoryFirst
                || miniGameMemoryPairs == miniGameMemoryTotalPairs) {
            return;
        }
        if (miniGameMemoryFirst < 0) {
            miniGameMemoryFirst = index;
        } else {
            miniGameMemorySecond = index;
            miniGameMemoryMoves++;
            if (miniGameMemoryBoard[miniGameMemoryFirst]
                    == miniGameMemoryBoard[miniGameMemorySecond]) {
                miniGameMemoryMatched[miniGameMemoryFirst] = true;
                miniGameMemoryMatched[miniGameMemorySecond] = true;
                miniGameMemoryFirst = -1;
                miniGameMemorySecond = -1;
                miniGameMemoryPairs++;
                if (miniGameMemoryPairs == miniGameMemoryTotalPairs) {
                    miniGameMemoryBestLevel = Math.max(miniGameMemoryBestLevel,
                            Math.min(MINI_GAME_MEMORY_MAX_LEVEL, miniGameMemoryLevel + 1));
                    getContext().getSharedPreferences(
                            "dvd_screen_settings", Context.MODE_PRIVATE).edit()
                            .putInt("mini_game_memory_best_level", miniGameMemoryBestLevel)
                            .apply();
                }
            } else {
                miniGameMemoryLocked = true;
                final int token = ++miniGameMemoryToken;
                postDelayed(() -> {
                    if (token == miniGameMemoryToken
                            && miniGameScreen == MINI_GAME_SCREEN_MEMORY) {
                        miniGameMemoryFirst = -1;
                        miniGameMemorySecond = -1;
                        miniGameMemoryLocked = false;
                        invalidate();
                    }
                }, 850L);
            }
        }
        invalidate();
    }



        private void returnToMiniGameMenu() {
        miniGameMemoryToken++;
        miniGameMemoryFirst = -1;
        miniGameMemorySecond = -1;
        miniGameMemoryLocked = false;
        miniGameScreen = MINI_GAME_SCREEN_MENU;
        invalidate();
    }

    private boolean isWinningCell(int index) {
        return miniGameWinningLine[0] == index
                || miniGameWinningLine[1] == index
                || miniGameWinningLine[2] == index;
    }

    private void startNewMiniGameRound() {
        for (int i = 0; i < miniGameBoard.length; i++) {
            miniGameBoard[i] = 0;
        }
        miniGameWinningLine[0] = -1;
        miniGameWinningLine[1] = -1;
        miniGameWinningLine[2] = -1;
        miniGameOver = false;
        miniGameDraw = false;
        miniGameWinner = 0;
        miniGameCurrentPlayer = 1;
        invalidate();
    }

    private void setMiniGameCpuMode(boolean enabled) {
        if (miniGameCpuMode != enabled) {
            miniGameCpuMode = enabled;
            startNewMiniGameRound();
        }
    }

    private void recordMiniGameWinner(int winner) {
        miniGameWinner = winner;
        miniGameOver = true;
        if (winner == 1) {
            miniGameCdWins++;
        } else if (winner == 2) {
            miniGameDvdWins++;
        }
        getContext().getSharedPreferences(
                "dvd_screen_settings", Context.MODE_PRIVATE).edit()
                .putInt("mini_game_cd_wins", miniGameCdWins)
                .putInt("mini_game_dvd_wins", miniGameDvdWins)
                .apply();
    }

    private boolean hasMiniGameWinningLine(int player) {
        final int[][] lines = {
                {0, 1, 2}, {3, 4, 5}, {6, 7, 8},
                {0, 3, 6}, {1, 4, 7}, {2, 5, 8},
                {0, 4, 8}, {2, 4, 6}
        };
        for (int[] line : lines) {
            if (miniGameBoard[line[0]] == player
                    && miniGameBoard[line[1]] == player
                    && miniGameBoard[line[2]] == player) {
                miniGameWinningLine[0] = line[0];
                miniGameWinningLine[1] = line[1];
                miniGameWinningLine[2] = line[2];
                return true;
            }
        }
        return false;
    }

    private void evaluateMiniGameBoard() {
        if (hasMiniGameWinningLine(1)) {
            recordMiniGameWinner(1);
            return;
        }
        if (hasMiniGameWinningLine(2)) {
            recordMiniGameWinner(2);
            return;
        }
        for (int cell : miniGameBoard) {
            if (cell == 0) {
                miniGameCurrentPlayer = miniGameCurrentPlayer == 1 ? 2 : 1;
                return;
            }
        }
        miniGameDraw = true;
        miniGameOver = true;
    }

    private void playMiniGameCell(int index) {
        if (index < 0 || index >= miniGameBoard.length
                || miniGameOver || miniGameBoard[index] != 0
                || (miniGameCpuMode && miniGameCurrentPlayer != 1)) {
            return;
        }
        miniGameBoard[index] = miniGameCurrentPlayer;
        evaluateMiniGameBoard();

        if (miniGameCpuMode && !miniGameOver && miniGameCurrentPlayer == 2) {
            int cpuMove = chooseMiniGameCpuMove();
            if (cpuMove >= 0) {
                miniGameBoard[cpuMove] = 2;
                evaluateMiniGameBoard();
            }
        }
        invalidate();
    }

    private int chooseMiniGameCpuMove() {
        int winningMove = findMiniGameTacticalMove(2);
        if (winningMove >= 0) {
            return winningMove;
        }
        int blockingMove = findMiniGameTacticalMove(1);
        if (blockingMove >= 0) {
            return blockingMove;
        }
        if (miniGameBoard[4] == 0) {
            return 4;
        }
        int[] corners = {0, 2, 6, 8};
        int[] sides = {1, 3, 5, 7};
        int[] choices = new int[4];
        int count = 0;
        for (int cell : corners) {
            if (miniGameBoard[cell] == 0) {
                choices[count++] = cell;
            }
        }
        if (count == 0) {
            for (int cell : sides) {
                if (miniGameBoard[cell] == 0) {
                    choices[count++] = cell;
                }
            }
        }
        return count == 0 ? -1 : choices[random.nextInt(count)];
    }

    private int findMiniGameTacticalMove(int player) {
        for (int i = 0; i < miniGameBoard.length; i++) {
            if (miniGameBoard[i] == 0) {
                miniGameBoard[i] = player;
                boolean wins = hasMiniGameWinningLine(player);
                miniGameWinningLine[0] = -1;
                miniGameWinningLine[1] = -1;
                miniGameWinningLine[2] = -1;
                miniGameBoard[i] = 0;
                if (wins) {
                    return i;
                }
            }
        }
        return -1;
    }

    private void drawSettingsPanel(Canvas canvas) {
        drawPanelBackground(canvas);
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.LEFT);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(dp(14f));
        uiPaint.setColor(Color.WHITE);
        canvas.drawText("Configurações",
                panelBounds.left + dp(12f), panelBounds.top + dp(28f), uiPaint);

        uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        uiPaint.setTextSize(dp(8f));
        uiPaint.setColor(Color.rgb(166, 178, 194));
        canvas.drawText("Ajustes do DVD Screen",
                panelBounds.left + dp(12f), panelBounds.top + dp(40f), uiPaint);

        drawSettingsRow(canvas, 0, "Módulos", "Escolher motor de animação", "›");
        drawSettingsRow(canvas, 1, "Skins", "Aparência da logo", "›");
        drawSettingsRow(canvas, 2, "Pontuação padrão", "Ver colisões", String.valueOf(score));
        drawSettingsRow(canvas, 3, "Efeito sonoro",
                soundEnabled ? "Som ativado" : "Som desativado", "");
        drawSettingsRow(canvas, 4, "Modo interativo", "Física, controles e cores", "›");
        drawSettingsRow(canvas, 5, "Ferramentas",
                "FFmpeg, arquivos, diagnóstico e Linux", "›");

        drawSettingsToggle(canvas, 3, soundEnabled);
        drawPanelClose(canvas);
    }

    private void drawToolsPanel(Canvas canvas) {
        drawPanelBackground(canvas);
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.LEFT);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(dp(14f));
        uiPaint.setColor(Color.WHITE);
        canvas.drawText("Ferramentas",
                panelBounds.left + dp(12f), panelBounds.top + dp(28f), uiPaint);

        uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        uiPaint.setTextSize(dp(8f));
        uiPaint.setColor(Color.rgb(166, 178, 194));
        canvas.drawText(ellipsizeText(toolsStatusText, uiPaint, panelBounds.width() - dp(24f)),
                panelBounds.left + dp(12f), panelBounds.top + dp(40f), uiPaint);

        drawOptionRow(canvas, toolOptionBounds[0],
                "FFmpeg", "Converter áudio e vídeo neste aparelho", "›");
        drawOptionRow(canvas, toolOptionBounds[1],
                "libarchive", "Ler e extrair arquivos compactados", "›");
        drawOptionRow(canvas, toolOptionBounds[2],
                "Diagnóstico", "Memória, Android e estado da animação", "›");
        drawOptionRow(canvas, toolOptionBounds[3],
                "Linux Controller", "Motor independente para a logo DVD",
                selectedModule == MODULE_LINUX ? "ATIVO" : "ATIVAR");
        drawPanelClose(canvas, "VOLTAR");
    }

    private void drawDiagnosticsPanel(Canvas canvas) {
        drawPanelBackground(canvas);
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.LEFT);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(dp(14f));
        uiPaint.setColor(Color.WHITE);
        canvas.drawText("Diagnóstico",
                panelBounds.left + dp(12f), panelBounds.top + dp(28f), uiPaint);

        Runtime runtime = Runtime.getRuntime();
        long usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L);
        long maxMb = runtime.maxMemory() / (1024L * 1024L);
        String[] lines = {
                "Android " + android.os.Build.VERSION.RELEASE
                        + " • API " + android.os.Build.VERSION.SDK_INT,
                "Tela: " + getWidth() + " × " + getHeight() + " px",
                "Memória Java: " + usedMb + " MB usados / " + maxMb + " MB",
                "Motor ativo: " + DvdModuleRegistry.name(selectedModule),
                "Ciclos do Linux Controller: " + linuxDvdModule.getCycleCount(),
                "Colisões do Linux Controller: " + linuxDvdModule.getCollisionCount(),
                "Pontuação total da logo: " + score
        };
        uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        uiPaint.setTextSize(dp(10f));
        uiPaint.setColor(Color.rgb(205, 216, 228));
        float baseline = panelBounds.top + dp(62f);
        for (String line : lines) {
            canvas.drawText(ellipsizeText(line, uiPaint, panelBounds.width() - dp(28f)),
                    panelBounds.left + dp(14f), baseline, uiPaint);
            baseline += dp(23f);
        }
        drawPanelClose(canvas, "VOLTAR");
    }

    private void drawModulesPanel(Canvas canvas) {
        drawPanelBackground(canvas);
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.LEFT);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(dp(14f));
        uiPaint.setColor(Color.WHITE);
        canvas.drawText("Módulos",
                panelBounds.left + dp(12f), panelBounds.top + dp(28f), uiPaint);

        uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        uiPaint.setTextSize(dp(8f));
        uiPaint.setColor(Color.rgb(166, 178, 194));
        canvas.drawText("Motor de animação ativo",
                panelBounds.left + dp(12f), panelBounds.top + dp(40f), uiPaint);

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
        uiPaint.setTextSize(dp(14f));
        uiPaint.setColor(Color.WHITE);
        canvas.drawText("Modo interativo",
                panelBounds.left + dp(12f), panelBounds.top + dp(28f), uiPaint);

        uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        uiPaint.setTextSize(dp(8f));
        uiPaint.setColor(Color.rgb(166, 178, 194));
        canvas.drawText("Controles e física",
                panelBounds.left + dp(12f), panelBounds.top + dp(40f), uiPaint);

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
        uiPaint.setTextSize(dp(9f));
        uiPaint.setColor(Color.rgb(238, 242, 248));
        float titleOffset = Math.min(dp(5f), row.height() * 0.22f);
        float descriptionOffset = Math.min(dp(8f), row.height() * 0.31f);
        float titleWidth = Math.max(dp(28f),
                row.width() - (row.width() < dp(180f) ? dp(64f) : dp(34f)));
        canvas.drawText(ellipsizeText(title, uiPaint, titleWidth),
                row.left + dp(13f), row.centerY() - titleOffset, uiPaint);

        uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        uiPaint.setTextSize(dp(7f));
        uiPaint.setColor(Color.rgb(156, 169, 185));
        float descriptionWidth = row.width() - (row.width() < dp(180f) ? dp(64f) : dp(34f));
        canvas.drawText(ellipsizeText(description, uiPaint, Math.max(dp(24f), descriptionWidth)),
                row.left + dp(13f), row.centerY() + descriptionOffset, uiPaint);

        if (trailingValue != null && !trailingValue.isEmpty()) {
            uiPaint.setTextAlign(Paint.Align.RIGHT);
            uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            uiPaint.setTextSize(dp(11f));
            uiPaint.setColor(DVD_BLUE);
            canvas.drawText(trailingValue, row.right - dp(10f),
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
        canvas.drawRoundRect(row, dp(11f), dp(11f), uiPaint);

        uiPaint.setStyle(Paint.Style.STROKE);
        uiPaint.setStrokeWidth(dp(0.8f));
        uiPaint.setColor(Color.rgb(48, 66, 87));
        canvas.drawRoundRect(row, dp(11f), dp(11f), uiPaint);

        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.LEFT);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(dp(10f));
        uiPaint.setColor(Color.rgb(238, 242, 248));
        float titleOffset = Math.min(dp(5f), row.height() * 0.22f);
        float descriptionOffset = Math.min(dp(7f), row.height() * 0.31f);
        canvas.drawText(ellipsizeText(title, uiPaint, row.width() - dp(28f)),
                row.left + dp(9f), row.centerY() - titleOffset, uiPaint);

        uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        uiPaint.setTextSize(dp(7f));
        uiPaint.setColor(Color.rgb(156, 169, 185));
        float descriptionWidth = Math.max(dp(30f), row.width() - dp(24f));
        canvas.drawText(ellipsizeText(description, uiPaint, descriptionWidth),
                row.left + dp(9f), row.centerY() + descriptionOffset, uiPaint);

        if (trailingValue != null && !trailingValue.isEmpty()) {
            uiPaint.setTextAlign(Paint.Align.RIGHT);
            uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            uiPaint.setTextSize("›".equals(trailingValue) ? dp(17f) : dp(11f));
            uiPaint.setColor(DVD_BLUE);
            canvas.drawText(trailingValue, row.right - dp(10f), row.centerY() + dp(4f), uiPaint);
        }
    }

    private void drawSettingsToggle(Canvas canvas, int index, boolean enabled) {
        drawToggle(canvas, settingsOptionBounds[index], enabled);
    }

    private void drawToggle(Canvas canvas, RectF row, boolean enabled) {
        float toggleWidth = dp(32f);
        float toggleHeight = dp(17f);
        float toggleRight = row.right - dp(9f);
        float toggleLeft = toggleRight - toggleWidth;
        float toggleTop = row.centerY() - toggleHeight * 0.5f;
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(enabled ? DVD_BLUE : Color.rgb(70, 82, 98));
        canvas.drawRoundRect(toggleLeft, toggleTop, toggleRight,
                toggleTop + toggleHeight, toggleHeight * 0.5f, toggleHeight * 0.5f, uiPaint);
        uiPaint.setColor(Color.WHITE);
        float knobX = enabled ? toggleRight - toggleHeight * 0.5f
                : toggleLeft + toggleHeight * 0.5f;
        canvas.drawCircle(knobX, row.centerY(), dp(6f), uiPaint);
    }

    private void drawPanelBackground(Canvas canvas) {
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(Color.argb(96, 0, 0, 0));
        canvas.drawRect(0f, 0f, getWidth(), getHeight(), uiPaint);

        uiPaint.setColor(PANEL_COLOR);
        canvas.drawRoundRect(panelBounds, dp(12f), dp(12f), uiPaint);

        uiPaint.setStyle(Paint.Style.STROKE);
        uiPaint.setStrokeWidth(dp(1.2f));
        uiPaint.setColor(Color.rgb(38, 69, 100));
        canvas.drawRoundRect(panelBounds, dp(12f), dp(12f), uiPaint);
    }

    private void drawPanelClose(Canvas canvas) {
        drawPanelClose(canvas, "FECHAR");
    }

    private void drawPanelClose(Canvas canvas, String label) {
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.CENTER);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(dp(10f));
        uiPaint.setColor(DVD_BLUE);
        Paint.FontMetrics closeMetrics = uiPaint.getFontMetrics();
        float closeBaseline = closeBounds.centerY()
                - (closeMetrics.ascent + closeMetrics.descent) * 0.5f;
        canvas.drawText(label, closeBounds.centerX(), closeBaseline, uiPaint);
    }

    private void drawScorePanel(Canvas canvas, boolean interactive) {
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(Color.argb(96, 0, 0, 0));
        canvas.drawRect(0f, 0f, getWidth(), getHeight(), uiPaint);

        uiPaint.setColor(PANEL_COLOR);
        canvas.drawRoundRect(panelBounds, dp(12f), dp(12f), uiPaint);

        uiPaint.setStyle(Paint.Style.STROKE);
        uiPaint.setStrokeWidth(dp(1.2f));
        uiPaint.setColor(Color.rgb(38, 69, 100));
        canvas.drawRoundRect(panelBounds, dp(12f), dp(12f), uiPaint);

        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.CENTER);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(dp(14f));
        uiPaint.setColor(Color.WHITE);
        canvas.drawText(interactive ? "PONTUAÇÃO INTERATIVA" : "PONTUAÇÃO PADRÃO",
                panelBounds.centerX(), panelBounds.top + dp(32f), uiPaint);

        int displayedScore = interactive ? interactiveScore : score;
        uiPaint.setTextSize(dp(46f));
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
                panelBounds.centerX(), scoreBaseline + dp(24f), uiPaint);
        canvas.drawText(interactive
                        ? "Lançar a logo e fazê-la quicar rende pontos"
                        : "Cada colisão da logo com uma parede vale +1",
                panelBounds.centerX(), panelBounds.bottom - dp(34f), uiPaint);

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
        uiPaint.setColor(Color.argb(96, 0, 0, 0));
        canvas.drawRect(0f, 0f, getWidth(), getHeight(), uiPaint);

        uiPaint.setColor(PANEL_COLOR);
        canvas.drawRoundRect(panelBounds, dp(12f), dp(12f), uiPaint);

        uiPaint.setStyle(Paint.Style.STROKE);
        uiPaint.setStrokeWidth(dp(1.2f));
        uiPaint.setColor(Color.rgb(38, 69, 100));
        canvas.drawRoundRect(panelBounds, dp(12f), dp(12f), uiPaint);

        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.LEFT);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(dp(14f));
        uiPaint.setColor(Color.WHITE);
        canvas.drawText("Skins", panelBounds.left + dp(12f),
                panelBounds.top + dp(28f), uiPaint);

        String selectedDescription;
        if (isNamedTextSkin(skin)) {
            selectedDescription = "Texto " + textSkinValue(skin)
                    + " • a própria palavra quica e muda de cor";
        } else if (isSymbolSkin(skin)) {
            selectedDescription = "Símbolo " + textSkinValue(skin)
                    + " • muda de cor ao bater nas paredes";
        } else if (isLetterSkin(skin)) {
            selectedDescription = "Letra " + textSkinValue(skin)
                    + " • muda de cor ao bater nas paredes";
        } else if (isNumberSkin(skin)) {
            selectedDescription = "Número " + textSkinValue(skin)
                    + " • muda de cor ao bater nas paredes";
        } else {
            selectedDescription = SKIN_DESCRIPTIONS[Math.min(
                    skin, ORIGINAL_SKIN_COUNT - 1)];
        }
        uiPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        uiPaint.setTextSize(dp(8f));
        uiPaint.setColor(Color.rgb(166, 178, 194));
        canvas.drawText(ellipsizeText(selectedDescription, uiPaint,
                        panelBounds.width() - dp(24f)),
                panelBounds.left + dp(12f), panelBounds.top + dp(40f), uiPaint);

        drawVariablesCategoryTab(canvas, 0, "ORIGINAIS");
        drawVariablesCategoryTab(canvas, 1, "ALFABETO");
        drawVariablesCategoryTab(canvas, 2, "NÚMEROS");
        drawVariablesCategoryTab(canvas, 3, "SÍMBOLOS");

        int save = canvas.save();
        canvas.clipRect(variablesGridBounds);
        if (variablesCategory == VARIABLES_CATEGORY_ORIGINALS) {
            drawOriginalSkinCells(canvas);
        } else if (variablesCategory == VARIABLES_CATEGORY_ALPHABET) {
            for (int i = 0; i < variableLetterBounds.length; i++) {
                String label = String.valueOf((char) ('A' + i));
                drawVariableSymbolCell(canvas, variableLetterBounds[i],
                        SKIN_LETTER_BASE + i, label);
            }
        } else if (variablesCategory == VARIABLES_CATEGORY_NUMBERS) {
            for (int i = 0; i < variableNumberBounds.length; i++) {
                drawVariableSymbolCell(canvas, variableNumberBounds[i],
                        SKIN_NUMBER_BASE + i, String.valueOf(i + 1));
            }
        } else {
            for (int i = 0; i < variableSymbolBounds.length; i++) {
                drawVariableSymbolCell(canvas, variableSymbolBounds[i],
                        SKIN_SYMBOL_BASE + i, VARIABLE_SYMBOLS[i]);
            }
        }
        canvas.restoreToCount(save);

        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.CENTER);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(dp(10f));
        uiPaint.setColor(DVD_BLUE);
        Paint.FontMetrics closeMetrics = uiPaint.getFontMetrics();
        float closeBaseline = closeBounds.centerY()
                - (closeMetrics.ascent + closeMetrics.descent) * 0.5f;
        canvas.drawText("VOLTAR", closeBounds.centerX(), closeBaseline, uiPaint);
    }

    private void drawVariablesCategoryTab(Canvas canvas, int category, String label) {
        RectF bounds = variablesCategoryBounds[category];
        boolean selected = variablesCategory == category;
        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(selected ? Color.rgb(20, 47, 74) : ROW_COLOR);
        canvas.drawRoundRect(bounds, dp(7f), dp(7f), uiPaint);
        uiPaint.setStyle(Paint.Style.STROKE);
        uiPaint.setStrokeWidth(selected ? dp(1.3f) : dp(0.8f));
        uiPaint.setColor(selected ? DVD_BLUE : Color.rgb(49, 61, 77));
        canvas.drawRoundRect(bounds, dp(7f), dp(7f), uiPaint);

        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.CENTER);
        uiPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiPaint.setTextSize(Math.min(dp(8f), bounds.width() * 0.17f));
        uiPaint.setColor(selected ? Color.WHITE : Color.rgb(174, 190, 208));
        Paint.FontMetrics metrics = uiPaint.getFontMetrics();
        float baseline = bounds.centerY() - (metrics.ascent + metrics.descent) * 0.5f;
        canvas.drawText(label, bounds.centerX(), baseline, uiPaint);
    }

    private void drawOriginalSkinCells(Canvas canvas) {
        for (int i = 0; i < ORIGINAL_SELECTABLE_SKIN_COUNT; i++) {
            RectF row = optionBounds[i];
            int skinId = originalSkinIdAt(i);
            boolean selected = skinId == skin;
            boolean textSkin = isNamedTextSkin(skinId);

            uiPaint.setStyle(Paint.Style.FILL);
            uiPaint.setColor(selected ? Color.rgb(20, 43, 67) : ROW_COLOR);
            canvas.drawRoundRect(row, dp(8f), dp(8f), uiPaint);

            uiPaint.setStyle(Paint.Style.STROKE);
            uiPaint.setStrokeWidth(selected ? dp(1.5f) : dp(0.8f));
            uiPaint.setColor(selected ? (textSkin ? colorForTextSkin(skinId) : DVD_BLUE)
                    : Color.rgb(49, 61, 77));
            canvas.drawRoundRect(row, dp(8f), dp(8f), uiPaint);

            uiPaint.setStyle(Paint.Style.FILL);
            uiPaint.setTextAlign(Paint.Align.LEFT);
            uiPaint.setTypeface(Typeface.create(textSkin ? "sans-serif-bold" : "sans-serif-medium",
                    textSkin ? Typeface.BOLD : Typeface.NORMAL));
            uiPaint.setTextSize(textSkin ? dp(11f) : dp(9f));
            uiPaint.setColor(selected ? Color.WHITE
                    : (textSkin ? colorForTextSkin(skinId) : Color.rgb(224, 229, 237)));
            Paint.FontMetrics nameMetrics = uiPaint.getFontMetrics();
            float nameBaseline = row.centerY()
                    - (nameMetrics.ascent + nameMetrics.descent) * 0.5f;
            float markerX = row.right - dp(11f);
            float textMaxWidth = Math.max(dp(28f), markerX - row.left - dp(17f));
            String skinName = ellipsizeText(SKIN_NAMES[i], uiPaint, textMaxWidth);
            canvas.drawText(skinName, row.left + dp(7f), nameBaseline, uiPaint);

            uiPaint.setStyle(Paint.Style.STROKE);
            uiPaint.setStrokeWidth(dp(1.4f));
            uiPaint.setColor(selected ? (textSkin ? colorForTextSkin(skinId) : DVD_BLUE)
                    : Color.rgb(103, 118, 137));
            canvas.drawCircle(markerX, row.centerY(), dp(5f), uiPaint);
            if (selected) {
                uiPaint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(markerX, row.centerY(), dp(2.5f), uiPaint);
            }
        }
    }

    private int originalSkinIdAt(int index) {
        if (index < ORIGINAL_SKIN_COUNT) {
            return index;
        }
        return index == ORIGINAL_SKIN_COUNT ? SKIN_DVD_TEXT : SKIN_CD_TEXT;
    }

    private void drawVariableSymbolCell(Canvas canvas, RectF bounds,
                                        int skinId, String label) {
        if (!RectF.intersects(bounds, variablesGridBounds)) {
            return;
        }
        boolean selected = skin == skinId;
        int accent = colorForTextSkin(skinId);

        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setColor(selected ? Color.rgb(22, 48, 73) : ROW_COLOR);
        canvas.drawRoundRect(bounds, dp(6f), dp(6f), uiPaint);

        uiPaint.setStyle(Paint.Style.STROKE);
        uiPaint.setStrokeWidth(selected ? dp(1.4f) : dp(0.8f));
        uiPaint.setColor(selected ? accent : Color.rgb(49, 61, 77));
        canvas.drawRoundRect(bounds, dp(6f), dp(6f), uiPaint);

        uiPaint.setStyle(Paint.Style.FILL);
        uiPaint.setTextAlign(Paint.Align.CENTER);
        uiPaint.setTypeface(Typeface.create("sans-serif-bold", Typeface.BOLD));
        uiPaint.setTextSize(Math.min(dp(13f), bounds.height() * 0.43f));
        uiPaint.setColor(selected ? Color.WHITE : accent);
        Paint.FontMetrics metrics = uiPaint.getFontMetrics();
        float baseline = bounds.centerY() - (metrics.ascent + metrics.descent) * 0.5f;
        canvas.drawText(label, bounds.centerX(), baseline, uiPaint);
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
            variablesScrollTouchActive = variablesPanelOpen
                    && variablesCategory != VARIABLES_CATEGORY_ORIGINALS
                    && variablesGridBounds.contains(touchX, touchY);
            variablesScrollMoved = false;
            variablesScrollStartY = touchY;
            variablesScrollStartOffset = variablesScrollOffset;

            if (miniGamePanelOpen || settingsPanelOpen || modulesPanelOpen || interactivePanelOpen
                    || toolsPanelOpen || diagnosticsPanelOpen
                    || scorePanelOpen || interactiveScorePanelOpen || variablesPanelOpen
                    || miniGameButtonBounds.contains(touchX, touchY)
                    || aiButtonBounds.contains(touchX, touchY)
                    || settingsButtonBounds.contains(touchX, touchY)) {
                return true;
            }

            if (isInsideLogo(touchX, touchY)) {
                // A down event is only a pending press. It must not move or
                // launch the logo until the finger crosses Android's touch slop.
                touchColorCandidate = touchColorEnabled;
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
            if (variablesPanelOpen && variablesScrollTouchActive) {
                float scrollDistance = variablesScrollStartY - touchY;
                if (Math.abs(scrollDistance) > touchSlop) {
                    variablesScrollMoved = true;
                    int count = variablesCategory == VARIABLES_CATEGORY_ALPHABET
                            ? SKIN_LETTER_COUNT
                            : (variablesCategory == VARIABLES_CATEGORY_NUMBERS
                            ? SKIN_NUMBER_COUNT : SKIN_SYMBOL_COUNT);
                    variablesScrollOffset = clamp(
                            variablesScrollStartOffset + scrollDistance,
                            0f, variableGridMaxScroll(count));
                    if (variablesCategory == VARIABLES_CATEGORY_ALPHABET) {
                        layoutVariableSymbolCells(variableLetterBounds, SKIN_LETTER_COUNT,
                                variablesScrollOffset);
                    } else if (variablesCategory == VARIABLES_CATEGORY_NUMBERS) {
                        layoutVariableSymbolCells(variableNumberBounds, SKIN_NUMBER_COUNT,
                                variablesScrollOffset);
                    } else if (variablesCategory == VARIABLES_CATEGORY_SYMBOLS) {
                        layoutVariableSymbolCells(variableSymbolBounds, SKIN_SYMBOL_COUNT,
                                variablesScrollOffset);
                    }
                    invalidate();
                    return true;
                }
            }
            float movement = distance(touchX, touchY, pointerDownX, pointerDownY);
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
            variablesScrollTouchActive = false;
            variablesScrollMoved = false;
            return true;
        }

        if (variablesPanelOpen && variablesScrollMoved) {
            variablesScrollTouchActive = false;
            variablesScrollMoved = false;
            invalidate();
            performClick();
            return true;
        }
        variablesScrollTouchActive = false;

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
        if (touchColorCandidate && !touchMoved && movement <= touchSlop) {
            changeLogoColorFromTouch();
            touchColorCandidate = false;
            performClick();
            return true;
        }
        touchColorCandidate = false;

        if (miniGamePanelOpen) {
            if (miniGameScreen == MINI_GAME_SCREEN_STACKING) {
                if (stackingGame.handleTap(touchX, touchY)
                        == CdDvdTowerGame.ACTION_BACK) {
                    returnToMiniGameMenu();
                }
            } else if (miniGameScreen == MINI_GAME_SCREEN_CHECKERS) {
                if (checkersGame.handleTap(touchX, touchY)
                        == CdDvdCheckersGame.ACTION_BACK) {
                    returnToMiniGameMenu();
                }
            } else if (miniGameScreen == MINI_GAME_SCREEN_MENU) {
                if (miniGameMenuCloseBounds.contains(touchX, touchY)
                        || !miniGamePanelBounds.contains(touchX, touchY)) {
                    miniGamePanelOpen = false;
                } else if (miniGameMenuCards[0].contains(touchX, touchY)) {
                    miniGameScreen = MINI_GAME_SCREEN_TIC_TAC_TOE;
                    startNewMiniGameRound();
                } else if (miniGameMenuCards[1].contains(touchX, touchY)) {
                    miniGameScreen = MINI_GAME_SCREEN_MEMORY;
                    startMemoryLevel(miniGameMemoryBestLevel);
                } else if (miniGameMenuCards[2].contains(touchX, touchY)) {
                    miniGameScreen = MINI_GAME_SCREEN_STACKING;
                    stackingGame.start(getWidth(), getHeight(),
                            getResources().getDisplayMetrics().density);
                    requestFocus();
                } else if (miniGameMenuCards[3].contains(touchX, touchY)) {
                    miniGameScreen = MINI_GAME_SCREEN_CHECKERS;
                    checkersGame.start(getWidth(), getHeight(),
                            getResources().getDisplayMetrics().density);
                    requestFocus();
                } else if (miniGameMenuCards[4].contains(touchX, touchY)) {
                    miniGameScreen = MINI_GAME_SCREEN_BRICK_BREAKER;
                    miniGamePanelOpen = false;
                    if (brickBreakerRequestedListener != null) {
                        brickBreakerRequestedListener.onBrickBreakerRequested();
                    }
                } else if (miniGameMenuCards[5].contains(touchX, touchY)) {
                    miniGameScreen = MINI_GAME_SCREEN_MENU;
                    miniGamePanelOpen = false;
                    if (classicArcadeRequestedListener != null) {
                        classicArcadeRequestedListener.onClassicArcadeRequested();
                    }
                }
            } else if ((miniGameScreen == MINI_GAME_SCREEN_MEMORY
                    ? miniGameMemoryBackBounds : miniGameBackBounds).contains(touchX, touchY)
                    || !miniGamePanelBounds.contains(touchX, touchY)) {
                returnToMiniGameMenu();
            } else if (miniGameScreen == MINI_GAME_SCREEN_TIC_TAC_TOE) {
                if (miniGameTwoPlayerBounds.contains(touchX, touchY)) {
                    setMiniGameCpuMode(false);
                } else if (miniGameCpuBounds.contains(touchX, touchY)) {
                    setMiniGameCpuMode(true);
                } else if (miniGameNewRoundBounds.contains(touchX, touchY)) {
                    startNewMiniGameRound();
                } else {
                    for (int i = 0; i < miniGameCellBounds.length; i++) {
                        if (miniGameCellBounds[i].contains(touchX, touchY)) {
                            playMiniGameCell(i);
                            break;
                        }
                    }
                }
            } else if (miniGameScreen == MINI_GAME_SCREEN_MEMORY) {
                if (miniGameMemoryNewRoundBounds.contains(touchX, touchY)) {
                    startNewMemoryGameRound();
                } else {
                    for (int i = 0; i < miniGameMemoryCardCount(); i++) {
                        if (miniGameMemoryCells[i].contains(touchX, touchY)) {
                            revealMemoryCard(i);
                            break;
                        }
                    }
                }
            }
            invalidate();
            performClick();
            return true;
        }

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
            } else if (settingsOptionBounds[5].contains(touchX, touchY)) {
                settingsPanelOpen = false;
                toolsPanelOpen = true;
            }
            invalidate();
            performClick();
            return true;
        }

        if (toolsPanelOpen) {
            if (closeBounds.contains(touchX, touchY)
                    || !panelBounds.contains(touchX, touchY)) {
                toolsPanelOpen = false;
                settingsPanelOpen = true;
            } else if (toolOptionBounds[0].contains(touchX, touchY)) {
                if (toolRequestedListener != null) {
                    toolRequestedListener.onToolRequested(TOOL_FFMPEG);
                }
            } else if (toolOptionBounds[1].contains(touchX, touchY)) {
                if (toolRequestedListener != null) {
                    toolRequestedListener.onToolRequested(TOOL_LIBARCHIVE);
                }
            } else if (toolOptionBounds[2].contains(touchX, touchY)) {
                toolsPanelOpen = false;
                diagnosticsPanelOpen = true;
            } else if (toolOptionBounds[3].contains(touchX, touchY)) {
                setSelectedModule(MODULE_LINUX);
                toolsStatusText = "Linux Controller ativo: a logo agora usa o motor Linux.";
            }
            invalidate();
            performClick();
            return true;
        }

        if (diagnosticsPanelOpen) {
            if (closeBounds.contains(touchX, touchY)
                    || !panelBounds.contains(touchX, touchY)) {
                diagnosticsPanelOpen = false;
                toolsPanelOpen = true;
                invalidate();
                performClick();
            }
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

        if (variablesPanelOpen) {
            if (closeBounds.contains(touchX, touchY)
                    || !panelBounds.contains(touchX, touchY)) {
                variablesPanelOpen = false;
                settingsPanelOpen = true;
                invalidate();
                performClick();
                return true;
            }

            for (int i = 0; i < variablesCategoryBounds.length; i++) {
                if (variablesCategoryBounds[i].contains(touchX, touchY)) {
                    if (variablesCategory != i) {
                        variablesCategory = i;
                        variablesScrollOffset = 0f;
                        updateControlGeometry();
                    }
                    invalidate();
                    performClick();
                    return true;
                }
            }

            if (variablesGridBounds.contains(touchX, touchY)) {
                if (variablesCategory == VARIABLES_CATEGORY_ORIGINALS) {
                    for (int i = 0; i < ORIGINAL_SELECTABLE_SKIN_COUNT; i++) {
                        if (optionBounds[i].contains(touchX, touchY)) {
                            selectSkinFromVariables(originalSkinIdAt(i));
                            return true;
                        }
                    }
                } else if (variablesCategory == VARIABLES_CATEGORY_ALPHABET) {
                    for (int i = 0; i < variableLetterBounds.length; i++) {
                        if (variableLetterBounds[i].contains(touchX, touchY)) {
                            selectSkinFromVariables(SKIN_LETTER_BASE + i);
                            return true;
                        }
                    }
                } else if (variablesCategory == VARIABLES_CATEGORY_NUMBERS) {
                    for (int i = 0; i < variableNumberBounds.length; i++) {
                        if (variableNumberBounds[i].contains(touchX, touchY)) {
                            selectSkinFromVariables(SKIN_NUMBER_BASE + i);
                            return true;
                        }
                    }
                } else {
                    for (int i = 0; i < variableSymbolBounds.length; i++) {
                        if (variableSymbolBounds[i].contains(touchX, touchY)) {
                            selectSkinFromVariables(SKIN_SYMBOL_BASE + i);
                            return true;
                        }
                    }
                }
            }
            return true;
        }

        if (aiButtonBounds.contains(touchX, touchY)) {
            if (aiRequestedListener != null) aiRequestedListener.onAiRequested();
            invalidate();
            performClick();
            return true;
        }

        if (miniGameButtonBounds.contains(touchX, touchY)) {
            miniGameScreen = MINI_GAME_SCREEN_MENU;
            miniGamePanelOpen = true;
            invalidate();
            performClick();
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

    private void selectSkinFromVariables(int selectedSkin) {
        setSkin(selectedSkin);
        variablesPanelOpen = false;
        settingsPanelOpen = true;
        if (skinSelectedListener != null) {
            skinSelectedListener.onSkinSelected(skin);
        }
        invalidate();
        performClick();
    }

    private boolean isInsideLogo(float touchX, float touchY) {
        float hitSlop = dp(2f);
        return touchX >= renderX - hitSlop
                && touchX <= renderX + logoWidth + hitSlop
                && touchY >= renderY - hitSlop
                && touchY <= renderY + logoHeight + hitSlop;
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

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (miniGamePanelOpen && miniGameScreen == MINI_GAME_SCREEN_STACKING
                && (keyCode == KeyEvent.KEYCODE_SPACE
                || keyCode == KeyEvent.KEYCODE_ENTER)) {
            stackingGame.dropOrRestart();
            invalidate();
            return true;
        }
        return super.onKeyDown(keyCode, event);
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

        if (selectedModule == MODULE_LINUX) {
            DvdMotionState step = linuxDvdModule.step(
                    x, y, velocityX, velocityY, maxX, maxY, animationAreaTop, deltaSeconds);
            applyEngineStep(step, false);
            return;
        }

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
        stackingGame.release();
        if (mediaEmojiBitmap != null) {
            mediaEmojiBitmap.recycle();
            mediaEmojiBitmap = null;
            mediaEmojiBitmapSkin = -1;
            mediaEmojiFilterHue = Float.NaN;
            mediaEmojiPaint.setColorFilter(null);
        }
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

    private void changeLogoColorFromTouch() {
        // A deliberate tap is an explicit color command, so it is immediate and
        // does not depend on the automatic-collision color setting or cooldown.
        pendingLogoColorChange = false;
        lastColorChangeUptimeMs = System.nanoTime() / 1_000_000L;
        applyLogoColor(nextDistinctLogoColor());
    }

    private int nextDistinctLogoColor() {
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
        return generatedColor;
    }

    private void applyLogoColor(int color) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        lastLogoHue = hsv[0];
        logoColor = color;
        if (selectedModule == MODULE_MISTER_DVD) {
            misterModule.setManualColor(logoColor);
        }
        if (logo != null) {
            logo.setTint(logoColor);
        }
        logoTextPaint.setColor(logoColor);
        // Invalidate the cached emoji tint so every skin picks up the new color.
        mediaEmojiFilterHue = Float.NaN;
        invalidate();
    }

    private void applyPendingLogoColorChange() {
        if (!pendingLogoColorChange || !autoColorsEnabled) {
            return;
        }

        // Automatic collision colors keep their rate limit. A direct touch tap
        // bypasses it, since the user expects an immediate visual response.
        long now = System.nanoTime() / 1_000_000L;
        if (lastColorChangeUptimeMs != 0L
                && now - lastColorChangeUptimeMs < MIN_COLOR_CHANGE_INTERVAL_MS) {
            return;
        }

        pendingLogoColorChange = false;
        lastColorChangeUptimeMs = now;
        applyLogoColor(nextDistinctLogoColor());
    }

    private static float hueDistance(float first, float second) {
        float difference = Math.abs(first - second) % 360f;
        return Math.min(difference, 360f - difference);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(value, max));
    }
}
