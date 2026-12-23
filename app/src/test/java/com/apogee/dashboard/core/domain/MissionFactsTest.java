package com.apogee.dashboard.core.domain;

import static com.apogee.dashboard.core.domain.MissionFacts.*;
import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

public class MissionFactsTest {
    private Evidence record(String id) { return new Evidence(id,"Synthetic",10,null); }
    private Launch flight(String id,long net) {
        return new Launch(id,id,"SpaceX","Falcon 9",null,null,null,null,null,net,null,null,null,
                LaunchPrecision.EXACT,LaunchStatus.SUCCESS,null);
    }

    @Test public void partialCoverageKeepsObservationAndCalculationTimesDistinct() {
        Launch unknown = new Launch("u","u","SpaceX","Falcon 9",null,null,null,null,null,null,null,null,null,
                LaunchPrecision.UNKNOWN,LaunchStatus.FAILURE,null);
        Fleet fleet = new Fleet(Arrays.asList(unknown,flight("a",20),flight("b",10)),
                Collections.singletonList(new Stage(record("b"),"a",null,null,null)),100,50L);
        assertEquals(Long.valueOf(50),fleet.oldestCheckUtc);
        assertEquals(Long.valueOf(10),fleet.firstNetUtc);
        assertEquals(Long.valueOf(20),fleet.lastNetUtc);
        assertEquals(1,fleet.withoutExactNet);
        assertEquals(1,fleet.withoutDocumentedCount);
        assertEquals(2,fleet.times(1970).size());
        assertTrue(fleet.directory("",true).isEmpty());
    }

    @Test public void unknownPayloadAndRecoveryStayUnknown() {
        Payload p = new Payload(record("P"),null,null,Double.NaN);
        assertNull(p.kilograms);
        assertEquals("Unknown",p.orbit);
        assertEquals(Recovery.UNKNOWN,new Stage(record("B"),"L","sea",null,null).outcome);
    }

    @Test public void chronologicalMilestonesNeverInferCompletion() {
        List<Event> events = new ArrayList<>();
        events.add(new Event(record("test"),"test",Phase.PLANNED,null,LaunchPrecision.EXACT));
        events.add(new Event(record("b"),"b",null,22L,LaunchPrecision.DAY));
        events.add(new Event(record("a"),"a",Phase.PLANNED,11L,LaunchPrecision.EXACT));
        List<Event> timeline = MissionFacts.timeline(events);
        assertEquals("a",timeline.get(0).text);
        assertEquals(Phase.PLANNED,timeline.get(0).phase);
        assertEquals(LaunchPrecision.UNKNOWN,timeline.get(2).precision);
        assertEquals(50,MissionFacts.timeline(Collections.nCopies(80,events.get(1))).size());
    }

    @Test public void fleetRejectsOrphansAndDeduplicates() {
        Stage b = new Stage(record("B"),"L","sea",null,5);
        Stage a = new Stage(record("A"),"K","land",null,5);
        Stage unknown = new Stage(record("C"),"L",null,null,null);
        Stage orphan = new Stage(record("D"),"X",null,null,99);
        Fleet fleet = new Fleet(Arrays.asList(flight("L",0),flight("L",0),flight("K",86400000L)),
                Arrays.asList(b,b,a,unknown,orphan),90000000);
        assertEquals(1,fleet.flights("B").size());
        assertEquals(3,fleet.directory("",false).size());
        assertEquals(2,fleet.directory("",true).size());
        assertEquals("A",fleet.directory("",true).get(0).booster.id);
        assertEquals(1.0,fleet.meanIntervalDays(1970),0);
        assertNull(fleet.meanIntervalDays(2000));
    }

    @Test public void scopedFleetRejectsWrongFamilyAndFutureEvidence() {
        Launch heavy = new Launch("H","Heavy","SpaceX","Falcon Heavy",null,null,null,null,null,1L,
                null,null,null,LaunchPrecision.EXACT,LaunchStatus.SUCCESS,null);
        Stage serial = new Stage(record("42"),"L","drone ship",Recovery.UNKNOWN,4,"B1001","active",true);
        Stage tied = new Stage(record("43"),"L","land",Recovery.FAILURE,4);
        Stage heavyStage = new Stage(record("44"),"H","land",Recovery.SUCCESS,10);
        Stage future = new Stage(new Evidence("45","Synthetic",101,null),"L",null,null,100);
        Fleet fleet = new Fleet(Arrays.asList(flight("L",0),heavy,flight("future",101)),
                Arrays.asList(serial,tied,heavyStage,future),100);
        assertEquals(2,fleet.directory("",false).size());
        assertEquals(serial,fleet.directory("b100",false).get(0));
        assertEquals(2,fleet.times(1970).size());
        assertTrue(FactRows.leaderboard(fleet).get(2).startsWith("#1"));
        assertTrue(FactRows.statistics(fleet,1970).contains("Partial cache"));
        assertTrue(FactRows.stage(serial).contains("outcome · UNKNOWN"));
        assertTrue(FactRows.stage(serial).contains("drone ship"));
    }

    @Test public void comparisonAndMilestonesRespectUncertainty() {
        Rocket a = new Rocket(record("A"),"A",50.0,"unknown",20.0);
        Rocket b = new Rocket(record("B"),"B",40.0,"unknown",30.0);
        assertFalse(a.comparablePayload(b));
        assertTrue(FactRows.comparison(a,b).contains("differ"));
        assertTrue(FactRows.comparison(a,a).contains("different configurations"));
        assertTrue(FactRows.payload(null).contains("unknown"));
        String milestone = FactRows.milestone(new Event(record("test"),"Test",Phase.PLANNED,0L,LaunchPrecision.YEAR));
        assertTrue(milestone.startsWith("1970") && milestone.contains("PLANNED"));
    }

    @Test public void fleetCapRetainsRecentBoosterHistory() {
        List<Stage> stages = new ArrayList<>();
        for (int i=0;i<=100;i++) stages.add(new Stage(new Evidence("b"+i,"Test",i,null),"L",null,null,i));
        stages.add(new Stage(new Evidence("b100","Test",0,null),"K",null,null,0));
        Fleet fleet = new Fleet(Arrays.asList(flight("L",0),flight("K",1)),stages,101);
        assertEquals(100,fleet.directory("",false).size());
        assertTrue(fleet.flights("b0").isEmpty());
        assertEquals(2,fleet.flights("b100").size());
        assertEquals("b100",fleet.directory("",true).get(0).booster.id);
    }

    @Test public void equivalentUnitsAndProportionalScale() {
        Rocket a = new Rocket(record("a"),"A",60.0,"LEO",500.0);
        Rocket b = new Rocket(record("b"),"B",90.0,"GTO",500.0);
        assertFalse(a.comparablePayload(b));
        assertArrayEquals(new double[]{200,300},a.bars(b,300),0.0001);
        assertEquals(0,new Rocket(record("c"),"C",null,null,null).bars(a,200).length);
    }
}
