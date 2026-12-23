package com.apogee.dashboard.core.navigation;

import com.apogee.dashboard.core.domain.DashboardEvaluation;
import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchStatus;

/**
 * Pure-Java navigation state holder managing the five-section v1.2 navigation
 * (Home/Dashboard, Launches, SpaceX, Explore, Track), Mission Detail with originating
 * return section, Launch Focus auto-entry/suppression (R10, T16), factual live-refresh
 * change summaries (R06, T09), and dashboard scroll offset across transitions and recreation.
 */
public final class ScreenRouter {
    private Destination currentDestination = Destination.DASHBOARD;
    private Destination returnDestination = Destination.DASHBOARD;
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

    public Destination getReturnDestination() {
        return returnDestination;
    }

    /**
     * Returns which of the five top-level tabs should display the active indicator.
     */
    public Destination getHighlightedSection() {
        if (currentDestination.isTopLevelSection()) {
            return currentDestination;
        }
        if (currentDestination == Destination.MISSION_DETAIL && returnDestination.isTopLevelSection()) {
            return returnDestination;
        }
        return Destination.DASHBOARD;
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

    public void selectSection(Destination section) {
        if (section == null || !section.isTopLevelSection()) {
            return;
        }
        if (currentDestination == Destination.LAUNCH_FOCUS && activeFocusLaunchId != null) {
            suppressedFocusLaunchId = activeFocusLaunchId;
        }
        this.settingsOpen = false;
        this.currentDestination = section;
        this.returnDestination = section;
    }

    public void openMissionDetail(Launch launch) {
        if (launch == null) {
            return;
        }
        if (currentDestination.isTopLevelSection()) {
            this.returnDestination = currentDestination;
        } else if (currentDestination == Destination.LAUNCH_FOCUS) {
            this.returnDestination = Destination.DASHBOARD;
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

    public boolean syncFocusEligibility(DashboardEvaluation eval) {
        return syncFocusEligibility(eval, -1);
    }

    /**
     * Evaluates automatic Launch Focus transitions (R10, T16, B07-01):
     * - Never auto-navigates away when the user is viewing Mission Detail, Settings, or
     *   another top-level section (Launches, SpaceX, Explore, Track).
     * - Clears prior launch suppression when a different featured launch takes over.
     * - Immediately exits Launch Focus back to Dashboard if focus eligibility is lost.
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

        if (settingsOpen
                || currentDestination == Destination.MISSION_DETAIL
                || (currentDestination.isTopLevelSection() && currentDestination != Destination.DASHBOARD)) {
            return false;
        }

        if (currentDestination == Destination.LAUNCH_FOCUS) {
            activeFocusLaunchId = featuredId;
            return false;
        }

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

    public void syncLiveSelectedLaunch(Launch liveLaunch) {
        if (liveLaunch == null || selectedLaunchId == null || !selectedLaunchId.equals(liveLaunch.getId())) {
            return;
        }
        if (baselineSelectedLaunch == null) {
            baselineSelectedLaunch = liveLaunch;
            lastKnownSelectedLaunch = liveLaunch;
            return;
        }
        lastKnownSelectedLaunch = liveLaunch;
        String summary = describeChange(baselineSelectedLaunch, liveLaunch);
        if (summary != null) {
            detailChangeSummary = summary;
        }
    }

    public boolean navigateBack() {
        if (settingsOpen) {
            settingsOpen = false;
            return true;
        }
        if (currentDestination == Destination.MISSION_DETAIL) {
            currentDestination = returnDestination.isTopLevelSection()
                    ? returnDestination
                    : Destination.DASHBOARD;
            detailChangeSummary = null;
            return true;
        }
        if (currentDestination == Destination.LAUNCH_FOCUS) {
            dismissLaunchFocus();
            return true;
        }
        if (currentDestination != Destination.DASHBOARD) {
            currentDestination = Destination.DASHBOARD;
            returnDestination = Destination.DASHBOARD;
            return true;
        }
        return false;
    }

    public void resetToDashboard() {
        this.currentDestination = Destination.DASHBOARD;
        this.returnDestination = Destination.DASHBOARD;
        this.settingsOpen = false;
        this.selectedLaunchId = null;
        this.baselineSelectedLaunch = null;
        this.lastKnownSelectedLaunch = null;
        this.detailChangeSummary = null;
        this.dashboardScrollY = 0;
        this.suppressedFocusLaunchId = null;
        this.activeFocusLaunchId = null;
    }

    public void restoreSelection(
            Destination destination,
            String launchId,
            int scrollY,
            boolean settingsOpen) {
        restoreSelection(
                destination,
                Destination.DASHBOARD,
                launchId,
                scrollY,
                settingsOpen,
                null,
                null);
    }

    public void restoreSelection(
            Destination destination,
            String launchId,
            int scrollY,
            boolean settingsOpen,
            String suppressedFocusLaunchId,
            String activeFocusLaunchId) {
        restoreSelection(
                destination,
                Destination.DASHBOARD,
                launchId,
                scrollY,
                settingsOpen,
                suppressedFocusLaunchId,
                activeFocusLaunchId);
    }

    public void restoreSelection(
            Destination destination,
            Destination returnDestination,
            String launchId,
            int scrollY,
            boolean settingsOpen,
            String suppressedFocusLaunchId,
            String activeFocusLaunchId) {
        this.currentDestination = destination != null ? destination : Destination.DASHBOARD;
        this.returnDestination = (returnDestination != null && returnDestination.isTopLevelSection())
                ? returnDestination
                : Destination.DASHBOARD;
        this.selectedLaunchId = launchId;
        this.dashboardScrollY = Math.max(0, scrollY);
        this.settingsOpen = settingsOpen;
        this.suppressedFocusLaunchId = suppressedFocusLaunchId;
        this.activeFocusLaunchId = activeFocusLaunchId;
    }

    private static String describeChange(Launch before, Launch after) {
        boolean netChanged = !equalsNullable(before.getNetUtc(), after.getNetUtc());
        boolean statusChanged = before.getStatus() != after.getStatus();
        boolean precisionChanged = before.getPrecision() != after.getPrecision();
        if (!netChanged && !statusChanged && !precisionChanged) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        if (statusChanged) {
            sb.append("Status changed to ").append(formatStatus(after.getStatus()));
        }
        if (netChanged) {
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append("scheduled time changed");
        }
        if (precisionChanged) {
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append("precision updated");
        }
        return sb.toString();
    }

    private static String formatStatus(LaunchStatus status) {
        switch (status) {
            case SCHEDULED:
                return "Scheduled";
            case TENTATIVE:
                return "Tentative";
            case HOLD:
                return "On Hold";
            case IN_FLIGHT:
                return "In flight";
            case SCRUBBED:
                return "Scrubbed";
            case SUCCESS:
                return "Success";
            case FAILURE:
                return "Failure";
            case PARTIAL_FAILURE:
                return "Partial failure";
            case CANCELLED:
                return "Cancelled";
            default:
                return "Unconfirmed";
        }
    }

    private static boolean equalsNullable(Long a, Long b) {
        return a == null ? b == null : a.equals(b);
    }
}
