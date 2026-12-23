package com.apogee.dashboard.core.domain;

/**
 * Immutable repository state separating cached schedule content from transport/freshness status.
 * Ensures no-cache errors are distinct from valid empty schedules and failed refreshes never
 * clear valid cached data (R04, R05).
 */
public final class RepositoryState {
    private final LaunchSnapshot snapshot;
    private final boolean hasCache;
    private final boolean initialLoadComplete;
    private final boolean refreshing;
    private final boolean offline;
    private final boolean rateLimited;
    private final String errorMessage;
    private final long nextEligibleRefreshUtc;

    public RepositoryState(
            LaunchSnapshot snapshot,
            boolean hasCache,
            boolean initialLoadComplete,
            boolean refreshing,
            boolean offline,
            boolean rateLimited,
            String errorMessage,
            long nextEligibleRefreshUtc) {
        this.snapshot = snapshot;
        this.hasCache = hasCache;
        this.initialLoadComplete = initialLoadComplete;
        this.refreshing = refreshing;
        this.offline = offline;
        this.rateLimited = rateLimited;
        this.errorMessage = errorMessage;
        this.nextEligibleRefreshUtc = nextEligibleRefreshUtc;
    }

    public static RepositoryState fromSnapshotOnly(LaunchSnapshot snapshot) {
        boolean loaded = snapshot != null && !snapshot.isLoading();
        return new RepositoryState(snapshot, loaded, loaded, false, false, false, null, 0L);
    }

    public LaunchSnapshot getSnapshot() {
        return snapshot;
    }

    public boolean hasCache() {
        return hasCache;
    }

    public boolean isInitialLoadComplete() {
        return initialLoadComplete;
    }

    public boolean isRefreshing() {
        return refreshing;
    }

    public boolean isOffline() {
        return offline;
    }

    public boolean isRateLimited() {
        return rateLimited;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public long getNextEligibleRefreshUtc() {
        return nextEligibleRefreshUtc;
    }

    public boolean isNoCacheError() {
        return initialLoadComplete && !hasCache && !refreshing && errorMessage != null;
    }
}
