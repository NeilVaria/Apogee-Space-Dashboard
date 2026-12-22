package com.apogee.dashboard.core.diagnostics;

import android.view.ViewGroup;
import com.apogee.dashboard.core.domain.Clock;
import com.apogee.dashboard.core.domain.LaunchDataSource;
import com.apogee.dashboard.core.platform.AppExecutors;

/**
 * Clean isolation seam between production app code and debug-only fixtures/diagnostics.
 * Release builds receive DiagnosticsBridge.NoOp; synthetic fixtures, scenario controls,
 * and the opt-in LL2 HTTPS TLS probe live exclusively under app/src/debug.
 */
public interface DiagnosticsBridge {
    boolean isEnabled();

    LaunchDataSource createDataSource(Clock clock);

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
        public LaunchDataSource createDataSource(final Clock clock) {
            return new LaunchDataSource() {
                private Listener listener;

                @Override
                public com.apogee.dashboard.core.domain.LaunchSnapshot currentSnapshot() {
                    return com.apogee.dashboard.core.domain.LaunchSnapshot.emptyNoCache(clock.nowUtcMillis());
                }

                @Override
                public void requestRefresh() {
                    if (listener != null) {
                        listener.onSnapshotChanged(currentSnapshot());
                    }
                }

                @Override
                public void setListener(Listener listener) {
                    this.listener = listener;
                }
            };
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
