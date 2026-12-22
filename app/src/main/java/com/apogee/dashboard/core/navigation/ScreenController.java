package com.apogee.dashboard.core.navigation;

import android.view.ViewGroup;

/**
 * Minimal view-controller lifecycle boundary owned by MainActivity.
 */
public interface ScreenController {
    void attach(ViewGroup container);

    void detach();

    void onResume();

    void onPause();

    boolean onBackPressed();
}
