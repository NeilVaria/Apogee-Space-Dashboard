package com.apogee.dashboard.feature.detail;

import com.apogee.dashboard.core.platform.ScreenRead;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.apogee.dashboard.ApogeeApplication;
import com.apogee.dashboard.R;
import com.apogee.dashboard.core.domain.DashboardEvaluation;
import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchPrecision;
import com.apogee.dashboard.core.domain.LaunchStatus;
import com.apogee.dashboard.core.domain.MissionFacts;
import com.apogee.dashboard.core.domain.MissionPolicy;
import com.apogee.dashboard.core.domain.TimeFormatter;
import com.apogee.dashboard.core.domain.Webcast;
import com.apogee.dashboard.core.flags.FeatureFlags;
import com.apogee.dashboard.core.flags.FeatureFlags.Source;
import com.apogee.dashboard.core.navigation.ScreenController;
import com.apogee.dashboard.data.MissionAlerts;
import com.apogee.dashboard.data.UpdateStore;
import com.apogee.dashboard.feature.FactPanels;
import com.apogee.dashboard.feature.common.UiColorHelper;
import io.nayuki.qrcodegen.QrCode;
import java.util.Collections;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Native Java/XML expanded mission detail controller (S02: R02, R06, B14A–D, B16A–D).
 * Organizes detail content into Mission, Vehicle & Payload (mounting FactPanels.mission),
 * and Updates (chronological LL2 updates + SQLite observed postponement history),
 * with explicit QR bitmap recycling (P1-04) and section-scoped UpdateStore refreshes.
 */
public final class MissionDetailController implements ScreenController {
    public interface Callbacks {
        void onBackRequested();

        void onToggleFavourite(Launch launch);

        void onTogglePin(Launch launch);

        void onToggleReminder(Launch launch);
    }

    private enum DetailTab { MISSION, VEHICLE, UPDATES }

    private final ApogeeApplication app;
    private final Callbacks callbacks;

    private View rootView;
    private Button backButton;
    private TextView titleView;
    private View statusDot;
    private TextView statusText;
    private Button tabMission;
    private Button tabVehicle;
    private Button tabUpdates;
    private Button actionFavBtn;
    private Button actionPinBtn;
    private Button actionReminderBtn;
    private View missingBanner;
    private TextView changeBanner;
    private View panelMission;
    private View panelVehicle;
    private View panelUpdates;

    private TextView timingNoteView;
    private TextView localTimeView;
    private TextView utcTimeView;
    private TextView precisionView;
    private TextView windowCountdown;
    private TextView windowView;
    private TextView sourceUpdatedView;
    private TextView fullLaunchNameView;
    private View missionNameGroup;
    private TextView missionNameView;
    private TextView descriptionView;
    private Button webcastRefreshBtn;
    private TextView webcastStatusView;
    private Button webcastOpenBtn;
    private ImageView webcastQrView;

    private TextView providerView;
    private TextView vehicleView;
    private TextView orbitView;
    private TextView siteView;
    private Button vehicleRefreshBtn;
    private TextView vehicleStatusView;
    private FrameLayout factsContainer;

    private Button updatesRefreshBtn;
    private TextView updatesStatusView;
    private TextView observedChangesView;
    private LinearLayout updatesListContainer;

    private DetailTab activeTab = DetailTab.MISSION;
    private Launch boundLaunch;
    private String lastVisualKey;
    private String lastLoadedAuxLaunchId;
    private Bitmap activeQrBitmap;
    private boolean attached;
    private int generation;
    private int actionGeneration;
    private final ScreenRead reads = new ScreenRead();

    public MissionDetailController(ApogeeApplication app, Callbacks callbacks) {
        this.app = app;
        this.callbacks = callbacks;
    }

