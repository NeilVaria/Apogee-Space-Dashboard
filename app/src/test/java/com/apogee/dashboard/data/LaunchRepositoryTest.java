package com.apogee.dashboard.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.apogee.dashboard.core.domain.Clock;
import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchPrecision;
import com.apogee.dashboard.core.domain.LaunchSnapshot;
import com.apogee.dashboard.core.domain.LaunchStatus;
import com.apogee.dashboard.core.domain.RepositoryState;
import com.apogee.dashboard.core.platform.NetworkAdvisory;
import com.apogee.dashboard.data.cache.AtomicSnapshotStore;
import com.apogee.dashboard.data.ll2.Ll2Adapter;
import com.apogee.dashboard.data.network.HttpTransport;
import com.apogee.dashboard.data.network.RefreshBudgetStore;
import com.apogee.dashboard.data.network.RefreshPolicy;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * B04 integration tests for cache-first cold start, offline persistence across restarts,
 * failure preservation without synthetic fallback, connectivity recovery, and lifecycle scheduling
 * (T06, T07, T11).
 */
public final class LaunchRepositoryTest {
    private static final long START_UTC = 1_798_040_000_000L;
    private static final String VALID_LL2_JSON =
            "{\"results\":[{\"id\":\"live-1\",\"name\":\"Falcon 9 | Live Mission\","
                    + "\"net\":\"2026-12-23T22:00:00Z\",\"net_precision\":{\"id\":1},"
                    + "\"status\":{\"id\":1,\"name\":\"Go for Launch\"},"
                    + "\"launch_service_provider\":{\"name\":\"SpaceX\"},"
                    + "\"rocket\":{\"configuration\":{\"full_name\":\"Falcon 9 Block 5\"}}}]}";

    @Rule
    public final TemporaryFolder tempFolder = new TemporaryFolder();

    private static final Executor DIRECT_EXECUTOR = new Executor() {
        @Override
        public void execute(Runnable command) {
            command.run();
        }
    };

    private static final class FakeClock implements Clock {
        long nowUtc;

        FakeClock(long nowUtc) {
            this.nowUtc = nowUtc;
        }

        @Override
        public long nowUtcMillis() {
            return nowUtc;
        }

        @Override
        public long elapsedRealtimeMillis() {
            return nowUtc;
        }
    }

    private static final class FakeScheduler implements LaunchRepository.ForegroundScheduler {
        int scheduledCount;
        int cancelledCount;
        Runnable pendingTask;

        @Override
        public void schedule(Runnable task, long delayMillis) {
            scheduledCount++;
            pendingTask = task;
        }

        @Override
        public void cancel(Runnable task) {
            cancelledCount++;
            if (pendingTask == task) {
                pendingTask = null;
            }
        }
    }

