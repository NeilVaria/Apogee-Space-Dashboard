package com.apogee.dashboard.feature.detail;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import com.apogee.dashboard.R;
import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchPrecision;
import com.apogee.dashboard.core.domain.TimeFormatter;
import com.apogee.dashboard.core.navigation.ScreenController;
import com.apogee.dashboard.feature.common.UiColorHelper;

/**
 * Native Java/XML mission detail screen controller (R02, R03, R06).
 * Shows local Europe/London time alongside explicit UTC reference and honest missing-data labels.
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
    private TextView localTimeView;
    private TextView utcTimeView;
    private TextView precisionView;
    private TextView windowView;
    private TextView descriptionView;
    private TextView providerView;
    private TextView vehicleView;
    private TextView orbitView;
    private TextView siteView;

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
        localTimeView = rootView.findViewById(R.id.detail_local_time);
        utcTimeView = rootView.findViewById(R.id.detail_utc_time);
        precisionView = rootView.findViewById(R.id.detail_precision);
        windowView = rootView.findViewById(R.id.detail_window);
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
    }

    @Override
    public void detach() {
        rootView = null;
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

    public void bind(Launch launch, boolean missingFromFeed, long nowUtc) {
        if (rootView == null || launch == null) {
            return;
        }
        Context context = rootView.getContext();

        titleView.setText(launch.getName());
        UiColorHelper.StatusBadge badge = UiColorHelper.badgeFor(launch, nowUtc);
        statusDot.setBackgroundResource(badge.dotDrawableRes);
        statusText.setText(badge.labelRes);
        statusText.setTextColor(UiColorHelper.getColor(context, badge.textColorRes));

        missingBanner.setVisibility(missingFromFeed ? View.VISIBLE : View.GONE);

        localTimeView.setText(TimeFormatter.formatLaunchScheduleSummary(launch));
        if (launch.getNetUtc() != null
                && (launch.getPrecision() == LaunchPrecision.EXACT
                        || launch.getPrecision() == LaunchPrecision.ESTIMATED)) {
            utcTimeView.setText(TimeFormatter.formatUtcDateTime(launch.getNetUtc()));
        } else {
            utcTimeView.setText(R.string.detail_utc_unavailable);
        }

        precisionView.setText(formatPrecision(launch));
        windowView.setText(formatWindow(context, launch));

        descriptionView.setText(nonEmptyOrFallback(
                launch.getDescription(), context.getString(R.string.description_unavailable)));
        providerView.setText(nonEmptyOrFallback(
                launch.getProvider(), context.getString(R.string.provider_unavailable)));
        vehicleView.setText(nonEmptyOrFallback(
                launch.getRocket(), context.getString(R.string.vehicle_unavailable)));
        orbitView.setText(nonEmptyOrFallback(
                launch.getOrbit(), context.getString(R.string.orbit_unavailable)));

        String siteText = formatSite(context, launch);
        siteView.setText(siteText);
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

    private static String formatWindow(Context context, Launch launch) {
        if (!launch.hasValidWindow() || launch.getPrecision() != LaunchPrecision.EXACT) {
            return context.getString(R.string.detail_window_unavailable);
        }
        String startUk = TimeFormatter.formatClockTimeUk(launch.getWindowStartUtc());
        String endUk = TimeFormatter.formatClockTimeUk(launch.getWindowEndUtc());
        return startUk + " – " + endUk + " UK";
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
}
