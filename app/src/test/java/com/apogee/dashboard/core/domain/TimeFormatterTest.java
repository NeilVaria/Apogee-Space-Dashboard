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

    @Test
    public void formatsInstantaneousSameDayMultiDayAndUnavailableWindowsHonestly() {
        // Instantaneous window (start == end) during winter GMT
        Launch instant = new Launch(
                "w1", "Instant", "SpaceX", "Falcon 9", null, null, null, null, null,
                WINTER_UTC, WINTER_UTC, WINTER_UTC, WINTER_UTC - 3_600_000L,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, null);
        String instantStr = TimeFormatter.formatLaunchWindow(instant);
        assertTrue(instantStr != null && instantStr.contains("instantaneous") && instantStr.contains("16:20 UK"));

        // Same-day 2-hour window during summer BST (16:20-18:20 UTC -> 17:20-19:20 UK)
        Launch sameDay = new Launch(
                "w2", "SameDay", "SpaceX", "Falcon 9", null, null, null, null, null,
                SUMMER_UTC, SUMMER_UTC, SUMMER_UTC + 2L * 3_600_000L, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, null);
        String sameDayStr = TimeFormatter.formatLaunchWindow(sameDay);
        assertTrue(sameDayStr != null && sameDayStr.contains("17:20 – 19:20 UK") && sameDayStr.contains("16:20 – 18:20 UTC"));

        // Multi-day window crossing midnight
        Launch multiDay = new Launch(
                "w3", "MultiDay", "SpaceX", "Falcon 9", null, null, null, null, null,
                WINTER_UTC, WINTER_UTC, WINTER_UTC + 12L * 3_600_000L, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, null);
        String multiDayStr = TimeFormatter.formatLaunchWindow(multiDay);
        assertTrue(multiDayStr != null && multiDayStr.contains("23 Dec") && multiDayStr.contains("24 Dec"));

        // Non-exact precision suppresses window string
        Launch approx = new Launch(
                "w4", "Approx", "SpaceX", "Falcon 9", null, null, null, null, null,
                WINTER_UTC, WINTER_UTC, WINTER_UTC + 3_600_000L, null,
                LaunchPrecision.DAY, LaunchStatus.TENTATIVE, null);
        org.junit.Assert.assertNull(TimeFormatter.formatLaunchWindow(approx));
    }

    @Test
    public void formatsHumanAgeAndSourceUpdatedWithoutInventingNullTimestamps() {
        assertEquals("0m", TimeFormatter.formatAgeHuman(0L));
        assertEquals("45m", TimeFormatter.formatAgeHuman(45L));
        assertEquals("2h", TimeFormatter.formatAgeHuman(120L));
        assertEquals("2h 15m", TimeFormatter.formatAgeHuman(135L));
        assertEquals("1d 3h", TimeFormatter.formatAgeHuman(27L * 60L));
        assertEquals("2d", TimeFormatter.formatAgeHuman(48L * 60L));

        org.junit.Assert.assertNull(TimeFormatter.formatSourceUpdated(null));
        String srcUpdated = TimeFormatter.formatSourceUpdated(SUMMER_UTC);
        assertTrue(srcUpdated != null && srcUpdated.contains("17:20 UK") && srcUpdated.contains("16:20 UTC"));
    }

    @Test
    public void disambiguatesUtcCalendarDateAcrossBstMidnightForWindowsAndSourceUpdates() {
        // 2026-07-15T23:30:00Z -> Thu 16 Jul 00:30 UK (BST), Wed 15 Jul 23:30 UTC (previous day!)
        long bstMidnightCrossUtc = Iso8601Parser.parseUtcMillis("2026-07-15T23:30:00Z");

        // 1. Source updated across BST midnight must include explicit UTC date (Wed 15 Jul)
        String srcCross = TimeFormatter.formatSourceUpdated(bstMidnightCrossUtc);
        assertTrue("Expected Thu 16 Jul UK + Wed 15 Jul UTC, got: " + srcCross,
                srcCross != null
                        && srcCross.contains("16 Jul")
                        && srcCross.contains("00:30 UK")
                        && srcCross.contains("15 Jul")
                        && srcCross.contains("23:30 UTC"));

        // 2. Instantaneous launch window across BST midnight
        Launch instantCross = new Launch(
                "bst-inst", "BST Instant", "SpaceX", "Falcon 9", null, null, null, null, null,
                bstMidnightCrossUtc, bstMidnightCrossUtc, bstMidnightCrossUtc, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, null);
        String instantStr = TimeFormatter.formatLaunchWindow(instantCross);
        assertTrue("Expected explicit UTC date on instantaneous BST window, got: " + instantStr,
                instantStr != null
                        && instantStr.contains("16 Jul")
                        && instantStr.contains("00:30 UK")
                        && instantStr.contains("15 Jul")
                        && instantStr.contains("23:30 UTC"));

        // 3. Same UK day (Thu 16 Jul 00:15 - 00:45 UK), both UTC endpoints on previous day (Wed 15 Jul 23:15 - 23:45 UTC)
        long startPrevUtc = Iso8601Parser.parseUtcMillis("2026-07-15T23:15:00Z");
        long endPrevUtc = Iso8601Parser.parseUtcMillis("2026-07-15T23:45:00Z");
        Launch sameUkPrevUtc = new Launch(
                "bst-prev", "BST Prev UTC Day", "SpaceX", "Falcon 9", null, null, null, null, null,
                startPrevUtc, startPrevUtc, endPrevUtc, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, null);
        String prevUtcStr = TimeFormatter.formatLaunchWindow(sameUkPrevUtc);
        assertTrue("Expected Thu 16 Jul UK and Wed 15 Jul UTC, got: " + prevUtcStr,
                prevUtcStr != null
                        && prevUtcStr.contains("16 Jul")
                        && prevUtcStr.contains("00:15 – 00:45 UK")
                        && prevUtcStr.contains("15 Jul")
                        && prevUtcStr.contains("23:15 – 23:45 UTC"));

        // 4. Same UK day (Thu 16 Jul 00:30 - 01:30 UK), UTC crosses midnight (Wed 15 Jul 23:30 - Thu 16 Jul 00:30 UTC)
        long endNextUtc = Iso8601Parser.parseUtcMillis("2026-07-16T00:30:00Z");
        Launch utcCrossesMidnight = new Launch(
                "bst-span", "BST Span UTC Midnight", "SpaceX", "Falcon 9", null, null, null, null, null,
                bstMidnightCrossUtc, bstMidnightCrossUtc, endNextUtc, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, null);
        String spanStr = TimeFormatter.formatLaunchWindow(utcCrossesMidnight);
        assertTrue("Expected both UTC dates when UTC crosses midnight, got: " + spanStr,
                spanStr != null
                        && spanStr.contains("16 Jul")
                        && spanStr.contains("00:30 – 01:30 UK")
                        && spanStr.contains("15 Jul · 23:30 UTC")
                        && spanStr.contains("16 Jul · 00:30 UTC"));
    }

    @Test
    public void reportsExplicitGmtAndBstZoneLabelsAcrossDst() {
        assertEquals("Europe/London (GMT)", TimeFormatter.formatUkZoneDisplay(WINTER_UTC));
        assertEquals("Europe/London (BST)", TimeFormatter.formatUkZoneDisplay(SUMMER_UTC));
    }
}