    @Override
    public void attach(ViewGroup container) {
        LayoutInflater inflater = LayoutInflater.from(container.getContext());
        rootView = inflater.inflate(R.layout.view_mission_detail, container, false);
        container.removeAllViews();
        container.addView(rootView);
        attached = true;

        backButton = rootView.findViewById(R.id.detail_back_button);
        titleView = rootView.findViewById(R.id.detail_title);
        statusDot = rootView.findViewById(R.id.detail_status_dot);
        statusText = rootView.findViewById(R.id.detail_status_text);
        tabMission = rootView.findViewById(R.id.detail_tab_mission);
        tabVehicle = rootView.findViewById(R.id.detail_tab_vehicle);
        tabUpdates = rootView.findViewById(R.id.detail_tab_updates);
        actionFavBtn = rootView.findViewById(R.id.detail_action_favourite);
        actionPinBtn = rootView.findViewById(R.id.detail_action_pin);
        actionReminderBtn = rootView.findViewById(R.id.detail_action_reminder);
        missingBanner = rootView.findViewById(R.id.detail_missing_banner);
        changeBanner = rootView.findViewById(R.id.detail_change_banner);
        panelMission = rootView.findViewById(R.id.detail_panel_mission);
        panelVehicle = rootView.findViewById(R.id.detail_panel_vehicle);
        panelUpdates = rootView.findViewById(R.id.detail_panel_updates);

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
        webcastRefreshBtn = rootView.findViewById(R.id.detail_webcast_refresh);
        webcastStatusView = rootView.findViewById(R.id.detail_webcast_status);
        webcastOpenBtn = rootView.findViewById(R.id.detail_webcast_open);
        webcastQrView = rootView.findViewById(R.id.detail_webcast_qr);

        providerView = rootView.findViewById(R.id.detail_provider);
        vehicleView = rootView.findViewById(R.id.detail_vehicle);
        orbitView = rootView.findViewById(R.id.detail_orbit);
        siteView = rootView.findViewById(R.id.detail_site);
        vehicleRefreshBtn = rootView.findViewById(R.id.detail_vehicle_refresh);
        vehicleStatusView = rootView.findViewById(R.id.detail_vehicle_status);
        factsContainer = rootView.findViewById(R.id.detail_facts_container);

        updatesRefreshBtn = rootView.findViewById(R.id.detail_updates_refresh);
        updatesStatusView = rootView.findViewById(R.id.detail_updates_status);
        observedChangesView = rootView.findViewById(R.id.detail_observed_changes);
        updatesListContainer = rootView.findViewById(R.id.detail_updates_list);

        backButton.setOnClickListener(v -> callbacks.onBackRequested());
        tabMission.setOnClickListener(v -> switchTab(DetailTab.MISSION));
        tabVehicle.setOnClickListener(v -> switchTab(DetailTab.VEHICLE));
        tabUpdates.setOnClickListener(v -> switchTab(DetailTab.UPDATES));

        actionFavBtn.setOnClickListener(v -> {
            if (boundLaunch != null) callbacks.onToggleFavourite(boundLaunch);
        });
        actionPinBtn.setOnClickListener(v -> {
            if (boundLaunch != null) callbacks.onTogglePin(boundLaunch);
        });
        actionReminderBtn.setOnClickListener(v -> {
            if (boundLaunch != null) callbacks.onToggleReminder(boundLaunch);
        });

        webcastRefreshBtn.setOnClickListener(v -> loadSecondaryData(true, Source.WEBCAST));
        vehicleRefreshBtn.setOnClickListener(v -> loadSecondaryData(true, Source.DETAIL));
        updatesRefreshBtn.setOnClickListener(v -> loadSecondaryData(true, Source.TIMELINE));

        activeTab = DetailTab.MISSION;
        lastVisualKey = null;
        lastLoadedAuxLaunchId = null;
        syncTabs();
    }

    @Override
    public void detach() {
        attached = false;
        generation++;
        actionGeneration++;
        reads.cancel();
        clearQrBitmap();
        rootView = null;
        lastVisualKey = null;
        lastLoadedAuxLaunchId = null;
        boundLaunch = null;
    }

    @Override
    public void onResume() {
        if (attached && reads.resumeCache()) loadSecondaryData(false, null);
    }

    @Override
    public void onPause() {
        reads.pause();
    }

    @Override
    public boolean onBackPressed() {
        callbacks.onBackRequested();
        return true;
    }

