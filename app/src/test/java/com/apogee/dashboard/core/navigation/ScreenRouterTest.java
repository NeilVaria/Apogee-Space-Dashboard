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

    @Test
    public void autoEntersLaunchFocusWithin60mAndRespectsManualSuppressionAndReentry() {
        ScreenRouter router = new ScreenRouter();
        long nowUtc = 1_798_040_000_000L;
        Launch soon = new Launch(
                "m-focus-1", "Aurora Relay", "SpaceX", "Falcon 9", "SLC-40", "Florida",
                null, null, null, nowUtc + 25L * 60_000L, null, null, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, "Go for Launch");
        com.apogee.dashboard.core.domain.LaunchSnapshot snapshot =
                new com.apogee.dashboard.core.domain.LaunchSnapshot(
                        1, nowUtc - 2L * 60_000L, "LL2", false, false, false, null, null,
                        java.util.Collections.singletonList(soon));

        com.apogee.dashboard.core.domain.DashboardEvaluation eligible =
                com.apogee.dashboard.core.domain.LaunchSelector.evaluate(snapshot, nowUtc);
        assertTrue(eligible.isFocusEligible());

        // Auto-enters Launch Focus from Dashboard
        assertTrue(router.syncFocusEligibility(eligible));
        assertEquals(Destination.LAUNCH_FOCUS, router.getCurrentDestination());

        // Back exits Launch Focus and suppresses auto-reentry for this same launch
        assertTrue(router.navigateBack());
        assertEquals(Destination.DASHBOARD, router.getCurrentDestination());
        assertTrue(router.isFocusSuppressedFor("m-focus-1"));
        assertFalse(router.syncFocusEligibility(eligible));
        assertEquals(Destination.DASHBOARD, router.getCurrentDestination());

        // Explicit re-entry clears suppression and returns to Launch Focus
        router.enterLaunchFocus("m-focus-1");
        assertEquals(Destination.LAUNCH_FOCUS, router.getCurrentDestination());
        assertFalse(router.isFocusSuppressedFor("m-focus-1"));

        // Suppression clears automatically when a different launch becomes featured
        router.dismissLaunchFocus();
        assertTrue(router.isFocusSuppressedFor("m-focus-1"));
        Launch nextLaunch = new Launch(
                "m-focus-2", "Horizon Two", "Rocket Lab", "Electron", "LC-1", "NZ",
                null, null, null, nowUtc + 15L * 60_000L, null, null, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, "Go for Launch");
        com.apogee.dashboard.core.domain.LaunchSnapshot nextSnap =
                new com.apogee.dashboard.core.domain.LaunchSnapshot(
                        1, nowUtc - 60_000L, "LL2", false, false, false, null, null,
                        java.util.Collections.singletonList(nextLaunch));
        com.apogee.dashboard.core.domain.DashboardEvaluation nextEval =
                com.apogee.dashboard.core.domain.LaunchSelector.evaluate(nextSnap, nowUtc);
        assertTrue(router.syncFocusEligibility(nextEval));
        assertEquals(Destination.LAUNCH_FOCUS, router.getCurrentDestination());
    }

    @Test
    public void launchFocusNeverInterruptsDetailOrSettingsAndCancelsOnHoldOrStale() {
        ScreenRouter router = new ScreenRouter();
        long nowUtc = 1_798_040_000_000L;
        Launch soon = new Launch(
                "m-focus-3", "Aurora Relay", "SpaceX", "Falcon 9", "SLC-40", "Florida",
                null, null, null, nowUtc + 10L * 60_000L, null, null, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, "Go for Launch");
        com.apogee.dashboard.core.domain.LaunchSnapshot freshSnap =
                new com.apogee.dashboard.core.domain.LaunchSnapshot(
                        1, nowUtc - 2L * 60_000L, "LL2", false, false, false, null, null,
                        java.util.Collections.singletonList(soon));
        com.apogee.dashboard.core.domain.DashboardEvaluation eligible =
                com.apogee.dashboard.core.domain.LaunchSelector.evaluate(freshSnap, nowUtc);

        // User viewing Mission Detail: focus must NOT auto-navigate away (R10, T16)
        router.openMissionDetail(soon);
        assertFalse(router.syncFocusEligibility(eligible));
        assertEquals(Destination.MISSION_DETAIL, router.getCurrentDestination());

        // User with Settings open on Dashboard: focus must NOT interrupt
        router.navigateBack();
        router.setSettingsOpen(true);
        assertFalse(router.syncFocusEligibility(eligible));
        assertEquals(Destination.DASHBOARD, router.getCurrentDestination());

        // Closing Settings allows Launch Focus entry
        router.setSettingsOpen(false);
        assertTrue(router.syncFocusEligibility(eligible));
        assertEquals(Destination.LAUNCH_FOCUS, router.getCurrentDestination());

        // Becoming stale (>30m) immediately cancels Launch Focus back to Dashboard
        com.apogee.dashboard.core.domain.DashboardEvaluation staleEval =
                com.apogee.dashboard.core.domain.LaunchSelector.evaluate(freshSnap, nowUtc + 35L * 60_000L);
        assertFalse(staleEval.isFocusEligible());
        assertTrue(router.syncFocusEligibility(staleEval));
        assertEquals(Destination.DASHBOARD, router.getCurrentDestination());

        // Recreating Activity preserves focus suppression across state restore (T10)
        router.restoreSelection(Destination.DASHBOARD, "m-focus-3", 90, false, "m-focus-3", null);
        assertTrue(router.isFocusSuppressedFor("m-focus-3"));
        assertFalse(router.syncFocusEligibility(eligible));
        assertEquals(Destination.DASHBOARD, router.getCurrentDestination());
    }

    @Test
    public void preservesDashboardScrollAcrossAutomaticAndManualLaunchFocusTransitions() {
        ScreenRouter router = new ScreenRouter();
        long nowUtc = 1_798_040_000_000L;
        Launch soon = new Launch(
                "m-focus-scroll", "Aurora Relay", "SpaceX", "Falcon 9", "SLC-40", "Florida",
                null, null, null, nowUtc + 20L * 60_000L, null, null, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, "Go for Launch");
        com.apogee.dashboard.core.domain.LaunchSnapshot freshSnap =
                new com.apogee.dashboard.core.domain.LaunchSnapshot(
                        1, nowUtc - 2L * 60_000L, "LL2", false, false, false, null, null,
                        java.util.Collections.singletonList(soon));
        com.apogee.dashboard.core.domain.DashboardEvaluation eligible =
                com.apogee.dashboard.core.domain.LaunchSelector.evaluate(freshSnap, nowUtc);

        // Automatic transition from scrolled dashboard (Y=245) into Launch Focus captures scroll (B07-01)
        assertTrue(router.syncFocusEligibility(eligible, 245));
        assertEquals(Destination.LAUNCH_FOCUS, router.getCurrentDestination());
        assertEquals(245, router.getDashboardScrollY());

        // Dismissing Focus returns to dashboard with Y=245 preserved
        assertTrue(router.navigateBack());
        assertEquals(Destination.DASHBOARD, router.getCurrentDestination());
        assertEquals(245, router.getDashboardScrollY());

        // Manual re-entry from further-scrolled dashboard (Y=410) captures Y=410
        router.enterLaunchFocus("m-focus-scroll", 410);
        assertEquals(Destination.LAUNCH_FOCUS, router.getCurrentDestination());
        assertEquals(410, router.getDashboardScrollY());

        // Navigating Focus -> Detail -> Back -> Dashboard retains Y=410
        router.openMissionDetail(soon);
        assertEquals(Destination.MISSION_DETAIL, router.getCurrentDestination());
        assertTrue(router.navigateBack());
        assertEquals(Destination.DASHBOARD, router.getCurrentDestination());
        assertEquals(410, router.getDashboardScrollY());

        // Re-entering Focus and losing eligibility (stale >30m) returns to dashboard still at Y=410
        router.enterLaunchFocus("m-focus-scroll", 410);
        com.apogee.dashboard.core.domain.DashboardEvaluation staleEval =
                com.apogee.dashboard.core.domain.LaunchSelector.evaluate(freshSnap, nowUtc + 35L * 60_000L);
        assertTrue(router.syncFocusEligibility(staleEval, -1));
        assertEquals(Destination.DASHBOARD, router.getCurrentDestination());
        assertEquals(410, router.getDashboardScrollY());
    }

    @Test
    public void fiveSectionNavigationReturnsFromDetailAndBlocksFocusInterruption() {
        ScreenRouter router = new ScreenRouter();
        long nowUtc = 1_798_040_000_000L;
        Launch soon = new Launch(
                "m-nav-5", "Starlink 15-21", "SpaceX", "Falcon 9", "SLC-40", "Florida",
                null, null, null, nowUtc + 15L * 60_000L, null, null, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, "Go for Launch");
        com.apogee.dashboard.core.domain.LaunchSnapshot snap =
                new com.apogee.dashboard.core.domain.LaunchSnapshot(
                        1, nowUtc - 60_000L, "LL2", false, false, false, null, null,
                        java.util.Collections.singletonList(soon));
        com.apogee.dashboard.core.domain.DashboardEvaluation focusEligible =
                com.apogee.dashboard.core.domain.LaunchSelector.evaluate(snap, nowUtc);

        // Selecting Launches, SpaceX, Explore, or Track must never be hijacked by Launch Focus
        for (Destination section : new Destination[]{
                Destination.LAUNCHES, Destination.SPACEX, Destination.EXPLORE, Destination.TRACK}) {
            router.selectSection(section);
            assertEquals(section, router.getCurrentDestination());
            assertEquals(section, router.getHighlightedSection());
            assertFalse(router.syncFocusEligibility(focusEligible, -1));
            assertEquals(section, router.getCurrentDestination());
        }

        // Opening Mission Detail from SpaceX returns to SpaceX on Back, then Back goes to Home
        router.selectSection(Destination.SPACEX);
        router.openMissionDetail(soon);
        assertEquals(Destination.MISSION_DETAIL, router.getCurrentDestination());
        assertEquals(Destination.SPACEX, router.getReturnDestination());
        assertEquals(Destination.SPACEX, router.getHighlightedSection());

        assertTrue(router.navigateBack());
        assertEquals(Destination.SPACEX, router.getCurrentDestination());
        assertTrue(router.navigateBack());
        assertEquals(Destination.DASHBOARD, router.getCurrentDestination());
        assertFalse(router.navigateBack());
    }
}
