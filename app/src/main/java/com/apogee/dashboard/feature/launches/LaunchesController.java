package com.apogee.dashboard.feature.launches;

import com.apogee.dashboard.core.platform.ScreenRead;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.apogee.dashboard.ApogeeApplication;
import com.apogee.dashboard.R;
import com.apogee.dashboard.core.domain.DisplayPolicy;
import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchHistory;
import com.apogee.dashboard.core.domain.LaunchSnapshot;
import com.apogee.dashboard.core.domain.LaunchStatus;
import com.apogee.dashboard.core.domain.RepositoryState;
import com.apogee.dashboard.core.domain.Schedule;
import com.apogee.dashboard.core.domain.TimeFormatter;
import com.apogee.dashboard.core.flags.FeatureFlags;
import com.apogee.dashboard.core.flags.FeatureFlags.Source;
import com.apogee.dashboard.core.navigation.ScreenController;
import com.apogee.dashboard.data.HistoryStore;
import com.apogee.dashboard.data.MissionAlerts;
import com.apogee.dashboard.feature.common.UiColorHelper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Native Launches section controller (S05: B01, B03, B04, B13A, B14A, B15A).
 * Combines Upcoming (with local provider/rocket/country filters), Favourites,
 * and searchable History (LL2) inside cohesive dark-theme native views.
 */
public final class LaunchesController implements ScreenController {
    public interface Callbacks {
        void onMissionSelected(Launch launch);

        void onSavedMissionSelected(String launchId);

        void onFiltersChanged();
    }

    private enum SubTab { UPCOMING, FAVOURITES, HISTORY }

    private final ApogeeApplication app;
    private final SharedPreferences options;
    private final Callbacks callbacks;

    private View rootView;
    private Button tabUpcoming;
    private Button tabFavourites;
    private Button tabHistory;
    private TextView countLabel;
    private View filterStrip;
    private Button filterProviderBtn;
    private Button filterRocketBtn;
    private Button filterCountryBtn;
    private Button filterClearBtn;
    private View historyControls;
    private EditText historyQueryInput;
    private Button historySearchBtn;
    private Button historyLoadBtn;
    private TextView statusNote;
    private LinearLayout listContainer;

    private SubTab activeTab = SubTab.UPCOMING;
    private RepositoryState latestRawState;
    private long latestNowUtc;
    private int historyNextPage = 1;
    private final ScreenRead reads = new ScreenRead();
    private int generation;
    private boolean attached;
    private AlertDialog activePicker;

    public LaunchesController(
            ApogeeApplication app,
            SharedPreferences options,
            Callbacks callbacks) {
        this.app = app;
        this.options = options;
        this.callbacks = callbacks;
    }

