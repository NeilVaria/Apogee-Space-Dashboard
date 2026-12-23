package com.apogee.dashboard.feature.detail;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import com.apogee.dashboard.R;
import com.apogee.dashboard.core.domain.DashboardEvaluation;
import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchPrecision;
import com.apogee.dashboard.core.domain.LaunchStatus;
import com.apogee.dashboard.core.domain.TimeFormatter;
import com.apogee.dashboard.core.navigation.ScreenController;
import com.apogee.dashboard.feature.common.UiColorHelper;

/**
 * Native Java/XML mission detail screen controller (B06: R02, R03, R06, T09).
 * Shows local Europe/London time alongside explicit UTC reference, instantaneous/multi-day
 * launch windows, upstream source-updated timestamp, live-refresh change notices, vanished-launch
 * retention without inferring outcome, and honest missing-data labels.
 */
public final class MissionDetailController implements ScreenController {
    public interface Callbacks {
        void onBackRequested();
    }

    private final Callbacks callbacks;

    private View rootView;
    private Button backButton;
    private TextView titleView;
    private View statusDot;
    private TextView statusText;
    private View missingBanner;
    private TextView changeBanner;
    private TextView timingNoteView;
    private TextView localTimeView;
    private TextView utcTimeView;
    private TextView precisionView;
    private TextView windowCountdown;
    private TextView windowView;

    private void updateWindow(Launch l, DashboardEvaluation eval, long now, boolean missing) {
        String text = com.apogee.dashboard.core.domain.MissionPolicy.window(l, eval, now, missing);
        windowCountdown.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
        windowCountdown.setText(text);
    }
    private TextView sourceUpdatedView;
    private TextView fullLaunchNameView;
    private View missionNameGroup;
    private TextView missionNameView;
    private TextView descriptionView;
    private TextView providerView;
    private TextView vehicleView;
    private TextView orbitView;
    private TextView siteView;

    private String lastVisualKey;

    public MissionDetailController(Callbacks callbacks) {
        this.callbacks = callbacks;
    }

