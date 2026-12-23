package com.apogee.dashboard.core.flags;

/** Version 1.3.0. Each source also needs explicit approval in the allowlist. */
public final class FeatureFlags {
    // Reviewed branch switches. Enable a host only after TLS and usage checks on the target.
    public enum Source { HISTORY, WEBCAST, TIMELINE, DETAIL, CONFIGURATION, LAUNCHER, STARSHIP, CATALOGUE, CELESTRAK, APOD, APOD_IMAGE, NEWS }
    private static final boolean V11 = true, V12 = true, V13 = true;
    private static final java.util.Set<Source> VERIFIED = java.util.Collections.unmodifiableSet(
            java.util.EnumSet.of(Source.HISTORY,Source.WEBCAST,Source.TIMELINE,Source.DETAIL,
                    Source.CONFIGURATION,Source.LAUNCHER,Source.STARSHIP,Source.CATALOGUE,
                    Source.CELESTRAK,Source.NEWS)); // STARSHIP is limited to program-linked launch rows.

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

    public static FeatureFlags releaseDefaults() {
        return new FeatureFlags(V11);
    }

    public static FeatureFlags v10CoreDefaults() {
        return new FeatureFlags(false);
    }

    public boolean isExpandedNavigationEnabled() {
        return expandedNavigationEnabled;
    }
}
