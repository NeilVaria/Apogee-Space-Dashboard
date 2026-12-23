package com.apogee.dashboard.data.cache;

import com.apogee.dashboard.core.domain.LaunchSnapshot;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import org.json.JSONException;

/**
 * Atomic internal-storage JSON cache implementing temp + fsync + rename (ADR-002).
 * Never overwrites or corrupts the previous good snapshot if serialization or I/O fails.
 */
public final class AtomicSnapshotStore implements SnapshotStore {
    public static final String DEFAULT_FILENAME = "apogee_snapshot_v1.json";

    private final File targetFile;
    private final File tempFile;

    public AtomicSnapshotStore(File directory) {
        this(directory, DEFAULT_FILENAME);
    }

    public AtomicSnapshotStore(File directory, String filename) {
        this.targetFile = new File(directory, filename);
        this.tempFile = new File(directory, filename + ".tmp");
    }

    @Override
    public synchronized LaunchSnapshot readLastGood() {
        if (!targetFile.isFile()) {
            return null;
        }
        long len = targetFile.length();
        if (len <= 0L || len > SnapshotJsonCodec.MAX_CACHE_BYTES) {
            return null;
        }
        try {
            byte[] bytes = readBounded(targetFile);
            return SnapshotJsonCodec.decodeFromUtf8Bytes(bytes);
        } catch (IOException ex) {
            return null;
        }
    }

    @Override
    public synchronized void writeAtomic(LaunchSnapshot snapshot) throws IOException {
        final byte[] encoded;
        try {
            encoded = SnapshotJsonCodec.encodeToUtf8Bytes(snapshot);
        } catch (JSONException | RuntimeException ex) {
            throw new IOException("Failed to serialize normalized snapshot", ex);
        }

        File parent = targetFile.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs() && !parent.exists()) {
            throw new IOException("Unable to create cache directory: " + parent);
        }

        FileOutputStream fos = null;
        boolean success = false;
        try {
            fos = new FileOutputStream(tempFile, false);
            fos.write(encoded);
            fos.flush();
            fos.getFD().sync();
            fos.close();
            fos = null;

            replaceTarget(tempFile, targetFile);
            success = true;
        } finally {
            if (fos != null) {
                try {
                    fos.close();
                } catch (IOException ignored) {
                }
            }
            if (!success && tempFile.exists()) {
                // Clean up abandoned temp file without touching existing targetFile.
                //noinspection ResultOfMethodCallIgnored
                tempFile.delete();
            }
        }
    }

    private static void replaceTarget(File sourceTemp, File target) throws IOException {
        if (sourceTemp.renameTo(target)) {
            return;
        }
        // On Windows JVM tests, File.renameTo fails when target exists; use backup swap.
        File backup = new File(target.getParentFile(), target.getName() + ".bak");
        if (backup.exists()) {
            //noinspection ResultOfMethodCallIgnored
            backup.delete();
        }
        boolean backedUp = target.exists() && target.renameTo(backup);
        if (sourceTemp.renameTo(target)) {
            if (backedUp) {
                //noinspection ResultOfMethodCallIgnored
                backup.delete();
            }
            return;
        }
        if (backedUp) {
            // Restore previous good file if rename failed.
            //noinspection ResultOfMethodCallIgnored
            backup.renameTo(target);
        }
        throw new IOException("Atomic rename failed for snapshot cache");
    }

    private static byte[] readBounded(File file) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int total = 0;
        try (FileInputStream fis = new FileInputStream(file)) {
            int n;
            while ((n = fis.read(buf)) != -1) {
                total += n;
                if (total > SnapshotJsonCodec.MAX_CACHE_BYTES) {
                    throw new IOException("Cache file exceeds 1 MiB cap");
                }
                out.write(buf, 0, n);
            }
        }
        return out.toByteArray();
    }
}
