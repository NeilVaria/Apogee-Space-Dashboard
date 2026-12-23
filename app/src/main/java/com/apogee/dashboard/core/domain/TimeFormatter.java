package com.apogee.dashboard.core.domain;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * API 22-safe date/time formatting using per-call SimpleDateFormat instances.
 * Uses Europe/London for exact instants and preserves UTC buckets for date-only
 * precisions so date-only schedules never shift across time zones (R03).
 */
public final class TimeFormatter {
    public static final String ZONE_UK = "Europe/London";
    public static final String ZONE_UTC = "UTC";

    private TimeFormatter() {
    }

    public static final class CountdownParts {
        public final long days;
        public final long hours;
        public final long minutes;
        public final long seconds;
        public final boolean showDays;

        public CountdownParts(long days, long hours, long minutes, long seconds, boolean showDays) {
            this.days = days;
            this.hours = hours;
            this.minutes = minutes;
            this.seconds = seconds;
            this.showDays = showDays;
        }

        public String formattedCompact() {
            if (showDays) {
                return String.format(Locale.UK, "%02d:%02d:%02d:%02d", days, hours, minutes, seconds);
            }
            return String.format(Locale.UK, "%02d:%02d:%02d", hours, minutes, seconds);
        }
    }

    public static CountdownParts splitCountdown(long totalSeconds) {
        long clamped = Math.max(0L, totalSeconds);
        long days = clamped / 86_400L;
        long hours = (clamped / 3_600L) % 24L;
        long minutes = (clamped / 60L) % 60L;
        long seconds = clamped % 60L;
        return new CountdownParts(days, hours, minutes, seconds, days > 0L);
    }

    public static String formatClockTimeUk(long utcMillis) {
        return format(utcMillis, "HH:mm", ZONE_UK);
    }

    public static String formatClockDateUk(long utcMillis) {
        return format(utcMillis, "dd MMM", ZONE_UK).toUpperCase(Locale.UK) + " · UK";
    }

    /**
     * Returns the explicit UK display timezone label reflecting GMT vs BST at utcMillis (R03, T10).
     */
    public static String formatUkZoneDisplay(long utcMillis) {
        TimeZone uk = TimeZone.getTimeZone(ZONE_UK);
        boolean dst = uk.inDaylightTime(new Date(utcMillis));
        return dst ? "Europe/London (BST)" : "Europe/London (GMT)";
    }

    public static String formatLocalDateTimeUk(long utcMillis) {
        return format(utcMillis, "EEE dd MMM · HH:mm", ZONE_UK) + " UK";
    }

    public static String formatUtcDateTime(long utcMillis) {
        return format(utcMillis, "EEE dd MMM yyyy · HH:mm", ZONE_UTC) + " UTC";
    }

    public static String formatShortDateUk(long utcMillis) {
        return format(utcMillis, "EEE dd MMM", ZONE_UK);
    }

    public static String formatDateBucketUtc(long utcMillis) {
        return format(utcMillis, "EEE dd MMM", ZONE_UTC);
    }

    public static String formatDayMonthBucketUtc(long utcMillis) {
        return format(utcMillis, "d MMM", ZONE_UTC);
    }

    public static String formatMonthBucketUtc(long utcMillis) {
        return format(utcMillis, "MMM yyyy", ZONE_UTC);
    }

    public static String formatYearBucketUtc(long utcMillis) {
        return format(utcMillis, "yyyy", ZONE_UTC);
    }

    public static String formatLaunchScheduleSummary(Launch launch) {
        if (launch == null || launch.getNetUtc() == null || launch.getPrecision() == LaunchPrecision.UNKNOWN) {
            return "Time TBC";
        }
        long net = launch.getNetUtc();
        switch (launch.getPrecision()) {
            case EXACT:
                return formatLocalDateTimeUk(net);
            case ESTIMATED:
                return formatLocalDateTimeUk(net) + " (est.)";
            case DAY:
                return formatDateBucketUtc(net) + " · date only";
            case MONTH:
                return formatMonthBucketUtc(net) + " · month only";
            case YEAR:
                return formatYearBucketUtc(net) + " · year only";
            case UNKNOWN:
            default:
                return "Time TBC";
        }
    }

    public static String formatRowPrimaryTime(Launch launch) {
        if (launch == null || launch.getNetUtc() == null || launch.getPrecision() == LaunchPrecision.UNKNOWN) {
            return "TBC";
        }
        long net = launch.getNetUtc();
        switch (launch.getPrecision()) {
            case EXACT:
                return formatClockTimeUk(net);
            case ESTIMATED:
                return "~" + formatClockTimeUk(net);
            case DAY:
                return formatDayMonthBucketUtc(net);
            case MONTH:
                return formatMonthBucketUtc(net);
            case YEAR:
                return formatYearBucketUtc(net);
            case UNKNOWN:
            default:
                return "TBC";
        }
    }

    public static String formatClockTimeUtc(long utcMillis) {
        return format(utcMillis, "HH:mm", ZONE_UTC);
    }

