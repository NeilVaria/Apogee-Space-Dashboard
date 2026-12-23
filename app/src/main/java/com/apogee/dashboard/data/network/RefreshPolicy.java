package com.apogee.dashboard.data.network;

import com.apogee.dashboard.core.domain.DashboardEvaluation;
import com.apogee.dashboard.core.domain.LaunchSelector;
import com.apogee.dashboard.core.domain.LaunchSnapshot;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.TimeZone;

/**
 * Persisted LL2 rate-budget, spacing, foreground cadence, Retry-After, backoff,
 * and clock-rollback guard implementing docs/API_CONTRACTS.md.
 */
public final class RefreshPolicy {
    public static final int MAX_ATTEMPTS_PER_HOUR = 12;
    public static final long MINUTE_MS = 60_000L;
    public static final long ROLLING_WINDOW_MS = 60L * MINUTE_MS;
    public static final long MIN_ATTEMPT_INTERVAL_MS = 5L * MINUTE_MS;
    public static final long NOMINAL_FOREGROUND_INTERVAL_MS = 15L * MINUTE_MS;
    public static final long FOCUS_FOREGROUND_INTERVAL_MS = 5L * MINUTE_MS;
    public static final long DEFAULT_429_COOLDOWN_MS = 60L * MINUTE_MS;
    public static final long HARD_ERROR_COOLDOWN_MS = 60L * MINUTE_MS;
    public static final long MAX_JITTER_MS = 60_000L;
    public static final long CLOCK_ROLLBACK_THRESHOLD_MS = 60_000L;

    private static final long[] BACKOFF_STEPS_MS = {
        15L * MINUTE_MS,
        30L * MINUTE_MS,
        60L * MINUTE_MS
    };

    public interface JitterSource {
        long nextJitterMs(long maxInclusiveMs);
    }

    public static final class RandomJitter implements JitterSource {
        private final Random random = new Random();

        @Override
        public long nextJitterMs(long maxInclusiveMs) {
            if (maxInclusiveMs <= 0L) {
                return 0L;
            }
            return (long) (random.nextDouble() * (maxInclusiveMs + 1L));
        }
    }

    public static final class Decision {
        public final boolean allowed;
        public final boolean rateLimited;
        public final long nextEligibleUtc;
        public final String reason;

        public Decision(boolean allowed, boolean rateLimited, long nextEligibleUtc, String reason) {
            this.allowed = allowed;
            this.rateLimited = rateLimited;
            this.nextEligibleUtc = nextEligibleUtc;
            this.reason = reason;
        }
    }

    private final RefreshBudgetStore store;
    private final JitterSource jitterSource;
    // Conservative in-session floor maintained even if disk persistence fails.
    private long inMemoryNextAllowedUtc;

    public RefreshPolicy(RefreshBudgetStore store) {
        this(store, new RandomJitter());
    }

    public RefreshPolicy(RefreshBudgetStore store, JitterSource jitterSource) {
        this.store = store;
        this.jitterSource = jitterSource;
    }

