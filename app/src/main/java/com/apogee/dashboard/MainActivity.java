package com.apogee.dashboard;

import android.annotation.SuppressLint;
import android.app.Activity;
import com.apogee.dashboard.core.domain.DisplayPolicy;
import com.apogee.dashboard.data.MissionAlerts;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;
import com.apogee.dashboard.core.domain.Clock;
import com.apogee.dashboard.core.domain.DashboardEvaluation;
import com.apogee.dashboard.core.domain.DisplayCategory;
import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchDataSource;
import com.apogee.dashboard.core.domain.LaunchSelector;
import com.apogee.dashboard.core.domain.LaunchSnapshot;
import com.apogee.dashboard.core.domain.RepositoryState;
import com.apogee.dashboard.core.domain.TimeFormatter;
import com.apogee.dashboard.core.navigation.Destination;
import com.apogee.dashboard.core.navigation.ScreenController;
import com.apogee.dashboard.core.navigation.ScreenRouter;
import com.apogee.dashboard.core.platform.AppExecutors;
import com.apogee.dashboard.core.platform.DisplayBrightnessPreset;
import com.apogee.dashboard.core.platform.DisplayPreferences;
import com.apogee.dashboard.core.platform.ForegroundTicker;
import com.apogee.dashboard.core.platform.FullscreenHelper;
import com.apogee.dashboard.core.platform.WindowWakeHelper;
import com.apogee.dashboard.feature.dashboard.DashboardController;
import com.apogee.dashboard.feature.detail.MissionDetailController;
import com.apogee.dashboard.feature.focus.LaunchFocusController;
import com.apogee.dashboard.feature.settings.SettingsOverlayController;
import java.util.Locale;

/**
 * Single landscape Activity hosting APOGEE's native Java/XML Views screens (S01–S04).
 * Owns persistent immersive fullscreen, foreground-only keep-screen-awake, app-window brightness
 * presets, Launch Focus lifecycle routing (R10/T16), generation-guarded 1 Hz foreground ticking
 * (T10), and clean state restoration across recreation and explicit exit.
 */
public final class MainActivity extends Activity {
    private static final String TAG = "ApogeeMain";
    private static final String STATE_DESTINATION = "dest";
    private static final String STATE_SELECTED_ID = "selected_id";
    private static final String STATE_SCROLL_Y = "scroll_y";
    private static final String STATE_SETTINGS_OPEN = "settings_open";
    private static final String STATE_IMMERSIVE = "immersive";
    private static final String STATE_SUPPRESSED_FOCUS_ID = "suppressed_focus_id";
    private static final String STATE_ACTIVE_FOCUS_ID = "active_focus_id";

    private Clock clock;
    private AppExecutors executors;
    private DisplayPreferences displayPreferences;
    private LaunchDataSource dataSource;
    private ScreenRouter router;
    private ForegroundTicker foregroundTicker;

    private TextView headerClockTime;
    private TextView headerClockDate;
    private FrameLayout contentContainer;
    private View footerStatusDot;
    private TextView footerCondition;
    private TextView footerUpdated;
    private View footerSyntheticBadge;
    private Button footerRefreshButton;
    private FrameLayout settingsOverlayContainer;

    private DashboardController dashboardController;
    private LaunchFocusController focusController;
    private MissionDetailController detailController;
    private SettingsOverlayController settingsController;
    private ScreenController activeController;

    private boolean immersiveEnabled = true;
    private boolean isResumed;
    private com.apogee.dashboard.feature.UpdateDialog updates;
    private com.apogee.dashboard.feature.TrackDialog track;
    private com.apogee.dashboard.feature.ExploreDialog explore;
    private com.apogee.dashboard.feature.HistoryDialog historyDialog;
    private final DisplayPolicy policy = new DisplayPolicy();
    private SharedPreferences options;
    private RepositoryState cachedInput, cachedOutput;
    private boolean nightActive;
    private long lastMinute = -1;
    private boolean schedulePage;

    private RepositoryState displayState() {
        RepositoryState raw = dataSource.currentState();
        if (!filtersActive()) return raw;
        if (cachedInput != raw) {
            cachedInput = raw;
            cachedOutput = DisplayPolicy.filter(raw,
                    options.getBoolean("spacex", false) ? "SpaceX" : options.getString("provider", ""),
                    options.getString("rocket", ""), options.getString("country", ""));
        }
        return cachedOutput;
    }

    private void updateNight(boolean manual) {
        long now = clock.nowUtcMillis();
        lastMinute = now / 60000L;
        long end = options.getBoolean("night", false)
                ? DisplayPolicy.nightEnd(now,options.getInt("start",22),options.getInt("end",7)) : 0;
        long override = options.getLong("manualUntil",0);
        if (manual || override!=end) {
            long next = manual ? end : 0;
            if (next!=override) options.edit().putLong("manualUntil",next).apply();
            override = next;
        }
        nightActive = DisplayPolicy.dim(end,override);
        if (isResumed) applyWindowPolicies();
    }

