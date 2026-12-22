package com.apogee.dashboard.core.platform;

import com.apogee.dashboard.core.domain.Clock;

/**
 * Android platform wall-clock and monotonic elapsed-realtime source.
 */
public final class SystemClock implements Clock {
    @Override
    public long nowUtcMillis() {
        return System.currentTimeMillis();
    }

    @Override
    public long elapsedRealtimeMillis() {
        return android.os.SystemClock.elapsedRealtime();
    }
}