    public synchronized Decision evaluateEligibility(
            long nowUtc, LaunchSnapshot currentSnapshot, boolean hasCache, boolean manual) {
        RefreshBudgetStore.BudgetState state = store.load();
        long effectiveNextAllowedUtc = Math.max(state.nextAllowedUtc, inMemoryNextAllowedUtc);

        // Guard wall-clock rollback across restarts conservatively rather than resetting budget.
        if (state.lastAttemptWallUtc > 0L
                && nowUtc < state.lastAttemptWallUtc - CLOCK_ROLLBACK_THRESHOLD_MS) {
            long deferredUntil = safeAdd(nowUtc, MIN_ATTEMPT_INTERVAL_MS);
            return new Decision(false, true, deferredUntil, "Clock rollback detected — refresh deferred");
        }

        // Routine automatic cadence check: when cache is fresh and no failure/429 backoff is active,
        // skip silently without surfacing a rate-limit warning in the UI while still respecting spacing.
        if (!manual && hasCache && currentSnapshot != null && !currentSnapshot.isLoading()
                && state.consecutiveFailures == 0 && inMemoryNextAllowedUtc <= nowUtc) {
            DashboardEvaluation eval = LaunchSelector.evaluate(currentSnapshot, nowUtc);
            long cadenceMs = eval.isFocusEligible()
                    ? FOCUS_FOREGROUND_INTERVAL_MS
                    : NOMINAL_FOREGROUND_INTERVAL_MS;
            long nextDueUtc = Math.max(
                    safeAdd(currentSnapshot.getFetchedAtUtc(), cadenceMs), effectiveNextAllowedUtc);
            if (nowUtc < nextDueUtc) {
                return new Decision(false, false, nextDueUtc, "Cache still within refresh interval");
            }
        }

        // Enforce persisted or in-memory conservative deadline (429 Retry-After, backoff, hard error, or 5m spacing).
        if (nowUtc < effectiveNextAllowedUtc) {
            return new Decision(false, true, effectiveNextAllowedUtc, "Refresh cooldown active");
        }

        // Enforce rolling 12 attempts per trailing 60 minutes across all paths.
        List<Long> activeWindow = pruneWindow(state.attemptTimestampsUtc, nowUtc);
        if (activeWindow.size() >= MAX_ATTEMPTS_PER_HOUR) {
            Collections.sort(activeWindow);
            long oldestInWindow = activeWindow.get(0);
            long windowOpensUtc = safeAdd(oldestInWindow, ROLLING_WINDOW_MS);
            return new Decision(false, true, windowOpensUtc, "Hourly request budget reached (12/hr)");
        }

        return new Decision(true, false, nowUtc, null);
    }

    /**
     * Deducts a request slot and persists synchronously BEFORE the HTTP attempt starts.
     *
     * @return true if the budget write succeeded and HTTP may proceed; false if persistence failed
     *         (in which case a conservative in-memory cooldown is applied and HTTP must not start).
     */
    public synchronized boolean recordAttemptStarted(long nowUtc) {
        RefreshBudgetStore.BudgetState current = store.load();
        List<Long> updated = pruneWindow(current.attemptTimestampsUtc, nowUtc);
        updated.add(nowUtc);
        long minNext = Math.max(current.nextAllowedUtc, safeAdd(nowUtc, MIN_ATTEMPT_INTERVAL_MS));
        boolean saved = store.save(new RefreshBudgetStore.BudgetState(
                updated, minNext, current.consecutiveFailures, nowUtc));
        if (!saved) {
            inMemoryNextAllowedUtc = Math.max(inMemoryNextAllowedUtc, safeAdd(nowUtc, MIN_ATTEMPT_INTERVAL_MS));
        }
        return saved;
    }

    /** Secondary data must leave four slots and never displace an upcoming check. */
    public synchronized boolean reserveSecondary(long now, LaunchSnapshot upcoming) {
        if (upcoming == null || upcoming.isLoading() || upcoming.isSynthetic()
                || now < upcoming.getFetchedAtUtc()
                || now - upcoming.getFetchedAtUtc() >= NOMINAL_FOREGROUND_INTERVAL_MS - MIN_ATTEMPT_INTERVAL_MS
                || LaunchSelector.evaluate(upcoming, now).isFocusEligible()) return false;
        if (!evaluateEligibility(now, upcoming, true, true).allowed) return false;
        if (pruneWindow(store.load().attemptTimestampsUtc, now).size() >= MAX_ATTEMPTS_PER_HOUR - 4) {
            return false;
        }
        return recordAttemptStarted(now);
    }

    public synchronized boolean recordSuccess(long nowUtc) {
        RefreshBudgetStore.BudgetState current = store.load();
        List<Long> updated = pruneWindow(current.attemptTimestampsUtc, nowUtc);
        long minNext = safeAdd(nowUtc, MIN_ATTEMPT_INTERVAL_MS);
        boolean saved = store.save(new RefreshBudgetStore.BudgetState(updated, minNext, 0, nowUtc));
        if (saved) {
            inMemoryNextAllowedUtc = 0L;
        } else {
            inMemoryNextAllowedUtc = Math.max(inMemoryNextAllowedUtc, minNext);
        }
        return saved;
    }

