package com.apogee.dashboard.data;

import com.apogee.dashboard.core.domain.MissionFacts.*;
import com.apogee.dashboard.core.domain.Webcast;
import com.apogee.dashboard.data.ll2.Updates;
import java.util.*;

/** Internal adapter boundary. Null collection means absent. Empty means verified empty. */
final class FactBatch {
    final Evidence launch;
    final String configuration, coverage, link;
    final List<Payload> payloads;
    final Map<String,Stage> stages;

    FactBatch(String requested, Evidence launch, String coverage, String link, String configuration,
              List<Payload> payloads, Map<String,Stage> stages) {
        Updates.endpoint(requested);
        validate(launch);
        if (!requested.equals(launch.id) || !Webcast.allowed(true,link))
            throw new IllegalArgumentException();
        this.launch = launch;
        this.coverage = text(coverage);
        this.link = link;
        this.configuration = configuration==null ? null : text(configuration);
        this.payloads = payloads==null ? null : Collections.unmodifiableList(new ArrayList<>(payloads));
        this.stages = stages==null ? null : Collections.unmodifiableMap(new LinkedHashMap<>(stages));
        if (payloads!=null) {
            Set<String> ids = new HashSet<>();
            if (payloads.size()>100) throw new IllegalArgumentException();
            for (Payload p : this.payloads) {
                validate(p.record);
                text(p.name);
                text(p.orbit);
                if (!requested.equals(p.launchId) || !ids.add(p.record.id)
                        || p.record.fetched>launch.fetched) throw new IllegalArgumentException();
            }
        }
        if (stages!=null) {
            if (stages.size()>20) throw new IllegalArgumentException();
            Set<String> boosters = new HashSet<>();
            for (Map.Entry<String,Stage> entry : this.stages.entrySet()) {
                text(entry.getKey());
                Stage s = entry.getValue();
                validate(s.booster);
                text(s.plan);
                text(s.serial);
                text(s.status);
                if (!requested.equals(s.launchId) || !boosters.add(s.booster.id)
                        || s.booster.fetched>launch.fetched) throw new IllegalArgumentException();
            }
        }
    }

    static void validate(Evidence e) {
        text(e.id);
        text(e.source);
        if (e.fetched<=0 || (e.updated!=null && e.updated>e.fetched)) throw new IllegalArgumentException();
    }

    static String text(String value) {
        if (value==null || value.trim().isEmpty() || value.length()>512 || value.indexOf(0)>=0)
            throw new IllegalArgumentException();
        return value;
    }
}
