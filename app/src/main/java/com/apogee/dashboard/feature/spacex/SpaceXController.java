package com.apogee.dashboard.feature.spacex;

import android.content.Context;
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
import com.apogee.dashboard.core.domain.FactRows;
import com.apogee.dashboard.core.domain.Fleet;
import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.MissionFacts;
import com.apogee.dashboard.core.domain.RepositoryState;
import com.apogee.dashboard.core.domain.TimeFormatter;
import com.apogee.dashboard.core.navigation.ScreenController;
import com.apogee.dashboard.data.HistoryStore;
import com.apogee.dashboard.feature.FactPanels;
import com.apogee.dashboard.feature.common.UiColorHelper;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.TimeZone;

/**
 * Native SpaceX Hub controller (S06: B17A Starship, B17B Boosters/Leaderboard, B17C Cadence).
 * Mounts Codex's prepared Fleet, FactRows, and FactPanels components on cached SpaceX records
 * with explicit partial-cache scope disclosures.
 */
public final class SpaceXController implements ScreenController {
    public interface Callbacks {
        void onMissionSelected(Launch launch);
    }

    private enum SubTab { OVERVIEW, BOOSTERS, LEADERBOARD, STARSHIP }

    private final ApogeeApplication app;
    private final Callbacks callbacks;

    private View rootView;
    private Button tabOverview;
    private Button tabBoosters;
    private Button tabLeaderboard;
    private Button tabStarship;
    private View boosterSearchRow;
    private EditText boosterQueryInput;
    private Button boosterSearchBtn;
    private TextView scopeBanner;
    private LinearLayout contentContainer;

    private SubTab activeTab = SubTab.OVERVIEW;
    private RepositoryState latestRawState;
    private long latestNowUtc;
    private boolean attached;
    private int generation;
    private Fleet cachedFleet;
    private com.apogee.dashboard.data.FactStore.Milestones cachedMilestones;

    public SpaceXController(ApogeeApplication app, Callbacks callbacks) {
        this.app = app;
        this.callbacks = callbacks;
    }

    @Override
    public void attach(ViewGroup container) {
        LayoutInflater inflater = LayoutInflater.from(container.getContext());
        rootView = inflater.inflate(R.layout.view_spacex, container, false);
        container.removeAllViews();
        container.addView(rootView);
        attached = true;

        tabOverview = rootView.findViewById(R.id.spacex_tab_overview);
        tabBoosters = rootView.findViewById(R.id.spacex_tab_boosters);
        tabLeaderboard = rootView.findViewById(R.id.spacex_tab_leaderboard);
        tabStarship = rootView.findViewById(R.id.spacex_tab_starship);
        boosterSearchRow = rootView.findViewById(R.id.spacex_booster_search_row);
        boosterQueryInput = rootView.findViewById(R.id.spacex_booster_query);
        boosterSearchBtn = rootView.findViewById(R.id.spacex_booster_search_button);
        scopeBanner = rootView.findViewById(R.id.spacex_scope_banner);
        contentContainer = rootView.findViewById(R.id.spacex_content_container);

        tabOverview.setOnClickListener(v -> switchTab(SubTab.OVERVIEW));
        tabBoosters.setOnClickListener(v -> switchTab(SubTab.BOOSTERS));
        tabLeaderboard.setOnClickListener(v -> switchTab(SubTab.LEADERBOARD));
        tabStarship.setOnClickListener(v -> switchTab(SubTab.STARSHIP));
        boosterSearchBtn.setOnClickListener(v -> render());
        boosterQueryInput.setOnEditorActionListener((v, actionId, event) -> {
            render();
            return true;
        });

        loadSpaceXFactsAsync();
        render();
    }

    @Override
    public void detach() {
        attached = false;
        generation++;
        rootView = null;
    }

    @Override
    public void onResume() {
        if (attached) {
            loadSpaceXFactsAsync();
        }
    }

    @Override
    public void onPause() {
    }

    @Override
    public boolean onBackPressed() {
        return false;
    }

    public void updateState(RepositoryState rawState, long nowUtc) {
        this.latestRawState = rawState;
        this.latestNowUtc = nowUtc;
        if (attached && activeTab == SubTab.OVERVIEW) {
            render();
        }
    }

    private void switchTab(SubTab tab) {
        if (activeTab == tab) {
            return;
        }
        activeTab = tab;
        render();
    }

