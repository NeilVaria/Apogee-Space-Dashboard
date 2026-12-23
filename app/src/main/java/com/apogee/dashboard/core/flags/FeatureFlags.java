package com.apogee.dashboard.core.flags;

/**
 * Minimal release feature-flag boundary. All post-MVP V1.1-V1.3 expansion flags
 * remain disabled in B02/B02A so unfinished destinations never appear prematurely.
 */
public final class FeatureFlags {
    // Reviewed branch switches. Enable a host only after TLS and usage checks on the target.
    public enum Source { HISTORY, WEBCAST, TIMELINE, DETAIL, CONFIGURATION, LAUNCHER, STARSHIP, CATALOGUE, CELESTRAK, APOD, APOD_IMAGE, NEWS }
    private static final boolean V11 = false, V12 = false, V13 = false;
    private static final java.util.Set<Source> VERIFIED = java.util.EnumSet.noneOf(Source.class);

    public static boolean permits(Source source) {
        return permits(source,V11,V12,V13,VERIFIED);
    }

    static boolean permits(Source source,boolean v11,boolean v12,boolean v13,java.util.Set<Source> verified) {
        if (source==null || !verified.contains(source)) return false;
        switch (source) {
            case HISTORY: case WEBCAST: return v11;
            case TIMELINE: case DETAIL: case CONFIGURATION: case LAUNCHER: case STARSHIP: return v12;
            case CATALOGUE: return v13 && v12 && verified.contains(Source.CONFIGURATION);
            case APOD_IMAGE: return v13 && verified.contains(Source.APOD);
            case APOD: case NEWS: case CELESTRAK: return v13;
            default: return false;
        }
    }

    private final boolean expandedNavigationEnabled;

    private FeatureFlags(boolean expandedNavigationEnabled) {
        this.expandedNavigationEnabled = expandedNavigationEnabled;
    }

    public static FeatureFlags v10CoreDefaults() {
        return new FeatureFlags(false);
    }

    public boolean isExpandedNavigationEnabled() {
        return expandedNavigationEnabled;
    }
}
