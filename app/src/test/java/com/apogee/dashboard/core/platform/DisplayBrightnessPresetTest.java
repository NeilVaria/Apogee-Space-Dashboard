package com.apogee.dashboard.core.platform;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Verifies app-window brightness preset values and legacy night_dim upgrade migration (R08, T12).
 */
public final class DisplayBrightnessPresetTest {
    @Test
    public void mapsPresetsToExpectedAppWindowBrightnessValues() {
        assertEquals(DisplayBrightnessPreset.SYSTEM_DEFAULT_BRIGHTNESS,
                DisplayBrightnessPreset.NORMAL.getWindowBrightness(), 0.0001f);
        assertFalse(DisplayBrightnessPreset.NORMAL.isDimmed());

        assertEquals(0.35f, DisplayBrightnessPreset.DIM.getWindowBrightness(), 0.0001f);
        assertTrue(DisplayBrightnessPreset.DIM.isDimmed());

        assertEquals(0.15f, DisplayBrightnessPreset.NIGHT.getWindowBrightness(), 0.0001f);
        assertTrue(DisplayBrightnessPreset.NIGHT.isDimmed());
    }

    @Test
    public void resolvesPersistedKeysAndMigratesLegacyNightDimPreference() {
        assertEquals(DisplayBrightnessPreset.NORMAL, DisplayBrightnessPreset.fromKey("normal", true));
        assertEquals(DisplayBrightnessPreset.DIM, DisplayBrightnessPreset.fromKey("dim", false));
        assertEquals(DisplayBrightnessPreset.NIGHT, DisplayBrightnessPreset.fromKey("night", false));

        // Legacy upgrade from B02A–B06 boolean night_dim when preset key not yet stored
        assertEquals(DisplayBrightnessPreset.NIGHT, DisplayBrightnessPreset.fromKey(null, true));
        assertEquals(DisplayBrightnessPreset.NORMAL, DisplayBrightnessPreset.fromKey(null, false));

        // Unknown/corrupt persisted key falls back safely
        assertEquals(DisplayBrightnessPreset.NORMAL, DisplayBrightnessPreset.fromKey("unknown", false));
        assertEquals(DisplayBrightnessPreset.NIGHT, DisplayBrightnessPreset.fromKey("unknown", true));
    }
}
