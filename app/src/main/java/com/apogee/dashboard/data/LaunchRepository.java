package com.apogee.dashboard.data;

import com.apogee.dashboard.core.domain.Clock;
import com.apogee.dashboard.core.domain.LaunchDataSource;
import com.apogee.dashboard.core.domain.LaunchSnapshot;
import com.apogee.dashboard.core.domain.RepositoryState;
import com.apogee.dashboard.core.platform.NetworkAdvisory;
import com.apogee.dashboard.data.cache.SnapshotStore;
import com.apogee.dashboard.data.ll2.Ll2Adapter;
import com.apogee.dashboard.data.ll2.Ll2SchemaException;
import com.apogee.dashboard.data.network.HttpTransport;
import com.apogee.dashboard.data.network.RefreshPolicy;
import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Cache-first production repository (ADR-002, API_CONTRACTS.md).
 * - Loads last-good atomic cache asynchronously off main thread before any network attempt.
 * - Single in-flight request guard prevents duplicate/overlapping fetches.
 * - Never overwrites valid cached data with failed, rate-limited, or malformed responses.
 * - Never falls back silently to synthetic fixtures.
 */
public final class LaunchRepository implements LaunchDataSource {
    public interface Logger {
        void info(String message);

        void warn(String message, Throwable error);
    }

    public static final Logger NO_OP_LOGGER = new Logger() {
        @Override
        public void info(String message) {
        }

        @Override
        public void warn(String message, Throwable error) {
        }
    };

    public interface ForegroundScheduler {
        void schedule(Runnable task, long delayMillis);

        void cancel(Runnable task);
    }

    private final Clock clock;
    private final Executor ioExecutor;
    private final SnapshotStore snapshotStore;
    private final HttpTransport httpTransport;
    private final Ll2Adapter adapter;
    private final RefreshPolicy refreshPolicy;
    private final NetworkAdvisory networkAdvisory;
    private final ForegroundScheduler foregroundScheduler;
    private final Logger logger;

    private final Object stateLock = new Object();
    private final AtomicBoolean cacheLoadStarted = new AtomicBoolean(false);
    private final AtomicBoolean refreshInFlight = new AtomicBoolean(false);

    private volatile Listener listener;
    private volatile boolean inForeground;
    private RepositoryState currentState;

    private final Runnable scheduledForegroundCheck = new Runnable() {
        @Override
        public void run() {
            if (!inForeground) {
                return;
            }
            triggerRefreshAsync(false);
        }
    };

    public LaunchRepository(
            Clock clock,
            Executor ioExecutor,
            SnapshotStore snapshotStore,
            HttpTransport httpTransport,
            Ll2Adapter adapter,
            RefreshPolicy refreshPolicy,
            NetworkAdvisory networkAdvisory,
            ForegroundScheduler foregroundScheduler,
            Logger logger) {
        this.clock = clock;
        this.ioExecutor = ioExecutor;
        this.snapshotStore = snapshotStore;
        this.httpTransport = httpTransport;
        this.adapter = adapter;
        this.refreshPolicy = refreshPolicy;
        this.networkAdvisory = networkAdvisory;
        this.foregroundScheduler = foregroundScheduler;
        this.logger = logger != null ? logger : NO_OP_LOGGER;
        this.currentState = new RepositoryState(
                LaunchSnapshot.loading(clock.nowUtcMillis(), false),
                false,
                false,
                false,
                false,
                false,
                null,
                0L);
    }

    @Override
    public RepositoryState currentState() {
        synchronized (stateLock) {
            return currentState;
        }
    }

    @Override
    public LaunchSnapshot currentSnapshot() {
        return currentState().getSnapshot();
    }

    @Override
    public void setListener(Listener listener) {
        this.listener = listener;
        if (listener != null) {
            listener.onStateChanged(currentState());
        }
    }

    @Override
    public void onForegroundResume() {
        inForeground = true;
        cancelScheduledCheck();
        if (cacheLoadStarted.compareAndSet(false, true)) {
            ioExecutor.execute(new Runnable() {
                @Override
                public void run() {
                    loadInitialCacheThenEvaluate();
                }
            });
        } else {
            triggerRefreshAsync(false);
        }
    }

