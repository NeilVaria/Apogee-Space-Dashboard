package com.apogee.dashboard.core.diagnostics;

import android.content.Context;
import android.view.ViewGroup;
import com.apogee.dashboard.core.domain.Clock;
import com.apogee.dashboard.core.domain.LaunchDataSource;
import com.apogee.dashboard.core.platform.AppExecutors;

/**
 * Clean isolation seam between production app code and debug-only fixtures/diagnostics.
 * Release builds receive DiagnosticsBridge.NoOp (identity wrapper around LaunchRepository);
 * opt-in synthetic scenarios and the LL2 probe live exclusively under app/src/debug.
 */
public interface DiagnosticsBridge {
    boolean isEnabled();

    LaunchDataSource wrapDataSource(LaunchDataSource liveDataSource, Clock clock);

    Context wrapActivityContext(Context base);

    void attachSettingsDiagnostics(
            ViewGroup debugSlot,
            AppExecutors executors,
            Runnable onScenarioChanged);

    final class NoOp implements DiagnosticsBridge {
        public static final NoOp INSTANCE = new NoOp();

        private NoOp() {
        }

        @Override
        public boolean isEnabled() {
            return false;
        }

        @Override
        public LaunchDataSource wrapDataSource(LaunchDataSource liveDataSource, Clock clock) {
            return liveDataSource;
        }

        @Override
        public Context wrapActivityContext(Context base) {
            return base;
        }

        @Override
        public void attachSettingsDiagnostics(
                ViewGroup debugSlot,
                AppExecutors executors,
                Runnable onScenarioChanged) {
            if (debugSlot != null) {
                debugSlot.setVisibility(android.view.View.GONE);
            }
        }
    }
}
