package com.apogee.dashboard.core.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/**
 * B03 regression tests for strict API 22-safe ISO-8601 UTC/offset parsing (T01).
 */
public final class Iso8601ParserTest {
    @Test
    public void parsesUtcAndOffsetsAndFractionalSeconds() {
        // 2026-12-23T18:00:00Z
        Long utc = Iso8601Parser.parseUtcMillis("2026-12-23T18:00:00Z");
        assertNotNull(utc);
        assertEquals(Long.valueOf(1_798_048_800_000L), utc);

        // Same instant expressed as +02:00 and -05:00
        assertEquals(utc, Iso8601Parser.parseUtcMillis("2026-12-23T20:00:00+02:00"));
        assertEquals(utc, Iso8601Parser.parseUtcMillis("2026-12-23T13:00:00-05:00"));
        assertEquals(utc, Iso8601Parser.parseUtcMillis("2026-12-23T20:00:00+0200"));

        // Fractional seconds (1, 3, and 6 digits)
        assertEquals(Long.valueOf(1_798_048_800_500L),
                Iso8601Parser.parseUtcMillis("2026-12-23T18:00:00.5Z"));
        assertEquals(Long.valueOf(1_798_048_800_123L),
                Iso8601Parser.parseUtcMillis("2026-12-23T18:00:00.123456Z"));
    }

    @Test
    public void handlesLeapDayStrictlyAndRejectsInvalidCalendarDates() {
        // 2024 is a leap year -> Feb 29 valid
        assertNotNull(Iso8601Parser.parseUtcMillis("2024-02-29T12:00:00Z"));

        // 2026 is not a leap year -> Feb 29 invalid
        assertNull(Iso8601Parser.parseUtcMillis("2026-02-29T12:00:00Z"));
        assertNull(Iso8601Parser.parseUtcMillis("2026-02-30T12:00:00Z"));
        assertNull(Iso8601Parser.parseUtcMillis("2026-13-01T00:00:00Z"));
        assertNull(Iso8601Parser.parseUtcMillis("2026-12-23T25:00:00Z"));
        assertNull(Iso8601Parser.parseUtcMillis("2026-12-23"));
        assertNull(Iso8601Parser.parseUtcMillis("not-a-timestamp"));
        assertNull(Iso8601Parser.parseUtcMillis("   "));
        assertNull(Iso8601Parser.parseUtcMillis(null));
    }
}
