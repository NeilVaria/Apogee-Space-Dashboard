package com.apogee.dashboard;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;
import com.apogee.dashboard.core.domain.Clock;
import com.apogee.dashboard.core.domain.DashboardEvaluation;
import com.apogee.dashboard.core.domain.DisplayCategory;
import com.apogee.dashboard.core.domain.DisplayPolicy;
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
import com.apogee.dashboard.core.platform.NotificationPresenter;
import com.apogee.dashboard.core.platform.WindowWakeHelper;
import com.apogee.dashboard.data.MissionAlerts;
import com.apogee.dashboard.feature.common.UiColorHelper;
import com.apogee.dashboard.feature.dashboard.DashboardController;
import com.apogee.dashboard.feature.detail.MissionDetailController;
import com.apogee.dashboard.feature.explore.ExploreController;
import com.apogee.dashboard.feature.focus.LaunchFocusController;
import com.apogee.dashboard.feature.launches.LaunchesController;
import com.apogee.dashboard.feature.settings.DisplayOptionsCoordinator;
import com.apogee.dashboard.feature.settings.SettingsOverlayController;
import com.apogee.dashboard.feature.spacex.SpaceXController;
import com.apogee.dashboard.feature.track.TrackController;
import java.util.Locale;

/**
 * Single landscape Activity hosting APOGEE's approved five-section native Java/XML Views UI
 * (Home, Launches, SpaceX, Explore, Track) plus Launch Focus (S03), expanded Mission Detail (S02),
 * and appliance-first Display Settings (S04).
 */
public final class MainActivity extends Activity {
    private static final String TAG = "ApogeeMain";
    private static final String STATE_DESTINATION = "dest";
    private static final String STATE_RETURN_DESTINATION = "return_dest";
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
    private DisplayOptionsCoordinator optionsCoordinator;
    private final DisplayPolicy rotationPolicy = new DisplayPolicy();

    private Button navHome;
    private Button navLaunches;
    private Button navSpaceX;
    private Button navExplore;
    private Button navTrack;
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
    private LaunchesController launchesController;
    private SpaceXController spaceXController;
    private ExploreController exploreController;
    private TrackController trackController;
    private LaunchFocusController focusController;
    private MissionDetailController detailController;
    private SettingsOverlayController settingsController;
    private ScreenController activeController;

    private boolean immersiveEnabled = true;
    private boolean isResumed;
    private boolean schedulePage;
    private boolean timeReceiverRegistered;
    private String lastRenderedSettingsZone;
    private String cachedPinnedLaunchId;
    private int pinGeneration;
    private int selectionToken;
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
                optionsCoordinator.evaluateNight(clock.nowUtcMillis(), false);
                applyWindowPolicies();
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
                        optionsCoordinator.invalidateFilterCache();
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

