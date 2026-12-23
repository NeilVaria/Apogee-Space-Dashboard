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
        public final long fetched,timelineFetched,webcastFetched;
        public final JSONArray rows;
        public final String webcast;
        Page(long fetched,JSONArray rows,String webcast) {
            this(fetched,rows,webcast,fetched,0);
        }
        Page(long fetched,JSONArray rows,String webcast,long timelineFetched,long webcastFetched) {
            this.timelineFetched = timelineFetched;
            this.webcastFetched = webcastFetched;
            this.fetched = fetched;
            this.rows = rows;
            this.webcast = webcast;
        }
    }

    public static final class Comment {
        public final long created;
        public final String text,url;
        Comment(JSONArray row) throws JSONException {
            created = row.getLong(0);
            text = row.getString(1);
            String link = row.optString(2,"");
            url = com.apogee.dashboard.core.domain.Webcast.allowed(true,link) ? link : "";
        }
    }

    public static final class Timeline {
        public final long fetched;
        public final java.util.List<Comment> rows;
        Timeline(Page page) throws JSONException {
            fetched = page.timelineFetched;
            java.util.List<Comment> result = new java.util.ArrayList<>();
            if (page.rows.length()>50) throw new JSONException("Unbounded timeline");
            for (int i=0;i<page.rows.length();i++) result.add(new Comment(page.rows.getJSONArray(i)));
            rows = java.util.Collections.unmodifiableList(result);
        }
    }

    public Timeline timeline(String id) throws JSONException {
        return new Timeline(read(id,Source.TIMELINE));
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
