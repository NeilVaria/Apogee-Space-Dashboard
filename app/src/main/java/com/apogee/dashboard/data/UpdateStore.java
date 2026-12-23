package com.apogee.dashboard.data;
import com.apogee.dashboard.core.flags.FeatureFlags;
import com.apogee.dashboard.core.flags.FeatureFlags.Source;


import com.apogee.dashboard.core.domain.LaunchSnapshot;
import com.apogee.dashboard.data.network.*;
import org.json.*;

public final class UpdateStore {
    private final LaunchDetailStore details;

    public UpdateStore(MissionArchive archive, RefreshPolicy budget, HttpTransport http) {
        this(new LaunchDetailStore(archive,budget,http));
    }

    public UpdateStore(LaunchDetailStore details) { this.details = details; }

    public static final class Page {
        public final long fetched;
        public final JSONArray rows;
        public final String webcast;
        Page(long fetched,JSONArray rows,String webcast) {
            this.fetched = fetched;
            this.rows = rows;
            this.webcast = webcast;
        }
    }

    public Page read(String id) throws JSONException {
        return details.read(id,null);
    }

    public Page read(String id,Source section) throws JSONException {
        return details.read(id,section);
    }

    public String refresh(String id,LaunchSnapshot upcoming,HistoryStore.Screen screen) throws JSONException {
        // Legacy caller does not identify its section. Require both permissions.
        if (!FeatureFlags.permits(Source.TIMELINE) || !FeatureFlags.permits(Source.WEBCAST))
            return "Detail refresh disabled";
        return refresh(id,upcoming,screen,Source.TIMELINE);
    }

    public String refresh(String id,LaunchSnapshot upcoming,HistoryStore.Screen screen,Source section) throws JSONException {
        return details.refresh(id,upcoming,screen,section);
    }
}
