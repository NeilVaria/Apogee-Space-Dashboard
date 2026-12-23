package com.apogee.dashboard.core.domain;

import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public class DisplayPolicyTest {
    @Test public void rotationStopsAndRestartsWithoutCatchup() {
        DisplayPolicy p = new DisplayPolicy();
        assertFalse(p.advance(0,30,true));
        assertTrue(p.advance(30000,30,true));
        assertFalse(p.advance(59999,30,false));
        assertFalse(p.advance(90000,30,true));
        assertTrue(p.advance(120000,30,true));
        assertFalse(p.advance(200000,0,true));
    }

    @Test public void ukNightAndOverrideAcrossDst() {
        for (String s : new String[]{"2026-03-29T01:05:00Z","2026-10-25T00:30:00Z","2026-10-25T01:30:00Z"}) {
            assertTrue(DisplayPolicy.nightAt(Iso8601Parser.parseUtcMillis(s),22,7));
        }
        assertFalse(DisplayPolicy.nightAt(Iso8601Parser.parseUtcMillis("2026-03-29T06:00:00Z"),22,7));
        long boundary = DisplayPolicy.nightEnd(Iso8601Parser.parseUtcMillis("2026-03-28T22:10:00Z"),22,7);
        assertEquals((long)Iso8601Parser.parseUtcMillis("2026-03-29T06:00:00Z"),boundary);
        assertTrue(DisplayPolicy.dim(boundary,0));
        assertFalse(DisplayPolicy.dim(boundary,boundary));
        assertFalse(DisplayPolicy.dim(DisplayPolicy.nightEnd(boundary-1,22,7),boundary));
        assertFalse(DisplayPolicy.dim(DisplayPolicy.nightEnd(boundary,22,7),boundary));
        assertTrue(DisplayPolicy.dim(DisplayPolicy.nightEnd(boundary+86400000-1,22,7),boundary));
        assertEquals((long)Iso8601Parser.parseUtcMillis("2026-10-25T07:00:00Z"),
                DisplayPolicy.nightEnd(Iso8601Parser.parseUtcMillis("2026-10-24T21:30:00Z"),22,7));
    }

    @Test public void countryNamesAndCodesAreCaseInsensitive() {
        assertEquals("United States",Schedule.country("Pad, usa"));
        assertEquals("United States",Schedule.country("Site, united STATES"));
        assertEquals("",Schedule.country("No known suffix"));
        assertEquals("",Schedule.country("Pad, not-a-country"));
    }

    private Launch mission(String provider) {
        return new Launch(provider,provider,provider,"Falcon",null,null,null,null,null,
                80000L,null,null,null,LaunchPrecision.EXACT,LaunchStatus.SCHEDULED,null);
    }

    @Test public void providerOnlyNeverInfersFromRocketAndPreservesOfflineState() {
        LaunchSnapshot s = new LaunchSnapshot(1,1000L,"LL2",false,true,false,"banner","Other",
                Arrays.asList(mission("Other"),mission("SpaceX")));
        RepositoryState result = DisplayPolicy.spaceX(new RepositoryState(s,true,true,false,true,true,"wait",9000));
        assertTrue(result.isOffline() && result.isRateLimited() && result.getSnapshot().isSynthetic());
        assertNull(result.getSnapshot().getNoticeBanner());
        assertEquals(1,result.getSnapshot().getLaunches().size());
        assertTrue(LaunchSelector.evaluate(result.getSnapshot(),2000).isFocusEligible());
        assertEquals(2,s.getLaunches().size());
        LaunchSnapshot other = new LaunchSnapshot(1,1000L,"LL2",false,true,false,null,null,
                Arrays.asList(mission("Other")));
        assertNull(LaunchSelector.evaluate(DisplayPolicy.spaceX(
                RepositoryState.fromSnapshotOnly(other)).getSnapshot(),2000).getFeatured());
    }
}
