package com.apogee.dashboard.data.cache;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchPrecision;
import com.apogee.dashboard.core.domain.LaunchSnapshot;
import com.apogee.dashboard.core.domain.LaunchStatus;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * B04 regression tests for atomic JSON cache persistence, corruption recovery,
 * schema version safety, and synthetic-write rejection (T07).
 */
public final class AtomicSnapshotStoreTest {
    @Rule
    public final TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void roundTripsNormalizedSnapshotAndValidEmptyList() throws Exception {
        File dir = tempFolder.newFolder("cache-rt");
        AtomicSnapshotStore store = new AtomicSnapshotStore(dir);
        assertNull(store.readLastGood());

        Launch launch = new Launch(
                "ll2-101",
                "Falcon 9 | Example",
                "SpaceX",
                "Falcon 9 Block 5",
                "SLC-40",
                "Cape Canaveral, FL",
                "Example Mission",
                "Mission description.",
                "LEO",
                1_798_048_800_000L,
                1_798_048_800_000L,
                1_798_051_500_000L,
                1_798_040_000_000L,
                LaunchPrecision.EXACT,
                LaunchStatus.SCHEDULED,
                "Go for Launch");
        LaunchSnapshot original = new LaunchSnapshot(
                1, 1_798_042_000_000L, "LL2", false, false, false, null, null,
                Collections.singletonList(launch));

        store.writeAtomic(original);
        LaunchSnapshot restored = store.readLastGood();

        assertNotNull(restored);
        assertEquals(1, restored.getSchemaVersion());
        assertEquals(1_798_042_000_000L, restored.getFetchedAtUtc());
        assertFalse(restored.isSynthetic());
        assertEquals(1, restored.getLaunches().size());
        Launch r = restored.getLaunches().get(0);
        assertEquals("ll2-101", r.getId());
        assertEquals("SpaceX", r.getProvider());
        assertEquals(LaunchPrecision.EXACT, r.getPrecision());
        assertEquals(LaunchStatus.SCHEDULED, r.getStatus());
        assertEquals(Long.valueOf(1_798_051_500_000L), r.getWindowEndUtc());

        // Valid empty list also persists cleanly
        LaunchSnapshot empty = new LaunchSnapshot(
                1, 1_798_043_000_000L, "LL2", false, false, false, null, null,
                Collections.<Launch>emptyList());
        store.writeAtomic(empty);
        LaunchSnapshot restoredEmpty = store.readLastGood();
        assertNotNull(restoredEmpty);
        assertTrue(restoredEmpty.getLaunches().isEmpty());
    }

    @Test
    public void failedOrSyntheticWritePreservesExistingGoodCache() throws Exception {
        File dir = tempFolder.newFolder("cache-preserve");
        AtomicSnapshotStore store = new AtomicSnapshotStore(dir);

        Launch launch = new Launch(
                "good-1", "Good Mission", "SpaceX", "Falcon 9", null, null,
                null, null, null, 1_798_048_800_000L, null, null, null,
                LaunchPrecision.EXACT, LaunchStatus.SCHEDULED, null);
        LaunchSnapshot good = new LaunchSnapshot(
                1, 1_798_042_000_000L, "LL2", false, false, false, null, null,
                Collections.singletonList(launch));
        store.writeAtomic(good);

        LaunchSnapshot synthetic = new LaunchSnapshot(
                1, 1_798_049_000_000L, "SYNTHETIC", false, true, false, null, null,
                Collections.singletonList(launch));
        try {
            store.writeAtomic(synthetic);
            fail("Synthetic snapshot must never be persisted to production cache");
        } catch (IOException expected) {
            // Expected
        }

        LaunchSnapshot stillGood = store.readLastGood();
        assertNotNull(stillGood);
        assertEquals("good-1", stillGood.getLaunches().get(0).getId());
        assertEquals(1_798_042_000_000L, stillGood.getFetchedAtUtc());
    }

    @Test
    public void recoversSafelyFromCorruptIncompatibleOrOversizedCache() throws Exception {
        File dir = tempFolder.newFolder("cache-corrupt");
        File target = new File(dir, AtomicSnapshotStore.DEFAULT_FILENAME);
        AtomicSnapshotStore store = new AtomicSnapshotStore(dir);

        writeRaw(target, "{corrupt json!!!");
        assertNull(store.readLastGood());

        writeRaw(target, "{\"schemaVersion\":99,\"fetchedAtUtc\":1000,\"source\":\"LL2\",\"partial\":false,\"launches\":[]}");
        assertNull(store.readLastGood());

        writeRaw(target, "{\"schemaVersion\":1,\"fetchedAtUtc\":1000,\"source\":\"LL2\",\"partial\":false,"
                + "\"launches\":[{\"id\":\"x\",\"name\":\"Inverted\",\"precision\":\"EXACT\","
                + "\"status\":\"SCHEDULED\",\"windowStartUtc\":2000,\"windowEndUtc\":1000}]}");
        assertNull(store.readLastGood());
    }

    private static void writeRaw(File target, String content) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(target, false)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
        }
    }
}
