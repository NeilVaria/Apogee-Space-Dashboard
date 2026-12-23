package com.apogee.dashboard.core.domain;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.Collections;

public class MissionPolicyTest {
    private Launch mission(long net, LaunchStatus status) {
        return new Launch("one","Mission",null,null,null,null,null,null,null,net,5000L,9000L,
                null,LaunchPrecision.EXACT,status,null);
    }
    @Test public void staleAndMissingSuppression() {
        Launch l = mission(4000000,LaunchStatus.SCHEDULED);
        assertTrue(MissionPolicy.canAlert(l,1800000,1000,false));
        assertFalse(MissionPolicy.canAlert(l,1800001,1000,false));
        assertTrue(MissionPolicy.canAlert(l,86400000,1000,true));
        assertFalse(MissionPolicy.canAlert(l,86400001,1000,true));
        assertFalse(MissionPolicy.canAlert(l,-60001,1000,true));
        assertFalse(MissionPolicy.canAlert(null,0,1000,true));
        assertFalse(MissionPolicy.canAlert(l,0,4000000,true));
        assertFalse(MissionPolicy.canAlert(mission(4000000,LaunchStatus.HOLD),0,1000,true));
    }
    @Test public void windowsUseOwnTimes() {
        Launch l = mission(7000,LaunchStatus.SCHEDULED);
        DashboardEvaluation e = LaunchSelector.evaluate(new LaunchSnapshot(1,1000,"LL2",false,true,
                false,null,null,Collections.singletonList(l)),1000);
        assertEquals("Window opens in 00:00:04",MissionPolicy.window(l,e,1000,false));
        assertEquals("Window closes in 00:00:04",MissionPolicy.window(l,e,5000,false));
        assertEquals("",MissionPolicy.window(l,e,9000,false));
        assertEquals("",MissionPolicy.window(l,e,1000,true));
    }
    @Test public void observationRequiresPreviousData() {
        Launch l = mission(7000,LaunchStatus.SCHEDULED);
        assertFalse(MissionPolicy.changed(null,l));
        assertFalse(MissionPolicy.changed(l,l));
        assertTrue(MissionPolicy.changed(l,mission(8000,LaunchStatus.SCHEDULED)));
        assertTrue(MissionPolicy.changed(l,mission(7000,LaunchStatus.HOLD)));
    }
}
