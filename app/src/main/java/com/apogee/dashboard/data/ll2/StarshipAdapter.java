package com.apogee.dashboard.data.ll2;

import com.apogee.dashboard.core.domain.*;
import com.apogee.dashboard.core.domain.MissionFacts.*;
import java.util.*;
import org.json.*;

/** Only confirmed program associations on the previous-launch feed. */
public final class StarshipAdapter {
    public final List<Event> events;
    public final Map<String,String> links;

    public StarshipAdapter(JSONObject page,LaunchSnapshot history) throws JSONException {
        JSONArray rows = page.getJSONArray("results");
        List<Event> items = new ArrayList<>();
        Map<String,String> sources = new LinkedHashMap<>();
        for (int i=0;i<rows.length();i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row==null) continue;
            Launch launch = history.findById(row.optString("id",""));
            JSONArray programs = row.optJSONArray("program");
            if (launch==null || programs==null) continue;
            boolean matched = false;
            for (int k=0;k<programs.length();k++) {
                JSONObject p = programs.optJSONObject(k);
                if (p!=null && "1".equals(p.optString("id","")) && "SpaceX Starship".equals(p.opt("name")))
                    matched = true;
            }
            if (!matched) continue;
            String url = Updates.endpoint(launch.getId()).replace("?mode=detailed","");
            if (!url.equals(row.opt("url"))) continue;
            String id = "LL2:launch:"+launch.getId();
            if (sources.containsKey(id)) throw new JSONException("Repeated Starship launch");
            long fetched = history.getFetchedAtUtc();
            Long updated = launch.getSourceUpdatedUtc();
            if (updated!=null && updated>fetched) continue;
            Phase phase = Phase.UNKNOWN;
            switch (launch.getStatus()) {
                case SUCCESS: case FAILURE: case PARTIAL_FAILURE: phase = Phase.COMPLETED; break;
                case SCHEDULED: case TENTATIVE: phase = Phase.PLANNED; break;
                default: break;
            }
            items.add(new Event(new Evidence(id,"LL2 2.3.0 previous launches",fetched,updated),
                    launch.getName()+" · "+launch.getStatus().name(),phase,launch.getNetUtc(),launch.getPrecision()));
            sources.put(id,url);
        }
        events = Collections.unmodifiableList(items);
        links = Collections.unmodifiableMap(sources);
    }
}
