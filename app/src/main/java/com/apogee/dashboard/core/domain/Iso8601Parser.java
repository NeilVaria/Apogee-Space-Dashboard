package com.apogee.dashboard.core.domain;

import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Strict API 22-safe ISO-8601 timestamp parser producing UTC epoch milliseconds.
 * Supports UTC 'Z' and explicit +/-HH:MM (or +/-HHMM) offsets with optional fractional seconds.
 * Rejects calendar-invalid dates (e.g., non-leap Feb 29) and never fabricates timestamps.
 */
public final class Iso8601Parser {
    // Bounds aligned with contracts/snapshot.schema.json (-62135596800000 .. 253402300799999)
    public static final long MIN_EPOCH_MS = -62_135_596_800_000L;
    public static final long MAX_EPOCH_MS = 253_402_300_799_999L;

    private static final Pattern ISO_PATTERN = Pattern.compile(
            "^(\\d{4})-(\\d{2})-(\\d{2})[Tt](\\d{2}):(\\d{2}):(\\d{2})(?:\\.(\\d{1,9}))?([Zz]|([+-])(\\d{2}):?(\\d{2}))$");

    private Iso8601Parser() {
    }

    public static Long parseUtcMillis(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        Matcher m = ISO_PATTERN.matcher(trimmed);
        if (!m.matches()) {
            return null;
        }

        int year = Integer.parseInt(m.group(1));
        int month = Integer.parseInt(m.group(2));
        int day = Integer.parseInt(m.group(3));
        int hour = Integer.parseInt(m.group(4));
        int minute = Integer.parseInt(m.group(5));
        int second = Integer.parseInt(m.group(6));

        if (month < 1 || month > 12 || day < 1 || day > 31
                || hour > 23 || minute > 59 || second > 59) {
            return null;
        }

        int millis = parseMillis(m.group(7));

        long offsetMs = 0L;
        String tzToken = m.group(8);
        if (!"Z".equalsIgnoreCase(tzToken)) {
            String sign = m.group(9);
            int offHour = Integer.parseInt(m.group(10));
            int offMin = Integer.parseInt(m.group(11));
            if (offHour > 23 || offMin > 59) {
                return null;
            }
            long absOffsetMs = (offHour * 60L + offMin) * 60_000L;
            offsetMs = "+".equals(sign) ? absOffsetMs : -absOffsetMs;
        }

        GregorianCalendar cal = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
        cal.setGregorianChange(new java.util.Date(Long.MIN_VALUE));
        cal.setLenient(false);
        cal.clear();
        cal.set(Calendar.YEAR, year);
        cal.set(Calendar.MONTH, month - 1);
        cal.set(Calendar.DAY_OF_MONTH, day);
        cal.set(Calendar.HOUR_OF_DAY, hour);
        cal.set(Calendar.MINUTE, minute);
        cal.set(Calendar.SECOND, second);
        cal.set(Calendar.MILLISECOND, millis);

        long localEpochMs;
        try {
            localEpochMs = cal.getTimeInMillis();
        } catch (IllegalArgumentException ex) {
            return null;
        }

        long utcMs = localEpochMs - offsetMs;
        if (utcMs < MIN_EPOCH_MS || utcMs > MAX_EPOCH_MS) {
            return null;
        }
        return utcMs;
    }

    private static int parseMillis(String fraction) {
        if (fraction == null || fraction.isEmpty()) {
            return 0;
        }
        StringBuilder padded = new StringBuilder(3);
        int len = Math.min(3, fraction.length());
        padded.append(fraction, 0, len);
        while (padded.length() < 3) {
            padded.append('0');
        }
        return Integer.parseInt(padded.toString());
    }
}
