package com.apogee.dashboard.core.navigation;

import com.apogee.dashboard.core.domain.Launch;

/**
 * Pure-Java navigation state holder retaining selection and dashboard scroll offset
 * across dashboard <-> mission detail transitions and configuration changes.
 */
public final class ScreenRouter {
    private Destination currentDestination = Destination.DASHBOARD;
    private String selectedLaunchId;
    private Launch lastKnownSelectedLaunch;
    private int dashboardScrollY;
    private boolean settingsOpen;

    public Destination getCurrentDestination() {
        return currentDestination;
    }

    public String getSelectedLaunchId() {
        return selectedLaunchId;
    }

    public Launch getLastKnownSelectedLaunch() {
        return lastKnownSelectedLaunch;
    }

    public int getDashboardScrollY() {
        return dashboardScrollY;
    }

    public void setDashboardScrollY(int scrollY) {
        this.dashboardScrollY = Math.max(0, scrollY);
    }

    public boolean isSettingsOpen() {
        return settingsOpen;
    }

    public void setSettingsOpen(boolean open) {
        this.settingsOpen = open;
    }

    public void openMissionDetail(Launch launch) {
        if (launch == null) {
            return;
        }
        this.selectedLaunchId = launch.getId();
        this.lastKnownSelectedLaunch = launch;
        this.settingsOpen = false;
        this.currentDestination = Destination.MISSION_DETAIL;
    }

    public void restoreSelection(Destination destination, String launchId, int scrollY, boolean settingsOpen) {
        this.currentDestination = destination != null ? destination : Destination.DASHBOARD;
        this.selectedLaunchId = launchId;
        this.dashboardScrollY = Math.max(0, scrollY);
        this.settingsOpen = settingsOpen;
    }

    /**
     * Resets transient navigation state on explicit app exit so reopening APOGEE in a warm
     * process starts cleanly on the dashboard with Settings closed.
     */
    public void resetToDashboard() {
        this.currentDestination = Destination.DASHBOARD;
        this.selectedLaunchId = null;
        this.lastKnownSelectedLaunch = null;
        this.dashboardScrollY = 0;
        this.settingsOpen = false;
    }

    /**
     * Handles back navigation cleanly: closes settings overlay first, then returns from detail to dashboard.
     *
     * @return true if navigation was consumed inside APOGEE; false if Activity should handle back normally.
     */
    public boolean navigateBack() {
        if (settingsOpen) {
            settingsOpen = false;
            return true;
        }
        if (currentDestination == Destination.MISSION_DETAIL) {
            currentDestination = Destination.DASHBOARD;
            return true;
        }
        return false;
    }
}
