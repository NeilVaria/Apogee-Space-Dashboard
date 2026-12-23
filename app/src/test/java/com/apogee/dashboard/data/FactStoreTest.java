package com.apogee.dashboard.data;

import com.apogee.dashboard.core.domain.MissionFacts.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class FactStoreTest {
    private static final String ID = "00000000-0000-0000-0000-000000000001";
    private final Evidence launch = new Evidence(ID,"source",10,9L);
    private final Evidence child = new Evidence("123","source",9,null);

    private FactBatch batch(List<Payload> payloads,Map<String,Stage> stages) {
        return new FactBatch(ID,launch,"partial","https://example.org/a",null,payloads,stages);
    }

    @Test public void onlyExplicitLinksAndStableIds() {
        Payload p = new Payload(child,ID,"Cargo",null,null);
        List<Payload> rows = new ArrayList<>(Collections.singletonList(p));
        FactBatch batch = batch(rows,null);
        rows.clear();
        assertEquals(1,batch.payloads.size());
        assertNull(batch.stages);
        assertTrue(batch(rows,null).payloads.isEmpty());
        assertThrows(UnsupportedOperationException.class,batch.payloads::clear);
        assertThrows(IllegalArgumentException.class,()->batch(Arrays.asList(p,p),null));
        assertThrows(IllegalArgumentException.class,()->batch(Collections.singletonList(
                new Payload(child,"other","Cargo",null,null)),null));
        assertThrows(IllegalArgumentException.class,()->batch(null,Collections.singletonMap(
                "stage",new Stage(child,"other","planned",Recovery.UNKNOWN,null))));
        assertThrows(IllegalArgumentException.class,()->FactBatch.validate(new Evidence("x","provider",3,4L)));
    }

    @Test public void closedSourcesNeverReadCachedData() {
        FactStore facts = new FactStore(null,null);
        assertTrue(facts.mission(ID).sections.isEmpty());
        assertTrue(facts.milestones(10).events.isEmpty());
        assertTrue(facts.fleet(10).directory("",true).isEmpty());
        RocketCatalogue rockets = new RocketCatalogue(null);
        assertTrue(rockets.search("").isEmpty());
        assertNull(rockets.detail("a"));
        assertNull(rockets.compare("a","b"));
    }

    @Test public void rejectDuplicatesBeforeOpeningDatabase() {
        Rocket rocket = new Rocket(child,"Rocket",12.0,null,null);
        assertThrows(IllegalArgumentException.class,()->new RocketCatalogue(null)
                .savePage(Arrays.asList(rocket,rocket)));
        assertThrows(IllegalArgumentException.class,()->new RocketCatalogue.Comparison(rocket,rocket));
    }
}
