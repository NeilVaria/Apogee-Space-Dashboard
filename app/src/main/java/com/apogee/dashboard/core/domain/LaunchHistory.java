package com.apogee.dashboard.core.domain;



public final class LaunchHistory {
    private LaunchHistory() {}
    public static String row(Launch l) {
        String result;
        switch (l.getStatus()) {
            case SUCCESS: result = "Success"; break;
            case FAILURE: result = "Failure"; break;
            case PARTIAL_FAILURE: result = "Partial failure"; break;
            case CANCELLED: result = "Cancelled"; break;
            default: result = "Outcome unknown";
        }
        return l.getName() + " · " + result + "\n" + TimeFormatter.formatLaunchScheduleSummary(l)
                + (l.getProvider() == null ? "" : " · " + l.getProvider())
                + (l.getRocket() == null ? "" : " · " + l.getRocket());
    }
}
