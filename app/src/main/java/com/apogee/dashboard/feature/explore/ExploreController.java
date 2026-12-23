package com.apogee.dashboard.feature.explore;

import com.apogee.dashboard.core.platform.ScreenRead;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.apogee.dashboard.ApogeeApplication;
import com.apogee.dashboard.R;
import com.apogee.dashboard.core.domain.Discovery;
import com.apogee.dashboard.core.domain.Discovery.Feed;
import com.apogee.dashboard.core.domain.Discovery.Item;
import com.apogee.dashboard.core.domain.FactRows;
import com.apogee.dashboard.core.domain.MissionFacts;
import com.apogee.dashboard.core.domain.TimeFormatter;
import com.apogee.dashboard.core.flags.FeatureFlags;
import com.apogee.dashboard.core.flags.FeatureFlags.Source;
import com.apogee.dashboard.core.navigation.ScreenController;
import com.apogee.dashboard.data.DiscoveryStore;
import com.apogee.dashboard.data.RocketCatalogue;
import com.apogee.dashboard.feature.FactPanels;
import com.apogee.dashboard.feature.common.UiColorHelper;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Native Explore section controller (S07: B20C Today in Space, B20A News, B20B APOD,
 * B18A/B18B Rocket Encyclopaedia & Side-by-Side Comparison).
 * Uses monotonic generation guards and explicit bitmap recycling (P1-04).
 */
public final class ExploreController implements ScreenController {
    private enum SubTab { TODAY, NEWS, APOD, ROCKETS }

    private final ApogeeApplication app;
    private final DiscoveryStore store;
    private final RocketCatalogue catalogue;

    private View rootView;
    private Button tabToday;
    private Button tabNews;
    private Button tabApod;
    private Button tabRockets;
    private Button actionButton;
    private View rocketControls;
    private EditText rocketQueryInput;
    private Button rocketSearchBtn;
    private TextView statusNote;
    private ImageView apodImageView;
    private LinearLayout contentContainer;

    private SubTab activeTab = SubTab.TODAY;
    private Bitmap activeBitmap;
    private boolean attached;
    private int generation;
    private final ScreenRead reads = new ScreenRead();
    private String compareFirstId;
    private int rocketFetchPage;

    public ExploreController(ApogeeApplication app) {
        this.app = app;
        this.store = new DiscoveryStore(app);
        this.catalogue = app.getRockets();
    }

    @Override
    public void attach(ViewGroup container) {
        LayoutInflater inflater = LayoutInflater.from(container.getContext());
        rootView = inflater.inflate(R.layout.view_explore, container, false);
        container.removeAllViews();
        container.addView(rootView);
        attached = true;

        tabToday = rootView.findViewById(R.id.explore_tab_today);
        tabNews = rootView.findViewById(R.id.explore_tab_news);
        tabApod = rootView.findViewById(R.id.explore_tab_apod);
        tabRockets = rootView.findViewById(R.id.explore_tab_rockets);
        actionButton = rootView.findViewById(R.id.explore_action_button);
        rocketControls = rootView.findViewById(R.id.explore_rocket_controls);
        rocketQueryInput = rootView.findViewById(R.id.explore_rocket_query);
        rocketSearchBtn = rootView.findViewById(R.id.explore_rocket_search_button);
        statusNote = rootView.findViewById(R.id.explore_status_note);
        apodImageView = rootView.findViewById(R.id.explore_apod_image);
        contentContainer = rootView.findViewById(R.id.explore_content_container);

        tabToday.setOnClickListener(v -> switchTab(SubTab.TODAY));
        tabNews.setOnClickListener(v -> switchTab(SubTab.NEWS));
        tabApod.setOnClickListener(v -> switchTab(SubTab.APOD));
        tabRockets.setOnClickListener(v -> switchTab(SubTab.ROCKETS));

        rocketSearchBtn.setOnClickListener(v -> loadRockets(false));
        rocketQueryInput.setOnEditorActionListener((v, actionId, event) -> {
            loadRockets(false);
            return true;
        });

        renderCurrentTab(false);
    }

    @Override
    public void detach() {
        attached = false;
        generation++;
        reads.cancel();
        clearBitmap();
        rootView = null;
    }

    @Override
    public void onResume() {
        if (attached && reads.resumeCache()) renderCurrentTab(false);
    }

