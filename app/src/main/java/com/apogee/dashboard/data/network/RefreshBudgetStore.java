package com.apogee.dashboard.data.network;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Persistence boundary for rolling LL2 request attempt timestamps, 429 deadlines,
 * backoff progression, and wall-clock rollback detection across app restarts.
 */
public interface RefreshBudgetStore {
    final class BudgetState {
        public final List<Long> attemptTimestampsUtc;
        public final long nextAllowedUtc;
        public final int consecutiveFailures;
        public final long lastAttemptWallUtc;

        public BudgetState(
                List<Long> attemptTimestampsUtc,
                long nextAllowedUtc,
                int consecutiveFailures,
                long lastAttemptWallUtc) {
            this.attemptTimestampsUtc = Collections.unmodifiableList(
                    new ArrayList<>(attemptTimestampsUtc));
            this.nextAllowedUtc = nextAllowedUtc;
            this.consecutiveFailures = consecutiveFailures;
            this.lastAttemptWallUtc = lastAttemptWallUtc;
        }

        public static BudgetState empty() {
            return new BudgetState(Collections.<Long>emptyList(), 0L, 0, 0L);
        }
    }

    BudgetState load();

    /**
     * Persists budget state synchronously on the caller's background worker thread.
     *
     * @return true if persistence succeeded, false if the write could not be confirmed.
     */
    boolean save(BudgetState state);

    final class InMemory implements RefreshBudgetStore {
        private BudgetState state = BudgetState.empty();

        @Override
        public synchronized BudgetState load() {
            return state;
        }

        @Override
        public synchronized boolean save(BudgetState state) {
            this.state = state != null ? state : BudgetState.empty();
            return true;
        }
    }

    final class SharedPrefs implements RefreshBudgetStore {
        private static final String PREFS_NAME = "apogee_ll2_budget_v1";
        private static final String KEY_ATTEMPTS = "attempts_utc";
        private static final String KEY_NEXT_ALLOWED = "next_allowed_utc";
        private static final String KEY_FAILURES = "consecutive_failures";
        private static final String KEY_LAST_WALL = "last_attempt_wall_utc";

        private final SharedPreferences prefs;

        public SharedPrefs(Context context) {
            this.prefs = context.getApplicationContext()
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        }

        @Override
        public synchronized BudgetState load() {
            String raw = prefs.getString(KEY_ATTEMPTS, "");
            List<Long> attempts = new ArrayList<>();
            if (raw != null && !raw.isEmpty()) {
                String[] parts = raw.split(",");
                for (String p : parts) {
                    try {
                        attempts.add(Long.parseLong(p.trim()));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
            long nextAllowed = prefs.getLong(KEY_NEXT_ALLOWED, 0L);
            int failures = prefs.getInt(KEY_FAILURES, 0);
            long lastWall = prefs.getLong(KEY_LAST_WALL, 0L);
            return new BudgetState(attempts, nextAllowed, failures, lastWall);
        }

        @Override
        public synchronized boolean save(BudgetState state) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < state.attemptTimestampsUtc.size(); i++) {
                if (i > 0) {
                    sb.append(',');
                }
                sb.append(state.attemptTimestampsUtc.get(i));
            }
            // Synchronous commit() on background worker thread so attempt budget is confirmed before HTTP starts.
            return prefs.edit()
                    .putString(KEY_ATTEMPTS, sb.toString())
                    .putLong(KEY_NEXT_ALLOWED, state.nextAllowedUtc)
                    .putInt(KEY_FAILURES, state.consecutiveFailures)
                    .putLong(KEY_LAST_WALL, state.lastAttemptWallUtc)
                    .commit();
        }
    }
}