        optionsCoordinator = new DisplayOptionsCoordinator(this, new DisplayOptionsCoordinator.Listener() {
            @Override
            public void onOptionsChanged(boolean resetRotation) {
                if (resetRotation) {
                    schedulePage = false;
                    rotationPolicy.advance(0, 0, false);
                }
                optionsCoordinator.invalidateFilterCache();
                renderActiveScreen(false);
            }

            @Override
            public void onNightModeChanged(boolean nightActive) {
                if (isResumed) {
                    applyWindowPolicies();
                    if (router.isSettingsOpen()) {
                        syncSettingsOverlay();
                    }
                }
            }
        });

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
            Destination restoredDest = parseDestination(
                    savedInstanceState.getString(STATE_DESTINATION), Destination.DASHBOARD);
            Destination restoredReturn = parseDestination(
                    savedInstanceState.getString(STATE_RETURN_DESTINATION), Destination.DASHBOARD);
            router.restoreSelection(
                    restoredDest,
                    restoredReturn,
                    savedInstanceState.getString(STATE_SELECTED_ID),
                    savedInstanceState.getInt(STATE_SCROLL_Y, 0),
                    savedInstanceState.getBoolean(STATE_SETTINGS_OPEN, false),
                    savedInstanceState.getString(STATE_SUPPRESSED_FOCUS_ID),
                    savedInstanceState.getString(STATE_ACTIVE_FOCUS_ID));
            immersiveEnabled = savedInstanceState.getBoolean(STATE_IMMERSIVE, immersiveEnabled);
        }

        handleDeepLinkIntent(getIntent());
        refreshPinnedMissionIdAsync();
        renderActiveScreen(true);
        syncSettingsOverlay();
        Log.i(TAG, "MainActivity created (sdk=" + Build.VERSION.SDK_INT
                + ", restored=" + restored
                + ", dest=" + router.getCurrentDestination().name()
                + ", fontScale=" + getResources().getConfiguration().fontScale + ")");
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleDeepLinkIntent(intent);
    }

    private void handleDeepLinkIntent(Intent intent) {
        if (intent == null) {
            return;
        }
        String launchId = intent.getStringExtra(NotificationPresenter.EXTRA_OPEN_LAUNCH_ID);
        if (launchId != null && !launchId.trim().isEmpty()) {
            intent.removeExtra(NotificationPresenter.EXTRA_OPEN_LAUNCH_ID);
            openSavedMission(launchId.trim());
        }
    }

    private void bindChromeViews() {
        View brandButton = findViewById(R.id.brand_button);
        navHome = findViewById(R.id.nav_tab_home);
        navLaunches = findViewById(R.id.nav_tab_launches);
        navSpaceX = findViewById(R.id.nav_tab_spacex);
        navExplore = findViewById(R.id.nav_tab_explore);
        navTrack = findViewById(R.id.nav_tab_track);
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

        brandButton.setOnClickListener(v -> selectTopLevelSection(Destination.DASHBOARD));
        navHome.setOnClickListener(v -> selectTopLevelSection(Destination.DASHBOARD));
        navLaunches.setOnClickListener(v -> selectTopLevelSection(Destination.LAUNCHES));
        navSpaceX.setOnClickListener(v -> selectTopLevelSection(Destination.SPACEX));
        navExplore.setOnClickListener(v -> selectTopLevelSection(Destination.EXPLORE));
        navTrack.setOnClickListener(v -> selectTopLevelSection(Destination.TRACK));

        settingsButton.setOnClickListener(v -> {
            boolean nextOpen = !router.isSettingsOpen();
            router.setSettingsOpen(nextOpen);
            syncSettingsOverlay();
            if (!nextOpen) {
                renderActiveScreen(false);
            }
        });

        footerRefreshButton.setOnClickListener(v -> dataSource.requestRefresh());
    }

    private void selectTopLevelSection(Destination section) {
        selectionToken++;
        captureDashboardScrollIfActive();
        schedulePage = false;
        rotationPolicy.advance(0, 0, false);
        router.selectSection(section);
        syncSettingsOverlay();
        renderActiveScreen(true);
    }

    private void initControllers(final ApogeeApplication app) {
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

        launchesController = new LaunchesController(
                app,
                optionsCoordinator.getPreferences(),
                new LaunchesController.Callbacks() {
                    @Override
                    public void onMissionSelected(Launch launch) {
                        router.openMissionDetail(launch);
                        renderActiveScreen(true);
                    }

                    @Override
                    public void onSavedMissionSelected(String launchId) {
                        openSavedMission(launchId);
                    }

                    @Override
                    public void onFiltersChanged() {
                        optionsCoordinator.invalidateFilterCache();
                    }
                });

        spaceXController = new SpaceXController(app, new SpaceXController.Callbacks() {
            @Override
            public void onMissionSelected(Launch launch) {
                router.openMissionDetail(launch);
                renderActiveScreen(true);
            }
        });

        exploreController = new ExploreController(app);
        trackController = new TrackController(app);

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

        detailController = new MissionDetailController(app, new MissionDetailController.Callbacks() {
            @Override
            public void onBackRequested() {
                selectionToken++;
                if (router.navigateBack()) {
                    renderActiveScreen(true);
                }
            }

            @Override
            public void onToggleFavourite(Launch launch) {
                mutateMissionPref(app, launch, 0);
            }

            @Override
            public void onTogglePin(Launch launch) {
                mutateMissionPref(app, launch, 1);
            }

            @Override
            public void onToggleReminder(Launch launch) {
                if (Build.VERSION.SDK_INT >= 33
                        && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
                    final String launchId = launch.getId();
                    executors.runOnIo(() -> {
                        boolean alreadyEnabled = MissionAlerts.prefs(app)
                                .getBoolean("alert." + launchId, false);
                        executors.runOnMain(() -> {
                            if (isFinishing() || isDestroyed()) {
                                return;
                            }
                            if (alreadyEnabled) {
                                mutateMissionPref(app, launch, 2);
                            } else {
                                requestPermissions(
                                        new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 15);
                                showMessage(R.string.pref_grant_notif_notice);
                            }
                        });
                    });
                    return;
                }
                mutateMissionPref(app, launch, 2);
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
                    }

                    @Override
                    public void onSelectBrightnessPreset(DisplayBrightnessPreset preset) {
                        displayPreferences.setBrightnessPreset(preset);
                        optionsCoordinator.evaluateNight(clock.nowUtcMillis(), true);
                        applyWindowPolicies();
                        syncSettingsOverlay();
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
        optionsCoordinator.bindSettingsControls(settingsOverlayContainer, clock.nowUtcMillis());
    }

    private void mutateMissionPref(ApogeeApplication app, Launch launch, int action) {
        DisplayOptionsCoordinator.mutateMissionPreferenceAsync(
                app,
                launch,
                dataSource.currentSnapshot(),
                action,
                (success, messageResId) -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    showMessage(messageResId);
                    refreshPinnedMissionIdAsync();
                    if (detailController != null && activeController == detailController) {
                        detailController.refreshActionButtonsAsync(launch.getId());
                    }
                });
    }

    private void refreshPinnedMissionIdAsync() {
        final int token = ++pinGeneration;
        executors.runOnIo(() -> {
            SharedPreferences p = MissionAlerts.prefs(getApplicationContext());
            String pinId = p.getString("pin", null);
            executors.runOnMain(() -> {
                if (isFinishing() || isDestroyed() || token != pinGeneration) {
                    return;
                }
                cachedPinnedLaunchId = pinId;
                if (activeController == dashboardController) {
                    renderActiveScreen(false);
                }
            });
        });
    }

    private void openSavedMission(String id) {
        final int token = ++selectionToken;
        LaunchSnapshot raw = dataSource.currentSnapshot();
        if (raw != null && !raw.isLoading() && !raw.isSynthetic()) {
            Launch live = raw.findById(id);
            if (live != null) {
                openSavedDetail(live);
                return;
            }
        }
        executors.runOnIo(() -> {
            Launch saved = MissionAlerts.readSaved(getApplicationContext(), id);
            executors.runOnMain(() -> {
                if (!isResumed || isDestroyed() || token != selectionToken) {
                    return;
                }
                openSavedDetail(saved);
            });
        });
    }

    private void openSavedDetail(Launch launch) {
        if (launch == null) {
            showMessage(R.string.pref_requires_live);
            return;
        }
        selectionToken++;
        captureDashboardScrollIfActive();
        router.openMissionDetail(launch);
        syncSettingsOverlay();
        renderActiveScreen(true);
    }

    private void showMessage(int resId) {
        Toast.makeText(this, resId, Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        isResumed = true;
        optionsCoordinator.evaluateNight(clock.nowUtcMillis(), false);
        dataSource.setListener(snapshotListener);
        dataSource.onForegroundResume();
        registerTimeReceiver();
        applyWindowPolicies();
        FullscreenHelper.applyImmersive(getWindow(), immersiveEnabled);
        refreshPinnedMissionIdAsync();

        if (activeController != null) {
            activeController.onResume();
        }
        renderActiveScreen(true);
        if (router.isSettingsOpen()) {
            syncSettingsOverlay();
        }
        foregroundTicker.start();
    }

    @Override
    protected void onPause() {
        isResumed = false;
        selectionToken++;
        foregroundTicker.stop();
        rotationPolicy.advance(0, 0, false);
        unregisterTimeReceiver();
        dataSource.onForegroundPause();
        dataSource.setListener(null);
        if (activeController != null) {
            activeController.onPause();
        }
        if (!isFinishing()) {
            captureDashboardScrollIfActive();
        }
        WindowWakeHelper.releaseWindowOverrides(getWindow());
        super.onPause();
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
        outState.putString(STATE_RETURN_DESTINATION, router.getReturnDestination().name());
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
        if (router.isSettingsOpen()) {
            selectionToken++;
            router.setSettingsOpen(false);
            syncSettingsOverlay();
            renderActiveScreen(false);
            syncApi33BackCallback();
            return true;
        }
        if (activeController != null && activeController.onBackPressed()) {
            selectionToken++;
            return true;
        }
        if (router.navigateBack()) {
            selectionToken++;
            syncSettingsOverlay();
            renderActiveScreen(true);
            syncApi33BackCallback();
            return true;
        }
        return false;
    }

    private void handleForegroundTick(long nowUtc) {
        if (!isResumed) {
            return;
        }
        optionsCoordinator.evaluateNightOnMinuteTick(nowUtc);
        updateClockHeader(nowUtc);
        RepositoryState filtered = optionsCoordinator.filteredState(dataSource.currentState());
        updateFooter(filtered, nowUtc);
        LaunchSnapshot snapshot = filtered.getSnapshot();
        DashboardEvaluation eval = LaunchSelector.evaluate(snapshot, nowUtc);

        int liveScrollY = getLiveDashboardScrollY();
        boolean ambient = router.getCurrentDestination() == Destination.DASHBOARD
                && !router.isSettingsOpen()
                && !eval.isFocusEligible()
                && eval.getFeatured() != null
                && !optionsCoordinator.isRotationPaused();
        if (rotationPolicy.advance(
                clock.elapsedRealtimeMillis(), optionsCoordinator.getRotationSeconds(), ambient)) {
            schedulePage = !schedulePage;
            renderActiveScreen(false);
        }

        if (router.syncFocusEligibility(eval, liveScrollY)) {
            renderActiveScreen(true);
        } else if (router.getCurrentDestination() == Destination.DASHBOARD && dashboardController != null) {
            dashboardController.onTick(filtered, nowUtc);
        } else if (router.getCurrentDestination() == Destination.LAUNCH_FOCUS && focusController != null) {
            focusController.onTick(snapshot, eval, nowUtc);
        } else if (router.getCurrentDestination() == Destination.MISSION_DETAIL && detailController != null) {
            Launch liveRecord = dataSource.currentSnapshot() != null
                    ? dataSource.currentSnapshot().findById(router.getSelectedLaunchId())
                    : null;
            Launch toShow = liveRecord != null ? liveRecord : router.getLastKnownSelectedLaunch();
            if (toShow != null) {
                detailController.onTick(
                        toShow, liveRecord == null, router.getDetailChangeSummary(), eval, nowUtc);
            }
        }

        if (router.isSettingsOpen()) {
            String currentZone = TimeFormatter.formatUkZoneDisplay(nowUtc);
            if (!currentZone.equals(lastRenderedSettingsZone)) {
                syncSettingsOverlay();
            }
        }
    }

    private void renderActiveScreen(boolean forceAttach) {
        long nowUtc = clock.nowUtcMillis();
        RepositoryState rawState = dataSource.currentState();
        RepositoryState filteredState = optionsCoordinator.filteredState(rawState);
        LaunchSnapshot snapshot = filteredState.getSnapshot();
        DashboardEvaluation eval = LaunchSelector.evaluate(snapshot, nowUtc);
        updateClockHeader(nowUtc);
        updateFooter(filteredState, nowUtc);

        int liveScrollY = getLiveDashboardScrollY();
        router.syncFocusEligibility(eval, liveScrollY);
        Destination destination = router.getCurrentDestination();
        syncNavTabs(router.getHighlightedSection());

        if (destination == Destination.MISSION_DETAIL) {
            Launch liveRecord = dataSource.currentSnapshot() != null
                    ? dataSource.currentSnapshot().findById(router.getSelectedLaunchId())
                    : null;
            if (liveRecord != null) {
                router.syncLiveSelectedLaunch(liveRecord);
            }
            Launch toShow = liveRecord != null ? liveRecord : router.getLastKnownSelectedLaunch();
            if (toShow == null) {
                router.navigateBack();
                destination = router.getCurrentDestination();
                syncNavTabs(router.getHighlightedSection());
            } else {
                attachControllerIfNeeded(detailController, forceAttach);
                detailController.bind(
                        toShow, liveRecord == null, router.getDetailChangeSummary(), eval, nowUtc);
                syncApi33BackCallback();
                return;
            }
        }

        if (destination == Destination.LAUNCH_FOCUS && eval.isFocusEligible() && eval.getFeatured() != null) {
            attachControllerIfNeeded(focusController, false);
            focusController.renderFull(snapshot, eval, nowUtc);
            syncApi33BackCallback();
            return;
        }

        if (destination == Destination.LAUNCHES) {
            attachControllerIfNeeded(launchesController, false);
            launchesController.updateState(rawState, nowUtc);
            syncApi33BackCallback();
            return;
        }

        if (destination == Destination.SPACEX) {
            attachControllerIfNeeded(spaceXController, false);
            spaceXController.updateState(rawState, nowUtc);
            syncApi33BackCallback();
            return;
        }

        if (destination == Destination.EXPLORE) {
            attachControllerIfNeeded(exploreController, false);
            syncApi33BackCallback();
            return;
        }

        if (destination == Destination.TRACK) {
            attachControllerIfNeeded(trackController, false);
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
        dashboardController.configure(
                optionsCoordinator.isSpaceXOnly(),
                optionsCoordinator.isFiltersActive(),
                optionsCoordinator.getWidgetOrder(),
                optionsCoordinator.isShowOverview(),
                schedulePage,
                optionsCoordinator.getRotationSeconds(),
                optionsCoordinator.isRotationPaused());
        dashboardController.renderFull(filteredState, nowUtc);
        bindDashboardPin(snapshot, eval);
        syncApi33BackCallback();
    }

    private void attachControllerIfNeeded(ScreenController target, boolean forceAttach) {
        if (activeController != target || forceAttach) {
            if (activeController != null && activeController != target) {
                captureDashboardScrollIfActive();
                activeController.detach();
            }
            if (activeController != target) {
                target.attach(contentContainer);
                activeController = target;
            }
        }
    }

    private void bindDashboardPin(LaunchSnapshot snapshot, DashboardEvaluation eval) {
        String pinnedId = cachedPinnedLaunchId;
        Launch pinned = (pinnedId == null || snapshot == null || snapshot.isSynthetic())
                ? null
                : snapshot.findById(pinnedId);
        boolean showPin = pinnedId != null
                && snapshot != null
                && !snapshot.isSynthetic()
                && !snapshot.isLoading()
                && (!optionsCoordinator.isFiltersActive() || pinned != null);
        if (!showPin) {
            dashboardController.bindPinnedMission(false, null, null);
            return;
        }
        String condition = eval.isClockBad()
                ? " · clock uncertain"
                : eval.isStale() ? " · stale" : "";
        String value = pinned == null
                ? "Missing from feed · outcome unknown"
                : pinned.getStatus().name().replace('_', ' ') + " · " + pinned.getName();
        String label = getString(R.string.option_pair, "Pinned" + condition, value);
        dashboardController.bindPinnedMission(true, label, v -> openSavedMission(pinnedId));
    }

    private void syncNavTabs(Destination activeSection) {
        styleNavTab(navHome, activeSection == Destination.DASHBOARD);
        styleNavTab(navLaunches, activeSection == Destination.LAUNCHES);
        styleNavTab(navSpaceX, activeSection == Destination.SPACEX);
        styleNavTab(navExplore, activeSection == Destination.EXPLORE);
        styleNavTab(navTrack, activeSection == Destination.TRACK);
    }

    private void styleNavTab(Button tab, boolean active) {
        tab.setSelected(active);
        tab.setBackgroundResource(active ? R.drawable.bg_tab_active : R.drawable.bg_tab_inactive);
        tab.setTextColor(UiColorHelper.getColor(
                this, active ? R.color.apogee_text_primary : R.color.apogee_text_secondary));
    }

    private void syncSettingsOverlay() {
        boolean open = router.isSettingsOpen();
        settingsOverlayContainer.setVisibility(open ? View.VISIBLE : View.GONE);
        if (open) {
            RepositoryState state = optionsCoordinator.filteredState(dataSource.currentState());
            boolean refreshing = state != null && state.isRefreshing();
            String zoneLabel = TimeFormatter.formatUkZoneDisplay(clock.nowUtcMillis());
            lastRenderedSettingsZone = zoneLabel;
            settingsController.renderState(
                    displayPreferences.isKeepScreenAwake(),
                    optionsCoordinator.isNightActive()
                            ? DisplayBrightnessPreset.NIGHT
                            : displayPreferences.getBrightnessPreset(),
                    immersiveEnabled,
                    refreshing,
                    zoneLabel,
                    BuildConfig.VERSION_NAME);
            optionsCoordinator.bindSettingsControls(settingsOverlayContainer, clock.nowUtcMillis());
        }
        syncApi33BackCallback();
    }

    private void applyWindowPolicies() {
        DisplayBrightnessPreset effective = optionsCoordinator.isNightActive()
                ? DisplayBrightnessPreset.NIGHT
                : displayPreferences.getBrightnessPreset();
        WindowWakeHelper.applyForegroundWindowState(
                getWindow(), displayPreferences.isKeepScreenAwake(), effective);
    }

    private void updateClockHeader(long nowUtc) {
        headerClockTime.setText(TimeFormatter.formatClockTimeUk(nowUtc));
        headerClockDate.setText(TimeFormatter.formatClockDateUk(nowUtc));
    }

    private void updateFooter(RepositoryState state, long nowUtc) {
        LaunchSnapshot snapshot = state.getSnapshot();
        DashboardEvaluation eval = LaunchSelector.evaluate(snapshot, nowUtc);
        footerSyntheticBadge.setVisibility(
                snapshot != null && snapshot.isSynthetic() ? View.VISIBLE : View.GONE);

        int dotDrawable;
        String condition;
        if (state.isRefreshing()) {
            dotDrawable = R.drawable.bg_status_dot_warn;
            condition = getString(R.string.footer_condition_refreshing);
        } else if (state.isNoCacheError()) {
            dotDrawable = R.drawable.bg_status_dot_danger;
            condition = getString(R.string.footer_condition_error);
        } else if (eval.getDisplayCategory() == DisplayCategory.LOADING) {
            dotDrawable = R.drawable.bg_status_dot_neutral;
            condition = getString(R.string.footer_condition_loading);
        } else if (eval.isClockBad()) {
            dotDrawable = R.drawable.bg_status_dot_danger;
            condition = getString(R.string.footer_condition_clock);
        } else if (state.isOffline()) {
            dotDrawable = R.drawable.bg_status_dot_warn;
            condition = getString(R.string.footer_condition_offline_cached);
        } else if (eval.isStale()) {
            dotDrawable = R.drawable.bg_status_dot_warn;
            condition = getString(R.string.footer_condition_stale);
        } else {
            dotDrawable = R.drawable.bg_status_dot;
            condition = getString(R.string.footer_condition_fresh);
        }
        footerStatusDot.setBackgroundResource(dotDrawable);
        footerCondition.setText(condition);

        String baseUpdated = (snapshot != null && !snapshot.isLoading() && snapshot.getFetchedAtUtc() > 0L)
                ? String.format(
                        Locale.UK,
                        "Last update %s UK · %s ago",
                        TimeFormatter.formatClockTimeUk(snapshot.getFetchedAtUtc()),
                        TimeFormatter.formatAgeHuman(
                                Math.max(0L, (nowUtc - snapshot.getFetchedAtUtc()) / 60_000L)))
                : "No cached schedule yet";
        String notice = state.getErrorMessage();
        if (notice != null && !notice.trim().isEmpty()) {
            footerUpdated.setText(getString(R.string.footer_updated_with_notice, baseUpdated, notice));
        } else {
            footerUpdated.setText(baseUpdated);
        }

        footerRefreshButton.setEnabled(!state.isRefreshing());
        footerRefreshButton.setText(state.isRefreshing()
                ? R.string.refreshing_action
                : R.string.refresh_action);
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
            OnBackInvokedCallback callback = this::handleInternalBack;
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
        registerReceiver(timeChangeReceiver, filter);
        timeReceiverRegistered = true;
    }

    private void unregisterTimeReceiver() {
        if (!timeReceiverRegistered) {
            return;
        }
        try {
            unregisterReceiver(timeChangeReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        timeReceiverRegistered = false;
    }

    private static Destination parseDestination(String name, Destination fallback) {
        if (name == null) {
            return fallback;
        }
        try {
            return Destination.valueOf(name);
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }
}
