package com.apogee.dashboard;

import android.app.Application;
import com.apogee.dashboard.core.diagnostics.DiagnosticsBridge;
import com.apogee.dashboard.core.diagnostics.DiagnosticsLoader;
import com.apogee.dashboard.core.domain.Clock;
import com.apogee.dashboard.core.domain.LaunchDataSource;
import com.apogee.dashboard.core.flags.FeatureFlags;
import com.apogee.dashboard.core.navigation.ScreenRouter;
import com.apogee.dashboard.core.platform.AppExecutors;
import com.apogee.dashboard.core.platform.DisplayPreferences;
import com.apogee.dashboard.core.platform.SystemClock;

/**
 * Application-scoped dependency container preserving shared state across Activity recreation.
 * Zero Google Play services, zero background polling services.
 */
public final class ApogeeApplication extends Application {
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
        featureFlags = FeatureFlags.v10CoreDefaults();
        executors = new AppExecutors();
        displayPreferences = new DisplayPreferences(this);
        diagnosticsBridge = DiagnosticsLoader.load();
        launchDataSource = diagnosticsBridge.createDataSource(clock);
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
