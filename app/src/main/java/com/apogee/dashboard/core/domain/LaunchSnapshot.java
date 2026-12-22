package com.apogee.dashboard.core.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Immutable normalized launch snapshot matching contracts/snapshot.schema.json.
 * Explicitly records whether the payload is synthetic so fixtures can never
 * masquerade as live data.
 */
public final class LaunchSnapshot {
    public static final int SCHEMA_VERSION_1 = 1;

    private final int schemaVersion;
    private final long fetchedAtUtc;
    private final String source;
    private final boolean partial;
    private final boolean synthetic;
    private final boolean loading;
    private final String noticeBanner;
    private final String noticeLaunchId;
    private final List<Launch> launches;

    public LaunchSnapshot(
            int schemaVersion,
            long fetchedAtUtc,
            String source,
            boolean partial,
            boolean synthetic,
            boolean loading,
            String noticeBanner,
            String noticeLaunchId,
            List<Launch> launches) {
        this.schemaVersion = schemaVersion;
        this.fetchedAtUtc = fetchedAtUtc;
        this.source = source != null ? source : "LL2";
        this.partial = partial;
        this.synthetic = synthetic;
        this.loading = loading;
        this.noticeBanner = noticeBanner;
        this.noticeLaunchId = noticeLaunchId;
        this.launches = launches == null
                ? Collections.<Launch>emptyList()
                : Collections.unmodifiableList(new ArrayList<>(launches));
    }

    public static LaunchSnapshot loading(long nowUtc, boolean synthetic) {
        return new LaunchSnapshot(
                SCHEMA_VERSION_1,
                nowUtc,
                synthetic ? "SYNTHETIC" : "LL2",
                false,
                synthetic,
                true,
                null,
                null,
                Collections.<Launch>emptyList());
    }

    public static LaunchSnapshot emptyNoCache(long nowUtc) {
        return new LaunchSnapshot(
                SCHEMA_VERSION_1,
                nowUtc,
                "LL2",
                false,
                false,
                false,
                null,
                null,
                Collections.<Launch>emptyList());
    }

    public int getSchemaVersion() {
        return schemaVersion;
    }

    public long getFetchedAtUtc() {
        return fetchedAtUtc;
    }

    public String getSource() {
        return source;
    }

    public boolean isPartial() {
        return partial;
    }

    public boolean isSynthetic() {
        return synthetic;
    }

    public boolean isLoading() {
        return loading;
    }

    public String getNoticeBanner() {
        return noticeBanner;
    }

    public String getNoticeLaunchId() {
        return noticeLaunchId;
    }

    public List<Launch> getLaunches() {
        return launches;
    }

    public Launch findById(String launchId) {
        if (launchId == null) {
            return null;
        }
        for (Launch launch : launches) {
            if (launchId.equals(launch.getId())) {
                return launch;
            }
        }
        return null;
    }
}
