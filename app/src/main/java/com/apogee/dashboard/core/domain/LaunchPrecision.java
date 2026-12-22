package com.apogee.dashboard.core.domain;

/**
 * Normalized NET precision categories aligned with contracts/snapshot.schema.json.
 */
public enum LaunchPrecision {
    EXACT,
    ESTIMATED,
    DAY,
    MONTH,
    YEAR,
    UNKNOWN;

    public static LaunchPrecision fromName(String raw) {
        if (raw == null) {
            return UNKNOWN;
        }
        try {
            return LaunchPrecision.valueOf(raw);
        } catch (IllegalArgumentException ex) {
            return UNKNOWN;
        }
    }
}
