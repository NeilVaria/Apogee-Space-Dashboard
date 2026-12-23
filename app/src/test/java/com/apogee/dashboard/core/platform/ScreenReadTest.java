package com.apogee.dashboard.core.platform;

import org.junit.Test;
import static org.junit.Assert.*;

public class ScreenReadTest {
    @Test public void pauseCancelsDispatchAndResumesOnlyAnInterruptedReadOnce() {
        ScreenRead reads = new ScreenRead();
        int initial = reads.begin();
        reads.pause();
        assertFalse(reads.current(initial));
        reads.complete(initial);
        reads.pause();
        assertTrue(reads.resumeCache());
        assertFalse(reads.resumeCache());
        int cached = reads.begin();
        reads.complete(cached);
        reads.pause();
        assertFalse(reads.resumeCache());
    }

    @Test public void navigationAndNewSelectionInvalidateOldRequests() {
        ScreenRead reads = new ScreenRead();
        int old = reads.begin();
        int latest = reads.begin();
        assertFalse(reads.current(old));
        reads.complete(old);
        assertTrue(reads.current(latest));
        reads.pause();
        assertTrue(reads.resumeCache());
        int leaving = reads.begin();
        reads.cancel();
        assertFalse(reads.current(leaving));
        assertFalse(reads.resumeCache());
    }
}
