package com.apogee.dashboard.data;

import android.content.SharedPreferences;
import android.os.SystemClock;
import com.apogee.dashboard.data.network.RefreshPolicy;
import java.util.*;

/** Single app process. All instances serialize read/check/commit, never network I/O. */
final class HostBudget {
    enum Result { RESERVED, LIMITED, STORAGE_ERROR }

    static final class State {
        final long next, tick, delay;
        State(long next,long tick,long delay) {
            this.next = next;
            this.tick = tick;
            this.delay = delay;
        }

        boolean ready(long now,long elapsed) {
            if (next<0 || tick<0 || delay<0 || now<=0 || elapsed<0) return false;
            // A smaller uptime indicates a reboot. The persisted UTC floor still applies.
            return due(now,next,elapsed<tick ? Long.MAX_VALUE : elapsed-tick,delay);
        }
    }

    interface Storage {
        State read(String key);
        boolean write(String key,State state);
    }

    interface Ticks { long now(); }

    private static final Map<String,State> pending = new HashMap<>();
    private final Storage storage;
    private final Ticks ticks;

    HostBudget(SharedPreferences prefs) {
        this(new Storage() {
            @Override public State read(String key) {
                // Existing installs have only Next. Retain that floor during migration.
                return new State(prefs.getLong(key+"Next",0),prefs.getLong(key+"Tick",0),
                        prefs.getLong(key+"Delay",0));
            }

            @Override public boolean write(String key,State state) {
                return prefs.edit().putLong(key+"Next",state.next).putLong(key+"Tick",state.tick)
                        .putLong(key+"Delay",state.delay).commit();
            }
        },SystemClock::elapsedRealtime);
    }

    HostBudget(Storage storage,Ticks ticks) {
        this.storage = storage;
        this.ticks = ticks;
    }

    static boolean due(long now,long next,long elapsed,long interval) {
        return now>=next && elapsed>=interval;
    }

    private static long add(long time,long duration) {
        return time>Long.MAX_VALUE-duration ? Long.MAX_VALUE : time+duration;
    }

    Result reserve(String key,long now,long interval) {
        synchronized (pending) {
            try {
                if (interval<=0 || now<=0) return Result.LIMITED;
                State unsaved = pending.get(key);
                if (unsaved!=null) {
                    // A failed read may have left a longer durable deadline unseen.
                    State restored = combine(storage.read(key),unsaved);
                    if (!storage.write(key,restored)) return Result.STORAGE_ERROR;
                    pending.remove(key);
                }
                long tick = ticks.now();
                if (!storage.read(key).ready(now,tick)) return Result.LIMITED;
                State reservation = new State(add(now,interval),tick,interval);
                return storage.write(key,reservation) ? Result.RESERVED : Result.STORAGE_ERROR;
            } catch (RuntimeException unavailable) {
                return Result.STORAGE_ERROR;
            }
        }
    }

    /** Extend both clocks from receipt. Never shorten an existing deadline. */
    boolean retry(String key,long now,int status,String header,long interval) {
        synchronized (pending) {
            Long target = RefreshPolicy.parseRetryAfterTargetUtc(now,header);
            if (target==null || target<=now) {
                if (status!=429) return true;
                target = add(now,Math.max(interval,RefreshPolicy.DEFAULT_429_COOLDOWN_MS));
            }
            long tick = ticks.now();
            State requested = new State(target,tick,target-now);
            State earlier = pending.get(key);
            if (earlier!=null) requested = combine(earlier,requested);
            pending.put(key,requested);
            try {
                State extended = combine(storage.read(key),requested);
                pending.put(key,extended);
                if (!storage.write(key,extended)) return false;
                pending.remove(key);
                return true;
            } catch (RuntimeException unavailable) {
                return false;
            }
        }
    }

    private static State combine(State old,State next) {
        long remaining = next.tick<old.tick ? 0 : old.delay-(next.tick-old.tick);
        return new State(Math.max(old.next,next.next),next.tick,Math.max(remaining,next.delay));
    }
}
