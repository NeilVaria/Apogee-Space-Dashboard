package com.apogee.dashboard.data.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchPrecision;
import com.apogee.dashboard.core.domain.LaunchSnapshot;
import com.apogee.dashboard.core.domain.LaunchStatus;
import java.util.Collections;
import org.junit.Test;

/**
 * B04 regression tests for LL2 12/hr rolling budget, 5m minimum spacing, 429 Retry-After,
 * transient backoff, hard-error cooldown, and wall-clock rollback guard (T06).
 */
public final class RefreshPolicyTest {
    private static final long BASE_UTC = 1_798_000_000_000L;
    private static final RefreshPolicy.JitterSource ZERO_JITTER = new RefreshPolicy.JitterSource() {
        @Override
        public long nextJitterMs(long maxInclusiveMs) {
            return 0L;
        }
    };

    @Test
    public void enforces12PerHourRollingCapAcrossRestartsAnd5MinSpacing() {
        RefreshBudgetStore.InMemory sharedStore = new RefreshBudgetStore.InMemory();
        RefreshPolicy policy = new RefreshPolicy(sharedStore, ZERO_JITTER);

        long now = BASE_UTC;
        for (int i = 0; i < 12; i++) {
            RefreshPolicy.Decision d = policy.evaluateEligibility(now, null, false, true);
            assertTrue("Attempt " + i + " should be allowed", d.allowed);
            policy.recordAttemptStarted(now);
            policy.recordSuccess(now);

            // Immediate retry within 5m must be blocked even for manual refresh
            RefreshPolicy.Decision tooSoon = policy.evaluateEligibility(
                    now + 4L * RefreshPolicy.MINUTE_MS, null, false, true);
            assertFalse(tooSoon.allowed);
            assertTrue(tooSoon.rateLimited);

            now += 5L * RefreshPolicy.MINUTE_MS;
        }

        // Simulate app restart with a brand new RefreshPolicy reading persisted store:
        // 12 attempts happened across [BASE, BASE+55m]; at BASE+59m59s, 13th must be blocked!
        RefreshPolicy afterRestart = new RefreshPolicy(sharedStore, ZERO_JITTER);
        RefreshPolicy.Decision blocked13 = afterRestart.evaluateEligibility(
                BASE_UTC + 59L * RefreshPolicy.MINUTE_MS + 59_000L, null, false, true);
        assertFalse("13th attempt inside 60m rolling window must be blocked", blocked13.allowed);
        assertTrue(blocked13.rateLimited);
        assertEquals(BASE_UTC + 60L * RefreshPolicy.MINUTE_MS, blocked13.nextEligibleUtc);

        // At BASE + 60m, oldest attempt exits window -> 13th allowed!
        RefreshPolicy.Decision allowedAfterWindow = afterRestart.evaluateEligibility(
                BASE_UTC + 60L * RefreshPolicy.MINUTE_MS, null, false, true);
        assertTrue(allowedAfterWindow.allowed);
    }

    @Test
    public void honors429RetryAfterSecondsDateAnd60MinFallbackWithNoManualOverride() {
        RefreshBudgetStore.InMemory store = new RefreshBudgetStore.InMemory();
        RefreshPolicy policy = new RefreshPolicy(store, ZERO_JITTER);

        long deadlineSec = policy.recordRateLimited(BASE_UTC, "900");
        assertEquals(BASE_UTC + 900_000L, deadlineSec);
        RefreshPolicy.Decision duringCooldown = policy.evaluateEligibility(
                BASE_UTC + 800_000L, null, false, true);
        assertFalse(duringCooldown.allowed);
        assertTrue(duringCooldown.rateLimited);

        // Missing/invalid Retry-After defaults to 60 minutes
        long deadlineFallback = policy.recordRateLimited(BASE_UTC + 1_000_000L, "garbage");
        assertEquals(BASE_UTC + 1_000_000L + 60L * RefreshPolicy.MINUTE_MS, deadlineFallback);

        // RFC-1123 HTTP-date Retry-After
        Long httpDateUtc = RefreshPolicy.parseRetryAfterTargetUtc(
                BASE_UTC, "Wed, 23 Dec 2026 06:30:00 GMT");
        assertTrue(httpDateUtc != null && httpDateUtc > BASE_UTC);
    }