    @Override
    public void onPause() {
        reads.pause();
    }

    @Override
    public boolean onBackPressed() {
        if (activeTab == SubTab.ROCKETS && compareFirstId != null) {
            compareFirstId = null;
            loadRockets(false);
            return true;
        }
        return false;
    }

    private void switchTab(SubTab tab) {
        if (activeTab == tab) {
            return;
        }
        activeTab = tab;
        compareFirstId = null;
        generation++;
        reads.cancel();
        clearBitmap();
        renderCurrentTab(false);
    }

    private void renderCurrentTab(boolean refreshRemote) {
        if (!attached || rootView == null) {
            return;
        }
        Context ctx = rootView.getContext();
        styleSubTab(ctx, tabToday, activeTab == SubTab.TODAY);
        styleSubTab(ctx, tabNews, activeTab == SubTab.NEWS);
        styleSubTab(ctx, tabApod, activeTab == SubTab.APOD);
        styleSubTab(ctx, tabRockets, activeTab == SubTab.ROCKETS);

        rocketControls.setVisibility(activeTab == SubTab.ROCKETS ? View.VISIBLE : View.GONE);
        if (activeTab != SubTab.APOD) {
            clearBitmap();
        }

        if (activeTab == SubTab.TODAY) {
            actionButton.setVisibility(View.GONE);
            statusNote.setVisibility(View.GONE);
            renderToday(ctx);
        } else if (activeTab == SubTab.NEWS) {
            boolean permitted = FeatureFlags.permits(Source.NEWS);
            actionButton.setVisibility(View.VISIBLE);
            actionButton.setEnabled(permitted);
            actionButton.setText(permitted ? R.string.explore_refresh_news : R.string.news_offline);
            actionButton.setOnClickListener(v -> loadFeed(Feed.NEWS, true));
            loadFeed(Feed.NEWS, refreshRemote);
        } else if (activeTab == SubTab.APOD) {
            boolean permitted = FeatureFlags.permits(Source.APOD);
            actionButton.setVisibility(View.VISIBLE);
            actionButton.setEnabled(permitted);
            actionButton.setText(permitted ? R.string.explore_refresh_apod : R.string.apod_offline);
            actionButton.setOnClickListener(v -> loadFeed(Feed.APOD, true));
            loadFeed(Feed.APOD, refreshRemote);
        } else {
            boolean permitted = FeatureFlags.permits(Source.CATALOGUE);
            actionButton.setVisibility(View.VISIBLE);
            actionButton.setEnabled(permitted && rocketFetchPage < 5);
            actionButton.setText(permitted
                    ? ctx.getString(R.string.explore_load_rockets_page, Math.min(rocketFetchPage + 1, 5))
                    : ctx.getString(R.string.explore_catalogue_offline));
            actionButton.setOnClickListener(v -> loadRockets(true));
            loadRockets(false);
        }
    }

    private void renderToday(Context ctx) {
        contentContainer.removeAllViews();
        List<Item> events = Discovery.events(app.getClock().nowUtcMillis());
        for (int i = 0; i < events.size(); i++) {
            addDiscoveryItem(ctx, events.get(i), i == events.size() - 1);
        }
    }

