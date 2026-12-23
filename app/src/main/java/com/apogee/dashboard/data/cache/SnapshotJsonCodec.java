package com.apogee.dashboard.data.cache;

import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchPrecision;
import com.apogee.dashboard.core.domain.LaunchSnapshot;
import com.apogee.dashboard.core.domain.LaunchStatus;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Strict bidirectional serializer for normalized snapshot schema v1
 * matching contracts/snapshot.schema.json (<=1 MiB cap, max 20 items, unique non-blank IDs).
 */
public final class SnapshotJsonCodec {
    public static final int MAX_CACHE_BYTES = 1024 * 1024;
    public static final int MAX_LAUNCHES = 20;

    private SnapshotJsonCodec() {
    }

    public static byte[] encodeToUtf8Bytes(LaunchSnapshot snapshot) throws JSONException {
        if (snapshot == null || snapshot.isSynthetic() || snapshot.isLoading()) {
            throw new IllegalArgumentException("Only validated non-synthetic snapshots may be persisted");
        }
        JSONObject root = new JSONObject();
        root.put("schemaVersion", LaunchSnapshot.SCHEMA_VERSION_1);
        root.put("fetchedAtUtc", snapshot.getFetchedAtUtc());
        root.put("source", "LL2");
        root.put("partial", snapshot.isPartial());

        JSONArray arr = new JSONArray();
        List<Launch> launches = snapshot.getLaunches();
        int count = Math.min(launches.size(), MAX_LAUNCHES);
        for (int i = 0; i < count; i++) {
            Launch l = launches.get(i);
            JSONObject obj = new JSONObject();
            obj.put("id", l.getId());
            obj.put("name", l.getName());
            putNullable(obj, "provider", l.getProvider());
            putNullable(obj, "rocket", l.getRocket());
            putNullable(obj, "site", l.getSite());
            putNullable(obj, "location", l.getLocation());
            putNullable(obj, "missionName", l.getMissionName());
            putNullable(obj, "description", l.getDescription());
            putNullable(obj, "orbit", l.getOrbit());
            putNullable(obj, "netUtc", l.getNetUtc());
            putNullable(obj, "windowStartUtc", l.getWindowStartUtc());
            putNullable(obj, "windowEndUtc", l.getWindowEndUtc());
            putNullable(obj, "sourceUpdatedUtc", l.getSourceUpdatedUtc());
            obj.put("precision", l.getPrecision().name());
            obj.put("status", l.getStatus().name());
            putNullable(obj, "sourceStatus", l.getSourceStatus());
            arr.put(obj);
        }
        root.put("launches", arr);

        byte[] bytes = root.toString().getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_CACHE_BYTES) {
            throw new IllegalStateException("Normalized snapshot exceeds 1 MiB cache cap");
        }
        return bytes;
    }

    public static LaunchSnapshot decodeFromUtf8Bytes(byte[] bytes) {
        if (bytes == null || bytes.length == 0 || bytes.length > MAX_CACHE_BYTES) {
            return null;
        }
        try {
            JSONObject root = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
            if (root.optInt("schemaVersion", -1) != LaunchSnapshot.SCHEMA_VERSION_1) {
                return null;
            }
            if (!"LL2".equals(root.optString("source", ""))) {
                return null;
            }
            if (!root.has("fetchedAtUtc") || root.isNull("fetchedAtUtc")
                    || !root.has("partial") || !root.has("launches")) {
                return null;
            }
            long fetchedAtUtc = root.getLong("fetchedAtUtc");
            boolean partial = root.getBoolean("partial");
            JSONArray arr = root.getJSONArray("launches");
            if (arr.length() > MAX_LAUNCHES) {
                return null;
            }

            List<Launch> launches = new ArrayList<>(arr.length());
            Set<String> seenIds = new HashSet<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                String id = obj.getString("id");
                String name = obj.getString("name");
                if (id.trim().isEmpty() || name.trim().isEmpty() || !seenIds.add(id)) {
                    return null;
                }
                Long windowStart = optLongNullable(obj, "windowStartUtc");
                Long windowEnd = optLongNullable(obj, "windowEndUtc");
                if (windowStart != null && windowEnd != null && windowStart > windowEnd) {
                    return null;
                }
                launches.add(new Launch(
                        id,
                        name,
                        optStringNullable(obj, "provider"),
                        optStringNullable(obj, "rocket"),
                        optStringNullable(obj, "site"),
                        optStringNullable(obj, "location"),
                        optStringNullable(obj, "missionName"),
                        optStringNullable(obj, "description"),
                        optStringNullable(obj, "orbit"),
                        optLongNullable(obj, "netUtc"),
                        windowStart,
                        windowEnd,
                        optLongNullable(obj, "sourceUpdatedUtc"),
                        LaunchPrecision.fromName(obj.getString("precision")),
                        LaunchStatus.fromName(obj.getString("status")),
                        optStringNullable(obj, "sourceStatus")));
            }
            return new LaunchSnapshot(
                    LaunchSnapshot.SCHEMA_VERSION_1,
                    fetchedAtUtc,
                    "LL2",
                    partial,
                    false,
                    false,
                    null,
                    null,
                    launches);
        } catch (Exception ex) {
            return null;
        }
    }

    private static void putNullable(JSONObject obj, String key, Object value) throws JSONException {
        obj.put(key, value != null ? value : JSONObject.NULL);
    }

    private static String optStringNullable(JSONObject obj, String key) {
        if (!obj.has(key) || obj.isNull(key)) {
            return null;
        }
        String val = obj.optString(key, null);
        return (val != null && !val.trim().isEmpty()) ? val : null;
    }

    private static Long optLongNullable(JSONObject obj, String key) throws JSONException {
        if (!obj.has(key) || obj.isNull(key)) {
            return null;
        }
        return obj.getLong(key);
    }
}