    @Override
    public void onForegroundPause() {
        inForeground = false;
        cancelScheduledCheck();
    }

    @Override
    public void requestRefresh() {
        if (cacheLoadStarted.compareAndSet(false, true)) {
            ioExecutor.execute(new Runnable() {
                @Override
                public void run() {
                    loadInitialCacheSync();
                    performRefreshIfEligible(true);
                }
            });
        } else {
            triggerRefreshAsync(true);
        }
    }

    private void loadInitialCacheThenEvaluate() {
        loadInitialCacheSync();
        if (inForeground) {
            performRefreshIfEligible(false);
        }
    }

    private void loadInitialCacheSync() {
        LaunchSnapshot cached = snapshotStore.readLastGood();
        boolean offline = !networkAdvisory.isNetworkLikelyAvailable();
        RepositoryState next;
        if (cached != null) {
            logger.info("Loaded last-good cached snapshot (launches="
                    + cached.getLaunches().size() + ")");
            next = new RepositoryState(
                    cached,
                    true,
                    true,
                    false,
                    offline,
                    false,
                    offline ? "Offline — showing cached schedule" : null,
                    0L);
        } else {
            logger.info("No valid cached snapshot on disk");
            next = new RepositoryState(
                    offline
                            ? LaunchSnapshot.emptyNoCache(clock.nowUtcMillis())
                            : LaunchSnapshot.loading(clock.nowUtcMillis(), false),
                    false,
                    true,
                    false,
                    offline,
                    false,
                    offline ? "Offline — unable to load launch schedule" : null,
                    0L);
        }
        publishState(next);
    }

    private void triggerRefreshAsync(final boolean manual) {
        ioExecutor.execute(new Runnable() {
            @Override
            public void run() {
                performRefreshIfEligible(manual);
            }
        });
    }

    private void performRefreshIfEligible(boolean manual) {
        if (!inForeground) {
            return;
        }
        if (!refreshInFlight.compareAndSet(false, true)) {
            return;
        }
        try {
            if (!inForeground) {
                return;
            }
            long nowUtc = clock.nowUtcMillis();
            RepositoryState base = currentState();
            boolean hasCache = base.hasCache();
            LaunchSnapshot existingSnapshot = base.getSnapshot();

            // Advisory offline check before deducting a request budget slot.
            if (!networkAdvisory.isNetworkLikelyAvailable()) {
                String msg = hasCache
                        ? "Offline — showing cached schedule"
                        : "Offline — unable to load launch schedule";
                publishState(new RepositoryState(
                        hasCache ? existingSnapshot : LaunchSnapshot.emptyNoCache(nowUtc),
                        hasCache,
                        true,
                        false,
                        true,
                        false,
                        msg,
                        0L));
                scheduleNextForegroundCheck(RefreshPolicy.MIN_ATTEMPT_INTERVAL_MS);
                return;
            }

            RefreshPolicy.Decision decision = refreshPolicy.evaluateEligibility(
                    nowUtc, existingSnapshot, hasCache, manual);
            if (!decision.allowed) {
                long waitMs = Math.max(1_000L, decision.nextEligibleUtc - nowUtc);
                String notice = decision.rateLimited
                        ? formatCooldownNotice(waitMs, decision.reason)
                        : ((base.isOffline() || base.isRateLimited()) ? null : base.getErrorMessage());
                publishState(new RepositoryState(
                        hasCache ? existingSnapshot : LaunchSnapshot.emptyNoCache(nowUtc),
                        hasCache,
                        true,
                        false,
                        false,
                        decision.rateLimited,
                        notice,
                        decision.nextEligibleUtc));
                scheduleNextForegroundCheck(waitMs);
                return;
            }

            // Recheck foreground eligibility right before deducting budget or starting network I/O.
            if (!inForeground) {
                return;
            }

            // Deduct and synchronously persist attempt slot BEFORE network call per API_CONTRACTS.md.
            if (!refreshPolicy.recordAttemptStarted(nowUtc)) {
                long deferredUntil = nowUtc > Long.MAX_VALUE - RefreshPolicy.MIN_ATTEMPT_INTERVAL_MS
                        ? Long.MAX_VALUE
                        : nowUtc + RefreshPolicy.MIN_ATTEMPT_INTERVAL_MS;
                logger.warn("Failed to persist LL2 request budget; aborting HTTP fetch conservatively", null);
                publishFailurePreservingCache(
                        existingSnapshot,
                        hasCache,
                        nowUtc,
                        false,
                        true,
                        "Unable to record request budget locally — refresh deferred",
                        deferredUntil);
                scheduleNextForegroundCheck(RefreshPolicy.MIN_ATTEMPT_INTERVAL_MS);
                return;
            }

            // Recheck foreground eligibility AFTER synchronous budget persistence and BEFORE HTTP.
            // Retain the deducted attempt slot conservatively if paused mid-commit.
            if (!inForeground) {
                return;
            }

            // Publish refreshing indicator without clearing valid cached content.
            publishState(new RepositoryState(
                    hasCache ? existingSnapshot : LaunchSnapshot.loading(nowUtc, false),
                    hasCache,
                    true,
                    true,
                    false,
                    false,
                    null,
                    0L));

            executeNetworkFetch(nowUtc, existingSnapshot, hasCache);
        } finally {
            refreshInFlight.set(false);
        }
    }

