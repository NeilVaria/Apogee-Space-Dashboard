package com.apogee.dashboard.core.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Deterministic result of evaluating a LaunchSnapshot at a given wall-clock instant.
 */
public final class DashboardEvaluation {
    private final Launch featured;
    private final List<Launch> upcomingFollowing;
    private final List<Launch> allCandidates;
    private final Long countdownSeconds;
    private final boolean focusEligible;
    private final boolean stale;
    private final boolean veryStale;
    private final boolean clockBad;
    private final DisplayCategory displayCategory;
    private final long snapshotAgeMinutes;

    public DashboardEvaluation(
            Launch featured,
            List<Launch> upcomingFollowing,
            List<Launch> allCandidates,
            Long countdownSeconds,
            boolean focusEligible,
            boolean stale,
            boolean veryStale,
            boolean clockBad,
            DisplayCategory displayCategory,
            long snapshotAgeMinutes) {
        this.featured = featured;
        this.upcomingFollowing = Collections.unmodifiableList(new ArrayList<>(upcomingFollowing));
        this.allCandidates = Collections.unmodifiableList(new ArrayList<>(allCandidates));
        this.countdownSeconds = countdownSeconds;
        this.focusEligible = focusEligible;
        this.stale = stale;
        this.veryStale = veryStale;
        this.clockBad = clockBad;
        this.displayCategory = displayCategory;
        this.snapshotAgeMinutes = snapshotAgeMinutes;
    }

    public Launch getFeatured() {
        return featured;
    }

    public List<Launch> getUpcomingFollowing() {
        return upcomingFollowing;
    }

    public List<Launch> getAllCandidates() {
        return allCandidates;
    }

    public Long getCountdownSeconds() {
        return countdownSeconds;
    }

    public boolean isFocusEligible() {
        return focusEligible;
    }

    public boolean isStale() {
        return stale;
    }

    public boolean isVeryStale() {
        return veryStale;
    }

    public boolean isClockBad() {
        return clockBad;
    }

    public DisplayCategory getDisplayCategory() {
        return displayCategory;
    }

    public String getDisplayLabel() {
        return displayCategory.getReferenceLabel();
    }

    public long getSnapshotAgeMinutes() {
        return snapshotAgeMinutes;
    }

    public boolean isCountdownActive() {
        return displayCategory == DisplayCategory.COUNTDOWN && countdownSeconds != null;
    }
}
