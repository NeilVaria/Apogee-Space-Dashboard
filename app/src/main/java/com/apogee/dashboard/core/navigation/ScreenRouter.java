package com.apogee.dashboard.core.navigation;

import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchStatus;

/**
 * Pure-Java navigation state holder retaining selection, latest known mission details,
 * factual live-refresh change summaries (R06, T09), and dashboard scroll offset
 * across dashboard <-> mission detail transitions and configuration changes.
 */
public final class ScreenRouter {
    private Destination currentDestination = Destination.DASHBOARD;
    private String selectedLaunchId;
    private Launch baselineSelectedLaunch;
    private Launch lastKnownSelectedLaunch;
    private String detailChangeSummary;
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

    public String getDetailChangeSummary() {
        return detailChangeSummary;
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
        this.baselineSelectedLaunch = launch;
        this.lastKnownSelectedLaunch = launch;
        this.detailChangeSummary = null;
        this.settingsOpen = false;
        this.currentDestination = Destination.MISSION_DETAIL;
    }

    /**
     * Synchronizes a refreshed live record while Mission Detail is open (R06, T09).
     * Retains the newest known version in case a subsequent refresh drops the launch,
     * and produces a factual change summary if status, NET, or precision changed since open.
     */
    public void syncLiveSelectedLaunch(Launch liveRecord) {
        if (liveRecord == null) {
            return;
        }
        if (selectedLaunchId == null || !selectedLaunchId.equals(liveRecord.getId())) {
            return;
        }
        if (baselineSelectedLaunch == null) {
            baselineSelectedLaunch = liveRecord;
        } else {
            detailChangeSummary = describeChange(baselineSelectedLaunch, liveRecord);
        }
        lastKnownSelectedLaunch = liveRecord;
    }

    public void restoreSelection(
            Destination destination, String launchId, int scrollY, boolean settingsOpen) {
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
        this.baselineSelectedLaunch = null;
        this.lastKnownSelectedLaunch = null;
        this.detailChangeSummary = null;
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
            detailChangeSummary = null;
            return true;
        }
        return false;
    }

    public static String describeChange(Launch baseline, Launch updated) {
        if (baseline == null || updated == null) {
            return null;
        }
        boolean statusChanged = baseline.getStatus() != updated.getStatus();
        boolean netChanged = !nullableEquals(baseline.getNetUtc(), updated.getNetUtc());
        boolean precisionChanged = baseline.getPrecision() != updated.getPrecision();

        if (!statusChanged && !netChanged && !precisionChanged) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        if (statusChanged) {
            sb.append("status changed to ").append(readableStatus(updated.getStatus()));
        }
        if (netChanged) {
            if (sb.length() > 0) {
                sb.append(" and ");
            }
            sb.append("scheduled time changed");
        } else if (precisionChanged) {
            if (sb.length() > 0) {
                sb.append(" and ");
            }
            sb.append("timing precision changed");
        }
        return sb.toString();
    }

    private static String readableStatus(LaunchStatus status) {
        if (status == null) {
            return "Unconfirmed";
        }
        switch (status) {
            case SCHEDULED:
                return "Scheduled";
            case TENTATIVE:
                return "Tentative";
            case HOLD:
                return "On Hold";
            case IN_FLIGHT:
                return "In Flight";
            case SUCCESS:
                return "Completed (Success)";
            case FAILURE:
                return "Completed (Failure)";
            case PARTIAL_FAILURE:
                return "Partial Failure";
            case CANCELLED:
                return "Cancelled";
            case SCRUBBED:
                return "Scrubbed";
            case UNKNOWN:
            default:
                return "Unconfirmed";
        }
    }

    private static boolean nullableEquals(Long a, Long b) {
        return a == null ? b == null : a.equals(b);
    }
}
