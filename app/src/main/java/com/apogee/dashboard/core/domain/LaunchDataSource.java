package com.apogee.dashboard.core.domain;

/**
 * Minimal repository seam separating UI controllers from future B03/B04 live cache & LL2 adapter.
 */
public interface LaunchDataSource {
    interface Listener {
        void onSnapshotChanged(LaunchSnapshot snapshot);
    }

    LaunchSnapshot currentSnapshot();

    void requestRefresh();

    void setListener(Listener listener);
}
