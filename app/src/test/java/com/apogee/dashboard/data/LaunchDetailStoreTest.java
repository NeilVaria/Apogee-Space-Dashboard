package com.apogee.dashboard.data;

import com.apogee.dashboard.core.flags.FeatureFlags.Source;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class LaunchDetailStoreTest {
    @Test public void missingAndNullPreserveSiblingWhileEmptyClearsOnlyRequestedSlice() throws Exception {
        JSONObject page = LaunchDetailStore.decode("[[1,2,3]]",10);
        assertEquals(10,page.getLong("timelineAt"));
        assertFalse(page.has("webcastAt"));
        JSONObject response = new JSONObject().put("id","a").put("updates",JSONObject.NULL)
                .put("vid_urls",new JSONArray());
        LaunchDetailStore.merge(page,LaunchDetailStore.project("a",response,20,true,true));
        assertEquals(10,page.getLong("timelineAt"));
        assertEquals(20,page.getLong("webcastAt"));
        assertEquals(1,page.getJSONArray("updates").length());
        response.put("updates",new JSONArray());
        LaunchDetailStore.merge(page,LaunchDetailStore.project("a",response,30,true,false));
        assertEquals(0,page.getJSONArray("updates").length());
        assertEquals(20,page.getLong("webcastAt"));
        LaunchDetailStore.merge(page,LaunchDetailStore.decode("[[1]]",25));
        assertEquals(0,page.getJSONArray("updates").length());
    }

    @Test public void staleOrFutureWebcastIsNeverPublishedToAnyScreen() {
        String link = "https://example.org/watch";
        assertEquals(link,LaunchDetailStore.officialAt(link,100,101));
        assertEquals("",LaunchDetailStore.officialAt(link,100,99));
        assertEquals("",LaunchDetailStore.officialAt(link,100,86400100));
        assertEquals("",LaunchDetailStore.officialAt("http://example.org/watch",100,101));
    }

    @Test public void closedSourcesNeverTouchStorageOrTransport() throws Exception {
        LaunchDetailStore store = new LaunchDetailStore(null,null,null);
        for (Source section : java.util.EnumSet.complementOf(
                java.util.EnumSet.of(Source.DETAIL,Source.WEBCAST,Source.TIMELINE)))
            assertEquals("Detail refresh disabled",store.refresh("a",null,null,section));
        assertEquals(0,store.read("00000000-0000-0000-0000-000000000000",Source.APOD).fetched);
    }

    @Test public void rejectMismatchedOrMalformedAndIgnoreUnpermitted() throws Exception {
        JSONObject detail = new JSONObject().put("id","a").put("vid_urls",new JSONArray().put(4));
        assertThrows(JSONException.class,()->LaunchDetailStore.project("b",detail,1,true,true));
        assertThrows(JSONException.class,()->LaunchDetailStore.project("a",detail,1,true,true));
        assertEquals(0,LaunchDetailStore.project("a",detail,1,true,false).length());
    }
}
