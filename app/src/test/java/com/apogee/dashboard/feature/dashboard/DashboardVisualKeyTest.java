package com.apogee.dashboard.feature.dashboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import com.apogee.dashboard.core.domain.DashboardEvaluation;
import com.apogee.dashboard.core.domain.DisplayCategory;
import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchPrecision;
import com.apogee.dashboard.core.domain.LaunchSelector;
import com.apogee.dashboard.core.domain.LaunchSnapshot;
import com.apogee.dashboard.core.domain.LaunchStatus;
import java.util.Collections;
import org.junit.Test;

/**
 * Regression tests for DashboardController visual-key invalidation on tick transitions.
 */
public final class DashboardVisualKeyTest {
    @Test
    public void visualKeyChangesAcross24HourVeryStaleBoundary() {
        long fetchedAt = 1_798_000_000_000L;
        Launch launch = new Launch(
                "m-stale",
                "Aurora Relay Stale",
                "SpaceX",
                "Falcon 9",
                "SLC-40",
                "Florida, USA",
                null,
                null,
                null,
                fetchedAt + 48L * 60L * 60_000L,
                null,
                null,
                null,
                LaunchPrecision.EXACT,
                LaunchStatus.SCHEDULED,
                null);
        LaunchSnapshot snapshot = new LaunchSnapshot(
                LaunchSnapshot.SCHEMA_VERSION_1,
                fetchedAt,
                "LL2",
                false,
                true,
                false,
                null,
                null,
                Collections.singletonList(launch));

        long atExactly24Hours = fetchedAt + LaunchSelector.VERY_STALE_THRESHOLD_MS;
        long justPast24Hours = atExactly24Hours + 1_000L;

        DashboardEvaluation staleEval = LaunchSelector.evaluate(snapshot, atExactly24Hours);
        DashboardEvaluation veryStaleEval = LaunchSelector.evaluate(snapshot, justPast24Hours);

        assertEquals(DisplayCategory.STALE, staleEval.getDisplayCategory());
        assertEquals(DisplayCategory.STALE, veryStaleEval.getDisplayCategory());
        assertTrue(staleEval.isStale());
        assertFalse(staleEval.isVeryStale());
        assertTrue(veryStaleEval.isStale());
        assertTrue(veryStaleEval.isVeryStale());

        String keyBefore = DashboardController.buildVisualKey(snapshot, staleEval);
        String keyAfter = DashboardController.buildVisualKey(snapshot, veryStaleEval);
        assertNotEquals(
                "Visual key must change when transitioning from stale (<=24h) to very stale (>24h)",
                keyBefore,
                keyAfter);
    }

    @Test
    public void visualKeyRemainsStableWithinSameStaleBand() {
        long fetchedAt = 1_798_000_000_000L;
        Launch launch = new Launch(
                "m-stale-2",
                "Aurora Relay Stale",
                "SpaceX",
                "Falcon 9",
                "SLC-40",
                "Florida, USA",
                null,
                null,
                null,
                fetchedAt + 48L * 60L * 60_000L,
                null,
                null,
                null,
                LaunchPrecision.EXACT,
                LaunchStatus.SCHEDULED,
                null);
        LaunchSnapshot snapshot = new LaunchSnapshot(
                LaunchSnapshot.SCHEMA_VERSION_1,
                fetchedAt,
                "LL2",
                false,
                true,
                false,
                null,
                null,
                Collections.singletonList(launch));

        DashboardEvaluation t1 = LaunchSelector.evaluate(snapshot, fetchedAt + 31L * 60_000L);
        DashboardEvaluation t2 = LaunchSelector.evaluate(snapshot, fetchedAt + 32L * 60_000L);

        assertEquals(
                DashboardController.buildVisualKey(snapshot, t1),
                DashboardController.buildVisualKey(snapshot, t2));
    }

    @Test
    public void visualKeyInvalidatesAtCountdownZeroPassedNetBoundaryWithoutInferringOutcome() {
        long fetchedAt = 1_798_000_000_000L;
        long netUtc = fetchedAt + 60_000L;
        Launch launch = new Launch(
                "m-zero", "Zero Transition", "SpaceX", "Falcon 9", "SLC-40", "Florida",
                null, null, null, netUtc, null, null, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, "Go");
        LaunchSnapshot snapshot = new LaunchSnapshot(
                LaunchSnapshot.SCHEMA_VERSION_1, fetchedAt, "LL2", false, false, false,
                null, null, Collections.singletonList(launch));

        DashboardEvaluation oneSecBefore = LaunchSelector.evaluate(snapshot, netUtc - 1_000L);
        DashboardEvaluation atZero = LaunchSelector.evaluate(snapshot, netUtc);

        assertEquals(DisplayCategory.COUNTDOWN, oneSecBefore.getDisplayCategory());
        assertEquals(Long.valueOf(1L), oneSecBefore.getCountdownSeconds());
        assertEquals(DisplayCategory.AWAITING_UPDATE, atZero.getDisplayCategory());
        org.junit.Assert.assertNull(atZero.getCountdownSeconds());
        assertNotEquals(
                DashboardController.buildVisualKey(snapshot, oneSecBefore),
                DashboardController.buildVisualKey(snapshot, atZero));
    }

    @Test
    public void detectsPageCapCoverageAt20LaunchesAndInvalidatesOnPartialFlag() {
        long fetchedAt = 1_798_000_000_000L;
        java.util.List<Launch> launches = new java.util.ArrayList<>();
        for (int i = 0; i < 19; i++) {
            launches.add(new Launch(
                    "id-" + i, "Mission " + i, "SpaceX", "Falcon 9", null, null, null, null, null,
                    fetchedAt + (i + 1) * 3_600_000L, null, null, null,
                    LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, null));
        }
        LaunchSnapshot snap19 = new LaunchSnapshot(
                1, fetchedAt, "LL2", false, false, false, null, null, launches);
        assertFalse(DashboardController.isPageCapExhausted(snap19));

        launches.add(new Launch(
                "id-19", "Mission 19", "SpaceX", "Falcon 9", null, null, null, null, null,
                fetchedAt + 20 * 3_600_000L, null, null, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, null));
        LaunchSnapshot snap20 = new LaunchSnapshot(
                1, fetchedAt, "LL2", false, false, false, null, null, launches);
        LaunchSnapshot snap20Partial = new LaunchSnapshot(
                1, fetchedAt, "LL2", true, false, false, null, null, launches);

        assertTrue(DashboardController.isPageCapExhausted(snap20));
        assertNotEquals(
                DashboardController.buildVisualKey(snap20, LaunchSelector.evaluate(snap20, fetchedAt + 1_000L)),
                DashboardController.buildVisualKey(snap20Partial, LaunchSelector.evaluate(snap20Partial, fetchedAt + 1_000L)));
    }

    @Test
    public void adaptsHeroTitleAndSubtitleLineCapsForLargeFontAccessibility() {
        assertFalse(DashboardController.isLargeFontScale(1.0f));
        assertFalse(DashboardController.isLargeFontScale(1.3f));
        assertEquals(3, DashboardController.heroTitleMaxLinesForFontScale(1.0f));
        assertEquals(2, DashboardController.heroSubtitleMaxLinesForFontScale(1.0f));

        assertTrue(DashboardController.isLargeFontScale(1.5f));
        assertTrue(DashboardController.isLargeFontScale(2.0f));
        assertEquals(1, DashboardController.heroTitleMaxLinesForFontScale(2.0f));
        assertEquals(1, DashboardController.heroSubtitleMaxLinesForFontScale(2.0f));
    }
}
