package com.apogee.dashboard.core.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Verifies API 22-safe Europe/London winter GMT vs summer BST formatting,
 * UTC reference output, non-shifting date-only buckets, and countdown splitting.
 */
public final class TimeFormatterTest {
    // 2026-12-23T16:20:00Z (UK winter GMT = UTC+0)
    private static final long WINTER_UTC = 1_798_042_800_000L;
    // 2026-07-15T16:20:00Z (UK summer BST = UTC+1 -> 17:20 UK)
    private static final long SUMMER_UTC = 1_784_132_400_000L;
    // 2026-07-01T00:00:00Z (midnight UTC during BST; date-only must stay 01 Jul)
    private static final long SUMMER_MIDNIGHT_UTC = 1_782_864_000_000L;

    @Test
    public void formatsWinterGmtAndSummerBstInEuropeLondon() {
        assertEquals("16:20", TimeFormatter.formatClockTimeUk(WINTER_UTC));
        assertEquals("17:20", TimeFormatter.formatClockTimeUk(SUMMER_UTC));
        assertTrue(TimeFormatter.formatUtcDateTime(SUMMER_UTC).contains("16:20 UTC"));
    }

    @Test
    public void dateOnlyPrecisionDoesNotShiftAcrossTimeZones() {
        Launch dayOnly = new Launch(
                "d1", "Day Only Mission", "Provider", "Rocket", null, null,
                null, null, null, SUMMER_MIDNIGHT_UTC, null, null, null,
                LaunchPrecision.DAY, LaunchStatus.TENTATIVE, null);

        String summary = TimeFormatter.formatLaunchScheduleSummary(dayOnly);
        assertTrue("Expected 01 Jul date bucket without BST shift, got: " + summary,
                summary.contains("01 Jul") && summary.contains("date only"));
    }

    @Test
    public void unknownPrecisionReturnsTimeTbc() {
        Launch unknown = new Launch(
                "u1", "Unknown Mission", null, null, null, null,
                null, null, null, null, null, null, null,
                LaunchPrecision.UNKNOWN, LaunchStatus.TENTATIVE, null);

        assertEquals("Time TBC", TimeFormatter.formatLaunchScheduleSummary(unknown));
        assertEquals("TBC", TimeFormatter.formatRowPrimaryTime(unknown));
    }

    @Test
    public void splitsCountdownAcrossDayBoundaryAndClampsNegative() {
        TimeFormatter.CountdownParts underDay = TimeFormatter.splitCountdown(6L * 3600 + 42L * 60 + 18L);
        assertFalse(underDay.showDays);
        assertEquals("06:42:18", underDay.formattedCompact());

        TimeFormatter.CountdownParts overDay = TimeFormatter.splitCountdown(90_061L);
        assertTrue(overDay.showDays);
        assertEquals("01:01:01:01", overDay.formattedCompact());

        TimeFormatter.CountdownParts negative = TimeFormatter.splitCountdown(-50L);
        assertEquals("00:00:00", negative.formattedCompact());
    }
}
