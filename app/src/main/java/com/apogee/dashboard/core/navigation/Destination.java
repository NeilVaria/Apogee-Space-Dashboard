package com.apogee.dashboard.core.navigation;

/**
 * Active navigation destinations for the single-Activity host.
 * Matches the five-section approved v1.2 navigation (Home, Launches, SpaceX, Explore, Track)
 * plus Launch Focus (S03) and Mission Detail (S02).
 */
public enum Destination {
    DASHBOARD,
    LAUNCHES,
    SPACEX,
    EXPLORE,
    TRACK,
    LAUNCH_FOCUS,
    MISSION_DETAIL;

    public boolean isTopLevelSection() {
        return this == DASHBOARD
                || this == LAUNCHES
                || this == SPACEX
                || this == EXPLORE
                || this == TRACK;
    }
}
