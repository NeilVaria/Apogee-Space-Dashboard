package com.apogee.dashboard.core.domain;

import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;

public class ScheduleTest {
    private Launch launch(String name, long day, LaunchPrecision precision) {
        return new Launch(name,name,"SpaceX","Falcon",null,"Cape Canaveral, FL, USA",
                null,null,null,day * 86400000L,null,null,null,precision,LaunchStatus.SCHEDULED,null);
    }
    @Test public void combinesFiltersAndPreservesUnknownLocations() {
        assertEquals("",Schedule.country("Unknown"));
        assertEquals("",Schedule.country("Pad, Unknown"));
        assertEquals("United States",Schedule.country("Cape Canaveral, FL, USA"));
        LaunchSnapshot s = new LaunchSnapshot(1,0,"LL2",false,true,false,null,null,
                Arrays.asList(launch("A",1,LaunchPrecision.EXACT)));
        RepositoryState raw = RepositoryState.fromSnapshotOnly(s);
        assertEquals(1,DisplayPolicy.filter(raw,"SpaceX","Falcon","United States").getSnapshot().getLaunches().size());
        assertTrue(DisplayPolicy.filter(raw,"SpaceX","Falcon","India").getSnapshot().getLaunches().isEmpty());
        assertTrue(DisplayPolicy.filter(raw,"SpaceX","Atlas","").getSnapshot().getLaunches().isEmpty());
    }
    @Test public void excludesFarBoundaryAndUnplacedTimes() {
        LaunchSnapshot s = new LaunchSnapshot(1,0,"LL2",false,true,false,null,null,
                Arrays.asList(launch("A",1,LaunchPrecision.EXACT),launch("B",7,LaunchPrecision.DAY),
                        launch("C",30,LaunchPrecision.EXACT),launch("D",2,LaunchPrecision.MONTH)));
        String text = Schedule.overview(s,0);
        assertTrue(text.contains("7 days  1 / 0"));
        assertTrue(text.contains("30 days  1 / 1"));
        assertTrue(text.contains("Unplaced  1"));
    }
}
