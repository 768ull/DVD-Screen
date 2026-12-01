package com.dvd.screen;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;

public final class MainActivity extends Activity {
    private static final long STARTUP_FREEZE_MS = 1600L;
    private static final int REQUIRED_STABLE_FRAMES = 8;
    private static final String PREFS_NAME = "dvd_screen_settings";
    private static final String PREF_LOGO_SKIN = "logo_skin";
    private static final String PREF_BOUNCE_SCORE = "bounce_score";
    private static final String PREF_BOUNCE_SOUND_ENABLED = "bounce_sound_enabled";
    private static final String PREF_INTERACTIVE_SCORE = "interactive_score";
    private static final String PREF_INTERACTIVE_MODE_ENABLED = "interactive_mode_enabled";
    private static final String PREF_TOUCH_COLOR_ENABLED = "touch_color_enabled";
    private static final String PREF_AUTO_COLORS_ENABLED = "auto_colors_enabled";
    private static final String PREF_FLOATING_MODE_ENABLED = "floating_mode_enabled";
    private static final String PREF_GRAVITY_THROW_ENABLED = "gravity_throw_enabled";
    private static final String PREF_ACTIVE_MODULE = "active_dvd_module";

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private DvdBounceView dvdView;
    private BrickBreakerView brickBreakerView;
    private FrameLayout contentRoot;
    private SharedPreferences preferences;
    private boolean brickBreakerVisible;
    private boolean activityResumed;
    private boolean windowFocused;
    private boolean unlockCheckScheduled;
    private Runnable unlockCheck;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        preferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        Window window = getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        window.setStatusBarColor(Color.BLACK);
        window.setNavigationBarColor(Color.BLACK);
        window.getDecorView().setBackgroundColor(Color.BLACK);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams attributes = window.getAttributes();
            attributes.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            window.setAttributes(attributes);
        }

        // All app content, including the Variáveis button and its skin selector,
        // is drawn by this app-owned custom View. No Android system Button or Dialog.
        dvdView = new DvdBounceView(this);
        brickBreakerView = new BrickBreakerView(this);
        brickBreakerView.setSoundEnabled(
                preferences.getBoolean(PREF_BOUNCE_SOUND_ENABLED, true));
        brickBreakerView.setOnExitListener(this::hideBrickBreaker);
        dvdView.setOnBrickBreakerRequestedListener(this::showBrickBreaker);
        dvdView.setSkin(preferences.getInt(
                PREF_LOGO_SKIN, DvdBounceView.SKIN_DVD_VIDEO));
        dvdView.setSelectedModule(
                preferences.getInt(PREF_ACTIVE_MODULE, DvdBounceView.MODULE_STANDARD));
        dvdView.setOnModuleSelectedListener(moduleId ->
                preferences.edit().putInt(PREF_ACTIVE_MODULE, moduleId).apply());
        dvdView.setOnSkinSelectedListener(skin ->
                preferences.edit().putInt(PREF_LOGO_SKIN, skin).apply());
        dvdView.setScore(preferences.getInt(PREF_BOUNCE_SCORE, 0));
        dvdView.setOnScoreChangedListener(score ->
                preferences.edit().putInt(PREF_BOUNCE_SCORE, score).apply());
        dvdView.setSoundEnabled(preferences.getBoolean(PREF_BOUNCE_SOUND_ENABLED, true));
        dvdView.setOnSoundEnabledChangedListener(enabled -> {
            preferences.edit().putBoolean(PREF_BOUNCE_SOUND_ENABLED, enabled).apply();
            brickBreakerView.setSoundEnabled(enabled);
        });
        dvdView.setInteractiveScore(preferences.getInt(PREF_INTERACTIVE_SCORE, 0));
        dvdView.setOnInteractiveScoreChangedListener(score ->
                preferences.edit().putInt(PREF_INTERACTIVE_SCORE, score).apply());
        dvdView.setInteractiveModeEnabled(
                preferences.getBoolean(PREF_INTERACTIVE_MODE_ENABLED, false));
        dvdView.setGravityThrowEnabled(
                preferences.getBoolean(PREF_GRAVITY_THROW_ENABLED, false));
        dvdView.setFloatingModeEnabled(
                preferences.getBoolean(PREF_FLOATING_MODE_ENABLED, false));
        dvdView.setTouchColorEnabled(
                preferences.getBoolean(PREF_TOUCH_COLOR_ENABLED, false));
        dvdView.setAutoColorsEnabled(
                preferences.getBoolean(PREF_AUTO_COLORS_ENABLED, true));
        dvdView.setOnInteractiveOptionChangedListener((option, enabled) -> {
            if (option == DvdBounceView.INTERACTIVE_OPTION_MODE) {
                preferences.edit().putBoolean(PREF_INTERACTIVE_MODE_ENABLED, enabled).apply();
            } else if (option == DvdBounceView.INTERACTIVE_OPTION_TOUCH_COLOR) {
                preferences.edit().putBoolean(PREF_TOUCH_COLOR_ENABLED, enabled).apply();
            } else if (option == DvdBounceView.INTERACTIVE_OPTION_AUTO_COLORS) {
                preferences.edit().putBoolean(PREF_AUTO_COLORS_ENABLED, enabled).apply();
            } else if (option == DvdBounceView.INTERACTIVE_OPTION_FLOATING) {
                preferences.edit().putBoolean(PREF_FLOATING_MODE_ENABLED, enabled).apply();
            } else if (option == DvdBounceView.INTERACTIVE_OPTION_GRAVITY_THROW) {
                preferences.edit().putBoolean(PREF_GRAVITY_THROW_ENABLED, enabled).apply();
            }
        });
        dvdView.lockAnimation();

        contentRoot = new FrameLayout(this);
        contentRoot.setBackgroundColor(Color.BLACK);
        contentRoot.addView(dvdView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        brickBreakerView.setVisibility(View.GONE);
        contentRoot.addView(brickBreakerView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(contentRoot);
        applyImmersiveMode();
    }

    @Override
    protected void onResume() {
        super.onResume();
        activityResumed = true;
        if (brickBreakerVisible && brickBreakerView != null) {
            brickBreakerView.setActive(true);
        } else if (dvdView != null) {
            dvdView.lockAnimation();
        }
        scheduleUnlockWhenFullyEntered();
    }

    @Override
    protected void onPause() {
        activityResumed = false;
        cancelUnlockCheck();
        if (dvdView != null) {
            dvdView.lockAnimation();
        }
        if (brickBreakerView != null) {
            brickBreakerView.setActive(false);
        }
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        windowFocused = hasFocus;

        if (hasFocus) {
            applyImmersiveMode();
            if (brickBreakerVisible && brickBreakerView != null) {
                brickBreakerView.setActive(true);
            } else {
                scheduleUnlockWhenFullyEntered();
            }
        } else {
            cancelUnlockCheck();
            if (dvdView != null) {
                dvdView.lockAnimation();
            }
            if (brickBreakerView != null) {
                brickBreakerView.setActive(false);
            }
        }
    }

    private void scheduleUnlockWhenFullyEntered() {
        if (!activityResumed || !windowFocused || dvdView == null || brickBreakerVisible
                || unlockCheckScheduled || dvdView.isAnimationUnlocked()) {
            return;
        }

        unlockCheckScheduled = true;
        final int[] lastSize = new int[] {-1, -1};
        final int[] stableFrames = new int[] {0};

        unlockCheck = new Runnable() {
            @Override
            public void run() {
                if (!activityResumed || !windowFocused || isFinishing() || dvdView == null) {
                    unlockCheckScheduled = false;
                    unlockCheck = null;
                    return;
                }

                int width = dvdView.getWidth();
                int height = dvdView.getHeight();
                if (width > 0 && height > 0
                        && width == lastSize[0] && height == lastSize[1]) {
                    stableFrames[0]++;
                } else {
                    stableFrames[0] = 0;
                    lastSize[0] = width;
                    lastSize[1] = height;
                }

                if (stableFrames[0] >= REQUIRED_STABLE_FRAMES) {
                    unlockCheckScheduled = false;
                    unlockCheck = null;
                    dvdView.unlockAnimation();
                    return;
                }

                dvdView.postOnAnimation(this);
            }
        };

        mainHandler.postDelayed(unlockCheck, STARTUP_FREEZE_MS);
    }

    private void cancelUnlockCheck() {
        if (unlockCheck != null) {
            mainHandler.removeCallbacks(unlockCheck);
            if (dvdView != null) {
                dvdView.removeCallbacks(unlockCheck);
            }
        }
        unlockCheck = null;
        unlockCheckScheduled = false;
    }


    private void showBrickBreaker() {
        if (brickBreakerVisible || brickBreakerView == null || dvdView == null) {
            return;
        }
        brickBreakerVisible = true;
        cancelUnlockCheck();
        brickBreakerView.prepareForEntry();
        dvdView.lockAnimation();
        dvdView.setVisibility(View.GONE);
        brickBreakerView.setVisibility(View.VISIBLE);
        brickBreakerView.setActive(activityResumed && windowFocused);
        brickBreakerView.requestFocus();
    }

    private void hideBrickBreaker() {
        if (!brickBreakerVisible || brickBreakerView == null || dvdView == null) {
            return;
        }
        brickBreakerVisible = false;
        brickBreakerView.setActive(false);
        brickBreakerView.setVisibility(View.GONE);
        dvdView.setVisibility(View.VISIBLE);
        scheduleUnlockWhenFullyEntered();
    }

    @Override
    public void onBackPressed() {
        if (brickBreakerVisible) {
            hideBrickBreaker();
            return;
        }
        super.onBackPressed();
    }

    private void applyImmersiveMode() {
        Window window = getWindow();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                controller.hide(WindowInsets.Type.statusBars()
                        | WindowInsets.Type.navigationBars());
                controller.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
            return;
        }

        View decor = window.getDecorView();
        decor.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        );
    }
}
