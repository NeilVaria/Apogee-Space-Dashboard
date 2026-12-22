package com.apogee.dashboard.core.platform;

import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;

/**
 * Landscape immersive fullscreen helper with API 22 sticky-immersive flags and guarded
 * API 30+ WindowInsetsController handling, plus explicit exit-fullscreen restoration.
 */
public final class FullscreenHelper {
    @SuppressWarnings("deprecation")
    private static final int LEGACY_IMMERSIVE_FLAGS =
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;

    private FullscreenHelper() {
    }

    public static void applyImmersive(Window window, boolean immersive) {
        if (window == null) {
            return;
        }
        View decorView = window.getDecorView();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            applyApi30(window, immersive);
        } else {
            applyLegacy(decorView, immersive);
        }
    }

    @SuppressWarnings("deprecation")
    private static void applyLegacy(View decorView, boolean immersive) {
        if (immersive) {
            decorView.setSystemUiVisibility(LEGACY_IMMERSIVE_FLAGS);
        } else {
            decorView.setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
        }
    }

    private static void applyApi30(Window window, boolean immersive) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return;
        }
        WindowInsetsController controller = window.getInsetsController();
        if (controller == null) {
            return;
        }
        if (immersive) {
            controller.setSystemBarsBehavior(
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            controller.hide(WindowInsets.Type.systemBars());
        } else {
            controller.show(WindowInsets.Type.systemBars());
        }
    }
}
