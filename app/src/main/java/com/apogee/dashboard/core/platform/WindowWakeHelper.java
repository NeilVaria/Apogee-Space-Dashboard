package com.apogee.dashboard.core.platform;

import android.view.Window;
import android.view.WindowManager;

/**
 * Manages foreground-only FLAG_KEEP_SCREEN_ON and app-window-only brightness presets (R07, R08).
 * Restores normal display timeout and system brightness whenever APOGEE leaves foreground or exits.
 */
public final class WindowWakeHelper {
    private WindowWakeHelper() {
    }

    public static float targetWindowBrightness(DisplayBrightnessPreset preset) {
        if (preset == null || preset == DisplayBrightnessPreset.NORMAL) {
            return WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        }
        return preset.getWindowBrightness();
    }

    public static void applyForegroundWindowState(
            Window window, boolean keepAwake, DisplayBrightnessPreset preset) {
        if (window == null) {
            return;
        }
        if (keepAwake) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        WindowManager.LayoutParams params = window.getAttributes();
        float targetBrightness = targetWindowBrightness(preset);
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