    @Test
    public void escalatesTransientBackoff15Then30Then60AndResetsOnSuccess() {
        RefreshBudgetStore.InMemory store = new RefreshBudgetStore.InMemory();
        RefreshPolicy policy = new RefreshPolicy(store, ZERO_JITTER);

        assertEquals(BASE_UTC + 15L * RefreshPolicy.MINUTE_MS, policy.recordTransientFailure(BASE_UTC));
        assertEquals(BASE_UTC + 30L * RefreshPolicy.MINUTE_MS, policy.recordTransientFailure(BASE_UTC));
        assertEquals(BASE_UTC + 60L * RefreshPolicy.MINUTE_MS, policy.recordTransientFailure(BASE_UTC));
        assertEquals(BASE_UTC + 60L * RefreshPolicy.MINUTE_MS, policy.recordTransientFailure(BASE_UTC));

        policy.recordSuccess(BASE_UTC + 65L * RefreshPolicy.MINUTE_MS);
        // Backoff resets to 15m on next failure
        long t2 = BASE_UTC + 70L * RefreshPolicy.MINUTE_MS;
        assertEquals(t2 + 15L * RefreshPolicy.MINUTE_MS, policy.recordTransientFailure(t2));
    }

    @Test
    public void guardsWallClockRollbackConservativelyAndRespectsFocusCadence() {
        RefreshBudgetStore.InMemory store = new RefreshBudgetStore.InMemory();
        RefreshPolicy policy = new RefreshPolicy(store, ZERO_JITTER);

        policy.recordAttemptStarted(BASE_UTC);
        policy.recordSuccess(BASE_UTC);

        // Roll clock back 2 hours -> must defer conservatively instead of resetting budget
        RefreshPolicy.Decision rollback = policy.evaluateEligibility(
                BASE_UTC - 2L * 60L * RefreshPolicy.MINUTE_MS, null, false, true);
        assertFalse(rollback.allowed);
        assertTrue(rollback.rateLimited);

        // Focus launch (<=60m) refreshes after 5m automatically; nominal launch waits 15m
        Launch focusLaunch = new Launch(
                "f1", "Focus Mission", "SpaceX", "Falcon 9", null, null, null, null, null,
                BASE_UTC + 30L * RefreshPolicy.MINUTE_MS, null, null, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, null);
        LaunchSnapshot focusSnap = new LaunchSnapshot(
                1, BASE_UTC, "LL2", false, false, false, null, null,
                Collections.singletonList(focusLaunch));

        assertTrue(policy.evaluateEligibility(
                BASE_UTC + 5L * RefreshPolicy.MINUTE_MS, focusSnap, true, false).allowed);

        Launch nominalLaunch = new Launch(
                "n1", "Nominal Mission", "SpaceX", "Falcon 9", null, null, null, null, null,
                BASE_UTC + 5L * 60L * RefreshPolicy.MINUTE_MS, null, null, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, null);
        LaunchSnapshot nominalSnap = new LaunchSnapshot(
                1, BASE_UTC, "LL2", false, false, false, null, null,
                Collections.singletonList(nominalLaunch));

        assertFalse(policy.evaluateEligibility(
                BASE_UTC + 10L * RefreshPolicy.MINUTE_MS, nominalSnap, true, false).allowed);
        assertTrue(policy.evaluateEligibility(
                BASE_UTC + 15L * RefreshPolicy.MINUTE_MS, nominalSnap, true, false).allowed);
    }

