package com.apogee.dashboard.data.ll2;

import com.apogee.dashboard.core.domain.LaunchPrecision;

/**
 * Maps verified Launch Library 2 v2.3.0 /config/net_precisions/ IDs to canonical LaunchPrecision.
 * Never elevates uncertain or unknown IDs to EXACT.
 */
public final class Ll2PrecisionMapper {
    private Ll2PrecisionMapper() {
    }

    public static LaunchPrecision mapPrecisionId(Integer precisionId) {
        if (precisionId == null) {
            return LaunchPrecision.UNKNOWN;
        }
        switch (precisionId) {
            case 0: // Second (SEC)
            case 1: // Minute (MIN)
                return LaunchPrecision.EXACT;
            case 2: // Hour (HR)
            case 3: // Morning (AM)
            case 4: // Afternoon (PM)
                return LaunchPrecision.ESTIMATED;
            case 5: // Day (DAY)
                return LaunchPrecision.DAY;
            case 6: // Week (WK) - preserve weekly uncertainty conservatively; never present as a specific calendar day
                return LaunchPrecision.UNKNOWN;
            case 7: // Month (M)
                return LaunchPrecision.MONTH;
            case 8:  // Q1
            case 9:  // Q2
            case 10: // Q3
            case 11: // Q4
            case 12: // H1
            case 13: // H2
            case 14: // Year (Y)
            case 15: // Fiscal Year (FY)
                return LaunchPrecision.YEAR;
            case 16: // Decade (DEC)
            default:
                return LaunchPrecision.UNKNOWN;
        }
    }
}
