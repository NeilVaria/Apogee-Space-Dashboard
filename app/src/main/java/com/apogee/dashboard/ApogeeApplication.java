package com.apogee.dashboard;

import android.app.Application;
import android.util.Log;
import com.apogee.dashboard.core.diagnostics.DiagnosticsBridge;
import com.apogee.dashboard.core.diagnostics.DiagnosticsLoader;
import com.apogee.dashboard.core.domain.Clock;
import com.apogee.dashboard.core.domain.LaunchDataSource;
import com.apogee.dashboard.core.flags.FeatureFlags;
import com.apogee.dashboard.core.navigation.ScreenRouter;
import com.apogee.dashboard.core.platform.AppExecutors;
import com.apogee.dashboard.core.platform.DisplayPreferences;
import com.apogee.dashboard.core.platform.NetworkAdvisory;
import com.apogee.dashboard.core.platform.SystemClock;
import com.apogee.dashboard.data.LaunchRepository;
import com.apogee.dashboard.data.MissionArchive;
import com.apogee.dashboard.data.MissionAlerts;
import com.apogee.dashboard.data.ll2.Ll2Adapter;
import com.apogee.dashboard.data.network.Ll2HttpTransport;
import com.apogee.dashboard.data.network.RefreshBudgetStore;
import com.apogee.dashboard.data.network.RefreshPolicy;
import java.util.concurrent.Executor;

/**
 * Application-scoped dependency container wiring the single authoritative cache-first
 * LaunchRepository and preserving shared state across Activity recreation.
 * Zero Google Play services, zero background polling services.
 */
public final class ApogeeApplication extends Application {
    private static final String REPO_TAG = "ApogeeRepo";

    private MissionArchive archive;
    private RefreshPolicy budget;
    private Ll2HttpTransport transport;
    public com.apogee.dashboard.data.UpdateStore getUpdates() {
        return new com.apogee.dashboard.data.UpdateStore(getDetails());
    }

    private com.apogee.dashboard.data.LaunchDetailStore details;
    public synchronized com.apogee.dashboard.data.LaunchDetailStore getDetails() {
        if (details==null) details = new com.apogee.dashboard.data.LaunchDetailStore(archive,budget,transport);
        return details;
    }
    public com.apogee.dashboard.data.HistoryStore getHistory() {
        return new com.apogee.dashboard.data.HistoryStore(archive,budget,transport,launchDataSource);
    }
    public com.apogee.dashboard.data.FactStore getFacts() {
        return new com.apogee.dashboard.data.FactStore(archive,getHistory());
    }
    public com.apogee.dashboard.data.RocketCatalogue getRockets() {
        return new com.apogee.dashboard.data.RocketCatalogue(archive,budget,transport);
    }
    public MissionArchive getArchive() { return archive; }
    private Clock clock;
    private FeatureFlags featureFlags;
    private AppExecutors executors;
    private DisplayPreferences displayPreferences;
    private DiagnosticsBridge diagnosticsBridge;
    private LaunchDataSource launchDataSource;
    private ScreenRouter screenRouter;

    @Override
    public void onCreate() {
        super.onCreate();
        clock = new SystemClock();
        featureFlags = FeatureFlags.releaseDefaults();
        executors = new AppExecutors();
        displayPreferences = new DisplayPreferences(this);
        diagnosticsBridge = DiagnosticsLoader.load();

        archive = new MissionArchive(this);
        MissionAlerts.restore(this);
        budget = new RefreshPolicy(new RefreshBudgetStore.SharedPrefs(this));
        transport = new Ll2HttpTransport();
        LaunchRepository liveRepository = new LaunchRepository(
                clock,
                new Executor() {
                    @Override
                    public void execute(Runnable command) {
                        executors.runOnIo(command);
                    }
                },
                archive,
                transport,
                new Ll2Adapter(),
                budget,
                new NetworkAdvisory.Android(this),
                new LaunchRepository.ForegroundScheduler() {
                    @Override
                    public void schedule(Runnable task, long delayMillis) {
                        executors.postMainDelayed(task, delayMillis);
                    }

                    @Override
                    public void cancel(Runnable task) {
                        executors.removeMainCallbacks(task);
                    }
                },
                new LaunchRepository.Logger() {
                    @Override
                    public void info(String message) {
                        Log.i(REPO_TAG, message);
                    }

                    @Override
                    public void warn(String message, Throwable error) {
                        if (error != null) {
                            Log.w(REPO_TAG, message, error);
                        } else {
                            Log.w(REPO_TAG, message);
                        }
                    }
                });

        launchDataSource = diagnosticsBridge.wrapDataSource(liveRepository, clock);
        screenRouter = new ScreenRouter();
    }

    public Clock getClock() {
        return clock;
    }

    public FeatureFlags getFeatureFlags() {
        return featureFlags;
    }

    public AppExecutors getExecutors() {
        return executors;
    }

    public DisplayPreferences getDisplayPreferences() {
        return displayPreferences;
    }

    public DiagnosticsBridge getDiagnosticsBridge() {
        return diagnosticsBridge;
    }

    public LaunchDataSource getLaunchDataSource() {
        return launchDataSource;
    }

    public ScreenRouter getScreenRouter() {
        return screenRouter;
    }
}