    @Override
    public void attach(ViewGroup container) {
        LayoutInflater inflater = LayoutInflater.from(container.getContext());
        rootView = inflater.inflate(R.layout.view_launches, container, false);
        container.removeAllViews();
        container.addView(rootView);
        attached = true;

        tabUpcoming = rootView.findViewById(R.id.launches_tab_upcoming);
        tabFavourites = rootView.findViewById(R.id.launches_tab_favourites);
        tabHistory = rootView.findViewById(R.id.launches_tab_history);
        countLabel = rootView.findViewById(R.id.launches_count_label);
        filterStrip = rootView.findViewById(R.id.launches_filter_strip);
        filterProviderBtn = rootView.findViewById(R.id.launches_filter_provider);
        filterRocketBtn = rootView.findViewById(R.id.launches_filter_rocket);
        filterCountryBtn = rootView.findViewById(R.id.launches_filter_country);
        filterClearBtn = rootView.findViewById(R.id.launches_filter_clear);
        historyControls = rootView.findViewById(R.id.launches_history_controls);
        historyQueryInput = rootView.findViewById(R.id.launches_history_query);
        historySearchBtn = rootView.findViewById(R.id.launches_history_search_button);
        historyLoadBtn = rootView.findViewById(R.id.launches_history_load_button);
        statusNote = rootView.findViewById(R.id.launches_status_note);
        listContainer = rootView.findViewById(R.id.launches_list_container);

        tabUpcoming.setOnClickListener(v -> switchTab(SubTab.UPCOMING));
        tabFavourites.setOnClickListener(v -> switchTab(SubTab.FAVOURITES));
        tabHistory.setOnClickListener(v -> switchTab(SubTab.HISTORY));

        filterProviderBtn.setOnClickListener(v -> openFilterPicker("provider",
                rootView.getContext().getString(R.string.filter_provider_label)));
        filterRocketBtn.setOnClickListener(v -> openFilterPicker("rocket",
                rootView.getContext().getString(R.string.filter_rocket_label)));
        filterCountryBtn.setOnClickListener(v -> openFilterPicker("country",
                rootView.getContext().getString(R.string.filter_country_label)));
        filterClearBtn.setOnClickListener(v -> {
            options.edit()
                    .remove("provider")
                    .remove("rocket")
                    .remove("country")
                    .remove("spacex")
                    .apply();
            callbacks.onFiltersChanged();
            render();
        });

        historySearchBtn.setOnClickListener(v -> loadHistory(false));
        historyLoadBtn.setOnClickListener(v -> loadHistory(true));
        historyQueryInput.setOnEditorActionListener((v, actionId, event) -> {
            loadHistory(false);
            return true;
        });

        render();
    }

    @Override
    public void detach() {
        reads.cancel();
        attached = false;
        generation++;
        dismissPicker();
        rootView = null;
    }

    @Override
    public void onResume() {
        if (attached) {
            render();
        }
    }

    @Override
    public void onPause() {
        reads.pause();
        generation++;
        dismissPicker();
    }

    @Override
    public boolean onBackPressed() {
        if (activePicker != null && activePicker.isShowing()) {
            dismissPicker();
            return true;
        }
        return false;
    }

    public void updateState(RepositoryState rawState, long nowUtc) {
        this.latestRawState = rawState;
        this.latestNowUtc = nowUtc;
        if (attached && activeTab != SubTab.HISTORY) {
            render();
        }
    }

    private void switchTab(SubTab target) {
        if (activeTab == target) {
            return;
        }
        reads.cancel();
        activeTab = target;
        generation++;
        render();
    }

    private void render() {
        if (!attached || rootView == null) {
            return;
        }
        Context ctx = rootView.getContext();
        styleSubTab(ctx, tabUpcoming, activeTab == SubTab.UPCOMING);
        styleSubTab(ctx, tabFavourites, activeTab == SubTab.FAVOURITES);
        styleSubTab(ctx, tabHistory, activeTab == SubTab.HISTORY);

        filterStrip.setVisibility(activeTab == SubTab.UPCOMING ? View.VISIBLE : View.GONE);
        historyControls.setVisibility(activeTab == SubTab.HISTORY ? View.VISIBLE : View.GONE);

        if (activeTab == SubTab.UPCOMING) {
            statusNote.setVisibility(View.GONE);
            bindFilterButtons(ctx);
            renderUpcoming(ctx);
        } else if (activeTab == SubTab.FAVOURITES) {
            statusNote.setVisibility(View.GONE);
            renderFavourites(ctx);
        } else {
            loadHistory(false);
        }
    }

    private void bindFilterButtons(Context ctx) {
        String provider = options.getBoolean("spacex", false)
                ? "SpaceX"
                : options.getString("provider", "");
        String rocket = options.getString("rocket", "");
        String country = options.getString("country", "");
        String all = ctx.getString(R.string.filter_all);

        filterProviderBtn.setText(ctx.getString(R.string.option_pair,
                ctx.getString(R.string.filter_provider_label),
                provider.isEmpty() ? all : provider));
        filterRocketBtn.setText(ctx.getString(R.string.option_pair,
                ctx.getString(R.string.filter_rocket_label),
                rocket.isEmpty() ? all : rocket));
        filterCountryBtn.setText(ctx.getString(R.string.option_pair,
                ctx.getString(R.string.filter_country_label),
                country.isEmpty() ? all : country));

        styleSubTab(ctx, filterProviderBtn, !provider.isEmpty());
        styleSubTab(ctx, filterRocketBtn, !rocket.isEmpty());
        styleSubTab(ctx, filterCountryBtn, !country.isEmpty());
        boolean anyActive = !provider.isEmpty() || !rocket.isEmpty() || !country.isEmpty();
        filterClearBtn.setVisibility(anyActive ? View.VISIBLE : View.GONE);
    }

