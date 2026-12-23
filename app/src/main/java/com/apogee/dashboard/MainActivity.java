package com.apogee.dashboard;

import android.annotation.SuppressLint;
import android.app.Activity;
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
        updateClockHeader(nowUtc);
        RepositoryState state = dataSource.currentState();
        updateFooter(state, nowUtc);
        LaunchSnapshot snapshot = state.getSnapshot();
        DashboardEvaluation eval = LaunchSelector.evaluate(snapshot, nowUtc);

        int liveScrollY = getLiveDashboardScrollY();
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
            Launch liveRecord = snapshot != null
                    ? snapshot.findById(router.getSelectedLaunchId())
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
    }

    @Override
    protected void onResume() {
        super.onResume();
        isResumed = true;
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
        foregroundTicker.stop();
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
        RepositoryState state = dataSource.currentState();
        LaunchSnapshot snapshot = state.getSnapshot();
        DashboardEvaluation eval = LaunchSelector.evaluate(snapshot, nowUtc);
        updateClockHeader(nowUtc);
        updateFooter(state, nowUtc);

        int liveScrollY = getLiveDashboardScrollY();
        router.syncFocusEligibility(eval, liveScrollY);
        Destination destination = router.getCurrentDestination();

        if (destination == Destination.MISSION_DETAIL) {
            Launch liveRecord = snapshot != null ? snapshot.findById(router.getSelectedLaunchId()) : null;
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
        dashboardController.renderFull(state, nowUtc);
        syncApi33BackCallback();
    }

    private void syncSettingsOverlay() {
        boolean open = router.isSettingsOpen();
        settingsOverlayContainer.setVisibility(open ? View.VISIBLE : View.GONE);
        if (open) {
            RepositoryState state = dataSource.currentState();
            boolean refreshing = state != null && state.isRefreshing();
            String zoneLabel = TimeFormatter.formatUkZoneDisplay(clock.nowUtcMillis());
            lastRenderedSettingsZone = zoneLabel;
            settingsController.renderState(
                    displayPreferences.isKeepScreenAwake(),
                    displayPreferences.getBrightnessPreset(),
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
                displayPreferences.getBrightnessPreset());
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
