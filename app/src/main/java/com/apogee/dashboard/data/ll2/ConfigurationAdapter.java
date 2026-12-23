package com.apogee.dashboard.data.ll2;

import com.apogee.dashboard.core.domain.MissionFacts.*;
import java.util.*;
import org.json.*;

/** LL2 2.3.0. Normal catalogue records carry labels only. */
public final class ConfigurationAdapter {
    private ConfigurationAdapter() {}

    public static String endpoint(int page) {
        if (page<0 || page>=5) throw new IllegalArgumentException();
        return "https://ll.thespacedevs.com/2.3.0/launcher_configurations/?mode=detailed&limit=20&offset="+(20*page);
    }

    private static Double positive(JSONObject row,String field) throws JSONException {
        if (row.isNull(field)) return null;
        if (!(row.opt(field) instanceof Number)) throw new JSONException("Invalid dimension");
        double value = row.getDouble(field);
        return value>0 && !Double.isInfinite(value) ? value : null;
    }

    public static Rocket parse(JSONObject row,long fetched,boolean detailed) throws JSONException {
        if (!(detailed ? "detailed" : "normal").equals(row.opt("response_mode"))
                || !(row.opt("id") instanceof Number) || !String.valueOf(row.opt("id")).matches("[1-9][0-9]{0,17}")
                || !(row.opt("full_name") instanceof String)
                || !(row.opt("is_placeholder") instanceof Boolean))
            throw new JSONException("Unexpected configuration");
        if (row.getBoolean("is_placeholder")) return null;
        Evidence e = new Evidence(String.valueOf(row.opt("id")),"LL2 2.3.0",fetched,null);
        Object active = row.opt("active");
        String state = Boolean.TRUE.equals(active) ? "Active" : Boolean.FALSE.equals(active) ? "Inactive" : null;
        // Orbit parameters and vehicle assumptions are missing, so no equivalent-load claim.
        Double length = detailed ? positive(row,"length") : null;
        // The capture establishes metres but does not certify complete-stack height.
        return new Rocket(e,row.getString("full_name"),null,
                null,detailed ? positive(row,"leo_capacity") : null,state,
                detailed ? "LL2 length "+(length==null ? "unknown" : length+" m")
                        +" · LEO capacity in kg · mission conditions unknown"
                        : "Catalogue entry · specifications not supplied");
    }

    public static List<Rocket> page(JSONObject root,long fetched) throws JSONException {
        return page(root,fetched,false);
    }

    public static List<Rocket> page(JSONObject root,long fetched,boolean detailed) throws JSONException {
        JSONArray rows = root.getJSONArray("results");
        if (rows.length()>20 || !(root.opt("count") instanceof Number)
                || root.getLong("count")<rows.length()) throw new JSONException("Invalid page");
        List<Rocket> result = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (int i=0;i<rows.length();i++) {
            Rocket rocket = parse(rows.getJSONObject(i),fetched,detailed);
            if (rocket==null) continue;
            if (!ids.add(rocket.configuration.id)) throw new JSONException("Repeated configuration");
            result.add(rocket);
        }
        return Collections.unmodifiableList(result);
    }
}