    private void renderUpcoming(Context ctx) {
        listContainer.removeAllViews();
        if (latestRawState == null || latestRawState.getSnapshot() == null
                || latestRawState.getSnapshot().isLoading()) {
            countLabel.setText(R.string.footer_condition_loading);
            addMessageRow(ctx, ctx.getString(R.string.loading_title));
            return;
        }
        String provider = options.getBoolean("spacex", false)
                ? "SpaceX"
                : options.getString("provider", "");
        String rocket = options.getString("rocket", "");
        String country = options.getString("country", "");
        RepositoryState filtered = DisplayPolicy.filter(latestRawState, provider, rocket, country);
        List<Launch> active = new ArrayList<>();
        for (Launch launch : filtered.getSnapshot().getLaunches()) {
            if (!launch.getStatus().isTerminal()) {
                active.add(launch);
            }
        }
        countLabel.setText(ctx.getString(R.string.dashboard_coverage_cap, active.size()));
        if (active.isEmpty()) {
            addMessageRow(ctx, ctx.getString(R.string.no_matches));
            return;
        }
        LayoutInflater inflater = LayoutInflater.from(ctx);
        for (int i = 0; i < active.size(); i++) {
            final Launch launch = active.get(i);
            View row = inflater.inflate(R.layout.item_upcoming_launch, listContainer, false);
            bindUpcomingRow(ctx, row, launch, i == active.size() - 1);
            row.setOnClickListener(v -> callbacks.onMissionSelected(launch));
            listContainer.addView(row);
        }
    }

    private void renderFavourites(Context ctx) {
        final int token = ++generation;
        listContainer.removeAllViews();
        countLabel.setText(R.string.saved_missions);
        app.getExecutors().runOnIo(() -> {
            SharedPreferences p = MissionAlerts.prefs(app);
            Set<String> idsSet = p.getStringSet("ids", Collections.emptySet());
            List<String> ids = new ArrayList<>(idsSet);
            Collections.sort(ids);
            String pinnedId = p.getString("pin", null);
            List<String[]> rows = new ArrayList<>();
            for (String id : ids) {
                String label = p.getString("label." + id, id);
                StringBuilder meta = new StringBuilder();
                if (id.equals(pinnedId)) {
                    meta.append("Pinned");
                }
                if (p.getBoolean("alert." + id, false)) {
                    if (meta.length() > 0) meta.append(" · ");
                    meta.append("15m reminder");
                }
                rows.add(new String[]{id, label, meta.length() == 0 ? "Favourite" : meta.toString()});
            }
            app.getExecutors().runOnMain(() -> {
                if (!attached || rootView == null || token != generation || activeTab != SubTab.FAVOURITES) {
                    return;
                }
                listContainer.removeAllViews();
                countLabel.setText(ctx.getString(R.string.saved_count_format, rows.size()));
                if (rows.isEmpty()) {
                    addMessageRow(ctx, ctx.getString(R.string.launches_favourites_empty));
                    return;
                }
                for (int i = 0; i < rows.size(); i++) {
                    final String id = rows.get(i)[0];
                    addActionRow(ctx, rows.get(i)[1], rows.get(i)[2], i == rows.size() - 1,
                            v -> callbacks.onSavedMissionSelected(id));
                }
            });
        });
    }

