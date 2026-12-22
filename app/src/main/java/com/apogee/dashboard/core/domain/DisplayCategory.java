package com.apogee.dashboard.core.domain;

/**
 * Canonical dashboard display states aligned with API_CONTRACTS.md and scripts/check_fixtures.py.
 */
public enum DisplayCategory {
    LOADING("Loading schedule"),
    EMPTY("No upcoming launches"),
    CLOCK_WARNING("Check device clock"),
    HOLD("On hold"),
    STALE("Last known schedule"),
    COUNTDOWN("Countdown"),
    AWAITING_UPDATE("Awaiting status update"),
    IN_FLIGHT("In flight"),
    TIME_TBC("Time TBC"),
    DATE_APPROXIMATE("Date approximate"),
    STATUS_UNCONFIRMED("Status unconfirmed");

    private final String referenceLabel;

    DisplayCategory(String referenceLabel) {
        this.referenceLabel = referenceLabel;
    }

    public String getReferenceLabel() {
        return referenceLabel;
    }
}
