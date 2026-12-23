package com.apogee.dashboard.data;

import com.apogee.dashboard.core.domain.*;
import com.apogee.dashboard.data.ll2.*;
import java.nio.file.*;
import org.json.*;
import static org.junit.Assert.*;

/** Optional offline replay of Gemini's local December 23 probes. No network or APK resources. */
public final class CheckCapturedResponses {
    private static String read(Path folder,String key) throws Exception {
        return new String(Files.readAllBytes(folder.resolve("p_"+key+".json")),"UTF-8");
    }
    public static void main(String[] args) throws Exception {
        Path folder = Paths.get(args[0]);
        long now = Iso8601Parser.parseUtcMillis("2026-12-23T20:00:00Z");
        JSONObject detail = new JSONObject(read(folder,"ll2_detail"));
        String id = detail.getString("id");
        LaunchDetailAdapter result = new LaunchDetailAdapter(id,detail,now,true,true);
        assertEquals("26",result.facts.configuration);
        assertNull(result.configuration.heightM);
        assertTrue(result.configuration.qualification.contains("18.0 m"));
        assertEquals(300,result.configuration.payloadKg,0);
        assertTrue(result.facts.stages.isEmpty());
        assertTrue(result.facts.payloads.isEmpty());
        JSONObject updates = LaunchDetailStore.project(id,detail,now,true,true);
        assertTrue(updates.getJSONArray("updates").length()>0);
        assertTrue(Webcast.eligible(true,updates.getString("official")));
        JSONObject page = new JSONObject(read(folder,"ll2_prev"));
        LaunchSnapshot launches = new Ll2Adapter().parsePage(page,now);
        assertEquals(2,launches.getLaunches().size());
        StarshipAdapter program = new StarshipAdapter(page,launches);
        assertEquals(1,program.events.size());
        assertEquals(MissionFacts.Phase.COMPLETED,program.events.get(0).phase);
        assertEquals(2,ConfigurationAdapter.page(new JSONObject(read(folder,"ll2_configs")),now).size());
        assertEquals(2,Discovery.parse(Discovery.Feed.NEWS,read(folder,"snapi")).size());
        assertTrue(IssOrbit.fromJson(read(folder,"celestrak"),now).usable(now));
        assertThrows(JSONException.class,()->Discovery.parse(Discovery.Feed.APOD,read(folder,"apod")));
        System.out.println("PASS previous, Starship launch, detail, updates, webcast, configurations, news, GP and APOD 503 rejection");
    }
}
