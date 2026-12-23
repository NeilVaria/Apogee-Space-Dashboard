package com.apogee.dashboard.feature.dashboard;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.apogee.dashboard.R;
import com.apogee.dashboard.core.domain.DashboardEvaluation;
import com.apogee.dashboard.core.domain.DisplayCategory;
import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchSelector;
import com.apogee.dashboard.core.domain.LaunchSnapshot;
import com.apogee.dashboard.core.domain.LaunchStatus;
import com.apogee.dashboard.core.domain.RepositoryState;
import com.apogee.dashboard.core.domain.TimeFormatter;
import com.apogee.dashboard.core.navigation.ScreenController;
import com.apogee.dashboard.data.ll2.Ll2Adapter;
import com.apogee.dashboard.feature.common.UiColorHelper;
import java.util.List;
import java.util.Locale;

/**
 * Native Java/XML dashboard screen controller (B05: R01, R03–R06, T03, T04, T08).
 * Renders featured mission, monotonic-ticked countdown (without bulk rebinding),
 * bounded upcoming scrollable list with explicit page-cap coverage label,
 * and honest loading/empty/error/stale/clock-warning/partial/hold states.
 */
public final class DashboardController implements ScreenController {
    public interface Callbacks {
        void onMissionSelected(Launch launch, int currentScrollY);

        void onLaunchFocusRequested(Launch launch, int currentScrollY);

        void onRefreshRequested();
    }

    private final Callbacks callbacks;

    private View rootView;
    private Button pinnedMissionButton;
    private TextView overviewBox;
    private View bannerView;
    private TextView bannerText;
    private Button bannerAction;
    private TextView countLabel;

    private View loadingPanel;
    private View emptyPanel;
    private TextView emptyTitle;
    private TextView emptyBody;
    private Button emptyRefreshButton;
    private View contentSplit;

    private View heroCard;
    private View heroStatusDot;
    private TextView heroStatusText;
    private TextView heroTitle;
    private TextView heroSubtitle;
    private TextView heroTimerLabel;
    private View heroCountdownRow;
    private View unitDaysGroup;
    private View colonDays;
    private TextView countdownDays;
    private TextView countdownHours;
    private TextView countdownMinutes;
    private TextView countdownSeconds;
    private TextView heroStateText;
    private TextView heroWhen;
    private TextView heroSite;
    private TextView heroLocation;
    private Button heroFocusButton;
    private Button heroDetailsButton;

    private TextView upcomingCountLabel;
    private ScrollView upcomingScroll;
    private LinearLayout upcomingListContainer;
    private TextView upcomingEmptyText;

    private String lastVisualKey;
    private String highlightedLaunchId;
    private int pendingScrollY;
    private boolean hasPendingScrollRestore;
    private boolean filtered, schedulePage;

    private boolean overview;
    private long overviewMinute = -1;

    public void configure(boolean spaceX, boolean active, int cards, boolean showSummary,
            boolean schedule, int seconds, boolean paused) {
        filtered = active;
        overview = (showSummary && cards != 2) || schedule;
        View hero = rootView.findViewById(R.id.hero_scroll);
        View list = rootView.findViewById(R.id.list_card);
        View gap = rootView.findViewById(R.id.card_gap);
        ViewGroup split = (ViewGroup) hero.getParent();
        View first = cards == 1 ? list : hero;
        if (split.getChildAt(0) != first) {
            split.removeView(first);
            split.addView(first, 0);
            split.removeView(gap);
            split.addView(gap, 1);
        }
        list.setVisibility(!schedule && cards == 2 ? View.GONE : View.VISIBLE);
        gap.setVisibility(!schedule && cards < 2 ? View.VISIBLE : View.GONE);
        schedule = schedule || cards == 3;
        schedulePage = schedule;
        TextView title = rootView.findViewById(R.id.display_heading);
        String heading = spaceX ? "SpaceX only" : active ? "Filtered" : schedule ? "Schedule" : "Launch dashboard";
        if (seconds > 0) heading += paused ? " · Paused" : " · " + seconds + "s";
        title.setText(heading);
        rootView.findViewById(R.id.hero_scroll).setVisibility(schedule ? View.GONE : View.VISIBLE);
        TextView listTitle = rootView.findViewById(R.id.schedule_heading);
        listTitle.setText(schedule ? "Launch schedule" : "Following launches");
    }