    @Test
    public void automaticCheckOnFreshCacheDoesNotFlagRateLimitedWhileManualTapDoes() {
        RefreshBudgetStore.InMemory store = new RefreshBudgetStore.InMemory();
        RefreshPolicy policy = new RefreshPolicy(store, ZERO_JITTER);

        policy.recordAttemptStarted(BASE_UTC);
        policy.recordSuccess(BASE_UTC);

        Launch nominalLaunch = new Launch(
                "n1", "Nominal Mission", "SpaceX", "Falcon 9", null, null, null, null, null,
                BASE_UTC + 5L * 60L * RefreshPolicy.MINUTE_MS, null, null, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, null);
        LaunchSnapshot freshSnap = new LaunchSnapshot(
                1, BASE_UTC, "LL2", false, false, false, null, null,
                Collections.singletonList(nominalLaunch));

        // 1 minute after a healthy fetch: automatic foreground check skips quietly (not rate-limited)
        RefreshPolicy.Decision autoCheck = policy.evaluateEligibility(
                BASE_UTC + RefreshPolicy.MINUTE_MS, freshSnap, true, false);
        assertFalse(autoCheck.allowed);
        assertFalse("Routine fresh-cache check must not flag rateLimited", autoCheck.rateLimited);
        assertEquals(BASE_UTC + RefreshPolicy.NOMINAL_FOREGROUND_INTERVAL_MS, autoCheck.nextEligibleUtc);

        // Explicit manual tap inside 5m spacing floor still reports rateLimited cooldown
        RefreshPolicy.Decision manualTap = policy.evaluateEligibility(
                BASE_UTC + RefreshPolicy.MINUTE_MS, freshSnap, true, true);
        assertFalse(manualTap.allowed);
        assertTrue(manualTap.rateLimited);
        assertEquals(BASE_UTC + RefreshPolicy.MIN_ATTEMPT_INTERVAL_MS, manualTap.nextEligibleUtc);
    }

    @Test
    public void honorsMultiDayRetryAfterWithout24HourTruncationAndPreventsOverflow() {
        RefreshBudgetStore.InMemory store = new RefreshBudgetStore.InMemory();
        RefreshPolicy policy = new RefreshPolicy(store, ZERO_JITTER);

        // 48 hours = 172800 seconds must be honored in full (never cut to 24h)
        long expected48h = BASE_UTC + 172_800_000L;
        long actual48h = policy.recordRateLimited(BASE_UTC, "172800");
        assertEquals(expected48h, actual48h);

        // Still blocked at +36 hours
        RefreshPolicy.Decision at36h = policy.evaluateEligibility(
                BASE_UTC + 36L * 60L * RefreshPolicy.MINUTE_MS, null, false, true);
        assertFalse(at36h.allowed);
        assertTrue(at36h.rateLimited);
        assertEquals(expected48h, at36h.nextEligibleUtc);

        // Allowed at +48 hours
        assertTrue(policy.evaluateEligibility(expected48h, null, false, true).allowed);

        // Huge Retry-After saturates safely at Long.MAX_VALUE without wrapping negative
        Long saturated = RefreshPolicy.parseRetryAfterTargetUtc(
                BASE_UTC, Long.toString(Long.MAX_VALUE));
        assertEquals(Long.valueOf(Long.MAX_VALUE), saturated);
    }

    @Test
    public void defersConservativelyWhenBudgetStorePersistenceFails() {
        RefreshBudgetStore failingStore = new RefreshBudgetStore() {
            @Override
            public BudgetState load() {
                return BudgetState.empty();
            }

            @Override
            public boolean save(BudgetState state) {
                return false;
            }
        };
        RefreshPolicy policy = new RefreshPolicy(failingStore, ZERO_JITTER);

        assertFalse("recordAttemptStarted must report persistence failure",
                policy.recordAttemptStarted(BASE_UTC));

        // Even though store returned empty on reload, in-memory conservative cooldown blocks retries
        RefreshPolicy.Decision retry = policy.evaluateEligibility(
                BASE_UTC + RefreshPolicy.MINUTE_MS, null, false, true);
        assertFalse(retry.allowed);
        assertTrue(retry.rateLimited);
        assertEquals(BASE_UTC + RefreshPolicy.MIN_ATTEMPT_INTERVAL_MS, retry.nextEligibleUtc);
    }
}
