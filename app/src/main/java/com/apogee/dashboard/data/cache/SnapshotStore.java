package com.apogee.dashboard.data.cache;

import com.apogee.dashboard.core.domain.LaunchSnapshot;
import java.io.IOException;

/**
 * Persistence boundary for the normalized last-good launch snapshot (ADR-002).
 */
public interface SnapshotStore {
    LaunchSnapshot readLastGood();

    void writeAtomic(LaunchSnapshot snapshot) throws IOException;
}
