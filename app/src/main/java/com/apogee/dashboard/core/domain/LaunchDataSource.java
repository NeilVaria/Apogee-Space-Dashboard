package com.apogee.dashboard.core.domain;

/**
 * Authoritative launch data source contract connecting UI controllers to LaunchRepository
 * (or opt-in debug fixture override in DEBUG builds only).
 */
public interface LaunchDataSource {
    interface Listener {
        void onStateChanged(RepositoryState state);
    }

    RepositoryState currentState();

    LaunchSnapshot currentSnapshot();

    void onForegroundResume();

    void onForegroundPause();

    void requestRefresh();

    void setListener(Listener listener);
}
