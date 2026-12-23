package com.apogee.dashboard.core.platform;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;

/**
 * Advisory network-availability check using ACCESS_NETWORK_STATE (API 22 compatible).
 */
public interface NetworkAdvisory {
    boolean isNetworkLikelyAvailable();

    final class Android implements NetworkAdvisory {
        private final Context appContext;

        public Android(Context context) {
            this.appContext = context.getApplicationContext();
        }

        @Override
        @SuppressWarnings("deprecation")
        public boolean isNetworkLikelyAvailable() {
            ConnectivityManager cm = (ConnectivityManager) appContext.getSystemService(
                    Context.CONNECTIVITY_SERVICE);
            if (cm == null) {
                return true;
            }
            NetworkInfo active = cm.getActiveNetworkInfo();
            return active != null && active.isConnected();
        }
    }
}
