package com.apogee.dashboard.data;

import com.apogee.dashboard.core.domain.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import static com.apogee.dashboard.data.AlarmWork.*;
import static org.junit.Assert.*;
import org.junit.Test;

public class AlarmWorkTest {
    private static final long NET = 10000000;
    private static final long DUE = NET-MissionPolicy.LEAD;
    private Launch launch(long net,LaunchStatus status) {
        return new Launch("id","Synthetic",null,null,null,null,null,null,null,net,null,null,null,
                LaunchPrecision.EXACT,status,null);
    }

    @Test public void coldStartupAndDuplicateDelivery() {
        Launch l = launch(NET,LaunchStatus.SCHEDULED);
        assertEquals(Action.ARM,decide(l,0,DUE-1,-1,-1,true,false));
        assertEquals(Action.RECOVER,decide(l,0,DUE,NET,-1,true,false));
        assertEquals(Action.DELIVER,decide(l,0,DUE,NET,-1,true,true));
        for (boolean fired : new boolean[]{false,true})
            assertEquals(Action.CANCEL,decide(l,0,DUE+1,NET,NET,true,fired));
        assertEquals(Action.CANCEL,decide(l,0,DUE,-1,-1,true,true));
        assertEquals(Action.CANCEL,decide(l,0,NET,NET,-1,true,true));
        assertEquals(Action.CANCEL,decide(l,0,DUE,NET,-1,false,true));
    }

    @Test public void staleRebootAndReschedule() {
        Launch l = launch(NET,LaunchStatus.SCHEDULED);
        assertEquals(Action.ARM,decide(l,1800001,DUE-1,NET,-1,true,false));
        assertEquals(Action.CANCEL,decide(l,1800001,DUE-1,-1,-1,true,false));
        assertEquals(Action.CANCEL,decide(l,86400001,DUE,NET,-1,true,true));
        assertEquals(Action.CANCEL,decide(l,-60001,DUE,NET,-1,true,true));
        assertEquals(Action.ARM,decide(launch(NET+5000,LaunchStatus.SCHEDULED),0,DUE,NET,NET,true,true));
        assertEquals(Action.CANCEL,decide(launch(NET-5000,LaunchStatus.SCHEDULED),0,DUE,NET,-1,true,true));
        for (LaunchStatus status : new LaunchStatus[]{LaunchStatus.HOLD,LaunchStatus.SCRUBBED,LaunchStatus.CANCELLED})
            assertEquals(Action.CANCEL,decide(launch(NET,status),0,DUE,NET,-1,true,true));
        assertEquals(Action.CANCEL,decide(null,0,DUE,NET,-1,true,true));
    }

    @Test public void noDeliveryBeforeDurableClaim() {
        StringBuilder order = new StringBuilder();
        try {
            afterCommit(() -> false,() -> order.append("sent"));
            fail();
        } catch (IllegalStateException expected) {
            assertEquals(0,order.length());
        }
        afterCommit(() -> { order.append("commit"); return true; },() -> order.append("-sent"));
        assertEquals("commit-sent",order.toString());
    }

    @Test public void receiverFinishesOnceEvenOnRejectionOrFailure() {
        AtomicInteger completed = new AtomicInteger();
        submit(Runnable::run,() -> {},completed::incrementAndGet);
        assertEquals(1,completed.get());
        try {
            submit(task -> { throw new RejectedExecutionException(); },() -> fail(),completed::incrementAndGet);
            fail();
        } catch (RejectedExecutionException expected) { assertEquals(2,completed.get()); }
        try {
            submit(Runnable::run,() -> { throw new IllegalStateException(); },completed::incrementAndGet);
            fail();
        } catch (IllegalStateException expected) { assertEquals(3,completed.get()); }
    }
}
