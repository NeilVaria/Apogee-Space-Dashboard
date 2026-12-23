package com.apogee.dashboard.data;

import com.apogee.dashboard.core.domain.Discovery;
import com.apogee.dashboard.core.domain.LaunchSnapshot;
import com.apogee.dashboard.core.domain.MissionFacts.*;
import com.apogee.dashboard.data.network.HttpTransport;
import java.util.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class BackendCorrectionsTest {
    @Test public void staleChildRejectsWholePayloadSliceBeforeAnyReplacement() {
        Payload current = new Payload(new Evidence("a","test",20,null),"A",null,null);
        Payload old = new Payload(new Evidence("b","test",10,null),"B",null,null);
        assertFalse(FactStore.replacePayloads(Arrays.asList(current,old),p -> p.record.fetched>=20));
        assertFalse(FactStore.replacePayloads(null,p -> true));
        assertTrue(FactStore.replacePayloads(Collections.emptyList(),p -> false));
        assertTrue(FactStore.replacePayloads(Collections.singletonList(current),p -> true));
    }

    @Test public void futureChecksNeverSuppressPageOrSectionRefresh() {
        assertFalse(SecondaryCache.recent(100,101));
        assertFalse(SecondaryCache.recent(100,0));
        assertTrue(SecondaryCache.recent(100,100));
        assertTrue(SecondaryCache.recent(3600000,1));
        assertFalse(SecondaryCache.recent(3600001,1));
        assertFalse(SecondaryCache.recent(Long.MIN_VALUE,1));
    }

    @Test public void rollbackRepairsOnlyReturnedSliceAndStillRejectsOlderResponses() throws Exception {
        JSONObject page = LaunchDetailStore.decode("[]",200);
        page.put("webcastAt",200).put("official","saved");
        LaunchDetailStore.merge(page,LaunchDetailStore.decode("[[1]]",100),100);
        assertEquals(100,page.getLong("timelineAt"));
        assertEquals(200,page.getLong("webcastAt"));
        LaunchDetailStore.merge(page,LaunchDetailStore.decode("[]",99),101);
        assertEquals(1,page.getJSONArray("updates").length());
    }

    @Test public void loadingOnlyPermitsRemovingRealFavourites() {
        assertTrue(MissionArchive.canEdit(LaunchSnapshot.loading(1,false),false));
        assertFalse(MissionArchive.canEdit(LaunchSnapshot.loading(1,false),true));
        assertFalse(MissionArchive.canEdit(LaunchSnapshot.loading(1,true),false));
        assertFalse(MissionArchive.canEdit(null,false));
    }

    @Test public void successfulDiscoveryCheckUsesResponseTime() throws Exception {
        long[] time = {100};
        HttpTransport fake = url -> {
            time[0] += 750;
            return new HttpTransport.HttpResponse(200,"{}",null);
        };
        DiscoveryStore.Response received = new DiscoveryStore.Response(fake,Discovery.Feed.NEWS,()->time[0]);
        assertEquals(850,received.completed);
        assertEquals(200,received.value.statusCode);
    }
}