    @Test
    public void loadsCacheFirstPersistsAcrossOfflineRestartAndRecoversOnline() throws Exception {
        File cacheDir = tempFolder.newFolder("repo-offline-restart");
        AtomicSnapshotStore store = new AtomicSnapshotStore(cacheDir);
        RefreshBudgetStore.InMemory budget = new RefreshBudgetStore.InMemory();
        FakeClock clock = new FakeClock(START_UTC);
        final AtomicBoolean online = new AtomicBoolean(true);
        final AtomicInteger httpCalls = new AtomicInteger(0);

        HttpTransport transport = new HttpTransport() {
            @Override
            public HttpResponse get(String url) {
                httpCalls.incrementAndGet();
                return new HttpResponse(200, VALID_LL2_JSON, null);
            }
        };
        NetworkAdvisory advisory = new NetworkAdvisory() {
            @Override
            public boolean isNetworkLikelyAvailable() {
                return online.get();
            }
        };

        // 1. Online cold start fetches live LL2 and persists atomically
        LaunchRepository repo1 = new LaunchRepository(
                clock, DIRECT_EXECUTOR, store, transport, new Ll2Adapter(),
                new RefreshPolicy(budget, max -> 0L), advisory, new FakeScheduler(), null);
        repo1.onForegroundResume();

        assertEquals(1, httpCalls.get());
        RepositoryState state1 = repo1.currentState();
        assertTrue(state1.hasCache());
        assertFalse(state1.isOffline());
        assertFalse(state1.isRateLimited());
        assertFalse(state1.getSnapshot().isSynthetic());
        assertEquals("live-1", state1.getSnapshot().getLaunches().get(0).getId());

        // Immediate automatic resume on fresh cache must not show a cooldown warning
        clock.nowUtc += 30_000L;
        repo1.onForegroundResume();
        assertEquals(1, httpCalls.get());
        assertFalse(repo1.currentState().isRateLimited());
        assertEquals(null, repo1.currentState().getErrorMessage());

        // 2. Disconnect network & simulate fresh process restart (new LaunchRepository instance)
        online.set(false);
        clock.nowUtc += 20L * RefreshPolicy.MINUTE_MS;
        FakeScheduler scheduler2 = new FakeScheduler();
        LaunchRepository repo2 = new LaunchRepository(
                clock, DIRECT_EXECUTOR, store, transport, new Ll2Adapter(),
                new RefreshPolicy(budget, max -> 0L), advisory, scheduler2, null);
        repo2.onForegroundResume();

        assertEquals("Must not hit HTTP while offline", 1, httpCalls.get());
        RepositoryState offlineState = repo2.currentState();
        assertTrue(offlineState.hasCache());
        assertTrue(offlineState.isOffline());
        assertFalse(offlineState.isNoCacheError());
        assertEquals("live-1", offlineState.getSnapshot().getLaunches().get(0).getId());

        // 3. Restore connectivity -> refresh succeeds and updates cache
        online.set(true);
        repo2.onForegroundResume();
        assertEquals(2, httpCalls.get());
        RepositoryState recovered = repo2.currentState();
        assertTrue(recovered.hasCache());
        assertFalse(recovered.isOffline());
        assertEquals(clock.nowUtc, recovered.getSnapshot().getFetchedAtUtc());

        // 4. Pause cancels foreground scheduled check (no background work)
        repo2.onForegroundPause();
        assertTrue(scheduler2.cancelledCount > 0);
        assertEquals(null, scheduler2.pendingTask);
    }

    @Test
    public void failedRefreshNeverOverwritesValidCacheAndNeverFallsBackToFixtures() throws Exception {
        File cacheDir = tempFolder.newFolder("repo-preserve-cache");
        AtomicSnapshotStore store = new AtomicSnapshotStore(cacheDir);
        Launch cachedLaunch = new Launch(
                "cached-good", "Cached Good Mission", "SpaceX", "Falcon 9", null, null,
                null, null, null, START_UTC + 7_200_000L, null, null, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, null);
        store.writeAtomic(new LaunchSnapshot(
                1, START_UTC - 20L * RefreshPolicy.MINUTE_MS, "LL2", false, false, false,
                null, null, Collections.singletonList(cachedLaunch)));

        FakeClock clock = new FakeClock(START_UTC);
        final List<HttpTransport.HttpResponse> responses = new ArrayList<>();
        responses.add(new HttpTransport.HttpResponse(503, "Service Unavailable", null));
        responses.add(new HttpTransport.HttpResponse(200, "{malformed json", null));
        responses.add(new HttpTransport.HttpResponse(429, "Too Many Requests", "1200"));
        final AtomicInteger idx = new AtomicInteger(0);

        HttpTransport failingTransport = new HttpTransport() {
            @Override
            public HttpResponse get(String url) {
                return responses.get(idx.getAndIncrement());
            }
        };

        LaunchRepository repo = new LaunchRepository(
                clock, DIRECT_EXECUTOR, store, failingTransport, new Ll2Adapter(),
                new RefreshPolicy(new RefreshBudgetStore.InMemory(), max -> 0L),
                () -> true, new FakeScheduler(), null);

        // 1. 503 failure -> preserves cached-good
        repo.onForegroundResume();
        RepositoryState after503 = repo.currentState();
        assertTrue(after503.hasCache());
        assertFalse(after503.getSnapshot().isSynthetic());
        assertEquals("cached-good", after503.getSnapshot().getLaunches().get(0).getId());
        assertNotNull(after503.getErrorMessage());

        // 2. Advance past 15m backoff -> malformed JSON -> still preserves cached-good
        clock.nowUtc += 16L * RefreshPolicy.MINUTE_MS;
        repo.requestRefresh();
        RepositoryState afterMalformed = repo.currentState();
        assertTrue(afterMalformed.hasCache());
        assertEquals("cached-good", afterMalformed.getSnapshot().getLaunches().get(0).getId());

        // 3. Advance past 60m hard-error defer -> HTTP 429 -> rate-limited & preserves cached-good
        clock.nowUtc += 61L * RefreshPolicy.MINUTE_MS;
        repo.requestRefresh();
        RepositoryState after429 = repo.currentState();
        assertTrue(after429.hasCache());
        assertTrue(after429.isRateLimited());
        assertEquals("cached-good", after429.getSnapshot().getLaunches().get(0).getId());
    }

