package com.apogee.dashboard.core.flags;

import java.util.*;
import static com.apogee.dashboard.core.flags.FeatureFlags.Source.*;
import static org.junit.Assert.*;
import org.junit.Test;

public class FeatureFlagsTest {
    @Test public void unverifiedExpansionHostsCannotSpend() {
        Set<FeatureFlags.Source> approved = EnumSet.of(HISTORY,WEBCAST,TIMELINE,DETAIL,
                CONFIGURATION,LAUNCHER,STARSHIP,CATALOGUE,CELESTRAK,NEWS);
        for (FeatureFlags.Source s : FeatureFlags.Source.values()) {
            assertEquals(s.name(),approved.contains(s),FeatureFlags.permits(s));
            assertFalse(FeatureFlags.permits(s,true,true,true,Collections.emptySet()));
        }
        assertTrue(FeatureFlags.releaseDefaults().isExpandedNavigationEnabled());
        assertFalse(FeatureFlags.permits(null));
        assertFalse(FeatureFlags.permits(CATALOGUE,true,true,true,EnumSet.of(CATALOGUE)));
        assertTrue(FeatureFlags.permits(CATALOGUE,true,true,true,EnumSet.of(CATALOGUE,CONFIGURATION)));
        for (FeatureFlags.Source s : EnumSet.of(DETAIL,CONFIGURATION,LAUNCHER,STARSHIP)) {
            assertFalse(FeatureFlags.permits(s,true,false,true,EnumSet.of(s)));
            assertTrue(FeatureFlags.permits(s,true,true,false,EnumSet.of(s)));
        }
        assertFalse(FeatureFlags.permits(APOD_IMAGE,true,true,true,EnumSet.of(APOD_IMAGE)));
        assertFalse(FeatureFlags.permits(APOD_IMAGE,true,true,false,EnumSet.of(APOD,APOD_IMAGE)));
        assertFalse(FeatureFlags.permits(APOD_IMAGE,true,true,true,EnumSet.of(APOD)));
        assertTrue(FeatureFlags.permits(APOD,true,true,true,EnumSet.of(APOD)));
        assertFalse(FeatureFlags.permits(TIMELINE,true,true,true,EnumSet.of(WEBCAST)));
        assertTrue(FeatureFlags.permits(APOD_IMAGE,true,true,true,EnumSet.of(APOD,APOD_IMAGE)));
        assertFalse(FeatureFlags.permits(NEWS,true,true,false,EnumSet.of(NEWS)));
        assertFalse(FeatureFlags.permits(TIMELINE,true,false,true,EnumSet.of(TIMELINE)));
        assertFalse(FeatureFlags.permits(WEBCAST,false,true,true,EnumSet.of(WEBCAST)));
    }
}
