package com.apogee.dashboard.core.domain;

import com.apogee.dashboard.data.network.*;
import com.apogee.dashboard.data.cache.SnapshotJsonCodec;
import java.util.*;
import static org.junit.Assert.*;
import org.junit.Test;

public class ExpansionIntegrationTest {
    private static final long NOW = 1704067200000L;

    private Launch launch(String id,String provider,long offset,LaunchStatus status) {
        return new Launch(id,id,provider,"Falcon 9","Pad","Florida, USA",null,null,null,NOW+offset,
                NOW+offset-60000,NOW+offset+60000,NOW,LaunchPrecision.EXACT,status,null);
    }

    private LaunchSnapshot feed(Launch... launches) {
        return new LaunchSnapshot(1,NOW,"LL2",false,false,false,null,null,Arrays.asList(launches));
    }

    @Test public void cachedFiltersNeverSpendOrHideCoreFocusFromBudget() throws Exception {
        LaunchSnapshot raw = feed(launch("other","Other",600000,LaunchStatus.SCHEDULED),
                launch("spx","SpaceX",86400000,LaunchStatus.SCHEDULED));
        LaunchSnapshot restored = SnapshotJsonCodec.decodeFromUtf8Bytes(SnapshotJsonCodec.encodeToUtf8Bytes(raw));
        assertNotNull(restored);
        assertEquals(Arrays.asList("All","United States"),Schedule.choices(restored,"country"));
        LaunchSnapshot visible = DisplayPolicy.filter(RepositoryState.fromSnapshotOnly(restored),
                "SpaceX","Falcon 9","United States").getSnapshot();
        assertEquals(1,visible.getLaunches().size());
        assertFalse(LaunchSelector.evaluate(visible,NOW).isFocusEligible());
        assertTrue(LaunchSelector.evaluate(restored,NOW).isFocusEligible());
        assertTrue(Schedule.overview(visible,NOW).contains("7 days  1 / 0"));
        RefreshBudgetStore store = new RefreshBudgetStore.InMemory();
        assertFalse(new RefreshPolicy(store).reserveSecondary(NOW,restored));
        assertTrue(store.load().attemptTimestampsUtc.isEmpty());
    }

    @Test public void heldAndDisappearedMissionsNeverBecomeSuccess() {
        Launch first = launch("one","SpaceX",1200000,LaunchStatus.SCHEDULED);
        Launch held = launch("one","SpaceX",1200000,LaunchStatus.HOLD);
        assertTrue(MissionPolicy.changed(first,held));
        assertTrue(MissionPolicy.canAlert(first,0,NOW,false));
        assertFalse(MissionPolicy.canAlert(held,0,NOW,true));
        assertTrue(LaunchHistory.row(held).contains("Outcome unknown"));
        assertTrue(new Fleet(Arrays.asList(first,held),Collections.emptyList(),NOW+3600000).times(2024).isEmpty());
        assertEquals("",MissionPolicy.window(first,LaunchSelector.evaluate(feed(),NOW),NOW,true));
        assertEquals("",MissionPolicy.window(first,LaunchSelector.evaluate(feed(first),NOW+1800001),NOW,true));
    }

    @Test public void secondaryRateLimitSurvivesPolicyRestart() {
        RefreshBudgetStore store = new RefreshBudgetStore.InMemory();
        RefreshPolicy policy = new RefreshPolicy(store);
        assertTrue(policy.reserveSecondary(NOW,feed()));
        policy.recordRateLimited(NOW,"1800");
        RefreshPolicy restarted = new RefreshPolicy(store);
        assertFalse(restarted.evaluateEligibility(NOW+300000,feed(),true,true).allowed);
        assertEquals(1,store.load().attemptTimestampsUtc.size());
    }
}
