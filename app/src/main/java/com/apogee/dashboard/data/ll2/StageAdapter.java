package com.apogee.dashboard.data.ll2;

import com.apogee.dashboard.core.domain.MissionFacts.*;
import java.util.*;
import org.json.*;

/** LL2 2.3.0 detailed stages. Unknown or conflicting associations preserve the prior slice. */
public final class StageAdapter {
    private StageAdapter() {}

    private static String id(JSONObject row) {
        Object raw = row.opt("id");
        return raw instanceof Number && raw.toString().matches("[1-9][0-9]{0,17}") ? raw.toString() : null;
    }

    private static String text(JSONObject row,String key) {
        if (row==null || !(row.opt(key) instanceof String)) return null;
        String value = row.optString(key).trim();
        return value.isEmpty() || value.length()>200 || value.indexOf(0)>=0 ? null : value;
    }

    private static Integer count(Object raw) {
        if (!(raw instanceof Number) || !raw.toString().matches("[0-9]{1,9}")) return null;
        return Integer.valueOf(raw.toString());
    }

    public static Map<String,Stage> parse(String launch,JSONArray rows,long fetched) {
        if (rows==null || rows.length()>20) return null;
        Map<String,Stage> result = new LinkedHashMap<>();
        Set<String> seen = new HashSet<>();
        for (int i=0;i<rows.length();i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row==null || !"Core".equals(row.opt("type"))) return null;
            String stage = id(row);
            JSONObject booster = row.optJSONObject("launcher");
            if (stage==null || result.containsKey(stage) || booster==null
                    || !Boolean.FALSE.equals(booster.opt("is_placeholder"))) return null;
            String key = id(booster);
            if (key==null || !seen.add(key) || !("https://ll.thespacedevs.com/2.3.0/launchers/"+key+"/")
                    .equals(booster.opt("url"))) return null;
            String plan = null;
            Recovery outcome = Recovery.UNKNOWN;
            JSONObject landing = row.optJSONObject("landing");
            if (landing!=null) {
                String method = text(landing.optJSONObject("type"),"name");
                String location = text(landing.optJSONObject("landing_location"),"name");
                plan = method==null ? location : location==null ? method : method+" · "+location;
                // Only this positive pair is confirmed. Never infer a failure from a pending plan.
                if (Boolean.TRUE.equals(landing.opt("attempt")) && Boolean.TRUE.equals(landing.opt("success")))
                    outcome = Recovery.SUCCESS;
            }
            result.put(stage,new Stage(new Evidence(key,"LL2 2.3.0 launcher",fetched,null),
                    launch,plan,outcome,count(booster.opt("flights")),text(booster,"serial_number"),
                    text(booster.optJSONObject("status"),"name"),
                    row.opt("reused") instanceof Boolean ? (Boolean)row.opt("reused") : null));
        }
        return Collections.unmodifiableMap(result);
    }
}