    private void loadFeed(Feed feed, boolean refreshRemote) {
        final int token = ++generation;
        final int lifeToken = reads.begin();
        final Context ctx = rootView.getContext();
        statusNote.setVisibility(View.VISIBLE);
        statusNote.setText(R.string.loading_title);

        app.getExecutors().runOnIo(() -> {
            if (!reads.current(lifeToken)) {
                return;
            }
            String note = "";
            if (refreshRemote && reads.current(lifeToken)) {
                boolean offline = app.getLaunchDataSource().currentState().isOffline();
                note = offline ? "Offline · cached entries only" : store.refresh(feed);
            }
            if (!reads.current(lifeToken)) {
                return;
            }
            DiscoveryStore.Page page = store.load(feed);
            Bitmap photo = null;
            if (feed == Feed.APOD && page != null && !page.rows.isEmpty()) {
                String imgUrl = page.rows.get(0).image;
                if (imgUrl != null && !imgUrl.isEmpty()) {
                    photo = store.image(imgUrl);
                }
            }
            final String finalNote = note;
            final DiscoveryStore.Page finalPage = page;
            final Bitmap finalPhoto = photo;
            app.getExecutors().runOnMain(() -> {
                if (!attached || rootView == null || token != generation
                        || !reads.current(lifeToken)) {
                    if (finalPhoto != null && !finalPhoto.isRecycled()) {
                        finalPhoto.recycle();
                    }
                    return;
                }
                reads.complete(lifeToken);
                clearBitmap();
                if (finalPhoto != null) {
                    activeBitmap = finalPhoto;
                    apodImageView.setImageBitmap(finalPhoto);
                    apodImageView.setVisibility(View.VISIBLE);
                }
                StringBuilder status = new StringBuilder();
                if (!finalNote.isEmpty()) {
                    status.append(finalNote);
                }
                if (finalPage != null && finalPage.fetched > 0L) {
                    if (status.length() > 0) status.append(" · ");
                    status.append("Cached ").append(TimeFormatter.formatUtcDateTime(finalPage.fetched));
                }
                if (status.length() > 0) {
                    statusNote.setText(status.toString());
                    statusNote.setVisibility(View.VISIBLE);
                } else {
                    statusNote.setVisibility(View.GONE);
                }

                contentContainer.removeAllViews();
                if (finalPage == null || finalPage.rows.isEmpty()) {
                    addMessageText(ctx, ctx.getString(R.string.explore_cache_empty));
                    return;
                }
                for (int i = 0; i < finalPage.rows.size(); i++) {
                    addDiscoveryItem(ctx, finalPage.rows.get(i), i == finalPage.rows.size() - 1);
                }
            });
        });
    }

    private void loadRockets(boolean fetchPage) {
        if (!attached || rootView == null) {
            return;
        }
        final int token = ++generation;
        final int lifeToken = reads.begin();
        final String query = rocketQueryInput.getText().toString().trim();
        final Context ctx = rootView.getContext();
        final int pageToFetch = rocketFetchPage;

        app.getExecutors().runOnIo(() -> {
            if (!reads.current(lifeToken)) {
                return;
            }
            String fetchNote = "";
            int nextPage = pageToFetch;
            if (fetchPage && pageToFetch < 5 && reads.current(lifeToken)) {
                boolean offline = app.getLaunchDataSource().currentState().isOffline();
                fetchNote = offline ? "Offline · cached configurations only"
                        : catalogue.fetch(
                                pageToFetch,
                                app.getLaunchDataSource().currentSnapshot(),
                                () -> reads.current(lifeToken));
                if (fetchNote.startsWith("Checked") || fetchNote.startsWith("Page already")) {
                    nextPage = Math.min(5, pageToFetch + 1);
                }
            }
            if (!reads.current(lifeToken)) {
                return;
            }
            Map<String, String> hits = catalogue.search(query);
            final String note = fetchNote;
            final int updatedPage = nextPage;
            app.getExecutors().runOnMain(() -> {
                if (!attached || rootView == null || token != generation
                        || !reads.current(lifeToken) || activeTab != SubTab.ROCKETS) {
                    return;
                }
                reads.complete(lifeToken);
                rocketFetchPage = updatedPage;
                boolean permitted = FeatureFlags.permits(Source.CATALOGUE);
                actionButton.setEnabled(permitted && rocketFetchPage < 5);
                if (permitted) {
                    actionButton.setText(ctx.getString(
                            R.string.explore_load_rockets_page, Math.min(rocketFetchPage + 1, 5)));
                }
                contentContainer.removeAllViews();
                statusNote.setVisibility(View.VISIBLE);
                String baseStatus = compareFirstId == null
                        ? hits.size() + " cached rocket configurations · tap to inspect or compare"
                        : "Select a second rocket configuration to compare against ID " + compareFirstId;
                statusNote.setText(note.isEmpty() ? baseStatus : note + " · " + baseStatus);
                if (hits.isEmpty()) {
                    addMessageText(ctx, ctx.getString(R.string.explore_rockets_empty));
                    return;
                }
                int idx = 0;
                int last = hits.size() - 1;
                for (Map.Entry<String, String> entry : hits.entrySet()) {
                    final String id = entry.getKey();
                    addActionRow(ctx, entry.getValue(), "Configuration ID " + id, idx == last,
                            v -> openRocketOrCompare(id));
                    idx++;
                }
            });
        });
    }

