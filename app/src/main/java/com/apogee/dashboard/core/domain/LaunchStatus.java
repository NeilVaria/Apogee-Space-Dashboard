package com.apogee.dashboard.core.domain;

/**
 * Normalized launch status categories aligned with contracts/snapshot.schema.json.
 */
public enum LaunchStatus {
    SCHEDULED,
    TENTATIVE,
    HOLD,
    SCRUBBED,
    IN_FLIGHT,
    SUCCESS,
    FAILURE,
    PARTIAL_FAILURE,
    CANCELLED,
    UNKNOWN;

    public boolean isTerminal() {
        return this == SCRUBBED
                || this == CANCELLED
                || this == SUCCESS
                || this == FAILURE
                || this == PARTIAL_FAILURE;
    }

    public boolean isActive() {
        return this == SCHEDULED || this == TENTATIVE;
    }

    public static LaunchStatus fromName(String raw) {
        if (raw == null) {
            return UNKNOWN;
        }
        try {
            return LaunchStatus.valueOf(raw);
        } catch (IllegalArgumentException ex) {
            return UNKNOWN;
        }
    }
}
