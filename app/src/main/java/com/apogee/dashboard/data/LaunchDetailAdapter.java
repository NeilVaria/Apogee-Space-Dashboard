package com.apogee.dashboard.data;

import com.apogee.dashboard.core.domain.Iso8601Parser;
import com.apogee.dashboard.core.domain.MissionFacts.*;
import com.apogee.dashboard.data.ll2.ConfigurationAdapter;
import com.apogee.dashboard.data.ll2.Updates;
import com.apogee.dashboard.data.ll2.StageAdapter;
import java.util.*;
import org.json.*;

/** LL2 2.3.0 detailed launch. Never infer payloads from spacecraft or mission names. */
final class LaunchDetailAdapter {
    final Rocket configuration;
    final FactBatch facts;

    LaunchDetailAdapter(String id, JSONObject row, long fetched, boolean configs, boolean launchers)
            throws JSONException {
        if (!id.equals(row.opt("id")) || !"detailed".equals(row.opt("response_mode")))
            throw new JSONException("Unexpected launch detail");
        Long updated = Iso8601Parser.parseUtcMillis(row.optString("last_updated",""));
        if (!row.isNull("last_updated") && updated==null) throw new JSONException("Invalid update time");
        JSONObject rocket = row.getJSONObject("rocket");
        Rocket config = null;
        if (configs && rocket.optJSONObject("configuration")!=null) {
            try {
                config = ConfigurationAdapter.parse(rocket.getJSONObject("configuration"),fetched,true);
            } catch (JSONException | IllegalArgumentException invalid) {
                // A malformed optional configuration must not discard the launch's stage evidence.
            }
        }
        configuration = config;
        // No positive payload association has been observed yet.
        JSONArray loads = rocket.optJSONArray("payloads");
        JSONArray stages = rocket.optJSONArray("launcher_stage");
        facts = new FactBatch(id,new Evidence(id,"LL2 2.3.0",fetched,updated),
                "One detailed launch",Updates.endpoint(id),
                configuration==null ? null : configuration.configuration.id,
                loads!=null && loads.length()==0 ? Collections.emptyList() : null,
                launchers ? StageAdapter.parse(id,stages,fetched) : null);
    }
}