    public DashboardController(Callbacks callbacks) {
        this.callbacks = callbacks;
    }

    /**
     * Sets initial selection and scroll offset when attaching or returning from Mission Detail.
     */
    public void setInitialState(String highlightedLaunchId, int initialScrollY) {
        this.highlightedLaunchId = highlightedLaunchId;
        this.pendingScrollY = Math.max(0, initialScrollY);
        this.hasPendingScrollRestore = true;
    }

    /**
     * Updates highlighted selection without overriding the user's current live scroll offset.
     */
    public void updateHighlightedLaunch(String highlightedLaunchId) {
        this.highlightedLaunchId = highlightedLaunchId;
    }

    public int getCurrentScrollY() {
        return upcomingScroll != null ? upcomingScroll.getScrollY() : pendingScrollY;
    }

    @Override
    public void attach(ViewGroup container) {
        LayoutInflater inflater = LayoutInflater.from(container.getContext());
        rootView = inflater.inflate(R.layout.view_dashboard, container, false);
        container.removeAllViews();
        container.addView(rootView);

        bannerView = rootView.findViewById(R.id.dashboard_banner);
        pinnedMissionButton = rootView.findViewById(R.id.pinned_mission);
        overviewBox = rootView.findViewById(R.id.dashboard_overview_box);
        bannerText = rootView.findViewById(R.id.dashboard_banner_text);
        bannerAction = rootView.findViewById(R.id.dashboard_banner_action);
        countLabel = rootView.findViewById(R.id.dashboard_count_label);

        loadingPanel = rootView.findViewById(R.id.dashboard_loading_panel);
        emptyPanel = rootView.findViewById(R.id.dashboard_empty_panel);
        emptyTitle = rootView.findViewById(R.id.dashboard_empty_title);
        emptyBody = rootView.findViewById(R.id.dashboard_empty_body);
        emptyRefreshButton = rootView.findViewById(R.id.dashboard_empty_refresh);
        contentSplit = rootView.findViewById(R.id.dashboard_content_split);

        heroCard = rootView.findViewById(R.id.hero_card);
        heroStatusDot = rootView.findViewById(R.id.hero_status_dot);
        heroStatusText = rootView.findViewById(R.id.hero_status_text);
        heroTitle = rootView.findViewById(R.id.hero_title);
        heroSubtitle = rootView.findViewById(R.id.hero_subtitle);
        heroTimerLabel = rootView.findViewById(R.id.hero_timer_label);
        heroCountdownRow = rootView.findViewById(R.id.hero_countdown_row);
        unitDaysGroup = rootView.findViewById(R.id.unit_days_group);
        colonDays = rootView.findViewById(R.id.colon_days);
        countdownDays = rootView.findViewById(R.id.countdown_days);
        countdownHours = rootView.findViewById(R.id.countdown_hours);
        countdownMinutes = rootView.findViewById(R.id.countdown_minutes);
        countdownSeconds = rootView.findViewById(R.id.countdown_seconds);
        heroStateText = rootView.findViewById(R.id.hero_state_text);
        heroWhen = rootView.findViewById(R.id.hero_when);
        heroSite = rootView.findViewById(R.id.hero_site);
        heroLocation = rootView.findViewById(R.id.hero_location);
        heroFocusButton = rootView.findViewById(R.id.hero_focus_button);
        heroDetailsButton = rootView.findViewById(R.id.hero_details_button);

        applyLargeFontHeroErgonomics(container.getContext());

        upcomingCountLabel = rootView.findViewById(R.id.upcoming_count_label);
        upcomingScroll = rootView.findViewById(R.id.upcoming_scroll);
        upcomingListContainer = rootView.findViewById(R.id.upcoming_list_container);
        upcomingEmptyText = rootView.findViewById(R.id.upcoming_empty_text);

        emptyRefreshButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onRefreshRequested();
            }
        });
        lastVisualKey = null;
    }

    /**
     * Binds the optional pinned-mission bar encapsulated inside DashboardController (P2-04).
     */
    public void bindPinnedMission(
            boolean show, String label, View.OnClickListener clickListener) {
        if (pinnedMissionButton == null) {
            return;
        }
        pinnedMissionButton.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            pinnedMissionButton.setText(label);
            pinnedMissionButton.setOnClickListener(clickListener);
        } else {
            pinnedMissionButton.setOnClickListener(null);
        }
    }

    @Override
    public void detach() {
        if (upcomingScroll != null) {
            pendingScrollY = upcomingScroll.getScrollY();
        }
        rootView = null;
        pinnedMissionButton = null;
        overviewBox = null;
        upcomingScroll = null;
        upcomingListContainer = null;
        lastVisualKey = null;
    }

    @Override
    public void onResume() {
    }

    @Override
    public void onPause() {
        if (upcomingScroll != null) {
            pendingScrollY = upcomingScroll.getScrollY();
        }
    }

    @Override
    public boolean onBackPressed() {
        return false;
    }

    public void renderFull(RepositoryState state, long nowUtc) {
        if (rootView == null || state == null) {
            return;
        }
        LaunchSnapshot snapshot = state.getSnapshot();
        DashboardEvaluation eval = LaunchSelector.evaluate(snapshot, nowUtc);
        lastVisualKey = buildStateVisualKey(state, snapshot, eval);
        bindEvaluation(state, snapshot, eval, nowUtc);
    }

    /**
     * Updates only the countdown digits on 1 Hz ticks without rebinding the full layout,
     * falling back to a full rebind only if the featured launch, timing, or display state transitions.
     */
    public void onTick(RepositoryState state, long nowUtc) {
        if (rootView == null || state == null) {
            return;
        }
        LaunchSnapshot snapshot = state.getSnapshot();
        DashboardEvaluation eval = LaunchSelector.evaluate(snapshot, nowUtc);
        String key = buildStateVisualKey(state, snapshot, eval);
        if (!key.equals(lastVisualKey) || (overview && overviewMinute != nowUtc / 60000L)) {
            lastVisualKey = key;
            bindEvaluation(state, snapshot, eval, nowUtc);
            return;
        }
        if (!state.isNoCacheError() && eval.isCountdownActive()) {
            bindCountdownDigits(eval.getCountdownSeconds());
        }
    }

    private void bindEvaluation(
            RepositoryState state,
            final LaunchSnapshot snapshot,
            DashboardEvaluation eval,
            long nowUtc) {
        Context context = rootView.getContext();
        DisplayCategory category = eval.getDisplayCategory();

        overviewMinute = nowUtc / 60000L;
        bindBanner(context, snapshot, eval);

        if (state.isNoCacheError()) {
            countLabel.setText(R.string.footer_condition_error);
            loadingPanel.setVisibility(View.GONE);
            emptyPanel.setVisibility(View.VISIBLE);
            contentSplit.setVisibility(View.GONE);
            emptyTitle.setText(R.string.no_cache_error_title);
            emptyBody.setText(state.getErrorMessage() != null
                    ? state.getErrorMessage()
                    : context.getString(R.string.no_cache_error_body));
            emptyRefreshButton.setText(R.string.retry_action);
            return;
        }

        if (category == DisplayCategory.LOADING) {
            countLabel.setText(R.string.footer_condition_loading);
            loadingPanel.setVisibility(View.VISIBLE);
            emptyPanel.setVisibility(View.GONE);
            contentSplit.setVisibility(View.GONE);
            return;
        }

        if (category == DisplayCategory.EMPTY || eval.getFeatured() == null) {
            countLabel.setText(R.string.dashboard_empty_count);
            loadingPanel.setVisibility(View.GONE);
            emptyPanel.setVisibility(View.VISIBLE);
            contentSplit.setVisibility(View.GONE);
            emptyTitle.setText(filtered ? R.string.no_matches : R.string.empty_title);
            emptyBody.setText(filtered ? R.string.no_matches_body : R.string.empty_body);
            emptyRefreshButton.setText(R.string.check_again_action);
            return;
        }

        loadingPanel.setVisibility(View.GONE);
        emptyPanel.setVisibility(View.GONE);
        contentSplit.setVisibility(View.VISIBLE);

        // Preserve live scroll position across in-place rebinds, or consume one-shot restore on attach/back.
        final int targetScrollY;
        if (hasPendingScrollRestore) {
            targetScrollY = pendingScrollY;
            hasPendingScrollRestore = false;
        } else if (upcomingScroll != null) {
            targetScrollY = upcomingScroll.getScrollY();
        } else {
            targetScrollY = 0;
        }

        countLabel.setText(formatCoverageLabel(context, snapshot, eval.getAllCandidates().size()));

        final Launch featured = eval.getFeatured();
        bindHeroCard(context, featured, eval, nowUtc);
        bindUpcomingList(context, schedulePage ? eval.getAllCandidates() : eval.getUpcomingFollowing(), nowUtc);
        if (overviewBox != null) {
            if (overview) {
                overviewBox.setText(com.apogee.dashboard.core.domain.Schedule.overview(snapshot, nowUtc));
                overviewBox.setVisibility(View.VISIBLE);
            } else {
                overviewBox.setVisibility(View.GONE);
            }
        }

        if (targetScrollY > 0 && upcomingScroll != null) {
            upcomingScroll.post(new Runnable() {
                @Override
                public void run() {
                    if (upcomingScroll != null) {
                        upcomingScroll.scrollTo(0, targetScrollY);
                    }
                }
            });
        }
    }

    private void bindBanner(
            Context context, final LaunchSnapshot snapshot, DashboardEvaluation eval) {
        if (snapshot != null && snapshot.getNoticeBanner() != null
                && !snapshot.getNoticeBanner().trim().isEmpty()) {
            bannerView.setVisibility(View.VISIBLE);
            bannerText.setText(snapshot.getNoticeBanner());
            final Launch target = snapshot.findById(snapshot.getNoticeLaunchId());
            if (target != null) {
                bannerAction.setVisibility(View.VISIBLE);
                bannerAction.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        callbacks.onMissionSelected(target, getCurrentScrollY());
                    }
                });
            } else {
                bannerAction.setVisibility(View.GONE);
            }
            return;
        }

        if (eval.isClockBad()) {
            bannerView.setVisibility(View.VISIBLE);
            bannerText.setText(R.string.dashboard_banner_clock);
            bannerAction.setVisibility(View.GONE);
            return;
        }

        if (eval.isVeryStale()) {
            bannerView.setVisibility(View.VISIBLE);
            bannerText.setText(context.getString(
                    R.string.dashboard_banner_very_stale,
                    TimeFormatter.formatAgeHuman(eval.getSnapshotAgeMinutes())));
            bannerAction.setVisibility(View.GONE);
            return;
        }

        if (eval.isStale()) {
            bannerView.setVisibility(View.VISIBLE);
            bannerText.setText(context.getString(
                    R.string.dashboard_banner_stale,
                    TimeFormatter.formatAgeHuman(eval.getSnapshotAgeMinutes())));
            bannerAction.setVisibility(View.GONE);
            return;
        }

        if (snapshot != null && snapshot.isPartial()) {
            bannerView.setVisibility(View.VISIBLE);
            bannerText.setText(R.string.dashboard_banner_partial);
            bannerAction.setVisibility(View.GONE);
            return;
        }

        bannerView.setVisibility(View.GONE);
    }

    private void bindHeroCard(
            Context context,
            final Launch featured,
            DashboardEvaluation eval,
            long nowUtc) {
        UiColorHelper.StatusBadge badge = UiColorHelper.badgeFor(featured, nowUtc);
        heroStatusDot.setBackgroundResource(badge.dotDrawableRes);
        heroStatusText.setText(badge.labelRes);
        heroStatusText.setTextColor(UiColorHelper.getColor(context, badge.textColorRes));

        heroTitle.setText(featured.getName());
        String provider = featured.getProvider() != null
                ? featured.getProvider()
                : context.getString(R.string.provider_unavailable);
        String rocket = featured.getRocket() != null
                ? featured.getRocket()
                : context.getString(R.string.vehicle_unavailable);
        heroSubtitle.setText(context.getString(R.string.hero_subtitle_format, provider, rocket));

        if (eval.isCountdownActive()) {
            heroTimerLabel.setText(featured.getStatus() == LaunchStatus.TENTATIVE
                    ? R.string.timer_label_tentative_countdown
                    : R.string.timer_label_countdown);
            heroCountdownRow.setVisibility(View.VISIBLE);
            heroStateText.setVisibility(View.GONE);
            bindCountdownDigits(eval.getCountdownSeconds());
        } else {
            heroTimerLabel.setText(R.string.timer_label_planned);
            heroCountdownRow.setVisibility(View.GONE);
            heroStateText.setVisibility(View.VISIBLE);
            heroStateText.setText(resolveStateCopy(context, eval));
        }

        String summary = TimeFormatter.formatLaunchScheduleSummary(featured);
        heroWhen.setText(summary);

        heroSite.setText(featured.getSite() != null
                ? featured.getSite()
                : context.getString(R.string.site_unavailable));
        heroLocation.setText(featured.getLocation() != null ? featured.getLocation() : "");
        heroLocation.setVisibility(
                featured.getLocation() != null && !featured.getLocation().isEmpty()
                        ? View.VISIBLE
                        : View.GONE);

        heroCard.setContentDescription(
                featured.getName() + ", " + context.getString(badge.labelRes) + ", " + summary);

        View.OnClickListener openFeatured = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onMissionSelected(featured, getCurrentScrollY());
            }
        };
        heroCard.setOnClickListener(openFeatured);
        heroDetailsButton.setOnClickListener(openFeatured);

        if (heroFocusButton != null) {
            if (eval.isFocusEligible()) {
                heroFocusButton.setVisibility(View.VISIBLE);
                heroFocusButton.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        callbacks.onLaunchFocusRequested(featured, getCurrentScrollY());
                    }
                });
            } else {
                heroFocusButton.setVisibility(View.GONE);
                heroFocusButton.setOnClickListener(null);
            }
        }
    }

    private void bindCountdownDigits(Long totalSeconds) {
        if (totalSeconds == null) {
            return;
        }
        TimeFormatter.CountdownParts parts = TimeFormatter.splitCountdown(totalSeconds);
        int daysVisibility = parts.showDays ? View.VISIBLE : View.GONE;
        unitDaysGroup.setVisibility(daysVisibility);
        colonDays.setVisibility(daysVisibility);
        if (parts.showDays) {
            countdownDays.setText(String.format(Locale.UK, "%02d", parts.days));
        }
        countdownHours.setText(String.format(Locale.UK, "%02d", parts.hours));
        countdownMinutes.setText(String.format(Locale.UK, "%02d", parts.minutes));
        countdownSeconds.setText(String.format(Locale.UK, "%02d", parts.seconds));
    }

    private String resolveStateCopy(Context context, DashboardEvaluation eval) {
        switch (eval.getDisplayCategory()) {
            case CLOCK_WARNING:
                return context.getString(R.string.state_clock_warning);
            case HOLD:
                return context.getString(R.string.state_countdown_hold);
            case STALE:
                return eval.isVeryStale()
                        ? context.getString(R.string.state_very_stale)
                        : context.getString(R.string.state_last_known);
            case AWAITING_UPDATE:
                return context.getString(R.string.state_awaiting_update);
            case IN_FLIGHT:
                return context.getString(R.string.state_in_flight);
            case TIME_TBC:
                return context.getString(R.string.state_time_tbc);
            case DATE_APPROXIMATE:
                return context.getString(R.string.state_date_approximate);
            case STATUS_UNCONFIRMED:
            default:
                return context.getString(R.string.state_unconfirmed);
        }
    }

    private void bindUpcomingList(Context context, List<Launch> following, long nowUtc) {
        upcomingListContainer.removeAllViews();
        upcomingCountLabel.setText(String.format(Locale.UK, "%d queued", following.size()));
        if (following.isEmpty()) {
            upcomingEmptyText.setVisibility(View.VISIBLE);
            return;
        }
        upcomingEmptyText.setVisibility(View.GONE);
        LayoutInflater inflater = LayoutInflater.from(context);
        int size = following.size();
        for (int i = 0; i < size; i++) {
            final Launch launch = following.get(i);
            View item = inflater.inflate(R.layout.item_upcoming_launch, upcomingListContainer, false);
            View rowRoot = item.findViewById(R.id.row_root);
            View statusDot = item.findViewById(R.id.row_status_dot);
            TextView title = item.findViewById(R.id.row_title);
            TextView subtitle = item.findViewById(R.id.row_subtitle);
            TextView timePrimary = item.findViewById(R.id.row_time_primary);
            TextView timeSecondary = item.findViewById(R.id.row_time_secondary);
            View divider = item.findViewById(R.id.row_divider);

            UiColorHelper.StatusBadge badge = UiColorHelper.badgeFor(launch, nowUtc);
            statusDot.setBackgroundResource(badge.dotDrawableRes);
            title.setText(launch.getName());
            String provider = launch.getProvider() != null
                    ? launch.getProvider()
                    : context.getString(R.string.provider_unavailable);
            String rocket = launch.getRocket() != null
                    ? launch.getRocket()
                    : context.getString(R.string.vehicle_unavailable);
            subtitle.setText(context.getString(R.string.row_subtitle_format, provider, rocket));
            String primaryTime = TimeFormatter.formatRowPrimaryTime(launch);
            String secondaryTime = TimeFormatter.formatRowSecondaryDate(launch, nowUtc);
            timePrimary.setText(primaryTime);
            timeSecondary.setText(secondaryTime);
            divider.setVisibility(i == size - 1 ? View.GONE : View.VISIBLE);
            rowRoot.setSelected(launch.getId().equals(highlightedLaunchId));
            rowRoot.setContentDescription(launch.getName() + ", "
                    + context.getString(badge.labelRes) + ", " + primaryTime + " " + secondaryTime);

            rowRoot.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    callbacks.onMissionSelected(launch, getCurrentScrollY());
                }
            });
            upcomingListContainer.addView(item);
        }
    }

    /**
     * At large system font scales (>= 1.5x, e.g. 200% T08), compact hero title/subtitle line caps
     * and countdown digit sizing (still in scaled sp) keep the primary countdown and scheduled
     * launch time visible above the fold without scrolling (SCREENS.md line 20).
     */
    private void applyLargeFontHeroErgonomics(Context context) {
        float fontScale = context.getResources().getConfiguration().fontScale;
        heroTitle.setMaxLines(heroTitleMaxLinesForFontScale(fontScale));
        heroSubtitle.setMaxLines(heroSubtitleMaxLinesForFontScale(fontScale));
        if (!isLargeFontScale(fontScale)) {
            return;
        }
        heroTitle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 20f);
        heroSubtitle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13f);
        heroTimerLabel.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10f);
        heroWhen.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14f);
        heroStateText.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 20f);

        float compactDigitSp = 28f;
        countdownDays.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, compactDigitSp);
        countdownHours.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, compactDigitSp);
        countdownMinutes.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, compactDigitSp);
        countdownSeconds.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, compactDigitSp);
        if (heroCountdownRow instanceof ViewGroup) {
            ViewGroup row = (ViewGroup) heroCountdownRow;
            for (int i = 0; i < row.getChildCount(); i++) {
                View child = row.getChildAt(i);
                if (child instanceof TextView) {
                    ((TextView) child).setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, compactDigitSp);
                }
            }
        }

        // Tighten vertical margins between title, subtitle, timer label and scheduled time at >=1.5x
        setTopMarginPx(heroTitle, dpToPx(context, 6));
        setTopMarginPx(heroTimerLabel, dpToPx(context, 8));
        setTopMarginPx(heroWhen, dpToPx(context, 6));
    }

    private static void setTopMarginPx(View view, int topPx) {
        ViewGroup.LayoutParams lp = view.getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) {
            ((ViewGroup.MarginLayoutParams) lp).topMargin = topPx;
            view.setLayoutParams(lp);
        }
    }

    private static int dpToPx(Context context, int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }

    public static boolean isLargeFontScale(float fontScale) {
        return fontScale >= 1.5f;
    }

    public static int heroTitleMaxLinesForFontScale(float fontScale) {
        return isLargeFontScale(fontScale) ? 1 : 3;
    }

    public static int heroSubtitleMaxLinesForFontScale(float fontScale) {
        return isLargeFontScale(fontScale) ? 1 : 2;
    }

    /**
     * Per API_CONTRACTS.md, explicitly labels bounded page coverage when the 20-item page is full.
     */
    public static boolean isPageCapExhausted(LaunchSnapshot snapshot) {
        return snapshot != null && snapshot.getLaunches().size() >= Ll2Adapter.MAX_LAUNCHES;
    }

    private static String formatCoverageLabel(
            Context context, LaunchSnapshot snapshot, int candidateCount) {
        if (isPageCapExhausted(snapshot)) {
            return context.getString(R.string.dashboard_coverage_cap, Ll2Adapter.MAX_LAUNCHES);
        }
        return String.format(
                Locale.UK, "%d %s · UK time",
                candidateCount, candidateCount == 1 ? "mission" : "missions");
    }

    private static String buildStateVisualKey(
            RepositoryState state, LaunchSnapshot snapshot, DashboardEvaluation eval) {
        return buildVisualKey(snapshot, eval) + "|"
                + state.isNoCacheError() + "|"
                + state.isOffline() + "|"
                + state.isRefreshing() + "|"
                + (state.getErrorMessage() != null ? state.getErrorMessage() : "");
    }

    public static String buildVisualKey(LaunchSnapshot snapshot, DashboardEvaluation eval) {
        Launch featured = eval.getFeatured();
        String featuredId = featured != null ? featured.getId() : "none";
        String featuredStatus = featured != null ? featured.getStatus().name() : "none";
        long featuredNet = featured != null && featured.getNetUtc() != null
                ? featured.getNetUtc() : -1L;
        String featuredPrecision = featured != null ? featured.getPrecision().name() : "none";
        long fetchedAt = snapshot != null ? snapshot.getFetchedAtUtc() : 0L;
        boolean partial = snapshot != null && snapshot.isPartial();
        String banner = snapshot != null && snapshot.getNoticeBanner() != null
                ? snapshot.getNoticeBanner()
                : "";
        return fetchedAt + "|" + featuredId + "|" + featuredStatus + "|" + featuredNet + "|"
                + featuredPrecision + "|" + eval.getDisplayCategory().name() + "|"
                + eval.isFocusEligible() + "|" + eval.isClockBad() + "|" + eval.isStale() + "|"
                + eval.isVeryStale() + "|" + partial + "|" + eval.getAllCandidates().size()
                + "|" + banner;
    }
}
