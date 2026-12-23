package com.apogee.dashboard.core.domain;

public final class MissionPolicy {
    private MissionPolicy() {}
    public static final long LEAD = 15 * 60000L;

    public static boolean canAlert(Launch l, long age, long now, boolean armed) {
        return l != null && l.getPrecision() == LaunchPrecision.EXACT && l.getStatus().isActive()
                && l.getNetUtc() != null && l.getNetUtc() > now && age >= -60000L
                && age <= (armed ? 86400000L : 1800000L);
    }

    public static String window(Launch l, DashboardEvaluation eval, long now, boolean missing) {
        if (missing || eval == null || eval.isStale() || eval.isClockBad()
                || !l.hasValidWindow() || !l.getStatus().isActive()
                || l.getPrecision() != LaunchPrecision.EXACT || l.getWindowEndUtc() <= now) return "";
        boolean opening = l.getWindowStartUtc() > now;
        long remaining = (opening ? l.getWindowStartUtc() : l.getWindowEndUtc()) - now;
        return (opening ? "Window opens in " : "Window closes in ")
                + TimeFormatter.splitCountdown((remaining + 999) / 1000).formattedCompact();
    }

    public static boolean changed(Launch previous, Launch current) {
        return previous != null && previous.getId().equals(current.getId())
                && (previous.getStatus() != current.getStatus()
                || !java.util.Objects.equals(previous.getNetUtc(), current.getNetUtc()));
    }
}
