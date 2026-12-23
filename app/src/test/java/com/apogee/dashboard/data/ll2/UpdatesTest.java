package com.apogee.dashboard.data.ll2;

import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class UpdatesTest {
    private static final String ID = "00000000-0000-0000-0000-000000000001";

    @Test public void explicitOfficialTypeRequiredAndNoTracking() throws Exception {
        String url = "https://www.youtube.com/watch?v=abcdefghijk";
        JSONObject video = new JSONObject().put("priority",10).put("url",url);
        JSONObject launch = new JSONObject().put("vid_urls",new JSONArray().put(video));
        assertEquals("",Updates.official(launch));
        JSONObject type = new JSONObject().put("id",1).put("name","Unofficial Webcast");
        video.put("type",type);
        assertEquals("",Updates.official(launch));
        type.put("name","Official Webcast");
        assertEquals(url,Updates.official(launch));
        for (String suffix : new String[]{"&utm_source=feed","#user","&si=abc"}) {
            video.put("url",url+suffix);
            assertEquals("",Updates.official(launch));
        }
    }

    @Test public void latestFiftyInOrderWithEvidence() throws Exception {
        JSONArray input = new JSONArray();
        for (int i=59;i>=0;i--) {
            JSONObject row = new JSONObject().put("comment","event "+i)
                    .put("created_on","2026-01-01T00:00:"+(i<10 ? "0" : "")+i+"Z")
                    .put("info_url",i==59 ? "https://example.org/source" : "http://example.org");
            input.put(row).put(row);
        }
        input.put(new JSONObject().put("comment","no date"));
        JSONArray result = Updates.project(ID,new JSONObject().put("id",ID).put("updates",input).toString());
        assertEquals(50,result.length());
        assertEquals("event 10",result.getJSONArray(0).getString(1));
        assertEquals("",result.getJSONArray(0).getString(2));
        assertEquals("https://example.org/source",result.getJSONArray(49).getString(2));
        assertTrue(Updates.endpoint(ID).contains(ID));
    }

    @Test(expected=IllegalArgumentException.class) public void rejectInjectedPath() {
        Updates.endpoint(ID+"/../");
    }

    @Test(expected=JSONException.class) public void rejectWrongMission() throws Exception {
        Updates.project(ID,new JSONObject().put("id","other").put("updates",new JSONArray()).toString());
    }

    @Test(expected=JSONException.class) public void rejectMalformedUpdates() throws Exception {
        Updates.project(ID,new JSONObject().put("id",ID).put("updates",new JSONArray().put(42)).toString());
    }
}
