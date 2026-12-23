package com.apogee.dashboard.core.platform;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.apogee.dashboard.core.domain.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

/**
 * Deterministic JVM verification of ForegroundTicker duplicate-job prevention, generation guards,
 * stop/resume lifecycle, and wall-clock/timezone jump realignment (B07-02, T10).
 */
public final class ForegroundTickerTest {
    private static final class FakeClock implements Clock {
        long nowUtc;
        long elapsed;

        FakeClock(long nowUtc) {
            this.nowUtc = nowUtc;
        }

        @Override
        public long nowUtcMillis() {
            return nowUtc;
        }

        @Override
        public long elapsedRealtimeMillis() {
            return elapsed;
        }
    }

    private static final class FakeScheduler implements ForegroundTicker.Scheduler {
        final List<Runnable> pending = new ArrayList<>();
        final List<Long> delays = new ArrayList<>();

        @Override
        public void postDelayed(Runnable task, long delayMillis) {
            pending.add(task);
            delays.add(delayMillis);
        }

        @Override
        public void cancel(Runnable task) {
            pending.remove(task);
        }

        Runnable takeSinglePending() {
            assertEquals("Expected exactly 1 pending ticker job", 1, pending.size());
            return pending.remove(0);
        }
    }

    @Test
    public void repeatedStartAndRescheduleNeverCreatesDuplicatePendingJobs() {
        FakeClock clock = new FakeClock(1_798_040_000_250L);
        FakeScheduler scheduler = new FakeScheduler();
        final AtomicInteger tickCount = new AtomicInteger(0);
        ForegroundTicker ticker = new ForegroundTicker(clock, scheduler, new ForegroundTicker.TickListener() {
            @Override
            public void onTick(long nowUtc) {
                tickCount.incrementAndGet();
            }
        });

        ticker.start();
        Runnable staleFirst = scheduler.pending.get(0);
        ticker.start();
        ticker.start();
        assertEquals(1, scheduler.pending.size());
        assertTrue(ticker.isRunning());

        // Firing a stale task from an earlier generation must be ignored completely
        staleFirst.run();
        assertEquals(0, tickCount.get());
        assertEquals(1, scheduler.pending.size());

        // Time/timezone change reschedule replaces the single pending task and realigns to new wall clock
        Runnable beforeReschedule = scheduler.pending.get(0);
        clock.nowUtc += 3_600_400L; // +1h 400ms (now at .650s)
        ticker.reschedule();
        assertEquals(1, scheduler.pending.size());
        assertEquals(Long.valueOf(350L), scheduler.delays.get(scheduler.delays.size() - 1));
        beforeReschedule.run();
        assertEquals(0, tickCount.get());
        assertEquals(1, scheduler.pending.size());

        // Running the active task fires once and queues exactly one follow-up tick
        clock.nowUtc += 350L;
        scheduler.takeSinglePending().run();
        assertEquals(1, tickCount.get());
        assertEquals(1, scheduler.pending.size());
    }

    @Test
    public void stopCancelsPendingTaskAndIgnoresLateCallback() {
        FakeClock clock = new FakeClock(1_798_040_000_100L);
        FakeScheduler scheduler = new FakeScheduler();
        final AtomicInteger tickCount = new AtomicInteger(0);
        ForegroundTicker ticker = new ForegroundTicker(clock, scheduler, new ForegroundTicker.TickListener() {
            @Override
            public void onTick(long nowUtc) {
                tickCount.incrementAndGet();
            }
        });

        ticker.start();
        Runnable captured = scheduler.pending.get(0);
        ticker.stop();

        assertFalse(ticker.isRunning());
        assertTrue(scheduler.pending.isEmpty());

        // Reschedule while stopped is a safe no-op
        ticker.reschedule();
        assertTrue(scheduler.pending.isEmpty());

        // Late already-dequeued callback is ignored and does not re-arm
        captured.run();
        assertEquals(0, tickCount.get());
        assertTrue(scheduler.pending.isEmpty());
    }

    @Test
    public void computesSafeNextSecondDelaysAcrossClockJumpsAndBoundaryConditions() {
        assertEquals(750L, ForegroundTicker.computeNextSecondDelayMs(1_798_040_000_250L));
        assertEquals(1_000L, ForegroundTicker.computeNextSecondDelayMs(1_798_040_000_000L));
        // <100ms remaining pads +1000ms to prevent double-ticks on the same wall second
        assertEquals(1_050L, ForegroundTicker.computeNextSecondDelayMs(1_798_040_000_950L));
        assertEquals(100L, ForegroundTicker.computeNextSecondDelayMs(1_798_040_000_900L));
        // Negative epoch safety
        assertEquals(200L, ForegroundTicker.computeNextSecondDelayMs(-200L));
    }

    @Test
    public void stopOrRescheduleTriggeredInsideOnTickDoesNotSpawnDuplicateChain() {
        FakeClock clock = new FakeClock(1_798_040_000_400L);
        FakeScheduler scheduler = new FakeScheduler();
        final ForegroundTicker[] holder = new ForegroundTicker[1];
        final AtomicBoolean stopOnTick = new AtomicBoolean(false);
        final AtomicBoolean rescheduleOnTick = new AtomicBoolean(true);

        holder[0] = new ForegroundTicker(clock, scheduler, new ForegroundTicker.TickListener() {
            @Override
            public void onTick(long nowUtc) {
                if (rescheduleOnTick.getAndSet(false)) {
                    holder[0].reschedule();
                } else if (stopOnTick.get()) {
                    holder[0].stop();
                }
            }
        });

        holder[0].start();
        scheduler.takeSinglePending().run();
        // Even though onTick called reschedule(), exactly 1 job must be pending
        assertEquals(1, scheduler.pending.size());

        stopOnTick.set(true);
        scheduler.takeSinglePending().run();
        // When onTick calls stop(), zero follow-up jobs may be queued
        assertTrue(scheduler.pending.isEmpty());
        assertFalse(holder[0].isRunning());
    }
}
