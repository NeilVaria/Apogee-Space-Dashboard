package com.apogee.dashboard.core.navigation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchPrecision;
import com.apogee.dashboard.core.domain.LaunchStatus;
import org.junit.Test;

/**
 * Verifies dashboard <-> detail navigation, scroll/selection retention, and back precedence.
 */
public final class ScreenRouterTest {
    @Test
    public void navigatesToDetailAndReturnsPreservingSelectionAndScroll() {
        ScreenRouter router = new ScreenRouter();
        Launch launch = new Launch(
                "m-42", "Aurora Relay", "SpaceX", "Falcon 9", "SLC-40", "Florida",
                null, null, null, 1_798_042_800_000L, null, null, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, null);

        router.setDashboardScrollY(180);
        router.openMissionDetail(launch);

        assertEquals(Destination.MISSION_DETAIL, router.getCurrentDestination());
        assertEquals("m-42", router.getSelectedLaunchId());
        assertSame(launch, router.getLastKnownSelectedLaunch());
        assertFalse(router.isSettingsOpen());

        // Settings overlay closes before returning from Mission Detail.
        router.setSettingsOpen(true);
        assertTrue(router.navigateBack());
        assertFalse(router.isSettingsOpen());
        assertEquals(Destination.MISSION_DETAIL, router.getCurrentDestination());

        // Second back returns to dashboard with preserved scroll and selection.
        assertTrue(router.navigateBack());
        assertEquals(Destination.DASHBOARD, router.getCurrentDestination());
        assertEquals(180, router.getDashboardScrollY());
        assertEquals("m-42", router.getSelectedLaunchId());

        // Third back at root is not consumed.
        assertFalse(router.navigateBack());
    }

    @Test
    public void restoresSavedNavigationState() {
        ScreenRouter router = new ScreenRouter();
        router.restoreSelection(Destination.MISSION_DETAIL, "m-99", 240, true);

        assertEquals(Destination.MISSION_DETAIL, router.getCurrentDestination());
        assertEquals("m-99", router.getSelectedLaunchId());
        assertEquals(240, router.getDashboardScrollY());
        assertTrue(router.isSettingsOpen());
    }

    @Test
    public void resetToDashboardClearsSettingsDetailSelectionAndScrollOnExplicitExit() {
        ScreenRouter router = new ScreenRouter();
        Launch launch = new Launch(
                "m-77", "Aurora Relay", "SpaceX", "Falcon 9", "SLC-40", "Florida",
                null, null, null, 1_798_042_800_000L, null, null, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, null);

        router.setDashboardScrollY(310);
        router.openMissionDetail(launch);
        router.setSettingsOpen(true);

        router.resetToDashboard();

        assertEquals(Destination.DASHBOARD, router.getCurrentDestination());
        assertFalse(router.isSettingsOpen());
        assertEquals(0, router.getDashboardScrollY());
        org.junit.Assert.assertNull(router.getSelectedLaunchId());
        org.junit.Assert.assertNull(router.getLastKnownSelectedLaunch());
    }

    @Test
    public void syncLiveSelectedLaunchReportsStatusAndNetChangesAndRetainsNewestVersion() {
        ScreenRouter router = new ScreenRouter();
        Launch initial = new Launch(
                "m-55", "Starlink Group 15", "SpaceX", "Falcon 9", "SLC-40", "Florida",
                null, null, null, 1_798_042_800_000L, null, null, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, "Go for Launch");

        router.setDashboardScrollY(220);
        router.openMissionDetail(initial);
        org.junit.Assert.assertNull(router.getDetailChangeSummary());

        // Live refresh shifts NET by +2h and places mission on HOLD
        Launch updated = new Launch(
                "m-55", "Starlink Group 15", "SpaceX", "Falcon 9", "SLC-40", "Florida",
                null, null, null, 1_798_050_000_000L, null, null, null,
                LaunchPrecision.EXACT, LaunchStatus.HOLD, "Launch on Hold");
        router.syncLiveSelectedLaunch(updated);

        assertSame(updated, router.getLastKnownSelectedLaunch());
        String summary = router.getDetailChangeSummary();
        assertTrue("Expected status + time change summary, got: " + summary,
                summary != null && summary.contains("On Hold") && summary.contains("scheduled time changed"));

        // Navigating back clears transient change banner while preserving scroll & selection
        assertTrue(router.navigateBack());
        assertEquals(Destination.DASHBOARD, router.getCurrentDestination());
        org.junit.Assert.assertNull(router.getDetailChangeSummary());
        assertEquals(220, router.getDashboardScrollY());
        assertEquals("m-55", router.getSelectedLaunchId());
    }
}
