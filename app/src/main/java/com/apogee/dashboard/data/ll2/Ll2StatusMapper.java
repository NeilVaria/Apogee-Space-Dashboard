package com.apogee.dashboard.data.ll2;

import com.apogee.dashboard.core.domain.LaunchStatus;

/**
 * Maps verified Launch Library 2 v2.3.0 /config/launch_statuses/ IDs to canonical LaunchStatus.
 * Unknown or missing IDs always normalize to LaunchStatus.UNKNOWN (never guessed from text).
 */
public final class Ll2StatusMapper {
    private Ll2StatusMapper() {
    }

    public static LaunchStatus mapStatusId(Integer statusId) {
        if (statusId == null) {
            return LaunchStatus.UNKNOWN;
        }
        switch (statusId) {
            case 1: // Go for Launch
                return LaunchStatus.SCHEDULED;
            case 2: // To Be Determined (TBD)
            case 8: // To Be Confirmed (TBC)
                return LaunchStatus.TENTATIVE;
            case 3: // Launch Successful
            case 9: // Payload Deployed
                return LaunchStatus.SUCCESS;
            case 4: // Launch Failure
                return LaunchStatus.FAILURE;
            case 5: // On Hold
                return LaunchStatus.HOLD;
            case 6: // Launch in Flight
                return LaunchStatus.IN_FLIGHT;
            case 7: // Launch was a Partial Failure
                return LaunchStatus.PARTIAL_FAILURE;
            default:
                return LaunchStatus.UNKNOWN;
        }
    }
}
