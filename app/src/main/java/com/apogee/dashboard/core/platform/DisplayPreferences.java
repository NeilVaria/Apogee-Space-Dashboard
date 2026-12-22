package com.apogee.dashboard.core.platform;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Local SharedPreferences store for desk display preferences (keep-awake and night dimming).
 * Never writes persistent Android system settings.
 */
public final class DisplayPreferences {
    private static final String PREFS_NAME = "apogee_display_prefs";
    private static final String KEY_KEEP_AWAKE = "keep_awake";
    private static final String KEY_NIGHT_DIM = "night_dim";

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

    public boolean isNightDimEnabled() {
        return prefs.getBoolean(KEY_NIGHT_DIM, false);
    }

    public void setNightDimEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_NIGHT_DIM, enabled).apply();
    }
}