    private void bindOption(int id, String key, String label, int[] values, String[] names) {
        android.widget.Button button = findViewById(id);
        int index = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == options.getInt(key, values[0])) index = i;
        }
        button.setText(getString(R.string.option_pair, label, names[index]));
        final int next = values[(index + 1) % values.length];
        button.setOnClickListener(v -> {
            options.edit().putInt(key, next).apply();
            if ("rotation".equals(key)) {
                schedulePage = false;
                policy.advance(0, 0, false);
            }
            updateNight(false);
            bindDisplayOptions();
            renderActiveScreen(false);
        });
    }

    private void bindToggle(int id, String key, String label) {
        android.widget.Button button = findViewById(id);
        boolean on = options.getBoolean(key, false);
        button.setText(getString(R.string.option_pair, label, on ? "On" : "Off"));
        button.setOnClickListener(v -> {
            options.edit().putBoolean(key, !on).apply();
            if ("spacex".equals(key)) options.edit().remove("provider").apply();
            if ("night".equals(key)) updateNight(false);
            bindDisplayOptions();
            renderActiveScreen(false);
        });
    }

    private boolean filtersActive() {
        return options.getBoolean("spacex", false) || !options.getString("provider", "").isEmpty()
                || !options.getString("rocket", "").isEmpty() || !options.getString("country", "").isEmpty();
    }

    private void bindFilter(int id, String key, String label) {
        Button button = findViewById(id);
        String value = options.getString(key, "");
        button.setText(getString(R.string.option_pair, label, value.isEmpty() ? "All" : value));
        button.setOnClickListener(v -> {
            LaunchSnapshot source = dataSource.currentSnapshot();
            executors.runOnIo(() -> {
                java.util.List<String> choices = com.apogee.dashboard.core.domain.Schedule.choices(source,key);
                executors.runOnMain(() -> {
                    if (isResumed && !isDestroyed() && router.isSettingsOpen()) showChoices(key,label,choices);
                });
            });
        });
    }

    private void showChoices(String key,String label,java.util.List<String> rows) {
        new android.app.AlertDialog.Builder(this).setTitle(label + " · cached values")
                .setItems(rows.toArray(new String[0]), (dialog, i) -> {
                    SharedPreferences.Editor editor = options.edit().putString(key, i == 0 ? "" : rows.get(i));
                    if (key.equals("provider")) editor.putBoolean("spacex", false);
                    editor.apply();
                    bindDisplayOptions();
                    renderActiveScreen(false);
                }).show();
    }

    private void bindDisplayOptions() {
        cachedInput = null;
        bindFilter(R.id.filter_provider, "provider", "Provider");
        bindFilter(R.id.filter_rocket, "rocket", "Rocket");
        bindFilter(R.id.filter_country, "country", "Launch country");
        findViewById(R.id.reset_filters).setOnClickListener(v -> {
            options.edit().remove("provider").remove("country").remove("rocket").remove("spacex").apply();
            bindDisplayOptions();
            renderActiveScreen(false);
        });
        bindOption(R.id.widget_order, "widgets", "Dashboard cards", new int[]{0,1,2,3},
                new String[]{"Featured / list","List / featured","Featured only","List only"});
        bindToggle(R.id.show_overview, "overview", "7 / 30 day summary");
        bindToggle(R.id.filter_spacex, "spacex", "SpaceX only");
        bindToggle(R.id.night_auto, "night", "Night schedule · UK");
        bindOption(R.id.night_start, "start", "Night starts", new int[]{22,23,0,19,20,21},
                new String[]{"22:00","23:00","00:00","19:00","20:00","21:00"});
        bindOption(R.id.night_end, "end", "Night ends", new int[]{7,8,9,5,6},
                new String[]{"07:00","08:00","09:00","05:00","06:00"});
        bindOption(R.id.rotation, "rotation", "Rotate dashboard / schedule",
                new int[]{0,30,60,120}, new String[]{"Off","30s","60s","120s"});
        bindToggle(R.id.rotation_pause, "paused", "Pause rotation");
    }
    private boolean timeReceiverRegistered;
    private String lastRenderedSettingsZone;
    private Object api33BackCallback;
    private boolean api33BackRegistered;

    private final BroadcastReceiver timeChangeReceiver = new BroadcastReceiver() {
        @Override
        @SuppressWarnings("deprecation")
        public void onReceive(Context context, Intent intent) {
            if (!isResumed) {
                return;
            }
            String action = intent != null ? intent.getAction() : null;
            if (ConnectivityManager.CONNECTIVITY_ACTION.equals(action)) {
                if (isInitialStickyBroadcast()) {
                    return;
                }
                dataSource.onForegroundResume();
            } else if (Intent.ACTION_TIME_CHANGED.equals(action)
                    || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                    || Intent.ACTION_DATE_CHANGED.equals(action)) {
                Log.i(TAG, "System time/timezone event received: " + action);
                if (foregroundTicker != null) {
                    foregroundTicker.reschedule();
                }
            }
            renderActiveScreen(true);
            syncSettingsOverlay();
        }
    };

    private final LaunchDataSource.Listener snapshotListener = new LaunchDataSource.Listener() {
        @Override
        public void onStateChanged(RepositoryState state) {
            executors.runOnMain(new Runnable() {
                @Override
                public void run() {
                    if (!isFinishing()) {
                        renderActiveScreen(true);
                        if (router.isSettingsOpen()) {
                            syncSettingsOverlay();
                        }
                    }
                }
            });
        }
    };

    @Override
    protected void attachBaseContext(Context newBase) {
        Context appContext = newBase.getApplicationContext();
        if (appContext instanceof ApogeeApplication) {
            super.attachBaseContext(
                    ((ApogeeApplication) appContext).getDiagnosticsBridge().wrapActivityContext(newBase));
        } else {
            super.attachBaseContext(newBase);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ApogeeApplication app = (ApogeeApplication) getApplication();
        clock = app.getClock();
        executors = app.getExecutors();
        displayPreferences = app.getDisplayPreferences();
        dataSource = app.getLaunchDataSource();
        router = app.getScreenRouter();
        foregroundTicker = new ForegroundTicker(
                clock,
                new ForegroundTicker.Scheduler() {
                    @Override
                    public void postDelayed(Runnable task, long delayMillis) {
                        executors.postMainDelayed(task, delayMillis);
                    }

                    @Override
                    public void cancel(Runnable task) {
                        executors.removeMainCallbacks(task);
                    }
                },
                new ForegroundTicker.TickListener() {
                    @Override
                    public void onTick(long nowUtc) {
                        handleForegroundTick(nowUtc);
                    }
                });

        setContentView(R.layout.activity_main);
        bindChromeViews();
        initControllers(app);

        immersiveEnabled = displayPreferences.isImmersiveEnabled();
        boolean restored = savedInstanceState != null;
        if (restored) {
            String destName = savedInstanceState.getString(STATE_DESTINATION);
            Destination restoredDest = Destination.DASHBOARD;
            if (destName != null) {
                try {
                    restoredDest = Destination.valueOf(destName);
                } catch (IllegalArgumentException ignored) {
                }
            }
            router.restoreSelection(
                    restoredDest,
                    savedInstanceState.getString(STATE_SELECTED_ID),
                    savedInstanceState.getInt(STATE_SCROLL_Y, 0),
                    savedInstanceState.getBoolean(STATE_SETTINGS_OPEN, false),
                    savedInstanceState.getString(STATE_SUPPRESSED_FOCUS_ID),
                    savedInstanceState.getString(STATE_ACTIVE_FOCUS_ID));
            immersiveEnabled = savedInstanceState.getBoolean(STATE_IMMERSIVE, immersiveEnabled);
        }

        renderActiveScreen(true);
        syncSettingsOverlay();
        Log.i(TAG, "MainActivity created (sdk=" + Build.VERSION.SDK_INT
                + ", restored=" + restored
                + ", dest=" + router.getCurrentDestination().name()
                + ", scrollY=" + router.getDashboardScrollY()
                + ", suppressedFocus=" + router.getSuppressedFocusLaunchId()
                + ", fontScale=" + getResources().getConfiguration().fontScale
                + ", keepAwake=" + displayPreferences.isKeepScreenAwake()
                + ", brightness=" + displayPreferences.getBrightnessPreset().getPrefKey()
                + ", immersive=" + immersiveEnabled + ")");
    }

    private void handleForegroundTick(long nowUtc) {
        if (!isResumed) {
            return;
        }
        if (lastMinute != nowUtc / 60000L) {
            updateNight(false);
            if (router.isSettingsOpen()) syncSettingsOverlay();
        }
        updateClockHeader(nowUtc);
        RepositoryState state = displayState();
        updateFooter(state, nowUtc);
        LaunchSnapshot snapshot = state.getSnapshot();
        DashboardEvaluation eval = LaunchSelector.evaluate(snapshot, nowUtc);

        int liveScrollY = getLiveDashboardScrollY();
        boolean ambient = router.getCurrentDestination() == Destination.DASHBOARD
                && !router.isSettingsOpen() && !eval.isFocusEligible()
                && eval.getFeatured() != null && !options.getBoolean("paused", false);
        if (policy.advance(clock.elapsedRealtimeMillis(), options.getInt("rotation", 0), ambient)) {
            schedulePage = !schedulePage;
            renderActiveScreen(false);
        }
        if (router.syncFocusEligibility(eval, liveScrollY)) {
            renderActiveScreen(true);
        } else if (router.getCurrentDestination() == Destination.DASHBOARD
                && dashboardController != null) {
            dashboardController.onTick(state, nowUtc);
        } else if (router.getCurrentDestination() == Destination.LAUNCH_FOCUS
                && focusController != null) {
            focusController.onTick(snapshot, eval, nowUtc);
        } else if (router.getCurrentDestination() == Destination.MISSION_DETAIL
                && detailController != null) {
            Launch liveRecord = dataSource.currentSnapshot() != null
                    ? dataSource.currentSnapshot().findById(router.getSelectedLaunchId())
                    : null;
            Launch toShow = liveRecord != null
                    ? liveRecord
                    : router.getLastKnownSelectedLaunch();
            if (toShow != null) {
                detailController.onTick(
                        toShow,
                        liveRecord == null,
                        router.getDetailChangeSummary(),
                        eval,
                        nowUtc);
            }
        }

        if (router.isSettingsOpen()) {
            String currentZone = TimeFormatter.formatUkZoneDisplay(nowUtc);
            if (!currentZone.equals(lastRenderedSettingsZone)) {
                syncSettingsOverlay();
            }
        }
    }

    private void bindChromeViews() {
        View brandButton = findViewById(R.id.brand_button);
        headerClockTime = findViewById(R.id.header_clock_time);
        headerClockDate = findViewById(R.id.header_clock_date);
        View settingsButton = findViewById(R.id.settings_button);
        contentContainer = findViewById(R.id.content_container);
        footerStatusDot = findViewById(R.id.footer_status_dot);
        footerCondition = findViewById(R.id.footer_condition);
        footerUpdated = findViewById(R.id.footer_updated);
        footerSyntheticBadge = findViewById(R.id.footer_synthetic_badge);
        footerRefreshButton = findViewById(R.id.footer_refresh_button);
        settingsOverlayContainer = findViewById(R.id.settings_overlay_container);

        brandButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (router.getCurrentDestination() != Destination.DASHBOARD
                        || router.isSettingsOpen()) {
                    router.setSettingsOpen(false);
                    if (router.getCurrentDestination() == Destination.MISSION_DETAIL) {
                        router.navigateBack();
                    } else if (router.getCurrentDestination() == Destination.LAUNCH_FOCUS) {
                        router.dismissLaunchFocus();
                    }
                    syncSettingsOverlay();
                    renderActiveScreen(true);
                }
            }
        });

        settingsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean nextOpen = !router.isSettingsOpen();
                router.setSettingsOpen(nextOpen);
                syncSettingsOverlay();
                if (!nextOpen) {
                    renderActiveScreen(false);
                }
            }
        });

        footerRefreshButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dataSource.requestRefresh();
            }
        });
    }

    private void initControllers(ApogeeApplication app) {
        dashboardController = new DashboardController(new DashboardController.Callbacks() {
            @Override
            public void onMissionSelected(Launch launch, int currentScrollY) {
                router.setDashboardScrollY(currentScrollY);
                router.openMissionDetail(launch);
                renderActiveScreen(true);
            }

            @Override
            public void onLaunchFocusRequested(Launch launch, int currentScrollY) {
                if (launch != null) {
                    router.enterLaunchFocus(launch.getId(), currentScrollY);
                    renderActiveScreen(true);
                }
            }

            @Override
            public void onRefreshRequested() {
                dataSource.requestRefresh();
            }
        });

        focusController = new LaunchFocusController(new LaunchFocusController.Callbacks() {
            @Override
            public void onReturnToDashboard() {
                router.dismissLaunchFocus();
                renderActiveScreen(true);
            }

            @Override
            public void onMissionDetailsRequested(Launch launch) {
                router.openMissionDetail(launch);
                renderActiveScreen(true);
            }
        });

        detailController = new MissionDetailController(new MissionDetailController.Callbacks() {
            @Override
            public void onBackRequested() {
                if (router.navigateBack()) {
                    renderActiveScreen(true);
                }
            }
        });

        settingsController = new SettingsOverlayController(
                new SettingsOverlayController.Callbacks() {
                    @Override
                    public void onCloseRequested() {
                        router.setSettingsOpen(false);
                        syncSettingsOverlay();
                        renderActiveScreen(false);
                    }

                    @Override
                    public void onToggleKeepAwake() {
                        boolean next = !displayPreferences.isKeepScreenAwake();
                        displayPreferences.setKeepScreenAwake(next);
                        applyWindowPolicies();
                        syncSettingsOverlay();
                        Log.i(TAG, "Keep-screen-awake toggled: " + next);
                    }

                    @Override
                    public void onSelectBrightnessPreset(DisplayBrightnessPreset preset) {
                        displayPreferences.setBrightnessPreset(preset);
                        updateNight(true);
                        applyWindowPolicies();
                        syncSettingsOverlay();
                        Log.i(TAG, "App-window brightness preset set: " + preset.getPrefKey());
                    }

                    @Override
                    public void onRefreshRequested() {
                        dataSource.requestRefresh();
                        syncSettingsOverlay();
                    }

                    @Override
                    public void onToggleFullscreen() {
                        immersiveEnabled = !immersiveEnabled;
                        displayPreferences.setImmersiveEnabled(immersiveEnabled);
                        FullscreenHelper.applyImmersive(getWindow(), immersiveEnabled);
                        syncSettingsOverlay();
                        Log.i(TAG, "Immersive fullscreen toggled: " + immersiveEnabled);
                    }

                    @Override
                    public void onExitAppRequested() {
                        Log.i(TAG, "User requested explicit APOGEE exit");
                        router.resetToDashboard();
                        syncSettingsOverlay();
                        WindowWakeHelper.releaseWindowOverrides(getWindow());
                        FullscreenHelper.applyImmersive(getWindow(), false);
                        finish();
                    }

                    @Override
                    public void onDebugScenarioChanged() {
                        renderActiveScreen(true);
                    }
                },
                app.getDiagnosticsBridge(),
                executors);
        settingsController.attach(settingsOverlayContainer);
        findViewById(R.id.track).setOnClickListener(v ->
                track = new com.apogee.dashboard.feature.TrackDialog(this));
        findViewById(R.id.explore).setOnClickListener(v ->
                explore = new com.apogee.dashboard.feature.ExploreDialog(this));
        findViewById(R.id.history).setOnClickListener(v ->
                historyDialog = new com.apogee.dashboard.feature.HistoryDialog(this));
        findViewById(R.id.saved_missions).setOnClickListener(v -> showFavourites());
        options = getSharedPreferences("expansion", MODE_PRIVATE);
        bindDisplayOptions();
    }

    @Override
    protected void onResume() {
        super.onResume();
        isResumed = true;
        updateNight(false);
        dataSource.setListener(snapshotListener);
        dataSource.onForegroundResume();
        registerTimeReceiver();
        applyWindowPolicies();
        FullscreenHelper.applyImmersive(getWindow(), immersiveEnabled);

        if (activeController != null) {
            activeController.onResume();
        }
        renderActiveScreen(true);
        if (router.isSettingsOpen()) {
            syncSettingsOverlay();
        }
        foregroundTicker.start();
        Log.i(TAG, "MainActivity resumed (keepAwake=" + displayPreferences.isKeepScreenAwake()
                + ", brightness=" + displayPreferences.getBrightnessPreset().getPrefKey()
                + ", immersive=" + immersiveEnabled + ")");
    }

    @Override
    protected void onPause() {
        isResumed = false;
        if (updates != null) {
            updates.close();
            updates = null;
        }
        if (track != null) {
            track.close();
            track = null;
        }
        if (explore != null) {
            explore.close();
            explore = null;
        }
        if (historyDialog != null) {
            historyDialog.close();
            historyDialog = null;
        }
        foregroundTicker.stop();
        policy.advance(0, 0, false);
        unregisterTimeReceiver();
        dataSource.onForegroundPause();
        dataSource.setListener(null);
        if (activeController != null) {
            activeController.onPause();
        }
        if (!isFinishing()) {
            captureDashboardScrollIfActive();
        }
        // Release keep-screen-awake and app-window brightness override immediately on leaving foreground.
        WindowWakeHelper.releaseWindowOverrides(getWindow());
        super.onPause();
        Log.i(TAG, "MainActivity paused (window wake & brightness overrides released)");
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && isResumed) {
            FullscreenHelper.applyImmersive(getWindow(), immersiveEnabled);
            applyWindowPolicies();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (!isFinishing()) {
            captureDashboardScrollIfActive();
        }
        outState.putString(STATE_DESTINATION, router.getCurrentDestination().name());
        outState.putString(STATE_SELECTED_ID, router.getSelectedLaunchId());
        outState.putInt(STATE_SCROLL_Y, router.getDashboardScrollY());
        outState.putBoolean(STATE_SETTINGS_OPEN, router.isSettingsOpen());
        outState.putBoolean(STATE_IMMERSIVE, immersiveEnabled);
        outState.putString(STATE_SUPPRESSED_FOCUS_ID, router.getSuppressedFocusLaunchId());
        outState.putString(STATE_ACTIVE_FOCUS_ID, router.getActiveFocusLaunchId());
    }

    @Override
    protected void onDestroy() {
        if (foregroundTicker != null) {
            foregroundTicker.stop();
        }
        unregisterTimeReceiver();
        unregisterApi33BackCallback();
        if (activeController != null) {
            activeController.detach();
            activeController = null;
        }
        super.onDestroy();
    }

    @Override
    @SuppressLint("GestureBackNavigation")
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (handleInternalBack()) {
            return;
        }
        Log.i(TAG, "User exited APOGEE via Back navigation");
        router.resetToDashboard();
        WindowWakeHelper.releaseWindowOverrides(getWindow());
        FullscreenHelper.applyImmersive(getWindow(), false);
        super.onBackPressed();
    }

    private boolean handleInternalBack() {
        if (router.navigateBack()) {
            syncSettingsOverlay();
            renderActiveScreen(true);
            syncApi33BackCallback();
            return true;
        }
        return false;
    }

    private int getLiveDashboardScrollY() {
        if (activeController == dashboardController && dashboardController != null) {
            return dashboardController.getCurrentScrollY();
        }
        return -1;
    }

    private void captureDashboardScrollIfActive() {
        int liveScrollY = getLiveDashboardScrollY();
        if (liveScrollY >= 0) {
            router.setDashboardScrollY(liveScrollY);
        }
    }

    private void syncApi33BackCallback() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return;
        }
        boolean shouldIntercept = router.isSettingsOpen()
                || router.getCurrentDestination() != Destination.DASHBOARD;
        if (shouldIntercept && !api33BackRegistered) {
            OnBackInvokedCallback callback = new OnBackInvokedCallback() {
                @Override
                public void onBackInvoked() {
                    handleInternalBack();
                }
            };
            api33BackCallback = callback;
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback);
            api33BackRegistered = true;
        } else if (!shouldIntercept && api33BackRegistered) {
            unregisterApi33BackCallback();
        }
    }

    private void unregisterApi33BackCallback() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && api33BackRegistered
                && api33BackCallback instanceof OnBackInvokedCallback) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(
                    (OnBackInvokedCallback) api33BackCallback);
            api33BackRegistered = false;
            api33BackCallback = null;
        }
    }

    private void renderActiveScreen(boolean forceAttach) {
        long nowUtc = clock.nowUtcMillis();
        RepositoryState state = displayState();
        LaunchSnapshot snapshot = state.getSnapshot();
        DashboardEvaluation eval = LaunchSelector.evaluate(snapshot, nowUtc);
        updateClockHeader(nowUtc);
        updateFooter(state, nowUtc);

        int liveScrollY = getLiveDashboardScrollY();
        router.syncFocusEligibility(eval, liveScrollY);
        Destination destination = router.getCurrentDestination();

        if (destination == Destination.MISSION_DETAIL) {
            Launch liveRecord = dataSource.currentSnapshot() != null ? dataSource.currentSnapshot().findById(router.getSelectedLaunchId()) : null;
            if (liveRecord != null) {
                router.syncLiveSelectedLaunch(liveRecord);
            }
            Launch toShow = liveRecord != null ? liveRecord : router.getLastKnownSelectedLaunch();
            if (toShow == null) {
                router.navigateBack();
                router.syncFocusEligibility(eval, getLiveDashboardScrollY());
                destination = router.getCurrentDestination();
            } else {
                if (activeController != detailController || forceAttach) {
                    if (activeController != null && activeController != detailController) {
                        captureDashboardScrollIfActive();
                        activeController.detach();
                    }
                    if (activeController != detailController) {
                        detailController.attach(contentContainer);
                        activeController = detailController;
                    }
                }
                if (detailController != null) {
                    findViewById(R.id.mission_actions).setOnClickListener(v -> missionActions(toShow));
                detailController.bind(
                            toShow,
                            liveRecord == null,
                            router.getDetailChangeSummary(),
                            eval,
                            nowUtc);
                }
                syncApi33BackCallback();
                return;
            }
        }

        if (destination == Destination.LAUNCH_FOCUS && eval.isFocusEligible() && eval.getFeatured() != null) {
            if (activeController != focusController) {
                if (activeController != null) {
                    captureDashboardScrollIfActive();
                    activeController.detach();
                }
                focusController.attach(contentContainer);
                activeController = focusController;
            }
            focusController.renderFull(snapshot, eval, nowUtc);
            syncApi33BackCallback();
            return;
        }

        if (activeController != dashboardController) {
            if (activeController != null) {
                activeController.detach();
            }
            dashboardController.setInitialState(
                    router.getSelectedLaunchId(), router.getDashboardScrollY());
            dashboardController.attach(contentContainer);
            activeController = dashboardController;
        } else {
            dashboardController.updateHighlightedLaunch(router.getSelectedLaunchId());
        }
        dashboardController.configure(options.getBoolean("spacex", false), filtersActive(),
                options.getInt("widgets", 0), options.getBoolean("overview", false), schedulePage,
                options.getInt("rotation", 0), options.getBoolean("paused", false));
        dashboardController.renderFull(state, nowUtc);
        Button pin = findViewById(R.id.pinned_mission);
        SharedPreferences saved = MissionAlerts.prefs(this);
        String pinnedId = saved.getString("pin", null);
        Launch pinned = pinnedId == null || snapshot == null || snapshot.isSynthetic() ? null
                : snapshot.findById(pinnedId);
        boolean showPin = pinnedId != null && snapshot != null && !snapshot.isSynthetic()
                && !snapshot.isLoading() && (!filtersActive() || pinned != null);
        pin.setVisibility(showPin ? View.VISIBLE : View.GONE);
        if (showPin) {
            String condition = eval.isClockBad() ? " · clock uncertain" : eval.isStale() ? " · stale" : "";
            pin.setText(getString(R.string.option_pair, "Pinned"+condition, pinned == null
                    ? "Missing from feed · outcome unknown" : pinned.getStatus().name().replace('_',' ')+" · "+pinned.getName()));
            pin.setOnClickListener(v -> openSaved(pinnedId));
        }
        syncApi33BackCallback();
    }

    private void openSaved(String id) {
        LaunchSnapshot raw = dataSource.currentSnapshot();
        if (raw == null || raw.isLoading() || raw.isSynthetic()) {
            message("Open the live or cached schedule first");
            return;
        }
        Launch l = raw.findById(id);
        if (l != null) {
            openSavedDetail(l);
            return;
        }
        executors.runOnIo(() -> {
            Launch saved = MissionAlerts.readSaved(getApplicationContext(),id);
            executors.runOnMain(() -> {
                if (!isResumed || isDestroyed() || dataSource.currentSnapshot()!=raw) return;
                openSavedDetail(saved);
            });
        });
    }

    private void openSavedDetail(Launch l) {
        if (l == null) {
            message("Last known details unavailable");
            return;
        }
        captureDashboardScrollIfActive();
        router.openMissionDetail(l);
        syncSettingsOverlay();
        renderActiveScreen(true);
    }

    private void message(String text) {
        android.widget.Toast.makeText(this, text, android.widget.Toast.LENGTH_LONG).show();
    }

    private void showFavourites() {
        SharedPreferences p = MissionAlerts.prefs(this);
        String[] ids = p.getStringSet("ids", java.util.Collections.emptySet()).toArray(new String[0]);
        String[] labels = new String[ids.length];
        for (int i = 0; i < ids.length; i++) labels[i] = p.getString("label." + ids[i], ids[i]);
        if (ids.length == 0) {
            message("Open mission details to add a favourite");
            return;
        }
        new AlertDialog.Builder(this).setTitle(R.string.saved_missions)
                .setItems(labels, (dialog, index) -> openSaved(ids[index])).show();
    }

    private void missionActions(Launch launch) {
        LaunchSnapshot raw = dataSource.currentSnapshot();
        if (raw == null || raw.isSynthetic() || raw.isLoading()) {
            message("Saved missions require a live or cached schedule");
            return;
        }
        SharedPreferences p = MissionAlerts.prefs(this);
        String id = launch.getId();
        boolean favourite = p.getStringSet("ids", java.util.Collections.emptySet()).contains(id);
        boolean pinned = id.equals(p.getString("pin", null));
        boolean alert = p.getBoolean("alert." + id, false);
        String[] items = {favourite ? "Remove favourite and alerts" : "Add favourite",
                pinned ? "Unpin" : "Favourite and pin to dashboard",
                alert ? "Disable reminder" : "Favourite and request reminder · 15 min before NET",
                "Observed changes", "Mission updates · LL2", "Official webcast and QR"};
        new AlertDialog.Builder(this).setTitle(launch.getName()).setItems(items, (dialog, action) -> {
            ApogeeApplication app = (ApogeeApplication) getApplication();
            if (action == 4 || action == 5) {
                updates = new com.apogee.dashboard.feature.UpdateDialog(this,id,action==5);
                return;
            }
            if (action == 3) {
                executors.runOnIo(() -> {
                    String text = app.getArchive().observations(id);
                    executors.runOnMain(() -> {
                        if (isResumed && !isDestroyed() && id.equals(router.getSelectedLaunchId())) {
                            new AlertDialog.Builder(this).setTitle("Observed changes · LL2")
                                    .setMessage(text).setPositiveButton(android.R.string.ok, null).show();
                        }
                    });
                });
                return;
            }
            if (action == 2 && !alert && Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 15);
                message("After granting permission, choose the reminder again");
                return;
            }
            java.util.Set<String> ids = new java.util.HashSet<>(
                    p.getStringSet("ids", java.util.Collections.emptySet()));
            SharedPreferences.Editor editor = p.edit();
            boolean remove = action == 0 && favourite;
            if (remove) {
                ids.remove(id);
                MissionAlerts.cancel(this, id);
                editor.remove("label." + id).remove("saved." + id).remove("alert." + id)
                        .remove("armed." + id).remove("sent." + id);
                if (pinned) editor.remove("pin");
            } else {
                if (!favourite && ids.size() >= 20) {
                    message("Remove a favourite first · 20 saved");
                    return;
                }
                ids.add(id);
                editor.putString("label." + id, launch.getName());
                if (action == 1) editor.putString("pin", pinned ? null : id);
                if (action == 2) editor.putBoolean("alert." + id, !alert);
            }
            editor.putStringSet("ids", ids).apply();
            executors.runOnIo(() -> {
                try {
                    app.getArchive().reconcileLatest(null);
                } catch (RuntimeException failure) {
                    executors.runOnMain(() -> message("Alarm scheduling unavailable"));
                }
            });
            message(remove ? "Favourite removed" : "Preferences saved · alerts require a fresh exact future NET");
        }).show();
    }

    private void syncSettingsOverlay() {
        boolean open = router.isSettingsOpen();
        settingsOverlayContainer.setVisibility(open ? View.VISIBLE : View.GONE);
        if (open) {
            RepositoryState state = displayState();
            boolean refreshing = state != null && state.isRefreshing();
            String zoneLabel = TimeFormatter.formatUkZoneDisplay(clock.nowUtcMillis());
            lastRenderedSettingsZone = zoneLabel;
            settingsController.renderState(
                    displayPreferences.isKeepScreenAwake(),
                    nightActive ? DisplayBrightnessPreset.NIGHT : displayPreferences.getBrightnessPreset(),
                    immersiveEnabled,
                    refreshing,
                    zoneLabel,
                    BuildConfig.VERSION_NAME);
        }
        syncApi33BackCallback();
    }

    private void applyWindowPolicies() {
        WindowWakeHelper.applyForegroundWindowState(
                getWindow(),
                displayPreferences.isKeepScreenAwake(),
                nightActive ? DisplayBrightnessPreset.NIGHT : displayPreferences.getBrightnessPreset());
    }

    private void updateClockHeader(long nowUtc) {
        headerClockTime.setText(TimeFormatter.formatClockTimeUk(nowUtc));
        headerClockDate.setText(TimeFormatter.formatClockDateUk(nowUtc));
    }

    private void updateFooter(RepositoryState state, long nowUtc) {
        LaunchSnapshot snapshot = state != null ? state.getSnapshot() : null;
        DashboardEvaluation eval = LaunchSelector.evaluate(snapshot, nowUtc);
        boolean synthetic = snapshot != null && snapshot.isSynthetic();
        footerSyntheticBadge.setVisibility(synthetic ? View.VISIBLE : View.GONE);

        boolean refreshing = state != null && state.isRefreshing();
        footerRefreshButton.setEnabled(!refreshing);
        footerRefreshButton.setText(refreshing ? R.string.refreshing_action : R.string.refresh_action);

        if (state != null && state.isNoCacheError()) {
            footerStatusDot.setBackgroundResource(R.drawable.bg_status_dot_danger);
            footerCondition.setText(R.string.footer_condition_error);
            footerUpdated.setText(state.getErrorMessage() != null ? state.getErrorMessage() : "");
            return;
        }

        if (eval.getDisplayCategory() == DisplayCategory.LOADING) {
            footerStatusDot.setBackgroundResource(R.drawable.bg_status_dot_neutral);
            footerCondition.setText(R.string.footer_condition_loading);
            footerUpdated.setText("");
            return;
        }

        if (eval.isClockBad()) {
            footerStatusDot.setBackgroundResource(R.drawable.bg_status_dot_danger);
            footerCondition.setText(R.string.footer_condition_clock);
        } else if (state != null && state.isOffline()) {
            footerStatusDot.setBackgroundResource(R.drawable.bg_status_dot_warn);
            footerCondition.setText(R.string.footer_condition_offline_cached);
        } else if (refreshing) {
            footerStatusDot.setBackgroundResource(R.drawable.bg_status_dot_neutral);
            footerCondition.setText(R.string.footer_condition_refreshing);
        } else if (eval.isStale()) {
            footerStatusDot.setBackgroundResource(R.drawable.bg_status_dot_warn);
            footerCondition.setText(R.string.footer_condition_stale);
        } else if (state != null && (state.isRateLimited() || state.getErrorMessage() != null)) {
            footerStatusDot.setBackgroundResource(R.drawable.bg_status_dot_warn);
            footerCondition.setText(R.string.footer_condition_fresh);
        } else {
            footerStatusDot.setBackgroundResource(R.drawable.bg_status_dot);
            footerCondition.setText(R.string.footer_condition_fresh);
        }

        if (snapshot != null && (state == null || state.hasCache())) {
            String checkedTime = TimeFormatter.formatClockTimeUk(snapshot.getFetchedAtUtc());
            long ageMin = eval.getSnapshotAgeMinutes();
            String ageText = String.format(
                    Locale.UK, "Last update %s UK · %dm ago", checkedTime, ageMin);
            if (state != null && !state.isOffline() && state.getErrorMessage() != null) {
                footerUpdated.setText(getString(
                        R.string.footer_updated_with_notice, ageText, state.getErrorMessage()));
            } else {
                footerUpdated.setText(ageText);
            }
        } else {
            footerUpdated.setText("");
        }
    }

    @SuppressWarnings("deprecation")
    private void registerTimeReceiver() {
        if (timeReceiverRegistered) {
            return;
        }
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        filter.addAction(Intent.ACTION_DATE_CHANGED);
        filter.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(timeChangeReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(timeChangeReceiver, filter);
        }
        timeReceiverRegistered = true;
    }

    private void unregisterTimeReceiver() {
        if (!timeReceiverRegistered) {
            return;
        }
        unregisterReceiver(timeChangeReceiver);
        timeReceiverRegistered = false;
    }
}
