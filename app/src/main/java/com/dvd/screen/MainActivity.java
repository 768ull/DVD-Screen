package com.dvd.screen;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public final class MainActivity extends Activity {
    private static final int DVD_BLUE = Color.rgb(22, 139, 255);
    private static final int REQUIRED_STABLE_FRAMES = 3;

    private FrameLayout root;
    private boolean screenStarted;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Keep the requested landscape mode explicit before creating any app UI.
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);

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

        // Show only a black launch surface while Android completes the rotation.
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        setContentView(root);
        applyImmersiveMode();

        root.postOnAnimation(() -> waitForStableLandscape(root, 0, 0, 0));
    }

    private void waitForStableLandscape(
            FrameLayout launchRoot, int previousWidth, int previousHeight, int stableFrames) {
        if (isFinishing() || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1
                && isDestroyed()) || launchRoot != root || screenStarted) {
            return;
        }

        int width = launchRoot.getWidth();
        int height = launchRoot.getHeight();

        int nextStableFrames = 0;
        if (width > 0 && height > 0 && width > height
                && width == previousWidth && height == previousHeight) {
            nextStableFrames = stableFrames + 1;
        }

        if (nextStableFrames >= REQUIRED_STABLE_FRAMES) {
            showMainScreen(launchRoot);
            return;
        }

        // Do not draw the logo or controls into a portrait/intermediate layout.
        final int framesForNextCheck = nextStableFrames;
        launchRoot.postOnAnimation(
                () -> waitForStableLandscape(launchRoot, width, height, framesForNextCheck));
    }

    private void showMainScreen(FrameLayout launchRoot) {
        if (screenStarted || launchRoot != root) {
            return;
        }
        screenStarted = true;

        DvdBounceView animation = new DvdBounceView(this);
        launchRoot.addView(animation, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        Button versionsButton = new Button(this);
        versionsButton.setText("Versões");
        versionsButton.setAllCaps(false);
        versionsButton.setTextColor(DVD_BLUE);
        versionsButton.setTextSize(14f);
        versionsButton.setBackgroundTintList(
                ColorStateList.valueOf(Color.argb(225, 24, 29, 37))
        );
        versionsButton.setMinWidth(0);
        versionsButton.setMinimumWidth(0);
        versionsButton.setMinHeight(0);
        versionsButton.setMinimumHeight(0);
        versionsButton.setPadding(dp(18), dp(8), dp(18), dp(8));
        versionsButton.setElevation(dp(8));
        versionsButton.setContentDescription("Abrir informações e histórico de versões");
        versionsButton.setOnClickListener(view -> showVersionsDialog());

        FrameLayout.LayoutParams buttonParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END
        );
        buttonParams.setMargins(0, 0, dp(20), dp(20));
        launchRoot.addView(versionsButton, buttonParams);

        applyImmersiveMode();
    }

    private void showVersionsDialog() {
        String versionName = "desconhecida";
        long versionCode = 0L;

        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            if (info.versionName != null) {
                versionName = info.versionName;
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                versionCode = info.getLongVersionCode();
            } else {
                versionCode = info.versionCode;
            }
        } catch (Exception ignored) {
            // Keep the fallback values if package metadata cannot be read.
        }

        String details =
                "Versão instalada: " + versionName
                + "\nCódigo da versão: " + versionCode
                + "\n\nHistórico"
                + "\n• " + versionName + " — Botão nativo Versões e abertura estabilizada."
                + "\n• 1.6.0 — Ícone DVD azul com margens adaptativas."
                + "\n\nAs próximas versões serão exibidas aqui após a atualização do aplicativo.";

        TextView message = new TextView(this);
        message.setText(details);
        message.setTextColor(Color.DKGRAY);
        message.setTextSize(16f);
        message.setLineSpacing(dp(3), 1f);
        message.setPadding(dp(22), dp(8), dp(22), dp(8));

        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(message);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Versões do DVD Screen")
                .setView(scrollView)
                .setPositiveButton("Fechar", null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(DVD_BLUE);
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
}
