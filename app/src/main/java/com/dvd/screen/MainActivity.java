package com.dvd.screen;

import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Point;
import android.os.Build;
import android.os.Bundle;
import android.view.Display;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

public final class MainActivity extends Activity {
    private static final int REQUIRED_STABLE_FRAMES = 4;
    private static final long ORIENTATION_HINT_DELAY_MS = 2500L;

    private FrameLayout root;
    private TextView orientationHint;
    private boolean animationStarted;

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

        // The manifest owns the fixed landscape request. Do not issue a second,
        // sensor-dependent orientation request during Activity creation.
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        setContentView(root);
        applyImmersiveMode();

        final FrameLayout launchRoot = root;
        launchRoot.postOnAnimation(() -> waitForLandscapeSurface(
                launchRoot, 0, 0, 0));

        launchRoot.postDelayed(() -> {
            if (!animationStarted && launchRoot == root && !isFinishing()) {
                showOrientationHint(launchRoot);
            }
        }, ORIENTATION_HINT_DELAY_MS);
    }

    private void waitForLandscapeSurface(
            FrameLayout launchRoot, int previousWidth, int previousHeight, int stableFrames) {
        if (isFinishing() || launchRoot != root || animationStarted) {
            return;
        }

        int width = launchRoot.getWidth();
        int height = launchRoot.getHeight();
        boolean landscapeReady = isActuallyLandscape(launchRoot, width, height);

        if (!landscapeReady) {
            launchRoot.postOnAnimation(
                    () -> waitForLandscapeSurface(launchRoot, 0, 0, 0));
            return;
        }

        int nextStableFrames = (width == previousWidth && height == previousHeight)
                ? stableFrames + 1 : 1;

        if (nextStableFrames >= REQUIRED_STABLE_FRAMES) {
            startAnimation(launchRoot);
            return;
        }

        final int framesForNextCheck = nextStableFrames;
        launchRoot.postOnAnimation(
                () -> waitForLandscapeSurface(
                        launchRoot, width, height, framesForNextCheck));
    }

    private boolean isActuallyLandscape(View view, int width, int height) {
        if (width <= height
                || getResources().getConfiguration().orientation
                != Configuration.ORIENTATION_LANDSCAPE) {
            return false;
        }

        Display display = getWindowManager().getDefaultDisplay();
        int rotation = display.getRotation();
        boolean displayRotatedSideways =
                rotation == SurfaceRotation.ROTATION_90
                        || rotation == SurfaceRotation.ROTATION_270;

        Point realDisplaySize = new Point();
        display.getRealSize(realDisplaySize);
        boolean naturallyLandscapeDisplay =
                realDisplaySize.x > realDisplaySize.y;

        // On a portrait-natural phone the display must really reach 90/270
        // degrees. The second condition also supports devices whose natural
        // orientation is landscape.
        return displayRotatedSideways || naturallyLandscapeDisplay;
    }

    private void showOrientationHint(FrameLayout launchRoot) {
        if (animationStarted || orientationHint != null || launchRoot != root) {
            return;
        }

        orientationHint = new TextView(this);
        orientationHint.setText("Coloque o telefone na horizontal para iniciar");
        orientationHint.setTextColor(Color.WHITE);
        orientationHint.setTextSize(15f);
        orientationHint.setGravity(android.view.Gravity.CENTER);
        orientationHint.setPadding(dp(24), dp(18), dp(24), dp(18));
        orientationHint.setBackgroundColor(Color.rgb(18, 18, 18));

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.CENTER
        );
        params.setMargins(dp(28), 0, dp(28), 0);
        launchRoot.addView(orientationHint, params);
    }

    private void startAnimation(FrameLayout launchRoot) {
        if (animationStarted || launchRoot != root) {
            return;
        }
        animationStarted = true;

        if (orientationHint != null) {
            launchRoot.removeView(orientationHint);
            orientationHint = null;
        }

        DvdBounceView animation = new DvdBounceView(this);
        launchRoot.addView(animation, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        applyImmersiveMode();
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            applyImmersiveMode();
        }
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

    private static final class SurfaceRotation {
        static final int ROTATION_90 = 1;
        static final int ROTATION_270 = 3;

        private SurfaceRotation() {}
    }
}
