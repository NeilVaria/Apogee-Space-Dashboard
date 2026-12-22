package com.apogee.dashboard.core.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Canonical launch selection and countdown policy aligned with docs/API_CONTRACTS.md
 * and scripts/check_fixtures.py.
 */
public final class LaunchSelector {
    public static final long MS_MINUTE = 60_000L;
    public static final long CLOCK_ROLLBACK_THRESHOLD_MS = 60_000L;
    public static final long STALE_THRESHOLD_MS = 30L * MS_MINUTE;
    public static final long VERY_STALE_THRESHOLD_MS = 24L * 60L * MS_MINUTE;
    public static final long LAUNCH_FOCUS_WINDOW_MS = 60L * MS_MINUTE;

    private static final Comparator<Launch> CANONICAL_ORDER = new Comparator<Launch>() {
        @Override
        public int compare(Launch a, Launch b) {
            Long netA = a.getNetUtc();
            Long netB = b.getNetUtc();
            if (netA == null && netB != null) {
                return 1;
            }
            if (netA != null && netB == null) {
                return -1;
            }
            if (netA != null) {
                int cmp = Long.compare(netA, netB);
                if (cmp != 0) {
                    return cmp;
                }
            }
            return a.getId().compareTo(b.getId());
        }
    };

    private LaunchSelector() {
    }

    public static DashboardEvaluation evaluate(LaunchSnapshot snapshot, long nowUtc) {
        if (snapshot == null || snapshot.isLoading()) {
            return new DashboardEvaluation(
                    null,
                    Collections.<Launch>emptyList(),
                    Collections.<Launch>emptyList(),
                    null,
                    false,
                    false,
                    false,
                    false,
                    DisplayCategory.LOADING,
                    0L);
        }

        long ageMs = nowUtc - snapshot.getFetchedAtUtc();
        boolean clockBad = ageMs < -CLOCK_ROLLBACK_THRESHOLD_MS;
        boolean stale = ageMs > STALE_THRESHOLD_MS;
        boolean veryStale = ageMs > VERY_STALE_THRESHOLD_MS;
        long ageMinutes = ageMs > 0L ? ageMs / MS_MINUTE : 0L;

        List<Launch> candidates = new ArrayList<>();
        for (Launch launch : snapshot.getLaunches()) {
            if (!launch.getStatus().isTerminal()) {
                candidates.add(launch);
            }
        }
        Collections.sort(candidates, CANONICAL_ORDER);

        Launch featured = selectFeatured(candidates, nowUtc);
        List<Launch> following = new ArrayList<>();
        for (Launch candidate : candidates) {
            if (featured == null || !candidate.getId().equals(featured.getId())) {
                following.add(candidate);
            }
        }

        Long countdownSeconds = null;
        boolean focus = false;
        DisplayCategory category;

        if (featured == null) {
            category = DisplayCategory.EMPTY;
        } else if (clockBad) {
            category = DisplayCategory.CLOCK_WARNING;
        } else if (featured.getStatus() == LaunchStatus.HOLD) {
            category = DisplayCategory.HOLD;
        } else if (stale) {
            category = DisplayCategory.STALE;
        } else if (isPreciseFuture(featured, nowUtc)) {
            long deltaMs = featured.getNetUtc() - nowUtc;
            countdownSeconds = (deltaMs + 999L) / 1000L;
            focus = deltaMs <= LAUNCH_FOCUS_WINDOW_MS;
            category = DisplayCategory.COUNTDOWN;
        } else if (featured.getStatus().isActive()
                && featured.getPrecision() == LaunchPrecision.EXACT
                && featured.getNetUtc() != null
                && featured.getNetUtc() <= nowUtc) {
            category = DisplayCategory.AWAITING_UPDATE;
        } else if (featured.getStatus() == LaunchStatus.IN_FLIGHT) {
            category = DisplayCategory.IN_FLIGHT;
        } else if (featured.getPrecision() == LaunchPrecision.UNKNOWN
                || featured.getNetUtc() == null) {
            category = DisplayCategory.TIME_TBC;
        } else if (featured.getPrecision() != LaunchPrecision.EXACT) {
            category = DisplayCategory.DATE_APPROXIMATE;
        } else {
            category = DisplayCategory.STATUS_UNCONFIRMED;
        }

        return new DashboardEvaluation(
                featured,
                following,
                candidates,
                countdownSeconds,
                focus,
                stale,
                veryStale,
                clockBad,
                category,
                ageMinutes);
    }

    private static Launch selectFeatured(List<Launch> sortedCandidates, long nowUtc) {
        for (Launch candidate : sortedCandidates) {
            if (isPreciseFuture(candidate, nowUtc)) {
                return candidate;
            }
        }
        for (Launch candidate : sortedCandidates) {
            if (candidate.getPrecision() != LaunchPrecision.EXACT) {
                return candidate;
            }
        }
        return sortedCandidates.isEmpty() ? null : sortedCandidates.get(0);
    }

    public static boolean isPreciseFuture(Launch launch, long nowUtc) {
        return launch.getStatus().isActive()
                && launch.getPrecision() == LaunchPrecision.EXACT
                && launch.getNetUtc() != null
                && launch.getNetUtc() > nowUtc;
    }
}
