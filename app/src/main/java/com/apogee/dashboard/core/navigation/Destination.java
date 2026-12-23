package com.apogee.dashboard.core.navigation;

/**
 * Active navigation destinations for the single-Activity host.
 * V1.0 MVP includes ambient Dashboard (S01), Mission Detail (S02), and Launch Focus (S03).
 * Future gated top-level tabs (Launches, SpaceX, Explore, Track) attach here when enabled.
 */
public enum Destination {
    DASHBOARD,
    LAUNCH_FOCUS,
    MISSION_DETAIL
}
