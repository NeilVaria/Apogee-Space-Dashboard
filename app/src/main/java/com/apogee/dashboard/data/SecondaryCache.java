package com.apogee.dashboard.data;

/** Wall-clock cache checks only. Network eligibility always belongs to RefreshPolicy. */
final class SecondaryCache {
    private SecondaryCache() {}

    static boolean recent(long now,long checked) {
        return checked>0 && checked<=now && now-checked<3600000L;
    }

    // A timestamp ahead of the current wall clock cannot order local observations.
    // Provider revisions are checked separately, even on clock rollback.
    static boolean newer(long prior,long incoming,long now) {
        return incoming>0 && incoming<=now && (prior>now || incoming>prior);
    }
}
