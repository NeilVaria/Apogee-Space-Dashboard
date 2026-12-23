package com.apogee.dashboard.debug;

import com.apogee.dashboard.core.domain.Clock;
import com.apogee.dashboard.core.domain.LaunchDataSource;
import com.apogee.dashboard.core.domain.LaunchSnapshot;
import com.apogee.dashboard.core.domain.RepositoryState;

/**
 * Debug-only switchable LaunchDataSource that defaults to the live production LaunchRepository.
 * Synthetic fixtures are strictly opt-in from Debug Settings and NEVER used as a fallback
 * when a real Launch Library 2 request fails.
 */
public final class SyntheticFixtureDataSource implements LaunchDataSource {
    public static final String MODE_LIVE = "live";

    private final LaunchDataSource liveDataSource;
    private final Clock clock;

    private String activeMode = MODE_LIVE;
    private LaunchSnapshot syntheticSnapshot;
    private Listener externalListener;

    private final Listener liveForwarder = new Listener() {
        @Override
        public void onStateChanged(RepositoryState state) {
            if (MODE_LIVE.equals(activeMode) && externalListener != null) {
                externalListener.onStateChanged(state);
            }
        }
    };

    public SyntheticFixtureDataSource(LaunchDataSource liveDataSource, Clock clock) {
        this.liveDataSource = liveDataSource;
        this.clock = clock;
    }

    public String getActiveMode() {
        return activeMode;
    }

    public void selectMode(String modeId) {
        String target = modeId != null ? modeId : MODE_LIVE;
        this.activeMode = target;
        if (MODE_LIVE.equals(target)) {
            this.syntheticSnapshot = null;
            if (externalListener != null) {
                externalListener.onStateChanged(liveDataSource.currentState());
            }
            liveDataSource.onForegroundResume();
        } else {
            this.syntheticSnapshot = SyntheticFixtureCatalog.buildScenario(target, clock.nowUtcMillis());
            if (externalListener != null) {
                externalListener.onStateChanged(RepositoryState.fromSnapshotOnly(syntheticSnapshot));
            }
        }
    }

    @Override
    public RepositoryState currentState() {
        if (MODE_LIVE.equals(activeMode)) {
            return liveDataSource.currentState();
        }
        return RepositoryState.fromSnapshotOnly(syntheticSnapshot);
    }

    @Override
    public LaunchSnapshot currentSnapshot() {
        return currentState().getSnapshot();
    }

    @Override
    public void onForegroundResume() {
        if (MODE_LIVE.equals(activeMode)) {
            liveDataSource.onForegroundResume();
        }
    }

    @Override
    public void onForegroundPause() {
        liveDataSource.onForegroundPause();
    }

    @Override
    public void requestRefresh() {
        if (MODE_LIVE.equals(activeMode)) {
            liveDataSource.requestRefresh();
        } else {
            this.syntheticSnapshot = SyntheticFixtureCatalog.buildScenario(activeMode, clock.nowUtcMillis());
            if (externalListener != null) {
                externalListener.onStateChanged(RepositoryState.fromSnapshotOnly(syntheticSnapshot));
            }
        }
    }

    @Override
    public void setListener(Listener listener) {
        this.externalListener = listener;
        liveDataSource.setListener(listener != null ? liveForwarder : null);
        if (listener != null) {
            listener.onStateChanged(currentState());
        }
    }
}