    @Override
    public void attach(ViewGroup container) {
        LayoutInflater inflater = LayoutInflater.from(container.getContext());
        rootView = inflater.inflate(R.layout.view_mission_detail, container, false);
        container.removeAllViews();
        container.addView(rootView);

        backButton = rootView.findViewById(R.id.detail_back_button);
        titleView = rootView.findViewById(R.id.detail_title);
        statusDot = rootView.findViewById(R.id.detail_status_dot);
        statusText = rootView.findViewById(R.id.detail_status_text);
        missingBanner = rootView.findViewById(R.id.detail_missing_banner);
        changeBanner = rootView.findViewById(R.id.detail_change_banner);
        timingNoteView = rootView.findViewById(R.id.detail_timing_note);
        localTimeView = rootView.findViewById(R.id.detail_local_time);
        utcTimeView = rootView.findViewById(R.id.detail_utc_time);
        precisionView = rootView.findViewById(R.id.detail_precision);
        windowCountdown = rootView.findViewById(R.id.window_countdown);
        windowView = rootView.findViewById(R.id.detail_window);
        sourceUpdatedView = rootView.findViewById(R.id.detail_source_updated);
        fullLaunchNameView = rootView.findViewById(R.id.detail_full_launch_name);
        missionNameGroup = rootView.findViewById(R.id.detail_mission_name_group);
        missionNameView = rootView.findViewById(R.id.detail_mission_name);
        descriptionView = rootView.findViewById(R.id.detail_description);
        providerView = rootView.findViewById(R.id.detail_provider);
        vehicleView = rootView.findViewById(R.id.detail_vehicle);
        orbitView = rootView.findViewById(R.id.detail_orbit);
        siteView = rootView.findViewById(R.id.detail_site);

        backButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onBackRequested();
            }
        });
        lastVisualKey = null;
    }

    @Override
    public void detach() {
        rootView = null;
        lastVisualKey = null;
    }

    @Override
    public void onResume() {
    }

    @Override
    public void onPause() {
    }

    @Override
    public boolean onBackPressed() {
        callbacks.onBackRequested();
        return true;
    }

    /**
     * Evaluates time-dependent detail state on 1 Hz ticks (B06-01), rebinding only when
     * NET is crossed or stale/very-stale/clock-warning state transitions.
     */
    public void onTick(
            Launch launch,
            boolean missingFromFeed,
            String changeSummary,
            DashboardEvaluation eval,
            long nowUtc) {
        if (rootView == null || launch == null) {
            return;
        }
        updateWindow(launch, eval, nowUtc, missingFromFeed);
        String key = buildVisualKey(launch, missingFromFeed, changeSummary, eval, nowUtc);
        if (!key.equals(lastVisualKey)) {
            bind(launch, missingFromFeed, changeSummary, eval, nowUtc);
        }
    }

    public void bind(
            Launch launch,
            boolean missingFromFeed,
            String changeSummary,
            DashboardEvaluation eval,
            long nowUtc) {
        if (rootView == null || launch == null) {
            return;
        }
        lastVisualKey = buildVisualKey(launch, missingFromFeed, changeSummary, eval, nowUtc);
        Context context = rootView.getContext();

        titleView.setText(launch.getName());
        UiColorHelper.StatusBadge badge = UiColorHelper.badgeFor(launch, nowUtc);
        statusDot.setBackgroundResource(badge.dotDrawableRes);
        statusText.setText(badge.labelRes);
        statusText.setTextColor(UiColorHelper.getColor(context, badge.textColorRes));

        missingBanner.setVisibility(missingFromFeed ? View.VISIBLE : View.GONE);
        if (!missingFromFeed && changeSummary != null && !changeSummary.trim().isEmpty()) {
            changeBanner.setText(context.getString(R.string.detail_change_notice, changeSummary));
            changeBanner.setVisibility(View.VISIBLE);
        } else {
            changeBanner.setVisibility(View.GONE);
        }

        updateWindow(launch, eval, nowUtc, missingFromFeed);
        bindTimingNote(launch, eval, nowUtc);

        localTimeView.setText(TimeFormatter.formatLaunchScheduleSummary(launch));
        if (launch.getNetUtc() != null
                && (launch.getPrecision() == LaunchPrecision.EXACT
                        || launch.getPrecision() == LaunchPrecision.ESTIMATED)) {
            utcTimeView.setText(TimeFormatter.formatUtcDateTime(launch.getNetUtc()));
        } else {
            utcTimeView.setText(R.string.detail_utc_unavailable);
        }

        precisionView.setText(formatPrecision(launch));
        String formattedWindow = TimeFormatter.formatLaunchWindow(launch);
        windowView.setText(formattedWindow != null
                ? formattedWindow
                : context.getString(R.string.detail_window_unavailable));

        String formattedSourceUpdated = TimeFormatter.formatSourceUpdated(launch.getSourceUpdatedUtc());
        sourceUpdatedView.setText(formattedSourceUpdated != null
                ? formattedSourceUpdated
                : context.getString(R.string.detail_source_updated_unavailable));

        fullLaunchNameView.setText(launch.getName());

        String missionName = launch.getMissionName();
        if (missionName != null && !missionName.trim().isEmpty()
                && !missionName.trim().equalsIgnoreCase(launch.getName().trim())) {
            missionNameView.setText(missionName.trim());
            missionNameGroup.setVisibility(View.VISIBLE);
        } else {
            missionNameGroup.setVisibility(View.GONE);
        }

        descriptionView.setText(nonEmptyOrFallback(
                launch.getDescription(), context.getString(R.string.description_unavailable)));
        providerView.setText(nonEmptyOrFallback(
                launch.getProvider(), context.getString(R.string.provider_unavailable)));
        vehicleView.setText(nonEmptyOrFallback(
                launch.getRocket(), context.getString(R.string.vehicle_unavailable)));
        orbitView.setText(nonEmptyOrFallback(
                launch.getOrbit(), context.getString(R.string.orbit_unavailable)));

        siteView.setText(formatSite(context, launch));
    }

    private void bindTimingNote(Launch launch, DashboardEvaluation eval, long nowUtc) {
        if (eval != null && eval.isClockBad()) {
            timingNoteView.setText(R.string.detail_timing_note_clock);
            timingNoteView.setVisibility(View.VISIBLE);
            return;
        }
        if (eval != null && eval.isVeryStale()) {
            timingNoteView.setText(R.string.detail_timing_note_very_stale);
            timingNoteView.setVisibility(View.VISIBLE);
            return;
        }
        if (eval != null && eval.isStale()) {
            timingNoteView.setText(R.string.detail_timing_note_stale);
            timingNoteView.setVisibility(View.VISIBLE);
            return;
        }
        if (launch.getStatus() == LaunchStatus.HOLD) {
            timingNoteView.setText(R.string.detail_timing_note_hold);
            timingNoteView.setVisibility(View.VISIBLE);
            return;
        }
        if (launch.getStatus().isActive()
                && launch.getPrecision() == LaunchPrecision.EXACT
                && launch.getNetUtc() != null
                && launch.getNetUtc() <= nowUtc) {
            timingNoteView.setText(R.string.detail_timing_note_passed_net);
            timingNoteView.setVisibility(View.VISIBLE);
            return;
        }
        timingNoteView.setVisibility(View.GONE);
    }

    private static String formatPrecision(Launch launch) {
        String sourceStatus = launch.getSourceStatus();
        String base;
        switch (launch.getPrecision()) {
            case EXACT:
                base = "Exact scheduled time (NET)";
                break;
            case ESTIMATED:
                base = "Estimated time";
                break;
            case DAY:
                base = "Date only (exact time unconfirmed)";
                break;
            case MONTH:
                base = "Month only";
                break;
            case YEAR:
                base = "Year only";
                break;
            case UNKNOWN:
            default:
                base = "Time unconfirmed (TBC)";
                break;
        }
        if (sourceStatus != null && !sourceStatus.trim().isEmpty()) {
            return base + " · " + sourceStatus;
        }
        return base;
    }

    private static String formatSite(Context context, Launch launch) {
        String site = launch.getSite();
        String location = launch.getLocation();
        if (site != null && !site.trim().isEmpty()
                && location != null && !location.trim().isEmpty()) {
            return site + "\n" + location;
        }
        if (site != null && !site.trim().isEmpty()) {
            return site;
        }
        if (location != null && !location.trim().isEmpty()) {
            return location;
        }
        return context.getString(R.string.site_unavailable);
    }

    private static String nonEmptyOrFallback(String value, String fallback) {
        if (value == null || value.trim().isEmpty()) {
            return fallback;
        }
        return value.trim();
    }

    /**
     * Pure visual key capturing all time- and state-dependent Mission Detail fields so 1 Hz ticks
     * rebind immediately upon crossing NET, stale (>30m), very-stale (>24h), or clock-bad boundaries
     * while avoiding unnecessary view updates on ordinary ticks (B06-01).
     */
    public static String buildVisualKey(
            Launch launch,
            boolean missingFromFeed,
            String changeSummary,
            DashboardEvaluation eval,
            long nowUtc) {
        if (launch == null) {
            return "none";
        }
        boolean passedNet = launch.getStatus().isActive()
                && launch.getPrecision() == LaunchPrecision.EXACT
                && launch.getNetUtc() != null
                && launch.getNetUtc() <= nowUtc;
        boolean clockBad = eval != null && eval.isClockBad();
        boolean stale = eval != null && eval.isStale();
        boolean veryStale = eval != null && eval.isVeryStale();
        long net = launch.getNetUtc() != null ? launch.getNetUtc() : -1L;
        long srcUpdated = launch.getSourceUpdatedUtc() != null ? launch.getSourceUpdatedUtc() : -1L;
        String change = changeSummary != null ? changeSummary : "";
        return launch.getId() + "|" + launch.getStatus().name() + "|" + launch.getPrecision().name()
                + "|" + net + "|" + srcUpdated + "|" + passedNet + "|" + missingFromFeed
                + "|" + clockBad + "|" + stale + "|" + veryStale + "|" + change;
    }
}