    public static String formatShortDateUtc(long utcMillis) {
        return format(utcMillis, "EEE dd MMM", ZONE_UTC);
    }

    public static String formatShortDateTimeUtc(long utcMillis) {
        return format(utcMillis, "EEE dd MMM · HH:mm", ZONE_UTC) + " UTC";
    }

    public static String formatAgeHuman(long ageMinutes) {
        long clamped = Math.max(0L, ageMinutes);
        if (clamped < 60L) {
            return clamped + "m";
        }
        long hours = clamped / 60L;
        long remMin = clamped % 60L;
        if (hours < 24L) {
            return remMin > 0L ? (hours + "h " + remMin + "m") : (hours + "h");
        }
        long days = hours / 24L;
        long remHours = hours % 24L;
        return remHours > 0L ? (days + "d " + remHours + "h") : (days + "d");
    }

    /**
     * Formats an exact, ordered launch window honestly without UTC date ambiguity (B06-02):
     * instantaneous windows are labeled explicitly; UTC calendar dates are always included
     * whenever the UTC date differs from the UK date (e.g. near midnight during BST) or spans days.
     * Non-exact or invalid/missing windows return null.
     */
    public static String formatLaunchWindow(Launch launch) {
        if (launch == null || !launch.hasValidWindow() || launch.getPrecision() != LaunchPrecision.EXACT) {
            return null;
        }
        long start = launch.getWindowStartUtc();
        long end = launch.getWindowEndUtc();
        String ukStartDate = formatShortDateUk(start);
        String ukEndDate = formatShortDateUk(end);
        String utcStartDate = formatShortDateUtc(start);
        String utcEndDate = formatShortDateUtc(end);

        if (start == end) {
            if (ukStartDate.equals(utcStartDate)) {
                return formatClockTimeUk(start) + " UK (instantaneous · "
                        + formatClockTimeUtc(start) + " UTC)";
            }
            return formatLocalDateTimeUk(start) + " (instantaneous · "
                    + formatShortDateTimeUtc(start) + ")";
        }

        if (ukStartDate.equals(ukEndDate)) {
            if (ukStartDate.equals(utcStartDate) && ukEndDate.equals(utcEndDate)) {
                return formatClockTimeUk(start) + " – " + formatClockTimeUk(end) + " UK ("
                        + formatClockTimeUtc(start) + " – " + formatClockTimeUtc(end) + " UTC)";
            }
            if (utcStartDate.equals(utcEndDate)) {
                return ukStartDate + " · " + formatClockTimeUk(start) + " – "
                        + formatClockTimeUk(end) + " UK (" + utcStartDate + " · "
                        + formatClockTimeUtc(start) + " – " + formatClockTimeUtc(end) + " UTC)";
            }
            return ukStartDate + " · " + formatClockTimeUk(start) + " – "
                    + formatClockTimeUk(end) + " UK (" + formatShortDateTimeUtc(start)
                    + " – " + formatShortDateTimeUtc(end) + ")";
        }

        return formatLocalDateTimeUk(start) + " – " + formatLocalDateTimeUk(end)
                + "\n(" + formatShortDateTimeUtc(start) + " – " + formatShortDateTimeUtc(end) + ")";
    }

    /**
     * Formats upstream sourceUpdatedUtc without ever substituting local fetch time.
     * Includes the explicit UTC calendar date whenever UTC and UK dates differ (e.g. during BST).
     */
    public static String formatSourceUpdated(Long sourceUpdatedUtc) {
        if (sourceUpdatedUtc == null) {
            return null;
        }
        String ukDate = formatShortDateUk(sourceUpdatedUtc);
        String utcDate = formatShortDateUtc(sourceUpdatedUtc);
        if (ukDate.equals(utcDate)) {
            return formatLocalDateTimeUk(sourceUpdatedUtc)
                    + " (" + formatClockTimeUtc(sourceUpdatedUtc) + " UTC)";
        }
        return formatLocalDateTimeUk(sourceUpdatedUtc)
                + " (" + formatShortDateTimeUtc(sourceUpdatedUtc) + ")";
    }

    public static String formatRowSecondaryDate(Launch launch, long nowUtc) {
        if (launch == null) {
            return "";
        }
        if (launch.getStatus() == LaunchStatus.HOLD) {
            return "On hold";
        }
        if (launch.getNetUtc() == null || launch.getPrecision() == LaunchPrecision.UNKNOWN) {
            return "Unconfirmed";
        }
        if (launch.getPrecision() == LaunchPrecision.EXACT) {
            if (launch.getStatus().isActive() && launch.getNetUtc() <= nowUtc) {
                return "Awaiting update";
            }
            return formatShortDateUk(launch.getNetUtc());
        }
        if (launch.getPrecision() == LaunchPrecision.ESTIMATED) {
            return "Estimated";
        }
        return "Date only";
    }

    private static String format(long utcMillis, String pattern, String zoneId) {
        SimpleDateFormat sdf = new SimpleDateFormat(pattern, Locale.UK);
        sdf.setTimeZone(TimeZone.getTimeZone(zoneId));
        return sdf.format(new Date(utcMillis));
    }
}
