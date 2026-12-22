package com.apogee.dashboard.core.domain;

/**
 * Injectable time source for deterministic domain policy evaluation and testing.
 */
public interface Clock {
    long nowUtcMillis();

    long elapsedRealtimeMillis();
}
