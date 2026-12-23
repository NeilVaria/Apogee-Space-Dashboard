package com.apogee.dashboard.data.network;

import com.apogee.dashboard.core.domain.*;
import java.util.Collections;
import org.junit.Test;
import static org.junit.Assert.*;

public class SecondaryTest {
    @Test public void fourSlotsReservedForUpcoming() {
        RefreshBudgetStore store = new RefreshBudgetStore.InMemory();
        RefreshPolicy p = new RefreshPolicy(store);
        long now = 100000000L;
        for (int i = 0; i <= 8; i++) {
            LaunchSnapshot feed = new LaunchSnapshot(1,now,"LL2",false,false,false,null,null,
                    Collections.emptyList());
            assertEquals(i < 8, p.reserveSecondary(now,feed));
            if (i == 8) assertTrue(p.evaluateEligibility(now,feed,true,true).allowed);
            now += 300000;
        }
    }
    @Test public void staleOrSyntheticCannotSpend() {
        RefreshPolicy p = new RefreshPolicy(new RefreshBudgetStore.InMemory());
        for (boolean synthetic : new boolean[]{true,false}) {
            LaunchSnapshot s = new LaunchSnapshot(1,1000,"LL2",false,synthetic,false,null,null,
                    Collections.emptyList());
            assertFalse(p.reserveSecondary(synthetic ? 1000 : 10000000, s));
        }
    }
    @Test public void officialOnly() {
        String url = "https://example.org/live?v=abc";
        assertNull(Webcast.encode(false,url));
        for (String invalid : new String[]{"http://example.org","https://","https://example.org:99999",
                "https://example.org@other.org","javascript:alert(0)"}) assertFalse(Webcast.allowed(true,invalid));
        assertTrue(Webcast.encode(true,url).size >= 21);
    }
    @Test public void passedTimeNeverConfirmsOutcome() {
        Launch launch = new Launch("id","Mission","SpaceX",null,null,null,null,null,null,0L,
                null,null,null,LaunchPrecision.EXACT,LaunchStatus.SCHEDULED,null);
        assertTrue(LaunchHistory.row(launch).contains("Outcome unknown"));
    }
}
