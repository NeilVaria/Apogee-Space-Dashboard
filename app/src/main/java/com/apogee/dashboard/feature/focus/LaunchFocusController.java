package com.apogee.dashboard.feature.focus;

import android.content.Context;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import com.apogee.dashboard.R;
import com.apogee.dashboard.core.domain.DashboardEvaluation;
import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchSnapshot;
import com.apogee.dashboard.core.domain.LaunchStatus;
import com.apogee.dashboard.core.domain.TimeFormatter;
import com.apogee.dashboard.core.navigation.ScreenController;
import com.apogee.dashboard.feature.common.UiColorHelper;
import java.util.Locale;

/**
 * Text-only S03 Launch Focus controller (R10, T16).
 * Shown only for precise, active, fresh future launches <=60 minutes from NET.
 * Never claims live telemetry, updates only countdown digits on 1 Hz ticks, and provides
 * one-tap return to ambient dashboard (suppressing auto-reentry for this launch) or detail.
 */
public final class LaunchFocusController implements ScreenController {
    public interface Callbacks {
        void onReturnToDashboard();

        void onMissionDetailsRequested(Launch launch);
    }

    private final Callbacks callbacks;

    private View rootView;
    private View statusDot;
    private TextView statusText;
    private TextView titleView;
    private TextView subtitleView;
    private TextView timerLabel;
    private View unitHoursGroup;
    private TextView colonHours;
    private TextView countdownHours;
    private TextView countdownMinutes;
    private TextView colonMinutes;
    private TextView countdownSeconds;
    private TextView whenView;
    private Button dashboardButton;
    private Button detailsButton;

    private String lastVisualKey;

    public LaunchFocusController(Callbacks callbacks) {
        this.callbacks = callbacks;
    }

    @Override
    public void attach(ViewGroup container) {
        LayoutInflater inflater = LayoutInflater.from(container.getContext());
        rootView = inflater.inflate(R.layout.view_launch_focus, container, false);
        container.removeAllViews();
        container.addView(rootView);

        statusDot = rootView.findViewById(R.id.focus_status_dot);
        statusText = rootView.findViewById(R.id.focus_status_text);
        titleView = rootView.findViewById(R.id.focus_title);
        subtitleView = rootView.findViewById(R.id.focus_subtitle);
        timerLabel = rootView.findViewById(R.id.focus_timer_label);
        unitHoursGroup = rootView.findViewById(R.id.focus_unit_hours_group);
        colonHours = rootView.findViewById(R.id.focus_colon_hours);
        countdownHours = rootView.findViewById(R.id.focus_countdown_hours);
        countdownMinutes = rootView.findViewById(R.id.focus_countdown_minutes);
        colonMinutes = rootView.findViewById(R.id.focus_colon_minutes);
        countdownSeconds = rootView.findViewById(R.id.focus_countdown_seconds);
        whenView = rootView.findViewById(R.id.focus_when);
        dashboardButton = rootView.findViewById(R.id.focus_dashboard_button);
        detailsButton = rootView.findViewById(R.id.focus_details_button);

        applyLargeFontErgonomics(container.getContext());

        dashboardButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onReturnToDashboard();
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
        callbacks.onReturnToDashboard();
        return true;
    }

    public void renderFull(LaunchSnapshot snapshot, DashboardEvaluation eval, long nowUtc) {
        if (rootView == null || eval == null || eval.getFeatured() == null) {
            return;
        }
        lastVisualKey = buildVisualKey(snapshot, eval);
        bindFocus(eval.getFeatured(), eval, nowUtc);
    }

    public void onTick(LaunchSnapshot snapshot, DashboardEvaluation eval, long nowUtc) {
        if (rootView == null || eval == null || eval.getFeatured() == null) {
            return;
        }
        String key = buildVisualKey(snapshot, eval);
        if (!key.equals(lastVisualKey)) {
            lastVisualKey = key;
            bindFocus(eval.getFeatured(), eval, nowUtc);
            return;
        }
        if (eval.isCountdownActive()) {
            bindCountdownDigits(eval.getCountdownSeconds());
        }
    }

