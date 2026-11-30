package com.dvd.screen;

import android.app.Activity;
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

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private FrameLayout root;
    private DvdBounceView dvdView;
    private boolean activityResumed;
    private boolean windowFocused;
    private boolean unlockCheckScheduled;
    private Runnable unlockCheck;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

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

        // The DVD logo is rendered immediately, but remains completely still
        // while Android opens the Activity and settles its final layout.
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        dvdView = new DvdBounceView(this);
        dvdView.lockAnimation();
        root.addView(dvdView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        setContentView(root);
        applyImmersiveMode();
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
