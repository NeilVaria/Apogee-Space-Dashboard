package com.apogee.dashboard.core.platform;

import com.apogee.dashboard.core.domain.Clock;

/**
 * Pure-Java, generation-guarded 1 Hz foreground ticker (T10).
 * Guarantees at most one pending scheduled tick across repeated start(), stop(), pause/resume,
 * Activity recreation, and wall-clock/timezone jumps, while ignoring any stale callbacks.
 */
public final class ForegroundTicker {
    public interface Scheduler {
        void postDelayed(Runnable task, long delayMillis);

        void cancel(Runnable task);
    }

    public interface TickListener {
        void onTick(long nowUtc);
    }

    private final Clock clock;
    private final Scheduler scheduler;
    private final TickListener listener;

    private boolean running;
    private long generation;
    private Runnable scheduledTask;

    public ForegroundTicker(Clock clock, Scheduler scheduler, TickListener listener) {
        this.clock = clock;
        this.scheduler = scheduler;
        this.listener = listener;
    }

    public boolean isRunning() {
        return running;
    }

    /**
     * Starts or restarts foreground ticking, cancelling any previously queued tick first so
     * repeated calls never create duplicate tick chains.
     */
    public void start() {
        cancelPending();
        generation++;
        running = true;
        scheduleNext(clock.nowUtcMillis(), generation);
    }

    /**
     * Stops foreground ticking immediately and invalidates any in-flight or stale tick callbacks.
     */
    public void stop() {
        running = false;
        generation++;
        cancelPending();
    }

    /**
     * Re-aligns the 1 Hz tick schedule after wall-clock, date, or timezone changes without
     * spawning duplicate chains. No-op when not currently running.
     */
    public void reschedule() {
        if (!running) {
            return;
        }
        cancelPending();
        generation++;
        scheduleNext(clock.nowUtcMillis(), generation);
    }

    public static long computeNextSecondDelayMs(long nowUtcMillis) {
        long mod = nowUtcMillis % 1_000L;
        if (mod < 0L) {
            mod += 1_000L;
        }
        long delayMs = 1_000L - mod;
        if (delayMs < 100L) {
            delayMs += 1_000L;
        }
        return delayMs;
    }

    private void scheduleNext(long nowUtcMillis, final long expectedGeneration) {
        Runnable task = new Runnable() {
            @Override
            public void run() {
                if (!running || expectedGeneration != generation) {
                    return;
                }
                scheduledTask = null;
                long tickNow = clock.nowUtcMillis();
                listener.onTick(tickNow);
                if (running && expectedGeneration == generation) {
                    scheduleNext(clock.nowUtcMillis(), expectedGeneration);
                }
            }
        };
        scheduledTask = task;
        scheduler.postDelayed(task, computeNextSecondDelayMs(nowUtcMillis));
    }

    private void cancelPending() {
        if (scheduledTask != null) {
            scheduler.cancel(scheduledTask);
            scheduledTask = null;
        }
    }
}