    private void loadSpaceXFactsAsync() {
        final int token = ++generation;
        final long asOf = latestNowUtc > 0 ? latestNowUtc : app.getClock().nowUtcMillis();
        app.getExecutors().runOnIo(() -> {
            com.apogee.dashboard.data.FactStore facts = app.getFacts();
            Fleet loadedFleet = facts.fleet(asOf);
            com.apogee.dashboard.data.FactStore.Milestones loadedMilestones = facts.milestones(asOf);
            app.getExecutors().runOnMain(() -> {
                if (!attached || rootView == null || token != generation) {
                    return;
                }
                cachedFleet = loadedFleet;
                cachedMilestones = loadedMilestones;
                render();
            });
        });
    }

    private void render() {
        if (!attached || rootView == null) {
            return;
        }
        Context ctx = rootView.getContext();
        styleSubTab(ctx, tabOverview, activeTab == SubTab.OVERVIEW);
        styleSubTab(ctx, tabBoosters, activeTab == SubTab.BOOSTERS);
        styleSubTab(ctx, tabLeaderboard, activeTab == SubTab.LEADERBOARD);
        styleSubTab(ctx, tabStarship, activeTab == SubTab.STARSHIP);
        boosterSearchRow.setVisibility(activeTab == SubTab.BOOSTERS ? View.VISIBLE : View.GONE);

        long now = latestNowUtc > 0 ? latestNowUtc : app.getClock().nowUtcMillis();
        Fleet fleet = cachedFleet != null
                ? cachedFleet
                : new Fleet(Collections.emptyList(), Collections.emptyList(), now);

        scopeBanner.setText(fleet.scope());
        contentContainer.removeAllViews();

        switch (activeTab) {
            case OVERVIEW:
                renderOverview(ctx, fleet, now);
                break;
            case BOOSTERS:
                renderBoosters(ctx, fleet);
                break;
            case LEADERBOARD:
                renderLeaderboard(ctx, fleet);
                break;
            case STARSHIP:
                renderStarship(ctx, now);
                break;
        }
    }

    private void renderOverview(Context ctx, Fleet fleet, long now) {
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utc.setTimeInMillis(now);
        int year = utc.get(Calendar.YEAR);
        addCardText(ctx, "ANNUAL CADENCE STATISTICS (" + year + ")",
                FactRows.statistics(fleet, year));

        addSectionHeader(ctx, "UPCOMING SPACEX MISSIONS");
        if (latestRawState == null || latestRawState.getSnapshot() == null
                || latestRawState.getSnapshot().isLoading()) {
            addBodyText(ctx, ctx.getString(R.string.loading_title));
            return;
        }
        RepositoryState sx = DisplayPolicy.spaceX(latestRawState);
        List<Launch> upcoming = new ArrayList<>();
        for (Launch launch : sx.getSnapshot().getLaunches()) {
            if (!launch.getStatus().isTerminal()) {
                upcoming.add(launch);
            }
        }
        if (upcoming.isEmpty()) {
            addBodyText(ctx, ctx.getString(R.string.spacex_no_upcoming));
            return;
        }
        for (int i = 0; i < upcoming.size(); i++) {
            final Launch launch = upcoming.get(i);
            String when = TimeFormatter.formatLaunchScheduleSummary(launch);
            String rocket = launch.getRocket() != null ? launch.getRocket()
                    : ctx.getString(R.string.vehicle_unavailable);
            addClickableRow(ctx, launch.getName(), when + " · " + rocket, i == upcoming.size() - 1,
                    v -> callbacks.onMissionSelected(launch));
        }
    }

    private void renderBoosters(Context ctx, Fleet fleet) {
        String query = boosterQueryInput.getText().toString().trim();
        List<MissionFacts.Stage> found = fleet.directory(query, false);
        if (found.isEmpty()) {
            addBodyText(ctx, ctx.getString(R.string.spacex_no_boosters));
            return;
        }
        for (int i = 0; i < found.size(); i++) {
            final MissionFacts.Stage stage = found.get(i);
            addClickableRow(ctx, stage.serial + " · ID " + stage.booster.id,
                    FactRows.stage(stage), i == found.size() - 1,
                    v -> {
                        contentContainer.removeAllViews();
                        View boosterPanel = FactPanels.booster(ctx, fleet, stage, id -> {
                            for (Launch l : fleet.flights(stage.booster.id)) {
                                if (l.getId().equals(id)) {
                                    callbacks.onMissionSelected(l);
                                    return;
                                }
                            }
                        });
                        contentContainer.addView(boosterPanel);
                    });
        }
    }

