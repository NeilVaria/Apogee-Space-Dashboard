package com.apogee.dashboard.data;

import com.apogee.dashboard.core.domain.*;
import com.apogee.dashboard.core.domain.MissionFacts.*;
import com.apogee.dashboard.data.ll2.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class ProviderProjectionTest {
    private static final String ID = "00000000-0000-0000-0000-000000000001";
    private static JSONObject config(boolean detailed) throws Exception {
        return new JSONObject().put("id",123).put("full_name","Vehicle")
                .put("active",false).put("is_placeholder",false)
                .put("response_mode",detailed ? "detailed" : "normal");
    }

    @Test public void cachedRowsAreImmutableAndRejectUntrustedLinks() throws Exception {
        JSONArray row = new JSONArray().put("title").put("source").put("https://example.org/article")
                .put("https://apod.nasa.gov/apod/image/2612/../private.jpg");
        JSONArray rows = new JSONArray().put(row);
        java.util.List<Discovery.Item> cached = Discovery.fromCache(Discovery.Feed.APOD,rows,true);
        assertNull(cached.get(0).image);
        assertThrows(UnsupportedOperationException.class,cached::clear);
        row.put(2,"http://example.org");
        assertThrows(JSONException.class,()->Discovery.fromCache(Discovery.Feed.NEWS,rows,false));
        UpdateStore.Timeline timeline = new UpdateStore.Timeline(new UpdateStore.Page(10,
                new JSONArray().put(new JSONArray().put(9).put("news").put("http://example.org")),""));
        assertEquals("",timeline.rows.get(0).url);
        assertThrows(UnsupportedOperationException.class,timeline.rows::clear);
    }

    @Test public void historyUiCanSearchWithoutNetworkAndLimitResults() throws Exception {
        JSONArray rows = new JSONArray().put(new JSONObject().put("id",ID).put("name","Demo launch"));
        LaunchSnapshot page = new Ll2Adapter().parsePage(new JSONObject().put("results",rows),10);
        HistoryStore.Result hits = new HistoryStore.Result(page.getLaunches()," DEMO ",10);
        assertEquals(1,hits.total);
        assertEquals(ID,hits.rows.get(0).getId());
        assertThrows(UnsupportedOperationException.class,hits.rows::clear);
        assertTrue(new HistoryStore.Result(page.getLaunches(),"",0).rows.isEmpty());
        HistoryStore store = new HistoryStore(null,null,null);
        assertEquals(1,HistoryStore.firstMissingPage(new long[10],100));
        assertEquals(2,HistoryStore.firstMissingPage(new long[]{99,101,99},100));
        assertEquals(3,HistoryStore.firstMissingPage(new long[]{99,99,0},100));
        long[] full = new long[10];
        java.util.Arrays.fill(full,99);
        assertEquals(11,HistoryStore.firstMissingPage(full,100));
        assertEquals("History refresh disabled",store.fetch(1,()->true));
    }

    @Test public void normalNeverSuppliesMeasurementsAndDuplicatesFail() throws Exception {
        JSONObject row = config(false).put("length",10);
        JSONObject page = new JSONObject().put("count",2);
        JSONArray rows = new JSONArray().put(row);
        page.put("results",rows);
        Rocket rocket = ConfigurationAdapter.page(page,10).get(0);
        assertNull(rocket.heightM);
        assertEquals("Inactive",rocket.service);
        rows.put(row);
        assertThrows(JSONException.class,()->ConfigurationAdapter.page(page,10));
        assertThrows(IllegalArgumentException.class,()->ConfigurationAdapter.endpoint(5));
        assertThrows(JSONException.class,()->ConfigurationAdapter.parse(config(true).put("length","10"),10,true));
        assertNull(ConfigurationAdapter.parse(config(true).put("is_placeholder",true),10,true));
    }

    @Test public void unconfirmedCollectionsDoNotBecomePayloadOrRecoveryClaims() throws Exception {
        JSONObject vehicle = new JSONObject().put("configuration",config(true).put("length",18).put("leo_capacity",300))
                .put("spacecraft_stage",new JSONArray().put(1)).put("launcher_stage",new JSONArray());
        JSONObject launch = new JSONObject().put("id",ID).put("response_mode","detailed").put("rocket",vehicle);
        LaunchDetailAdapter a = new LaunchDetailAdapter(ID,launch,10,true,true);
        assertNull(a.facts.payloads);
        assertTrue(a.facts.stages.isEmpty());
        assertEquals("123",a.facts.configuration);
        assertEquals(300,a.configuration.payloadKg,0);
        assertFalse(a.configuration.comparablePayload(a.configuration));
        assertNull(a.configuration.configuration.updated);
        vehicle.put("launcher_stage",new JSONArray().put(1)).put("payloads",new JSONArray());
        LaunchDetailAdapter b = new LaunchDetailAdapter(ID,launch,10,false,true);
        assertNull(b.configuration);
        assertNull(b.facts.stages);
        assertTrue(b.facts.payloads.isEmpty());
        assertThrows(JSONException.class,()->new LaunchDetailAdapter("wrong",launch,10,true,true));
    }

    @Test public void stageIdentityAndLandingDoNotDependOnMissionOutcome() throws Exception {
        JSONObject launcher = new JSONObject().put("id",123).put("is_placeholder",false)
                .put("url","https://ll.thespacedevs.com/2.3.0/launchers/123/")
                .put("status",new JSONObject().put("name","active"));
        JSONObject landing = new JSONObject().put("attempt",true).put("success",false);
        JSONObject stage = new JSONObject().put("id",7).put("launcher",launcher).put("type","Core")
                .put("launcher_flight_number",2).put("landing",landing);
        JSONArray rows = new JSONArray().put(stage);
        Stage core = StageAdapter.parse(ID,rows,10).get("7");
        assertNull(core.documentedFlights);
        assertNull(core.reused);
        assertEquals(Recovery.UNKNOWN,core.outcome);
        landing.put("success",true);
        assertEquals(Recovery.SUCCESS,StageAdapter.parse(ID,rows,10).get("7").outcome);
        landing.put("attempt",false);
        assertEquals(Recovery.UNKNOWN,StageAdapter.parse(ID,rows,10).get("7").outcome);
        assertNull(StageAdapter.parse(ID,new JSONArray().put(stage).put(stage),10));
        launcher.put("id",999);
        assertNull(StageAdapter.parse(ID,rows,10));
    }

    @Test public void detailedConfigurationUsesOnlyQualifiedMeasurements() throws Exception {
        assertTrue(ConfigurationAdapter.endpoint(1).contains("mode=detailed"));
        JSONObject page = new JSONObject().put("count",1).put("results",
                new JSONArray().put(config(true).put("length",20).put("leo_capacity",200)));
        Rocket rocket = ConfigurationAdapter.page(page,10,true).get(0);
        assertNull(rocket.heightM);
        assertTrue(rocket.qualification.contains("20.0 m"));
        assertEquals(200,rocket.payloadKg,0);
    }

    @Test public void starshipRequiresProgramIdentityAndMatchingEvidence() throws Exception {
        JSONObject program = new JSONObject().put("id",2).put("name","SpaceX Starship");
        JSONObject row = new JSONObject().put("id",ID).put("name","Starship")
                .put("program",new JSONArray().put(program)).put("status",new JSONObject().put("id",3))
                .put("url",Updates.endpoint(ID).replace("?mode=detailed",""));
        JSONObject page = new JSONObject().put("results",new JSONArray().put(row));
        LaunchSnapshot parsed = new Ll2Adapter().parsePage(page,1000);
        assertTrue(new StarshipAdapter(page,parsed).events.isEmpty());
        program.put("id",1);
        Event event = new StarshipAdapter(page,parsed).events.get(0);
        assertEquals(Phase.COMPLETED,event.phase);
        assertEquals(LaunchPrecision.UNKNOWN,event.precision);
        row.put("url","https://example.org");
        assertTrue(new StarshipAdapter(page,parsed).events.isEmpty());
    }
}