    private void bindFocus(final Launch featured, DashboardEvaluation eval, long nowUtc) {
        Context context = rootView.getContext();
        UiColorHelper.StatusBadge badge = UiColorHelper.badgeFor(featured, nowUtc);
        statusDot.setBackgroundResource(badge.dotDrawableRes);
        statusText.setText(badge.labelRes);
        statusText.setTextColor(UiColorHelper.getColor(context, badge.textColorRes));

        titleView.setText(featured.getName());
        String provider = featured.getProvider() != null
                ? featured.getProvider()
                : context.getString(R.string.provider_unavailable);
        String rocket = featured.getRocket() != null
                ? featured.getRocket()
                : context.getString(R.string.vehicle_unavailable);
        String location = featured.getLocation() != null
                ? featured.getLocation()
                : (featured.getSite() != null ? featured.getSite() : context.getString(R.string.site_unavailable));
        subtitleView.setText(context.getString(R.string.focus_subtitle_format, provider, rocket, location));

        timerLabel.setText(featured.getStatus() == LaunchStatus.TENTATIVE
                ? R.string.timer_label_tentative_countdown
                : R.string.timer_label_countdown);

        if (eval.isCountdownActive()) {
            bindCountdownDigits(eval.getCountdownSeconds());
        }
        whenView.setText(TimeFormatter.formatLaunchScheduleSummary(featured));

        detailsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onMissionDetailsRequested(featured);
            }
        });
    }

    private void bindCountdownDigits(long totalSeconds) {
        TimeFormatter.CountdownParts parts = TimeFormatter.splitCountdown(totalSeconds);
        boolean showHours = parts.hours > 0L || parts.days > 0L;
        unitHoursGroup.setVisibility(showHours ? View.VISIBLE : View.GONE);
        colonHours.setVisibility(showHours ? View.VISIBLE : View.GONE);
        if (showHours) {
            long totalHours = parts.days * 24L + parts.hours;
            countdownHours.setText(String.format(Locale.UK, "%02d", totalHours));
        }
        countdownMinutes.setText(String.format(Locale.UK, "%02d", parts.minutes));
        countdownSeconds.setText(String.format(Locale.UK, "%02d", parts.seconds));
    }

    private void applyLargeFontErgonomics(Context context) {
        float fontScale = context.getResources().getConfiguration().fontScale;
        titleView.setMaxLines(titleMaxLinesForFontScale(fontScale));
        if (fontScale < 1.5f) {
            return;
        }
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        timerLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        whenView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        float compactSp = 32f;
        countdownHours.setTextSize(TypedValue.COMPLEX_UNIT_SP, compactSp);
        colonHours.setTextSize(TypedValue.COMPLEX_UNIT_SP, compactSp);
        countdownMinutes.setTextSize(TypedValue.COMPLEX_UNIT_SP, compactSp);
        colonMinutes.setTextSize(TypedValue.COMPLEX_UNIT_SP, compactSp);
        countdownSeconds.setTextSize(TypedValue.COMPLEX_UNIT_SP, compactSp);
    }

    public static int titleMaxLinesForFontScale(float fontScale) {
        return fontScale >= 1.5f ? 1 : 2;
    }

    public static String buildVisualKey(LaunchSnapshot snapshot, DashboardEvaluation eval) {
        Launch featured = eval != null ? eval.getFeatured() : null;
        String featuredId = featured != null ? featured.getId() : "none";
        String featuredName = featured != null ? featured.getName() : "";
        String status = featured != null ? featured.getStatus().name() : "none";
        long net = featured != null && featured.getNetUtc() != null ? featured.getNetUtc() : -1L;
        long fetchedAt = snapshot != null ? snapshot.getFetchedAtUtc() : 0L;
        boolean eligible = eval != null && eval.isFocusEligible();
        boolean stale = eval != null && eval.isStale();
        boolean clockBad = eval != null && eval.isClockBad();
        return fetchedAt + "|" + featuredId + "|" + featuredName + "|" + status + "|"
                + net + "|" + eligible + "|" + stale + "|" + clockBad;
    }
}
