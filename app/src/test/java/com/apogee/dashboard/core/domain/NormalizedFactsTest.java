package com.apogee.dashboard.core.domain;

import java.io.*;
import java.util.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.apogee.dashboard.core.domain.MissionFacts.*;

public class NormalizedFactsTest {
    private JSONObject fixture() throws Exception {
        try (InputStream stream = getClass().getResourceAsStream("/expansion/normalized-facts.json");
             Scanner scanner = new Scanner(Objects.requireNonNull(stream),"UTF-8")) {
            JSONObject root = new JSONObject(scanner.useDelimiter("\\A").next());
            assertTrue(root.getBoolean("synthetic"));
            assertEquals("normalized-test-input-v1",root.getString("format"));
            return root;
        }
    }

    @Test public void noPayloadLeaksAcrossMissions() throws Exception {
        JSONObject input = fixture();
        JSONArray rows = input.getJSONArray("payloads");
        List<Payload> all = new ArrayList<>();
        for (int i=0;i<rows.length();i++) {
            JSONArray row = rows.getJSONArray(i);
            Evidence evidence = new Evidence(row.getString(0),"Synthetic",input.getLong("asOf"),null);
            all.add(new Payload(evidence,row.isNull(1) ? null : row.getString(1),row.getString(2),
                    null,kilograms(row.getDouble(3),row.getString(4))));
        }
        List<Payload> result = payloadsFor(input.getString("launchId"),all);
        assertEquals(2,result.size());
        assertEquals("Orbiter",result.get(0).name);
        assertEquals(1250,result.get(0).kilograms,0);
        assertNull(result.get(1).kilograms);
        assertTrue(payloadsFor("absent",all).isEmpty());
        assertEquals(10,metres(10.0,"m"),0);
        assertNull(metres(10.0,"ft"));
        assertNull(kilograms(Double.MAX_VALUE,"t"));
    }

    @Test public void recoveryRequiresExplicitAttemptEvidence() throws Exception {
        JSONArray cases = fixture().getJSONArray("recoveryCases");
        assertEquals(9,cases.length());
        for (int i=0;i<cases.length();i++) {
            JSONArray row = cases.getJSONArray(i);
            assertEquals(row.getString(2),recovery(row.isNull(0) ? null : row.getBoolean(0),
                    row.isNull(1) ? null : row.getBoolean(1)).name());
        }
    }

    private Event event(String id,long fetched,Long updated) {
        return new Event(new Evidence(id,"Synthetic",fetched,updated),"Test",Phase.PLANNED,500L,LaunchPrecision.DAY);
    }

    @Test public void latestRevisionWinsBeforeTrimming() {
        Event revised = event("event:A",20,19L);
        List<Event> page = new ArrayList<>(Collections.nCopies(80,event("event:A",30,10L)));
        page.add(revised);
        page.add(event("event:A",40,null));
        page.add(event("launch:A",15,11L));
        page.add(event("event:B",60,55L));
        page.add(event("event:C",25,55L));
        for (int i=0;i<2;i++) {
            List<Event> selected = milestones(page,50);
            assertEquals(2,selected.size());
            assertSame(revised,selected.get(0));
            assertEquals("launch:A",selected.get(1).record.id);
            Collections.reverse(page);
        }
    }
}
