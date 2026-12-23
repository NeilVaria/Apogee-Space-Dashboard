package com.apogee.dashboard.core.platform;

/**
 * App-window-only brightness presets for desk operation (R08, T12).
 * Never modifies persistent Android system brightness settings.
 * Pure Java enum so brightness mapping and preference migration are JVM-testable.
 */
public enum DisplayBrightnessPreset {
    /** Defers to Android system brightness (WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE). */
    NORMAL("normal", -1.0f),
    /** Moderate desk dimming for low ambient room light. */
    DIM("dim", 0.35f),
    /** Deep night dimming for dark-room bedside/desk use. */
    NIGHT("night", 0.15f);

    public static final float SYSTEM_DEFAULT_BRIGHTNESS = -1.0f;

    private final String prefKey;
    private final float windowBrightness;

    DisplayBrightnessPreset(String prefKey, float windowBrightness) {
        this.prefKey = prefKey;
        this.windowBrightness = windowBrightness;
    }

    public String getPrefKey() {
        return prefKey;
    }

    public float getWindowBrightness() {
        return windowBrightness;
    }

    public boolean isDimmed() {
        return this != NORMAL;
    }

    /**
     * Resolves a persisted preference key, migrating legacy boolean night_dim cleanly on upgrade.
     */
    public static DisplayBrightnessPreset fromKey(String key, boolean legacyNightDim) {
        if (key != null) {
            for (DisplayBrightnessPreset preset : values()) {
                if (preset.prefKey.equals(key)) {
                    return preset;
                }
            }
        }
        return legacyNightDim ? NIGHT : NORMAL;
    }
}
