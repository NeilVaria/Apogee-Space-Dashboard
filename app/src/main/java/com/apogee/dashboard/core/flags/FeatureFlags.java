package com.apogee.dashboard.core.flags;

/**
 * Minimal release feature-flag boundary. All post-MVP V1.1-V1.3 expansion flags
 * remain disabled in B02/B02A so unfinished destinations never appear prematurely.
 */
public final class FeatureFlags {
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