    private void renderLeaderboard(Context ctx, Fleet fleet) {
        List<String> rows = FactRows.leaderboard(fleet);
        for (int i = 0; i < rows.size(); i++) {
            addBodyText(ctx, rows.get(i));
        }
    }

    private void renderStarship(Context ctx, long now) {
        addBodyText(ctx, ctx.getString(R.string.spacex_starship_note));
        List<MissionFacts.Event> events = cachedMilestones != null
                ? cachedMilestones.events : Collections.emptyList();
        java.util.Map<String, String> links = cachedMilestones != null
                ? cachedMilestones.links : Collections.emptyMap();
        View panel = FactPanels.milestones(ctx, events, now, id -> {
            String url = links.get(id);
            if (url != null && com.apogee.dashboard.core.domain.Webcast.allowed(true, url)) {
                try {
                    ctx.startActivity(new android.content.Intent(
                            android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                            .addCategory(android.content.Intent.CATEGORY_BROWSABLE));
                } catch (android.content.ActivityNotFoundException missing) {
                    android.widget.Toast.makeText(ctx, R.string.browser_missing,
                            android.widget.Toast.LENGTH_LONG).show();
                }
            }
        });
        contentContainer.addView(panel);
    }

    private void addSectionHeader(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(UiColorHelper.getColor(ctx, R.color.apogee_accent));
        tv.setTextSize(12f);
        tv.setPadding(0, dp(ctx, 12), 0, dp(ctx, 6));
        contentContainer.addView(tv);
    }

    private void addCardText(Context ctx, String header, String body) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_panel);
        int pad = dp(ctx, 12);
        card.setPadding(pad, pad, pad, pad);
        TextView h = new TextView(ctx);
        h.setText(header);
        h.setTextColor(UiColorHelper.getColor(ctx, R.color.apogee_accent));
        h.setTextSize(12f);
        card.addView(h);
        TextView b = new TextView(ctx);
        b.setText(body);
        b.setTextColor(UiColorHelper.getColor(ctx, R.color.apogee_text_primary));
        b.setTextSize(14f);
        b.setPadding(0, dp(ctx, 4), 0, 0);
        card.addView(b);
        contentContainer.addView(card);
    }

    private void addBodyText(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(UiColorHelper.getColor(ctx, R.color.apogee_text_secondary));
        tv.setTextSize(14f);
        tv.setPadding(0, dp(ctx, 6), 0, dp(ctx, 6));
        contentContainer.addView(tv);
    }

    private void addClickableRow(
            Context ctx, String primary, String secondary, boolean isLast, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setBackgroundResource(R.drawable.bg_selectable_row);
        row.setClickable(true);
        row.setFocusable(true);
        row.setMinimumHeight(dp(ctx, 48));
        int pad = dp(ctx, 10);
        row.setPadding(pad, pad, pad, pad);
        row.setOnClickListener(click);

        TextView t = new TextView(ctx);
        t.setText(primary);
        t.setTextColor(UiColorHelper.getColor(ctx, R.color.apogee_text_primary));
        t.setTextSize(15f);
        row.addView(t);

        TextView s = new TextView(ctx);
        s.setText(secondary);
        s.setTextColor(UiColorHelper.getColor(ctx, R.color.apogee_text_secondary));
        s.setTextSize(13f);
        row.addView(s);

        contentContainer.addView(row);
        if (!isLast) {
            View div = new View(ctx);
            div.setBackgroundColor(UiColorHelper.getColor(ctx, R.color.apogee_divider));
            contentContainer.addView(div, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 1));
        }
    }

    private static void styleSubTab(Context ctx, Button button, boolean active) {
        button.setBackgroundResource(active ? R.drawable.bg_button_accent : R.drawable.bg_button_outline);
        button.setTextColor(UiColorHelper.getColor(
                ctx, active ? R.color.apogee_accent : R.color.apogee_text_primary));
    }

    private static int dp(Context ctx, int value) {
        return Math.round(value * ctx.getResources().getDisplayMetrics().density);
    }
}