    private void loadHistory(boolean fetchNextPage) {
        if (!attached || rootView == null) {
            return;
        }
        final int token = ++generation;
        final int request = reads.begin();
        final String query = historyQueryInput.getText().toString().trim();
        final Context ctx = rootView.getContext();
        statusNote.setVisibility(View.VISIBLE);
        statusNote.setText(R.string.history_read);
        historySearchBtn.setEnabled(false);
        historyLoadBtn.setEnabled(false);

        app.getExecutors().runOnIo(() -> {
            if (!reads.current(request)) return;
            HistoryStore store = app.getHistory();
            String message = "";
            int nextUiPage = store.nextPage();
            if (fetchNextPage) {
                boolean offline = app.getLaunchDataSource().currentState().isOffline();
                if (nextUiPage > 10) {
                    message = "All 10 history pages cached";
                } else {
                    message = offline ? "Offline · cached history only"
                            : store.fetch(nextUiPage,
                                    () -> reads.current(request));
                    nextUiPage = store.nextPage();
                }
            }
            HistoryStore.Result result = store.search(query, 200);
            final int resolvedNextPage = nextUiPage;
            final String note = message;
            final int totalCached = result.total;
            final List<Launch> matched = result.rows;
            app.getExecutors().runOnMain(() -> {
                if (!attached || rootView == null || token != generation || activeTab != SubTab.HISTORY) {
                    return;
                }
                reads.complete(request);
                historyNextPage = resolvedNextPage;
                historySearchBtn.setEnabled(true);
                boolean permitted = FeatureFlags.permits(Source.HISTORY);
                historyLoadBtn.setEnabled(permitted && resolvedNextPage <= 10);
                if (!permitted) {
                    historyLoadBtn.setText(R.string.offline_only);
                } else if (resolvedNextPage > 10) {
                    historyLoadBtn.setText(R.string.history_all_cached);
                } else {
                    historyLoadBtn.setText(ctx.getString(R.string.load_history, resolvedNextPage));
                }

                String header = totalCached + " cached past launches · showing " + matched.size();
                if (!note.isEmpty()) {
                    header = note + " · " + header;
                }
                statusNote.setText(header);
                countLabel.setText(ctx.getString(R.string.history_count_format, matched.size(), totalCached));

                listContainer.removeAllViews();
                if (matched.isEmpty()) {
                    addMessageRow(ctx, ctx.getString(R.string.launches_history_empty));
                    return;
                }
                for (int i = 0; i < matched.size(); i++) {
                    final Launch launch = matched.get(i);
                    String[] parts = LaunchHistory.row(launch).split("\n", 2);
                    String primary = parts[0];
                    String secondary = parts.length > 1 ? parts[1] : "";
                    addActionRow(ctx, primary, secondary, i == matched.size() - 1,
                            v -> callbacks.onMissionSelected(launch));
                }
            });
        });
    }

    private void openFilterPicker(String key, String label) {
        if (!attached || rootView == null) {
            return;
        }
        final int token = ++generation;
        final LaunchSnapshot snapshot = latestRawState != null ? latestRawState.getSnapshot() : null;
        final Context ctx = rootView.getContext();
        app.getExecutors().runOnIo(() -> {
            List<String> choices = Schedule.choices(snapshot, key);
            app.getExecutors().runOnMain(() -> {
                if (!attached || rootView == null || token != generation) {
                    return;
                }
                dismissPicker();
                activePicker = new AlertDialog.Builder(ctx)
                        .setTitle(label + " · cached values")
                        .setItems(choices.toArray(new String[0]), (dialog, which) -> {
                            SharedPreferences.Editor editor = options.edit()
                                    .putString(key, which == 0 ? "" : choices.get(which));
                            if ("provider".equals(key)) {
                                editor.putBoolean("spacex", false);
                            }
                            editor.apply();
                            callbacks.onFiltersChanged();
                            render();
                        })
                        .show();
            });
        });
    }

    private void dismissPicker() {
        if (activePicker != null) {
            if (activePicker.isShowing()) {
                activePicker.dismiss();
            }
            activePicker = null;
        }
    }