    public synchronized long recordRateLimited(long nowUtc, String retryAfterHeader) {
        RefreshBudgetStore.BudgetState current = store.load();
        List<Long> updated = pruneWindow(current.attemptTimestampsUtc, nowUtc);
        Long parsedTarget = parseRetryAfterTargetUtc(nowUtc, retryAfterHeader);
        long deadline = parsedTarget != null && parsedTarget > nowUtc
                ? parsedTarget
                : safeAdd(nowUtc, DEFAULT_429_COOLDOWN_MS);
        deadline = Math.max(deadline, safeAdd(nowUtc, MIN_ATTEMPT_INTERVAL_MS));
        boolean saved = store.save(new RefreshBudgetStore.BudgetState(
                updated, deadline, current.consecutiveFailures + 1, nowUtc));
        if (!saved) {
            inMemoryNextAllowedUtc = Math.max(inMemoryNextAllowedUtc, deadline);
        }
        return deadline;
    }

    public synchronized long recordTransientFailure(long nowUtc) {
        RefreshBudgetStore.BudgetState current = store.load();
        List<Long> updated = pruneWindow(current.attemptTimestampsUtc, nowUtc);
        int stepIndex = Math.min(current.consecutiveFailures, BACKOFF_STEPS_MS.length - 1);
        long delay = BACKOFF_STEPS_MS[stepIndex] + Math.max(0L, jitterSource.nextJitterMs(MAX_JITTER_MS));
        long deadline = safeAdd(nowUtc, delay);
        boolean saved = store.save(new RefreshBudgetStore.BudgetState(
                updated, deadline, current.consecutiveFailures + 1, nowUtc));
        if (!saved) {
            inMemoryNextAllowedUtc = Math.max(inMemoryNextAllowedUtc, deadline);
        }
        return deadline;
    }

    public synchronized long recordHardFailure(long nowUtc) {
        RefreshBudgetStore.BudgetState current = store.load();
        List<Long> updated = pruneWindow(current.attemptTimestampsUtc, nowUtc);
        long deadline = safeAdd(nowUtc, HARD_ERROR_COOLDOWN_MS);
        boolean saved = store.save(new RefreshBudgetStore.BudgetState(
                updated, deadline, current.consecutiveFailures + 1, nowUtc));
        if (!saved) {
            inMemoryNextAllowedUtc = Math.max(inMemoryNextAllowedUtc, deadline);
        }
        return deadline;
    }

    public static Long parseRetryAfterTargetUtc(long nowUtc, String header) {
        if (header == null) {
            return null;
        }
        String trimmed = header.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        // Try integer delay-seconds first (RFC 9110): honor valid server deadlines with overflow-safe math.
        try {
            long seconds = Long.parseLong(trimmed);
            if (seconds >= 0L) {
                long delayMs = seconds > Long.MAX_VALUE / 1_000L
                        ? Long.MAX_VALUE
                        : seconds * 1_000L;
                return safeAdd(nowUtc, delayMs);
            }
            return null;
        } catch (NumberFormatException ignored) {
        }
        // Try HTTP-date (IMF-fixdate: "Wed, 23 Dec 2026 01:30:00 GMT")
        SimpleDateFormat sdf = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US);
        sdf.setTimeZone(TimeZone.getTimeZone("GMT"));
        sdf.setLenient(false);
        try {
            Date parsed = sdf.parse(trimmed);
            return parsed != null ? parsed.getTime() : null;
        } catch (ParseException ignored) {
            return null;
        }
    }

    private static long safeAdd(long base, long positiveDelta) {
        if (positiveDelta <= 0L) {
            return base;
        }
        if (base > Long.MAX_VALUE - positiveDelta) {
            return Long.MAX_VALUE;
        }
        return base + positiveDelta;
    }

    private static List<Long> pruneWindow(List<Long> timestamps, long nowUtc) {
        List<Long> active = new ArrayList<>();
        long cutoff = nowUtc - ROLLING_WINDOW_MS;
        for (Long ts : timestamps) {
            if (ts != null && ts > cutoff && ts <= nowUtc + CLOCK_ROLLBACK_THRESHOLD_MS) {
                active.add(ts);
            }
        }
        return active;
    }
}