    private void executeNetworkFetch(
            long attemptUtc, LaunchSnapshot existingSnapshot, boolean hasCache) {
        try {
            HttpTransport.HttpResponse response = httpTransport.get(Ll2Adapter.UPCOMING_URL);
            long doneUtc = clock.nowUtcMillis();
            int code = response.statusCode;

            if (code >= 200 && code < 300) {
                LaunchSnapshot parsed = adapter.parseUpcomingResponse(response.body, doneUtc);
                // Persist atomically BEFORE publishing immutable UI state.
                snapshotStore.writeAtomic(parsed);
                refreshPolicy.recordSuccess(doneUtc);
                logger.info("LL2 refresh succeeded (HTTP " + code + ", launches="
                        + parsed.getLaunches().size() + ", partial=" + parsed.isPartial() + ")");
                publishState(new RepositoryState(
                        parsed,
                        true,
                        true,
                        false,
                        false,
                        false,
                        parsed.isPartial() ? "Partial schedule data (some records skipped)" : null,
                        doneUtc + RefreshPolicy.MIN_ATTEMPT_INTERVAL_MS));
                scheduleNextForegroundCheck(RefreshPolicy.FOCUS_FOREGROUND_INTERVAL_MS);
                return;
            }

            if (code == 429) {
                long deadline = refreshPolicy.recordRateLimited(doneUtc, response.retryAfterHeader);
                long waitMs = Math.max(1_000L, deadline - doneUtc);
                logger.warn("LL2 HTTP 429 rate limited; next allowed in " + (waitMs / 60_000L) + "m", null);
                publishFailurePreservingCache(
                        existingSnapshot,
                        hasCache,
                        doneUtc,
                        false,
                        true,
                        formatCooldownNotice(waitMs, "LL2 rate limit (HTTP 429)"),
                        deadline);
                scheduleNextForegroundCheck(waitMs);
                return;
            }

            if (code == 401 || code == 403 || code == 404) {
                long deadline = refreshPolicy.recordHardFailure(doneUtc);
                logger.warn("LL2 hard HTTP failure: " + code, null);
                publishFailurePreservingCache(
                        existingSnapshot,
                        hasCache,
                        doneUtc,
                        false,
                        false,
                        "LL2 request rejected (HTTP " + code + ")",
                        deadline);
                scheduleNextForegroundCheck(Math.max(1_000L, deadline - doneUtc));
                return;
            }

            // 5xx or unexpected status -> bounded transient backoff (15/30/60m + jitter)
            long deadline = refreshPolicy.recordTransientFailure(doneUtc);
            logger.warn("LL2 transient HTTP failure: " + code, null);
            publishFailurePreservingCache(
                    existingSnapshot,
                    hasCache,
                    doneUtc,
                    false,
                    false,
                    "Launch Library 2 unavailable (HTTP " + code + ")",
                    deadline);
            scheduleNextForegroundCheck(Math.max(1_000L, deadline - doneUtc));
        } catch (Ll2SchemaException ex) {
            long doneUtc = clock.nowUtcMillis();
            long deadline = refreshPolicy.recordHardFailure(doneUtc);
            logger.warn("LL2 schema validation failed; preserving last-good cache", ex);
            publishFailurePreservingCache(
                    existingSnapshot,
                    hasCache,
                    doneUtc,
                    false,
                    false,
                    "Unexpected schedule format from Launch Library 2",
                    deadline);
            scheduleNextForegroundCheck(Math.max(1_000L, deadline - doneUtc));
        } catch (HttpTransport.TransportException ex) {
            long doneUtc = clock.nowUtcMillis();
            if (ex.kind == HttpTransport.TransportException.Kind.TLS_ERROR
                    || ex.kind == HttpTransport.TransportException.Kind.NON_HTTPS_URL) {
                long deadline = refreshPolicy.recordHardFailure(doneUtc);
                logger.warn("LL2 TLS/HTTPS failure (fail-closed)", ex);
                publishFailurePreservingCache(
                        existingSnapshot,
                        hasCache,
                        doneUtc,
                        false,
                        false,
                        "Secure HTTPS connection failed (TLS validation)",
                        deadline);
                scheduleNextForegroundCheck(Math.max(1_000L, deadline - doneUtc));
            } else {
                long deadline = refreshPolicy.recordTransientFailure(doneUtc);
                boolean offline = !networkAdvisory.isNetworkLikelyAvailable();
                logger.warn("LL2 transport failure (" + ex.kind + ")", ex);
                String msg = offline
                        ? (hasCache ? "Offline — showing cached schedule"
                                : "Offline — unable to load launch schedule")
                        : "Unable to reach Launch Library 2";
                publishFailurePreservingCache(
                        existingSnapshot,
                        hasCache,
                        doneUtc,
                        offline,
                        false,
                        msg,
                        deadline);
                scheduleNextForegroundCheck(Math.max(1_000L, deadline - doneUtc));
            }
        } catch (IOException ex) {
            // Atomic cache write failed: preserve existing cache state and defer transiently.
            long doneUtc = clock.nowUtcMillis();
            long deadline = refreshPolicy.recordTransientFailure(doneUtc);
            logger.warn("Atomic cache write failed; retaining previous state", ex);
            publishFailurePreservingCache(
                    existingSnapshot,
                    hasCache,
                    doneUtc,
                    false,
                    false,
                    "Unable to save schedule cache locally",
                    deadline);
            scheduleNextForegroundCheck(Math.max(1_000L, deadline - doneUtc));
        }
    }

