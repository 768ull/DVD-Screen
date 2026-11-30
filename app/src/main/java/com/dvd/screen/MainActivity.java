package com.dvd.screen;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

public final class MainActivity extends Activity {
    private static final long STARTUP_FREEZE_MS = 1600L;
    private static final int REQUIRED_STABLE_FRAMES = 8;
    private static final String PREFS_NAME = "dvd_screen_settings";
    private static final String PREF_LOGO_SKIN = "logo_skin";

    private static final String[] LOGO_SKINS = {
            "DVD Video — logotipo com VIDEO no disco",
            "DVD Clássico — DVD com disco e furo central",
            "DVD Video (Alt) — VIDEO separado abaixo do disco"
    };

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private LinearLayout root;
    private DvdBounceView dvdView;
    private SharedPreferences preferences;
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

        // A regular Android layout: animated area plus a fixed native control row.
        // "Variáveis" is a real native Button, not a floating bubble.
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);

        dvdView = new DvdBounceView(this);
        int savedSkin = preferences.getInt(PREF_LOGO_SKIN, DvdBounceView.SKIN_DVD_VIDEO);
        dvdView.setSkin(savedSkin);
        dvdView.lockAnimation();

        LinearLayout.LayoutParams animationParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        );
        root.addView(dvdView, animationParams);

        FrameLayout controlsRow = new FrameLayout(this);
        controlsRow.setBackgroundColor(Color.BLACK);
        Button variablesButton = new Button(this);
        variablesButton.setText("Variáveis");
        variablesButton.setAllCaps(false);
        variablesButton.setTextColor(Color.rgb(22, 139, 255));
        variablesButton.setContentDescription("Escolher a aparência do logotipo DVD");
        variablesButton.setOnClickListener(view -> showVariablesDialog());

        FrameLayout.LayoutParams buttonParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
        );
        controlsRow.addView(variablesButton, buttonParams);

        int buttonRowHeight = dp(56);
        root.addView(controlsRow, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, buttonRowHeight
        ));

        setContentView(root);
        applyImmersiveMode();
    }

    private void showVariablesDialog() {
        int selectedSkin = dvdView.getSkin();
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Variáveis do logotipo DVD")
                .setSingleChoiceItems(LOGO_SKINS, selectedSkin, (popup, which) -> {
                    dvdView.setSkin(which);
                    preferences.edit().putInt(PREF_LOGO_SKIN, which).apply();
                    popup.dismiss();
                })
                .setNegativeButton("Fechar", null)
                .create();
        dialog.show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        activityResumed = true;
        if (dvdView != null) {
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
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        windowFocused = hasFocus;

        if (hasFocus) {
            applyImmersiveMode();
            scheduleUnlockWhenFullyEntered();
        } else {
            cancelUnlockCheck();
            if (dvdView != null) {
                dvdView.lockAnimation();
            }
        }
    }

    private void scheduleUnlockWhenFullyEntered() {
        if (!activityResumed || !windowFocused || root == null || dvdView == null
                || unlockCheckScheduled || dvdView.isAnimationUnlocked()) {
            return;
        }

        unlockCheckScheduled = true;
        final int[] lastSize = new int[] {-1, -1};
        final int[] stableFrames = new int[] {0};

        unlockCheck = new Runnable() {
            @Override
            public void run() {
                if (!activityResumed || !windowFocused || isFinishing()
                        || root == null || dvdView == null) {
                    unlockCheckScheduled = false;
                    unlockCheck = null;
                    return;
                }

                int width = root.getWidth();
                int height = root.getHeight();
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

                root.postOnAnimation(this);
            }
        };

        mainHandler.postDelayed(unlockCheck, STARTUP_FREEZE_MS);
    }

    private void cancelUnlockCheck() {
        if (unlockCheck != null) {
            mainHandler.removeCallbacks(unlockCheck);
            if (root != null) {
                root.removeCallbacks(unlockCheck);
            }
        }
        unlockCheck = null;
        unlockCheckScheduled = false;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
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
