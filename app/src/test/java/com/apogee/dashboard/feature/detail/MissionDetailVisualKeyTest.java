package com.apogee.dashboard.feature.detail;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import com.apogee.dashboard.core.domain.DashboardEvaluation;
import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchPrecision;
import com.apogee.dashboard.core.domain.LaunchSelector;
import com.apogee.dashboard.core.domain.LaunchSnapshot;
import com.apogee.dashboard.core.domain.LaunchStatus;
import java.util.Collections;
import org.junit.Test;

/**
 * B06-01 regression tests verifying that MissionDetailController visual keys invalidate
 * on 1 Hz ticks when crossing NET, 30m stale, 24h very-stale, or clock-rollback boundaries,
 * while remaining stable on normal ticks.
 */
public final class MissionDetailVisualKeyTest {
    private static final long FETCHED_AT = 1_798_000_000_000L;

    @Test
    public void visualKeyInvalidatesWhenOpenMissionCrossesNet() {
        long netUtc = FETCHED_AT + 120_000L;
        Launch launch = new Launch(
                "m-net", "Falcon 9 | Mission", "SpaceX", "Falcon 9", "SLC-40", "Florida",
                null, null, null, netUtc, netUtc, netUtc, FETCHED_AT - 60_000L,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, "Go for Launch");
        LaunchSnapshot snap = new LaunchSnapshot(
                1, FETCHED_AT, "LL2", false, false, false, null, null,
                Collections.singletonList(launch));

        DashboardEvaluation beforeNet = LaunchSelector.evaluate(snap, netUtc - 1_000L);
        DashboardEvaluation atNet = LaunchSelector.evaluate(snap, netUtc);

        String keyBefore = MissionDetailController.buildVisualKey(
                launch, false, null, beforeNet, netUtc - 1_000L);
        String keySameBand = MissionDetailController.buildVisualKey(
                launch, false, null, LaunchSelector.evaluate(snap, netUtc - 2_000L), netUtc - 2_000L);
        String keyAtNet = MissionDetailController.buildVisualKey(
                launch, false, null, atNet, netUtc);

        assertEquals("Normal 1 Hz ticks before NET must not rebind detail", keySameBand, keyBefore);
        assertNotEquals("Crossing NET while detail is open must invalidate detail visual key",
                keyBefore, keyAtNet);
    }

    @Test
    public void visualKeyInvalidatesAcrossStaleVeryStaleAndClockRollbackBoundaries() {
        long netUtc = FETCHED_AT + 48L * 60L * 60_000L;
        Launch launch = new Launch(
                "m-stale", "Electron | Mission", "Rocket Lab", "Electron", "LC-1B", "NZ",
                null, null, null, netUtc, null, null, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, "Go");
        LaunchSnapshot snap = new LaunchSnapshot(
                1, FETCHED_AT, "LL2", false, false, false, null, null,
                Collections.singletonList(launch));

        long freshTime = FETCHED_AT + 10L * 60_000L;
        long staleTime = FETCHED_AT + LaunchSelector.STALE_THRESHOLD_MS + 1_000L;
        long veryStaleTime = FETCHED_AT + LaunchSelector.VERY_STALE_THRESHOLD_MS + 1_000L;
        long rollbackTime = FETCHED_AT - 120_000L;

        String kFresh = MissionDetailController.buildVisualKey(
                launch, false, null, LaunchSelector.evaluate(snap, freshTime), freshTime);
        String kStale = MissionDetailController.buildVisualKey(
                launch, false, null, LaunchSelector.evaluate(snap, staleTime), staleTime);
        String kVeryStale = MissionDetailController.buildVisualKey(
                launch, false, null, LaunchSelector.evaluate(snap, veryStaleTime), veryStaleTime);
        String kClockBad = MissionDetailController.buildVisualKey(
                launch, false, null, LaunchSelector.evaluate(snap, rollbackTime), rollbackTime);

        assertNotEquals("Crossing 30m stale threshold must update open detail", kFresh, kStale);
        assertNotEquals("Crossing 24h very-stale threshold must update open detail", kStale, kVeryStale);
        assertNotEquals("Clock rollback must update open detail", kFresh, kClockBad);
    }
}
