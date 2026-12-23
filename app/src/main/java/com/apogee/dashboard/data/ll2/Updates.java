package com.apogee.dashboard.data.ll2;

import com.apogee.dashboard.core.domain.*;
import org.json.*;
import java.util.*;

public final class Updates {
    private Updates() {}

    public static String endpoint(String id) {
        if (id==null || !id.matches("(?i)[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}"))
            throw new IllegalArgumentException();
        return "https://ll.thespacedevs.com/2.3.0/launches/"+id+"/?mode=detailed";
    }

    public static String official(JSONObject launch) {
        JSONArray videos = launch.optJSONArray("vid_urls");
        if (videos==null) return "";
        for (int i=0;i<videos.length();i++) {
            JSONObject video = videos.optJSONObject(i);
            if (video==null) continue;
            JSONObject type = video.optJSONObject("type");
            if (type==null || !"1".equals(type.optString("id",""))
                    || !"Official Webcast".equals(type.optString("name",""))) continue;
            String link = video.optString("url","");
            if (Webcast.eligible(true,link)) return link;
        }
        return "";
    }

    /** Retain only timestamped comments and HTTPS evidence, never the full response. */
    public static JSONArray project(String id,String body) throws JSONException {
        return project(id,new JSONObject(body));
    }

    public static JSONArray project(String id,JSONObject root) throws JSONException {
        if (!id.equals(root.optString("id"))) throw new JSONException("Wrong mission");
        JSONArray updates = root.getJSONArray("updates");
        TreeMap<Long,Map<String,String>> ordered = new TreeMap<>();
        for (int i=0;i<updates.length();i++) {
            JSONObject update = updates.optJSONObject(i);
            if (update==null || !(update.opt("comment") instanceof String)) continue;
            Long utc = Iso8601Parser.parseUtcMillis(update.optString("created_on",""));
            String comment = update.getString("comment").trim();
            if (utc==null || comment.isEmpty()) continue;
            if (comment.length()>400) comment = comment.substring(0,399)+"…";
            String link = update.optString("info_url","");
            if (!ordered.containsKey(utc)) ordered.put(utc,new LinkedHashMap<>());
            Map<String,String> group = ordered.get(utc);
            group.put(comment,Webcast.allowed(true,link) ? link : "");
            if (group.size()>50) group.remove(group.keySet().iterator().next());
            if (ordered.size()>50) ordered.remove(ordered.firstKey());
        }
        if (ordered.isEmpty() && updates.length()>0) throw new JSONException("Invalid updates");
        List<JSONArray> result = new ArrayList<>();
        for (Map.Entry<Long,Map<String,String>> group : ordered.entrySet()) {
            for (Map.Entry<String,String> entry : group.getValue().entrySet()) {
                result.add(new JSONArray().put(group.getKey().longValue()).put(entry.getKey()).put(entry.getValue()));
            }
        }
        JSONArray tail = new JSONArray();
        for (int i=Math.max(0,result.size()-50);i<result.size();i++) tail.put(result.get(i));
        return tail;
    }
}
