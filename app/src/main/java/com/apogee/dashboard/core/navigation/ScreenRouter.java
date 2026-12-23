package com.apogee.dashboard.core.navigation;

import com.apogee.dashboard.core.domain.DashboardEvaluation;
import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchStatus;

/**
 * Pure-Java navigation state holder retaining selection, latest known mission details,
 * factual live-refresh change summaries (R06, T09), Launch Focus auto-entry/suppression (R10, T16),
 * and dashboard scroll offset across transitions and Activity recreation.
 */
public final class ScreenRouter {
    private Destination currentDestination = Destination.DASHBOARD;
    private String selectedLaunchId;
    private Launch baselineSelectedLaunch;
    private Launch lastKnownSelectedLaunch;
    private String detailChangeSummary;
    private int dashboardScrollY;
    private boolean settingsOpen;
    private String suppressedFocusLaunchId;
    private String activeFocusLaunchId;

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

    public String getSuppressedFocusLaunchId() {
        return suppressedFocusLaunchId;
    }

    public String getActiveFocusLaunchId() {
        return activeFocusLaunchId;
    }

    public boolean isFocusSuppressedFor(String launchId) {
        return launchId != null && launchId.equals(suppressedFocusLaunchId);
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
     * Explicitly re-enables Launch Focus (S03, R10) for the given eligible launch ID,
     * clearing any prior manual suppression.
     */
    public void enterLaunchFocus(String launchId) {
        if (launchId == null) {
            return;
        }
        this.suppressedFocusLaunchId = null;
        this.activeFocusLaunchId = launchId;
        this.settingsOpen = false;
        this.currentDestination = Destination.LAUNCH_FOCUS;
    }

    /**
     * Explicitly enters Launch Focus while preserving the current dashboard scroll offset (B07-01).
     */
    public void enterLaunchFocus(String launchId, int currentDashboardScrollY) {
        if (launchId == null) {
            return;
        }
        setDashboardScrollY(currentDashboardScrollY);
        enterLaunchFocus(launchId);
    }

    /**
     * Manually exits Launch Focus back to the ambient dashboard and suppresses automatic
     * re-entry for this same launch until another launch becomes featured or the user
     * explicitly re-enables focus (S03, R10, T16).
     */
    public void dismissLaunchFocus() {
        if (activeFocusLaunchId != null) {
            suppressedFocusLaunchId = activeFocusLaunchId;
        }
        if (currentDestination == Destination.LAUNCH_FOCUS) {
            currentDestination = Destination.DASHBOARD;
        }
    }

    /**
     * Evaluates automatic Launch Focus transitions without modifying dashboard scroll offset.
     */
    public boolean syncFocusEligibility(DashboardEvaluation eval) {
        return syncFocusEligibility(eval, -1);
    }

    /**
     * Evaluates automatic Launch Focus transitions (R10, T16, B07-01):
     * - Never auto-navigates away when the user is viewing Mission Detail or Settings.
     * - Clears prior launch suppression when a different featured launch takes over.
     * - Immediately exits Launch Focus back to Dashboard if focus eligibility is lost
     *   (hold, stale, clock warning, passed NET, or empty).
     * - Enters Launch Focus from Dashboard when focus-eligible and not suppressed for this launch,
     *   capturing currentDashboardScrollY (when >= 0) so returning to Dashboard restores position.
     *
     * @return true if the active destination changed.
     */
    public boolean syncFocusEligibility(DashboardEvaluation eval, int currentDashboardScrollY) {
        Launch featured = eval != null ? eval.getFeatured() : null;
        String featuredId = featured != null ? featured.getId() : null;

        if (suppressedFocusLaunchId != null
                && featuredId != null
                && !suppressedFocusLaunchId.equals(featuredId)) {
            suppressedFocusLaunchId = null;
        }

        boolean eligible = eval != null && eval.isFocusEligible() && featuredId != null;
        if (!eligible) {
            activeFocusLaunchId = null;
            if (currentDestination == Destination.LAUNCH_FOCUS) {
                currentDestination = Destination.DASHBOARD;
                return true;
            }
            return false;
        }

        if (currentDestination == Destination.MISSION_DETAIL || settingsOpen) {
            return false;
        }

        if (currentDestination == Destination.LAUNCH_FOCUS) {
            activeFocusLaunchId = featuredId;
            return false;
        }

        if (currentDestination == Destination.DASHBOARD) {
            if (featuredId.equals(suppressedFocusLaunchId)) {
                return false;
            }
            if (currentDashboardScrollY >= 0) {
                setDashboardScrollY(currentDashboardScrollY);
            }
            activeFocusLaunchId = featuredId;
            currentDestination = Destination.LAUNCH_FOCUS;
            return true;
        }
        return false;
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
            Destination destination,
            String launchId,
            int scrollY,
            boolean settingsOpen) {
        restoreSelection(destination, launchId, scrollY, settingsOpen, null, null);
    }

    public void restoreSelection(
            Destination destination,
            String launchId,
            int scrollY,
            boolean settingsOpen,
            String suppressedFocusLaunchId,
            String activeFocusLaunchId) {
        this.currentDestination = destination != null ? destination : Destination.DASHBOARD;
        this.selectedLaunchId = launchId;
        this.dashboardScrollY = Math.max(0, scrollY);
        this.settingsOpen = settingsOpen;
        this.suppressedFocusLaunchId = suppressedFocusLaunchId;
        this.activeFocusLaunchId = activeFocusLaunchId;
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
        this.suppressedFocusLaunchId = null;
        this.activeFocusLaunchId = null;
    }

    /**
     * Handles back navigation cleanly: closes settings overlay first, then returns from detail
     * or Launch Focus (respecting suppression) back to dashboard.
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
        if (currentDestination == Destination.LAUNCH_FOCUS) {
            dismissLaunchFocus();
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