    private void openRocketOrCompare(String id) {
        final int token = ++generation;
        final Context ctx = rootView.getContext();
        final String firstId = compareFirstId;
        app.getExecutors().runOnIo(() -> {
            if (firstId != null) {
                RocketCatalogue.Comparison comparison = catalogue.compare(firstId, id);
                app.getExecutors().runOnMain(() -> {
                    if (!attached || rootView == null || token != generation || activeTab != SubTab.ROCKETS) {
                        return;
                    }
                    compareFirstId = null;
                    contentContainer.removeAllViews();
                    if (comparison == null) {
                        addMessageText(ctx, "Choose two different cached rocket configurations.");
                    } else {
                        contentContainer.addView(FactPanels.comparison(ctx, comparison.left, comparison.right));
                    }
                });
                return;
            }
            MissionFacts.Rocket selected = catalogue.detail(id);
            app.getExecutors().runOnMain(() -> {
                if (!attached || rootView == null || token != generation || selected == null) {
                    return;
                }
                contentContainer.removeAllViews();
                addMessageText(ctx, FactRows.rocket(selected));
                Button compareBtn = new Button(ctx);
                compareBtn.setBackgroundResource(R.drawable.bg_button_accent);
                compareBtn.setTextColor(UiColorHelper.getColor(ctx, R.color.apogee_accent));
                compareBtn.setText(R.string.explore_compare_button);
                compareBtn.setMinimumHeight(dp(ctx, 48));
                compareBtn.setOnClickListener(v -> {
                    compareFirstId = id;
                    loadRockets(false);
                });
                contentContainer.addView(compareBtn);
            });
        });
    }

    private void addDiscoveryItem(Context ctx, Item item, boolean isLast) {
        addDiscoveryCard(ctx, item.title, item.credit, item.link, isLast);
    }

    private void addDiscoveryCard(Context ctx, String titleText, String creditText, String link, boolean isLast) {
        LinearLayout block = new LinearLayout(ctx);
        block.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(ctx, 10);
        block.setPadding(0, pad, 0, pad);

        TextView title = new TextView(ctx);
        title.setText(titleText);
        title.setTextColor(UiColorHelper.getColor(ctx, R.color.apogee_text_primary));
        title.setTextSize(15f);
        block.addView(title);

        TextView credit = new TextView(ctx);
        credit.setText(creditText);
        credit.setTextColor(UiColorHelper.getColor(ctx, R.color.apogee_text_secondary));
        credit.setTextSize(13f);
        credit.setPadding(0, dp(ctx, 4), 0, 0);
        block.addView(credit);

        if (link != null) {
            String host = Uri.parse(link).getHost();
            Button openBtn = new Button(ctx);
            openBtn.setBackgroundResource(R.drawable.bg_button_outline);
            openBtn.setTextColor(UiColorHelper.getColor(ctx, R.color.apogee_accent));
            openBtn.setTextSize(13f);
            openBtn.setAllCaps(false);
            openBtn.setMinimumHeight(dp(ctx, 48));
            openBtn.setText(ctx.getString(R.string.open_site, host != null ? host : "source"));
            openBtn.setOnClickListener(v -> openExternalLink(ctx, link));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(ctx, 8);
            block.addView(openBtn, lp);
        }

        contentContainer.addView(block);
        if (!isLast) {
            View div = new View(ctx);
            div.setBackgroundColor(UiColorHelper.getColor(ctx, R.color.apogee_divider));
            contentContainer.addView(div, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 1));
        }
    }

    private void addActionRow(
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

    private void addMessageText(Context ctx, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(UiColorHelper.getColor(ctx, R.color.apogee_text_secondary));
        tv.setTextSize(15f);
        tv.setPadding(0, dp(ctx, 8), 0, dp(ctx, 8));
        contentContainer.addView(tv);
    }

    private void openExternalLink(Context ctx, String url) {
        try {
            ctx.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addCategory(Intent.CATEGORY_BROWSABLE));
        } catch (ActivityNotFoundException missing) {
            Toast.makeText(ctx, R.string.browser_missing, Toast.LENGTH_LONG).show();
        }
    }

    private void clearBitmap() {
        if (apodImageView != null) {
            apodImageView.setImageDrawable(null);
            apodImageView.setVisibility(View.GONE);
        }
        if (activeBitmap != null && !activeBitmap.isRecycled()) {
            activeBitmap.recycle();
        }
        activeBitmap = null;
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
