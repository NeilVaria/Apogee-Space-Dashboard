package com.apogee.dashboard.data;

import static org.junit.Assert.*;
import com.apogee.dashboard.core.domain.Discovery.Feed;
import org.junit.Test;

public class HostBudgetTest {
    static final class Disk implements HostBudget.Storage {
        HostBudget.State value = new HostBudget.State(0,0,0);
        boolean failRead, failWrite;
        @Override public HostBudget.State read(String key) {
            if (failRead) throw new IllegalStateException();
            return value;
        }
        @Override public boolean write(String key,HostBudget.State state) {
            if (failWrite) return false;
            value = state;
            return true;
        }
    }

    private static final long NOW = 1704067200000L;
    private static final long HOUR = 3600000L;

    @Test public void restartForwardJumpRollbackAndReboot() {
        Disk disk = new Disk();
        HostBudget first = new HostBudget(disk,() -> 1000);
        assertEquals(HostBudget.Result.RESERVED,first.reserve("restart",NOW,HOUR));
        assertEquals(HostBudget.Result.LIMITED,new HostBudget(disk,() -> 2000).reserve("restart",NOW+2*HOUR,HOUR));
        assertEquals(HostBudget.Result.LIMITED,new HostBudget(disk,() -> HOUR+1000).reserve("restart",NOW-1,HOUR));
        assertEquals(HostBudget.Result.LIMITED,new HostBudget(disk,() -> 100).reserve("restart",NOW+HOUR-1,HOUR));
        assertEquals(HostBudget.Result.RESERVED,new HostBudget(disk,() -> 100).reserve("restart",NOW+HOUR,HOUR));
    }

    @Test public void failedPersistencePreventsDispatchAndRetainsLongRetry() {
        Disk disk = new Disk();
        HostBudget gate = new HostBudget(disk,() -> 100);
        disk.failRead = true;
        assertEquals(HostBudget.Result.STORAGE_ERROR,gate.reserve("failure",NOW,HOUR));
        disk.failRead = false;
        disk.failWrite = true;
        assertEquals(HostBudget.Result.STORAGE_ERROR,gate.reserve("failure",NOW,HOUR));
        disk.failWrite = false;
        assertEquals(HostBudget.Result.RESERVED,gate.reserve("failure",NOW,HOUR));
        disk.failWrite = true;
        assertFalse(gate.retry("failure",NOW,429,"7200",HOUR));
        assertEquals(HostBudget.Result.STORAGE_ERROR,gate.reserve("failure",NOW+HOUR,HOUR));
        disk.failWrite = false;
        HostBudget recreated = new HostBudget(disk,() -> 100+HOUR);
        assertEquals(HostBudget.Result.LIMITED,recreated.reserve("failure",NOW+HOUR,HOUR));
        assertEquals(NOW+2*HOUR,disk.value.next);
    }

    @Test public void invalid429HeaderUsesReceiptTimeAndNeverShortens() {
        for (String header : new String[]{null,"","0","-1","garbage"}) {
            Disk disk = new Disk();
            HostBudget gate = new HostBudget(disk,() -> 1000);
            long day = Feed.APOD.interval;
            assertEquals(HostBudget.Result.RESERVED,gate.reserve("image",NOW,day));
            assertTrue(gate.retry("image",NOW+12000,429,header,day));
            assertEquals(NOW+12000+day,disk.value.next);
            assertTrue(gate.retry("image",NOW+13000,429,"1",day));
            assertEquals(NOW+12000+day,disk.value.next);
        }
    }

    @Test public void parallelReservationsCannotDoubleSpend() throws Exception {
        Disk disk = new Disk();
        java.util.concurrent.atomic.AtomicInteger permitted = new java.util.concurrent.atomic.AtomicInteger();
        Runnable work = () -> {
            if (new HostBudget(disk,() -> 500).reserve("parallel",NOW,HOUR)==HostBudget.Result.RESERVED)
                permitted.incrementAndGet();
        };
        Thread a = new Thread(work), b = new Thread(work);
        a.start();
        b.start();
        a.join();
        b.join();
        assertEquals(1,permitted.get());
    }

    @Test public void bothClocksMustAllowAttempt() {
        for (Feed feed : Feed.values()) {
            assertFalse(HostBudget.due(10,11,Long.MAX_VALUE,feed.interval));
            assertFalse(HostBudget.due(12,11,feed.interval-1,feed.interval));
            assertTrue(HostBudget.due(11,11,feed.interval,feed.interval));
        }
    }
}