    private void bindUpcomingRow(Context ctx, View row, Launch launch, boolean isLast) {
        View dot = row.findViewById(R.id.row_status_dot);
        TextView title = row.findViewById(R.id.row_title);
        TextView subtitle = row.findViewById(R.id.row_subtitle);
        TextView primaryTime = row.findViewById(R.id.row_time_primary);
        TextView secondaryTime = row.findViewById(R.id.row_time_secondary);
        View divider = row.findViewById(R.id.row_divider);

        UiColorHelper.StatusBadge badge = UiColorHelper.badgeFor(launch, latestNowUtc);
        dot.setBackgroundResource(badge.dotDrawableRes);
        title.setText(launch.getName());
        String provider = launch.getProvider() != null ? launch.getProvider()
                : ctx.getString(R.string.provider_unavailable);
        String rocket = launch.getRocket() != null ? launch.getRocket()
                : ctx.getString(R.string.vehicle_unavailable);
        subtitle.setText(ctx.getString(R.string.row_subtitle_format, provider, rocket));

        primaryTime.setText(TimeFormatter.formatRowPrimaryTime(launch));
        secondaryTime.setText(launch.getNetUtc() != null
                ? TimeFormatter.formatShortDateUk(launch.getNetUtc())
                : ctx.getString(badge.labelRes));
        divider.setVisibility(isLast ? View.GONE : View.VISIBLE);
    }

    private void addActionRow(
            Context ctx, String primary, String secondary, boolean isLast, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setBackgroundResource(R.drawable.bg_selectable_row);
        row.setClickable(true);
        row.setFocusable(true);
        int padH = dp(ctx, 12);
        int padV = dp(ctx, 10);
        row.setPadding(padH, padV, padH, padV);
        row.setMinimumHeight(dp(ctx, 48));
        row.setOnClickListener(click);

        TextView title = new TextView(ctx);
        title.setText(primary);
        title.setTextColor(UiColorHelper.getColor(ctx, R.color.apogee_text_primary));
        title.setTextSize(15f);
        row.addView(title);

        if (secondary != null && !secondary.isEmpty()) {
            TextView sub = new TextView(ctx);
            sub.setText(secondary);
            sub.setTextColor(UiColorHelper.getColor(ctx, R.color.apogee_text_secondary));
            sub.setTextSize(13f);
            row.addView(sub);
        }
        listContainer.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (!isLast) {
            View div = new View(ctx);
            div.setBackgroundColor(UiColorHelper.getColor(ctx, R.color.apogee_divider));
            listContainer.addView(div, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 1));
        }
    }

    private void addMessageRow(Context ctx, String message) {
        TextView tv = new TextView(ctx);
        tv.setText(message);
        tv.setTextColor(UiColorHelper.getColor(ctx, R.color.apogee_text_secondary));
        tv.setTextSize(15f);
        int pad = dp(ctx, 14);
        tv.setPadding(pad, pad, pad, pad);
        listContainer.addView(tv);
    }

    private static void styleSubTab(Context ctx, Button button, boolean active) {
        button.setBackgroundResource(active ? R.drawable.bg_button_accent : R.drawable.bg_button_outline);
        button.setTextColor(UiColorHelper.getColor(
                ctx, active ? R.color.apogee_accent : R.color.apogee_text_primary));
    }

    private static int resolveStatusColor(Context ctx, Launch launch) {
        if (launch.getStatus() == LaunchStatus.HOLD) {
            return UiColorHelper.getColor(ctx, R.color.apogee_warning);
        }
        if (launch.getStatus() == LaunchStatus.SCHEDULED) {
            return UiColorHelper.getColor(ctx, R.color.apogee_positive);
        }
        if (launch.getStatus() == LaunchStatus.TENTATIVE) {
            return UiColorHelper.getColor(ctx, R.color.apogee_accent);
        }
        return UiColorHelper.getColor(ctx, R.color.apogee_text_secondary);
    }

    private static int dp(Context ctx, int value) {
        return Math.round(value * ctx.getResources().getDisplayMetrics().density);
    }
}
