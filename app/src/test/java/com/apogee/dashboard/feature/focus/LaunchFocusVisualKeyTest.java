package com.apogee.dashboard.feature.focus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import com.apogee.dashboard.core.domain.DashboardEvaluation;
import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchPrecision;
import com.apogee.dashboard.core.domain.LaunchSelector;
import com.apogee.dashboard.core.domain.LaunchSnapshot;
import com.apogee.dashboard.core.domain.LaunchStatus;
import java.util.Collections;
import org.junit.Test;

/**
 * Verifies Launch Focus 1 Hz visual-key stability (no bulk rebind on normal ticks)
 * and large-font line-cap ergonomics (R10, T08, T16).
 */
public final class LaunchFocusVisualKeyTest {
    private static final long BASE_NOW = 1_798_040_000_000L;

    @Test
    public void visualKeyRemainsStableAcrossNormalCountdownTicksAndChangesOnEligibilityLoss() {
        Launch launch = new Launch(
                "m-focus", "Starlink Group 15", "SpaceX", "Falcon 9", "SLC-40", "Florida",
                null, null, null, BASE_NOW + 20L * 60_000L, null, null, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, "Go for Launch");
        LaunchSnapshot snapshot = new LaunchSnapshot(
                1, BASE_NOW - 2L * 60_000L, "LL2", false, false, false, null, null,
                Collections.singletonList(launch));

        DashboardEvaluation evalT0 = LaunchSelector.evaluate(snapshot, BASE_NOW);
        DashboardEvaluation evalT1 = LaunchSelector.evaluate(snapshot, BASE_NOW + 1_000L);
        assertTrue(evalT0.isFocusEligible());
        assertEquals(
                LaunchFocusController.buildVisualKey(snapshot, evalT0),
                LaunchFocusController.buildVisualKey(snapshot, evalT1));

        // Crossing past NET loses focus eligibility and changes the visual key immediately
        DashboardEvaluation evalPastNet = LaunchSelector.evaluate(snapshot, BASE_NOW + 21L * 60_000L);
        assertNotEquals(
                LaunchFocusController.buildVisualKey(snapshot, evalT0),
                LaunchFocusController.buildVisualKey(snapshot, evalPastNet));
    }

    @Test
    public void compactsFocusTitleMaxLinesAtLargeFontScales() {
        assertEquals(2, LaunchFocusController.titleMaxLinesForFontScale(1.0f));
        assertEquals(2, LaunchFocusController.titleMaxLinesForFontScale(1.3f));
        assertEquals(1, LaunchFocusController.titleMaxLinesForFontScale(1.5f));
        assertEquals(1, LaunchFocusController.titleMaxLinesForFontScale(2.0f));
    }
}
