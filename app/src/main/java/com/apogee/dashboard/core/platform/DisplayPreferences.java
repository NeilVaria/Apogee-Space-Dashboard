package com.apogee.dashboard.core.platform;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Local SharedPreferences store for desk display preferences (keep-awake, app-window brightness
 * preset, and immersive fullscreen). Never writes persistent Android system settings.
 */
public final class DisplayPreferences {
    private static final String PREFS_NAME = "apogee_display_prefs";
    private static final String KEY_KEEP_AWAKE = "keep_awake";
    private static final String KEY_NIGHT_DIM_LEGACY = "night_dim";
    private static final String KEY_BRIGHTNESS_PRESET = "brightness_preset";
    private static final String KEY_IMMERSIVE_ENABLED = "immersive_enabled";

    private final SharedPreferences prefs;

    public DisplayPreferences(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public boolean isKeepScreenAwake() {
        return prefs.getBoolean(KEY_KEEP_AWAKE, true);
    }

    public void setKeepScreenAwake(boolean enabled) {
        prefs.edit().putBoolean(KEY_KEEP_AWAKE, enabled).apply();
    }

    public DisplayBrightnessPreset getBrightnessPreset() {
        String key = prefs.getString(KEY_BRIGHTNESS_PRESET, null);
        boolean legacyNightDim = prefs.getBoolean(KEY_NIGHT_DIM_LEGACY, false);
        return DisplayBrightnessPreset.fromKey(key, legacyNightDim);
    }

    public void setBrightnessPreset(DisplayBrightnessPreset preset) {
        DisplayBrightnessPreset safe = preset != null ? preset : DisplayBrightnessPreset.NORMAL;
        prefs.edit()
                .putString(KEY_BRIGHTNESS_PRESET, safe.getPrefKey())
                .putBoolean(KEY_NIGHT_DIM_LEGACY, safe == DisplayBrightnessPreset.NIGHT)
                .apply();
    }

    public boolean isImmersiveEnabled() {
        return prefs.getBoolean(KEY_IMMERSIVE_ENABLED, true);
    }

    public void setImmersiveEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_IMMERSIVE_ENABLED, enabled).apply();
    }
}