    private void publishFailurePreservingCache(
            LaunchSnapshot existingSnapshot,
            boolean hasCache,
            long nowUtc,
            boolean offline,
            boolean rateLimited,
            String message,
            long nextEligibleUtc) {
        publishState(new RepositoryState(
                hasCache ? existingSnapshot : LaunchSnapshot.emptyNoCache(nowUtc),
                hasCache,
                true,
                false,
                offline,
                rateLimited,
                message,
                nextEligibleUtc));
    }

    private void publishState(RepositoryState next) {
        synchronized (stateLock) {
            this.currentState = next;
        }
        Listener currentListener = this.listener;
        if (currentListener != null) {
            currentListener.onStateChanged(next);
        }
    }

    private void scheduleNextForegroundCheck(long delayMs) {
        if (!inForeground || foregroundScheduler == null) {
            return;
        }
        long clamped = Math.max(5_000L, Math.min(delayMs, RefreshPolicy.ROLLING_WINDOW_MS));
        foregroundScheduler.cancel(scheduledForegroundCheck);
        foregroundScheduler.schedule(scheduledForegroundCheck, clamped);
    }

    private void cancelScheduledCheck() {
        if (foregroundScheduler != null) {
            foregroundScheduler.cancel(scheduledForegroundCheck);
        }
    }

    private static String formatCooldownNotice(long waitMs, String prefix) {
        long clampedMs = Math.max(1L, waitMs);
        long minutes = (clampedMs / 60_000L) + ((clampedMs % 60_000L) > 0L ? 1L : 0L);
        return String.format(Locale.UK, "%s · wait %dm", prefix, Math.max(1L, minutes));
    }
}