    @Test
    public void coldStartOfflineWithoutCacheShowsNoCacheErrorDistinctFromEmpty() throws Exception {
        File cacheDir = tempFolder.newFolder("repo-cold-offline");
        AtomicSnapshotStore store = new AtomicSnapshotStore(cacheDir);
        FakeClock clock = new FakeClock(START_UTC);

        LaunchRepository repo = new LaunchRepository(
                clock, DIRECT_EXECUTOR, store,
                url -> { throw new AssertionError("Should not call network while offline"); },
                new Ll2Adapter(),
                new RefreshPolicy(new RefreshBudgetStore.InMemory(), max -> 0L),
                () -> false, new FakeScheduler(), null);

        repo.onForegroundResume();

        RepositoryState state = repo.currentState();
        assertFalse(state.hasCache());
        assertTrue(state.isOffline());
        assertTrue(state.isNoCacheError());
        assertFalse(state.getSnapshot().isSynthetic());
    }

    @Test
    public void deduplicatesOverlappingConcurrentRefreshRequests() throws Exception {
        File cacheDir = tempFolder.newFolder("repo-single-inflight");
        AtomicSnapshotStore store = new AtomicSnapshotStore(cacheDir);
        FakeClock clock = new FakeClock(START_UTC);
        final AtomicInteger httpCalls = new AtomicInteger(0);
        final java.util.concurrent.CountDownLatch enteredTransport = new java.util.concurrent.CountDownLatch(1);
        final java.util.concurrent.CountDownLatch releaseTransport = new java.util.concurrent.CountDownLatch(1);

        HttpTransport blockingTransport = new HttpTransport() {
            @Override
            public HttpResponse get(String url) {
                httpCalls.incrementAndGet();
                enteredTransport.countDown();
                try {
                    releaseTransport.await(5, java.util.concurrent.TimeUnit.SECONDS);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
                return new HttpResponse(200, VALID_LL2_JSON, null);
            }
        };

        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            LaunchRepository repo = new LaunchRepository(
                    clock, pool, store, blockingTransport, new Ll2Adapter(),
                    new RefreshPolicy(new RefreshBudgetStore.InMemory(), max -> 0L),
                    () -> true, new FakeScheduler(), null);

            repo.onForegroundResume();
            assertTrue(enteredTransport.await(5, java.util.concurrent.TimeUnit.SECONDS));

            // Fire overlapping manual refresh while first request is still in-flight
            repo.requestRefresh();
            Thread.sleep(150L);
            releaseTransport.countDown();

            pool.shutdown();
            assertTrue(pool.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS));
            assertEquals("Only one HTTP request should execute for overlapping triggers", 1, httpCalls.get());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    public void skipsQueuedRefreshAfterLeavingForegroundWithoutDeductingBudgetOrCallingHttp()
            throws Exception {
        File cacheDir = tempFolder.newFolder("repo-pause-race");
        AtomicSnapshotStore store = new AtomicSnapshotStore(cacheDir);
        RefreshBudgetStore.InMemory budget = new RefreshBudgetStore.InMemory();
        FakeClock clock = new FakeClock(START_UTC);
        final AtomicInteger httpCalls = new AtomicInteger(0);
        final List<Runnable> queuedTasks = new ArrayList<>();

        Executor deferredExecutor = new Executor() {
            @Override
            public void execute(Runnable command) {
                queuedTasks.add(command);
            }
        };

        LaunchRepository repo = new LaunchRepository(
                clock,
                deferredExecutor,
                store,
                url -> {
                    httpCalls.incrementAndGet();
                    return new HttpTransport.HttpResponse(200, VALID_LL2_JSON, null);
                },
                new Ll2Adapter(),
                new RefreshPolicy(budget, max -> 0L),
                () -> true,
                new FakeScheduler(),
                null);

        // User enters app, taps refresh, then immediately leaves foreground before worker runs
        repo.onForegroundResume();
        repo.requestRefresh();
        repo.onForegroundPause();

        // Drain queued background tasks after pause
        for (Runnable r : queuedTasks) {
            r.run();
        }

        assertEquals("Paused queued work must not perform HTTP", 0, httpCalls.get());
        assertEquals("Paused queued work must not deduct request budget",
                0, budget.load().attemptTimestampsUtc.size());
    }

    @Test
    public void abortsHttpConservativelyAndPreservesCacheWhenBudgetPersistenceFails()
            throws Exception {
        File cacheDir = tempFolder.newFolder("repo-budget-fail");
        AtomicSnapshotStore store = new AtomicSnapshotStore(cacheDir);
        Launch existingLaunch = new Launch(
                "cached-good", "Falcon 9 | Cached", "SpaceX", "Falcon 9", null, null, null, null, null,
                START_UTC + 3_600_000L, null, null, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, "Go");
        store.writeAtomic(new LaunchSnapshot(
                1, START_UTC - 60L * RefreshPolicy.MINUTE_MS, "LL2", false, false, false, null, null,
                Collections.singletonList(existingLaunch)));

        RefreshBudgetStore failingBudgetStore = new RefreshBudgetStore() {
            @Override
            public BudgetState load() {
                return BudgetState.empty();
            }

            @Override
            public boolean save(BudgetState state) {
                return false;
            }
        };

        final AtomicInteger httpCalls = new AtomicInteger(0);
        LaunchRepository repo = new LaunchRepository(
                new FakeClock(START_UTC),
                DIRECT_EXECUTOR,
                store,
                url -> {
                    httpCalls.incrementAndGet();
                    return new HttpTransport.HttpResponse(200, VALID_LL2_JSON, null);
                },
                new Ll2Adapter(),
                new RefreshPolicy(failingBudgetStore, max -> 0L),
                () -> true,
                new FakeScheduler(),
                null);

        repo.onForegroundResume();

        assertEquals("HTTP must not start if budget persistence fails", 0, httpCalls.get());
        RepositoryState state = repo.currentState();
        assertTrue(state.hasCache());
        assertTrue(state.isRateLimited());
        assertEquals("cached-good", state.getSnapshot().getLaunches().get(0).getId());
        assertNotNull(state.getErrorMessage());
    }

    @Test
    public void abortsHttpAfterBudgetCommitWhenPausedDuringPersistenceAndRetainsDeductedSlot()
            throws Exception {
        File cacheDir = tempFolder.newFolder("repo-pause-during-save");
        AtomicSnapshotStore store = new AtomicSnapshotStore(cacheDir);
        FakeClock clock = new FakeClock(START_UTC);
        final AtomicInteger httpCalls = new AtomicInteger(0);
        final LaunchRepository[] repoRef = new LaunchRepository[1];
        final RefreshBudgetStore.InMemory backingStore = new RefreshBudgetStore.InMemory();

        RefreshBudgetStore pausingOnSaveStore = new RefreshBudgetStore() {
            @Override
            public BudgetState load() {
                return backingStore.load();
            }

            @Override
            public boolean save(BudgetState state) {
                boolean saved = backingStore.save(state);
                // Simulate app pausing while synchronous budget commit is running
                if (repoRef[0] != null) {
                    repoRef[0].onForegroundPause();
                }
                return saved;
            }
        };

        LaunchRepository repo = new LaunchRepository(
                clock,
                DIRECT_EXECUTOR,
                store,
                url -> {
                    httpCalls.incrementAndGet();
                    return new HttpTransport.HttpResponse(200, VALID_LL2_JSON, null);
                },
                new Ll2Adapter(),
                new RefreshPolicy(pausingOnSaveStore, max -> 0L),
                () -> true,
                new FakeScheduler(),
                null);
        repoRef[0] = repo;

        repo.onForegroundResume();

        assertEquals("HTTP must not start if paused during synchronous budget commit", 0, httpCalls.get());
        assertEquals("Deducted request slot must be retained conservatively",
                1, backingStore.load().attemptTimestampsUtc.size());
    }
}
