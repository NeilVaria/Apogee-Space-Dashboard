package com.apogee.dashboard.core.platform;

import android.view.Window;
import android.view.WindowManager;

/**
 * Manages foreground-only FLAG_KEEP_SCREEN_ON and app-window-only night dimming (R07, R08).
 * Restores normal display timeout and system brightness whenever APOGEE leaves foreground.
 */
public final class WindowWakeHelper {
    private static final float NIGHT_DIM_WINDOW_BRIGHTNESS = 0.22f;

    private WindowWakeHelper() {
    }

    public static void applyForegroundWindowState(
            Window window, boolean keepAwake, boolean nightDim) {
        if (window == null) {
            return;
        }
        if (keepAwake) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        WindowManager.LayoutParams params = window.getAttributes();
        float targetBrightness = nightDim
                ? NIGHT_DIM_WINDOW_BRIGHTNESS
                : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        if (params.screenBrightness != targetBrightness) {
            params.screenBrightness = targetBrightness;
            window.setAttributes(params);
        }
    }

    public static void releaseWindowOverrides(Window window) {
        if (window == null) {
            return;
        }
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowManager.LayoutParams params = window.getAttributes();
        if (params.screenBrightness != WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE) {
            params.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
            window.setAttributes(params);
        }
    }
}