    public void onTick(
            Launch launch,
            boolean missingFromFeed,
            String changeSummary,
            DashboardEvaluation eval,
            long nowUtc) {
        if (rootView == null || launch == null) {
            return;
        }
        String key = buildVisualKey(launch, missingFromFeed, changeSummary, eval, nowUtc);
        if (!key.equals(lastVisualKey)) {
            bind(launch, missingFromFeed, changeSummary, eval, nowUtc);
        } else {
            updateWindow(launch, eval, nowUtc, missingFromFeed);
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
        boundLaunch = launch;
        lastVisualKey = buildVisualKey(launch, missingFromFeed, changeSummary, eval, nowUtc);
        Context context = rootView.getContext();

        titleView.setText(launch.getName());
        fullLaunchNameView.setText(launch.getName());

        UiColorHelper.StatusBadge badge = UiColorHelper.badgeFor(launch, nowUtc);
        statusText.setText(badge.labelRes);
        statusText.setTextColor(UiColorHelper.getColor(context, badge.textColorRes));
        statusDot.setBackgroundResource(badge.dotDrawableRes);

        missingBanner.setVisibility(missingFromFeed ? View.VISIBLE : View.GONE);
        if (changeSummary != null && !changeSummary.trim().isEmpty()) {
            changeBanner.setText(context.getString(R.string.detail_change_notice, changeSummary));
            changeBanner.setVisibility(View.VISIBLE);
        } else {
            changeBanner.setVisibility(View.GONE);
        }

        bindTimingNote(launch, eval, nowUtc);

        localTimeView.setText(TimeFormatter.formatLaunchScheduleSummary(launch));
        if (launch.getPrecision() == LaunchPrecision.EXACT && launch.getNetUtc() != null) {
            utcTimeView.setText(TimeFormatter.formatUtcDateTime(launch.getNetUtc()));
        } else if (launch.getPrecision() == LaunchPrecision.ESTIMATED && launch.getNetUtc() != null) {
            utcTimeView.setText(context.getString(
                    R.string.detail_utc_est_format,
                    TimeFormatter.formatUtcDateTime(launch.getNetUtc())));
        } else {
            utcTimeView.setText(R.string.detail_utc_unavailable);
        }

        precisionView.setText(formatPrecision(launch));
        String formattedWindow = TimeFormatter.formatLaunchWindow(launch);
        windowView.setText(formattedWindow != null
                ? formattedWindow
                : context.getString(R.string.detail_window_unavailable));
        updateWindow(launch, eval, nowUtc, missingFromFeed);

        String formattedSourceUpdated = TimeFormatter.formatSourceUpdated(launch.getSourceUpdatedUtc());
        sourceUpdatedView.setText(formattedSourceUpdated != null
                ? formattedSourceUpdated
                : context.getString(R.string.detail_source_updated_unavailable));

        String missionName = launch.getMissionName();
        if (missionName != null && !missionName.trim().isEmpty()
                && !missionName.trim().equals(launch.getName())) {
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

        boolean selectionChanged = !launch.getId().equals(lastLoadedAuxLaunchId);
        if (selectionChanged) {
            lastLoadedAuxLaunchId = launch.getId();
            factsContainer.removeAllViews();
            factsContainer.addView(FactPanels.mission(
                    context,
                    launch.getId(),
                    Collections.<MissionFacts.Payload>emptyList(),
                    Collections.<MissionFacts.Stage>emptyList()));
            loadSecondaryData(false, null);
        }
        refreshActionButtonsAsync(launch.getId());
    }

    public void refreshActionButtonsAsync(String launchId) {
        if (!attached || launchId == null) {
            return;
        }
        final int token = ++actionGeneration;
        app.getExecutors().runOnIo(() -> {
            SharedPreferences p = MissionAlerts.prefs(app);
            boolean fav = p.getStringSet("ids", Collections.emptySet()).contains(launchId);
            boolean pin = launchId.equals(p.getString("pin", null));
            boolean alert = p.getBoolean("alert." + launchId, false);
            app.getExecutors().runOnMain(() -> {
                if (!attached || rootView == null || token != actionGeneration
                        || boundLaunch == null || !launchId.equals(boundLaunch.getId())) {
                    return;
                }
                Context ctx = rootView.getContext();
                actionFavBtn.setText(fav ? R.string.action_favourite_remove : R.string.action_favourite_add);
                styleSubTab(ctx, actionFavBtn, fav);
                actionPinBtn.setText(pin ? R.string.action_pin_remove : R.string.action_pin_add);
                styleSubTab(ctx, actionPinBtn, pin);
                actionReminderBtn.setText(alert ? R.string.action_reminder_remove : R.string.action_reminder_add);
                styleSubTab(ctx, actionReminderBtn, alert);
            });
        });
    }

    private void switchTab(DetailTab tab) {
        if (activeTab == tab) {
            return;
        }
        activeTab = tab;
        syncTabs();
    }

    private void syncTabs() {
        if (rootView == null) {
            return;
        }
        Context ctx = rootView.getContext();
        styleSubTab(ctx, tabMission, activeTab == DetailTab.MISSION);
        styleSubTab(ctx, tabVehicle, activeTab == DetailTab.VEHICLE);
        styleSubTab(ctx, tabUpdates, activeTab == DetailTab.UPDATES);
        panelMission.setVisibility(activeTab == DetailTab.MISSION ? View.VISIBLE : View.GONE);
        panelVehicle.setVisibility(activeTab == DetailTab.VEHICLE ? View.VISIBLE : View.GONE);
        panelUpdates.setVisibility(activeTab == DetailTab.UPDATES ? View.VISIBLE : View.GONE);
    }

    private void loadSecondaryData(boolean fetchRemote, Source requestedSection) {
        if (!attached || rootView == null || boundLaunch == null) {
            return;
        }
        final String launchId = boundLaunch.getId();
        final int token = ++generation;
        final int lifeToken = reads.begin();
        final Context ctx = rootView.getContext();

        boolean webcastPermitted = FeatureFlags.permits(Source.WEBCAST);
        boolean detailPermitted = FeatureFlags.permits(Source.DETAIL);
        boolean updatesPermitted = FeatureFlags.permits(Source.TIMELINE);
        webcastRefreshBtn.setEnabled(webcastPermitted);
        webcastRefreshBtn.setText(webcastPermitted ? R.string.webcast_refresh_action : R.string.offline_only);
        vehicleRefreshBtn.setEnabled(detailPermitted);
        vehicleRefreshBtn.setText(detailPermitted ? R.string.detail_vehicle_refresh_action : R.string.offline_only);
        updatesRefreshBtn.setEnabled(updatesPermitted);
        updatesRefreshBtn.setText(updatesPermitted ? R.string.updates_refresh_action : R.string.offline_only);

        app.getExecutors().runOnIo(() -> {
            if (!reads.current(lifeToken)) {
                return;
            }
            UpdateStore store = app.getUpdates();
            com.apogee.dashboard.data.FactStore factStore = app.getFacts();
            String note = "";
            String observed = "";
            UpdateStore.Page page = null;
            UpdateStore.Timeline timeline = null;
            com.apogee.dashboard.data.FactStore.Mission missionFacts = null;
            MissionFacts.Rocket rocketConfig = null;
            Bitmap qr = null;
            try {
                observed = app.getArchive().observations(launchId);
                if (fetchRemote && requestedSection != null && reads.current(lifeToken)) {
                    boolean offline = app.getLaunchDataSource().currentState().isOffline();
                    com.apogee.dashboard.data.HistoryStore.Screen screen = () -> reads.current(lifeToken);
                    note = offline ? "Offline · cached details only"
                            : (requestedSection == Source.DETAIL
                                    ? app.getDetails().refresh(
                                            launchId,
                                            app.getLaunchDataSource().currentSnapshot(),
                                            screen,
                                            Source.DETAIL)
                                    : store.refresh(
                                            launchId,
                                            app.getLaunchDataSource().currentSnapshot(),
                                            screen,
                                            requestedSection));
                }
                if (!reads.current(lifeToken)) {
                    return;
                }
                page = store.read(launchId);
                timeline = store.timeline(launchId);
                missionFacts = factStore.mission(launchId);
                if (missionFacts != null && missionFacts.configurationId != null) {
                    rocketConfig = app.getRockets().detail(missionFacts.configurationId);
                }
                if (page != null && page.webcast != null && Webcast.eligible(true, page.webcast)) {
                    qr = renderQrBitmap(page.webcast);
                }
            } catch (JSONException | RuntimeException ex) {
                note = "Cached details unavailable";
            }
            final String finalNote = note;
            final String finalObserved = observed;
            final UpdateStore.Page finalPage = page;
            final UpdateStore.Timeline finalTimeline = timeline;
            final com.apogee.dashboard.data.FactStore.Mission finalMissionFacts = missionFacts;
            final MissionFacts.Rocket finalRocketConfig = rocketConfig;
            final Bitmap finalQr = qr;

            app.getExecutors().runOnMain(() -> {
                if (!attached || rootView == null || token != generation
                        || !reads.current(lifeToken)
                        || boundLaunch == null || !launchId.equals(boundLaunch.getId())) {
                    if (finalQr != null && !finalQr.isRecycled()) {
                        finalQr.recycle();
                    }
                    return;
                }
                reads.complete(lifeToken);
                clearQrBitmap();
                bindMissionFactsSection(ctx, launchId, finalMissionFacts, finalRocketConfig,
                        requestedSection == Source.DETAIL ? finalNote : "");
                bindWebcastSection(ctx, finalPage, finalQr,
                        requestedSection == Source.WEBCAST ? finalNote : "");
                bindUpdatesSection(ctx, finalTimeline, finalObserved,
                        requestedSection == Source.TIMELINE ? finalNote : "");
            });
        });
    }

    private void bindMissionFactsSection(
            Context ctx,
            String launchId,
            com.apogee.dashboard.data.FactStore.Mission facts,
            MissionFacts.Rocket rocketConfig,
            String detailNote) {
        if (detailNote != null && !detailNote.isEmpty()) {
            vehicleStatusView.setText(detailNote);
            vehicleStatusView.setVisibility(View.VISIBLE);
        } else {
            vehicleStatusView.setVisibility(View.GONE);
        }
        factsContainer.removeAllViews();
        if (rocketConfig != null) {
            TextView cfg = new TextView(ctx);
            cfg.setText(com.apogee.dashboard.core.domain.FactRows.rocket(rocketConfig));
            cfg.setTextColor(UiColorHelper.getColor(ctx, R.color.apogee_text_primary));
            cfg.setTextSize(14f);
            cfg.setPadding(0, 0, 0, 12);
            factsContainer.addView(cfg);
        }
        java.util.List<MissionFacts.Payload> payloads = facts != null
                ? facts.payloads : Collections.emptyList();
        java.util.List<MissionFacts.Stage> stages = facts != null
                ? facts.stages : Collections.emptyList();
        factsContainer.addView(FactPanels.mission(ctx, launchId, payloads, stages));
        if (facts != null && !facts.sections.isEmpty()) {
            StringBuilder prov = new StringBuilder();
            for (java.util.Map.Entry<String, com.apogee.dashboard.data.FactStore.Section> entry
                    : facts.sections.entrySet()) {
                if (prov.length() > 0) prov.append("\n");
                com.apogee.dashboard.data.FactStore.Section s = entry.getValue();
                prov.append(entry.getKey()).append(": ").append(s.coverage)
                        .append(" · ").append(s.record.credit());
            }
            TextView note = new TextView(ctx);
            note.setText(prov.toString());
            note.setTextColor(UiColorHelper.getColor(ctx, R.color.apogee_text_secondary));
            note.setTextSize(12f);
            note.setPadding(0, 8, 0, 0);
            factsContainer.addView(note);
        }
    }

    private void bindWebcastSection(Context ctx, UpdateStore.Page page, Bitmap qr, String note) {
        String url = page != null ? page.webcast : null;
        if (url != null && Webcast.allowed(true, url)) {
            String host = Uri.parse(url).getHost();
            String checked = page.webcastFetched > 0L
                    ? " · Checked " + TimeFormatter.formatUtcDateTime(page.webcastFetched)
                    : "";
            webcastStatusView.setText(ctx.getString(
                    R.string.detail_webcast_verified_format, host != null ? host : url) + checked);
            webcastOpenBtn.setText(ctx.getString(R.string.open_site, host != null ? host : "webcast"));
            webcastOpenBtn.setVisibility(View.VISIBLE);
            webcastOpenBtn.setOnClickListener(v -> openExternalLink(ctx, url));
            if (qr != null) {
                activeQrBitmap = qr;
                webcastQrView.setImageBitmap(qr);
                webcastQrView.setVisibility(View.VISIBLE);
            }
        } else {
            StringBuilder status = new StringBuilder();
            if (note != null && !note.isEmpty()) {
                status.append(note).append(" · ");
            }
            if (page != null && page.webcastFetched > 0L) {
                status.append("Checked ").append(TimeFormatter.formatUtcDateTime(page.webcastFetched)).append(" · ");
            }
            status.append(ctx.getString(R.string.webcast_unavailable));
            webcastStatusView.setText(status.toString());
            webcastOpenBtn.setVisibility(View.GONE);
            webcastQrView.setVisibility(View.GONE);
            if (qr != null && !qr.isRecycled()) {
                qr.recycle();
            }
        }
    }

    private void bindUpdatesSection(
            Context ctx, UpdateStore.Timeline timeline, String observed, String note) {
        StringBuilder status = new StringBuilder();
        if (note != null && !note.isEmpty()) {
            status.append(note);
        }
        if (timeline != null && timeline.fetched > 0L) {
            if (status.length() > 0) status.append(" · ");
            status.append("Cached ").append(TimeFormatter.formatUtcDateTime(timeline.fetched));
        }
        if (status.length() > 0) {
            updatesStatusView.setText(status.toString());
            updatesStatusView.setVisibility(View.VISIBLE);
        } else {
            updatesStatusView.setText("");
            updatesStatusView.setVisibility(View.GONE);
        }

        observedChangesView.setText(observed != null && !observed.trim().isEmpty()
                ? ctx.getString(R.string.detail_observed_changes_format, observed)
                : ctx.getString(R.string.detail_observed_changes_none));

        updatesListContainer.removeAllViews();
        java.util.List<UpdateStore.Comment> rows = timeline != null ? timeline.rows : Collections.emptyList();
        if (rows.isEmpty()) {
            TextView empty = new TextView(ctx);
            empty.setText(R.string.updates_none_cached);
            empty.setTextColor(UiColorHelper.getColor(ctx, R.color.apogee_text_secondary));
            empty.setTextSize(14f);
            updatesListContainer.addView(empty);
            return;
        }
        for (int i = 0; i < rows.size(); i++) {
            UpdateStore.Comment item = rows.get(i);
            LinearLayout block = new LinearLayout(ctx);
            block.setOrientation(LinearLayout.VERTICAL);
            block.setPadding(0, 8, 0, 8);

            TextView head = new TextView(ctx);
            head.setText(item.created > 0L ? TimeFormatter.formatUtcDateTime(item.created) : "Update");
            head.setTextColor(UiColorHelper.getColor(ctx, R.color.apogee_accent));
            head.setTextSize(13f);
            block.addView(head);

            TextView body = new TextView(ctx);
            body.setText(item.text);
            body.setTextColor(UiColorHelper.getColor(ctx, R.color.apogee_text_primary));
            body.setTextSize(14f);
            block.addView(body);

            if (item.url != null && Webcast.allowed(true, item.url)) {
                String host = Uri.parse(item.url).getHost();
                Button linkBtn = new Button(ctx);
                linkBtn.setBackgroundResource(R.drawable.bg_button_outline);
                linkBtn.setTextColor(UiColorHelper.getColor(ctx, R.color.apogee_accent));
                linkBtn.setTextSize(12f);
                linkBtn.setAllCaps(false);
                linkBtn.setText(ctx.getString(R.string.open_site, host != null ? host : "source"));
                linkBtn.setOnClickListener(v -> openExternalLink(ctx, item.url));
                block.addView(linkBtn);
            }
            updatesListContainer.addView(block);
        }
    }

    private void openExternalLink(Context ctx, String url) {
        try {
            ctx.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addCategory(Intent.CATEGORY_BROWSABLE));
        } catch (ActivityNotFoundException missing) {
            Toast.makeText(ctx, R.string.browser_missing, Toast.LENGTH_LONG).show();
        }
    }

    private void clearQrBitmap() {
        if (webcastQrView != null) {
            webcastQrView.setImageDrawable(null);
            webcastQrView.setVisibility(View.GONE);
        }
        if (activeQrBitmap != null && !activeQrBitmap.isRecycled()) {
            activeQrBitmap.recycle();
        }
        activeQrBitmap = null;
    }

    private static Bitmap renderQrBitmap(String url) {
        QrCode code = Webcast.encode(true, url);
        if (code == null) {
            return null;
        }
        int border = 4;
        int scale = Math.max(2, 220 / (code.size + border * 2));
        int dim = (code.size + border * 2) * scale;
        Bitmap bmp = Bitmap.createBitmap(dim, dim, Bitmap.Config.RGB_565);
        int[] row = new int[dim];
        for (int y = 0; y < dim; y++) {
            int my = y / scale - border;
            for (int x = 0; x < dim; x++) {
                int mx = x / scale - border;
                boolean dark = mx >= 0 && my >= 0 && mx < code.size && my < code.size
                        && code.getModule(mx, my);
                row[x] = dark ? 0xFF000000 : 0xFFFFFFFF;
            }
            bmp.setPixels(row, 0, dim, 0, y, dim, 1);
        }
        return bmp;
    }

    private void updateWindow(Launch l, DashboardEvaluation eval, long now, boolean missing) {
        String text = MissionPolicy.window(l, eval, now, missing);
        windowCountdown.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
        windowCountdown.setText(text);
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

    private static void styleSubTab(Context ctx, Button button, boolean active) {
        button.setBackgroundResource(active ? R.drawable.bg_button_accent : R.drawable.bg_button_outline);
        button.setTextColor(UiColorHelper.getColor(
                ctx, active ? R.color.apogee_accent : R.color.apogee_text_primary));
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
