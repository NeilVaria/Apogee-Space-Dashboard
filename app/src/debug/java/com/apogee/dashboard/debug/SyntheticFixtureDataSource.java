package com.apogee.dashboard.debug;

import com.apogee.dashboard.core.domain.Clock;
import com.apogee.dashboard.core.domain.LaunchDataSource;
import com.apogee.dashboard.core.domain.LaunchSnapshot;

/**
 * Debug-only in-memory LaunchDataSource backed by deterministic synthetic scenarios.
 */
public final class SyntheticFixtureDataSource implements LaunchDataSource {
    private final Clock clock;
    private String activeScenarioId = SyntheticFixtureCatalog.SCENARIO_NORMAL;
    private LaunchSnapshot snapshot;
    private Listener listener;

    public SyntheticFixtureDataSource(Clock clock) {
        this.clock = clock;
        this.snapshot = SyntheticFixtureCatalog.buildScenario(activeScenarioId, clock.nowUtcMillis());
    }

    public String getActiveScenarioId() {
        return activeScenarioId;
    }

    public void selectScenario(String scenarioId) {
        this.activeScenarioId = scenarioId != null
                ? scenarioId
                : SyntheticFixtureCatalog.SCENARIO_NORMAL;
        this.snapshot = SyntheticFixtureCatalog.buildScenario(activeScenarioId, clock.nowUtcMillis());
        if (listener != null) {
            listener.onSnapshotChanged(this.snapshot);
        }
    }

    @Override
    public LaunchSnapshot currentSnapshot() {
        return snapshot;
    }

    @Override
    public void requestRefresh() {
        this.snapshot = SyntheticFixtureCatalog.buildScenario(activeScenarioId, clock.nowUtcMillis());
        if (listener != null) {
            listener.onSnapshotChanged(this.snapshot);
        }
    }

    @Override
    public void setListener(Listener listener) {
        this.listener = listener;
    }
}
