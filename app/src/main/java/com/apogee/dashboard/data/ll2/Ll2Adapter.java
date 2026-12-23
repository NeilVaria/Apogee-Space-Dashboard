package com.apogee.dashboard.data.ll2;

import com.apogee.dashboard.core.domain.Iso8601Parser;
import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchPrecision;
import com.apogee.dashboard.core.domain.LaunchSnapshot;
import com.apogee.dashboard.core.domain.LaunchStatus;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Pure-Java adapter translating Launch Library 2 v2.3.0 /launches/upcoming/ payloads
 * into canonical normalized APOGEE LaunchSnapshot models per docs/API_CONTRACTS.md.
 */
public final class Ll2Adapter {
    public static final String UPCOMING_URL =
            "https://ll.thespacedevs.com/2.3.0/launches/upcoming/?limit=20&ordering=net&mode=normal";
    public static final int MAX_LAUNCHES = 20;
    public static final int MAX_ID_OR_NAME_LENGTH = 200;
    public static final int MAX_SHORT_LABEL_LENGTH = 160;
    public static final int MAX_DESCRIPTION_LENGTH = 4000;

    public LaunchSnapshot parseUpcomingResponse(String rawJson, long fetchedAtUtc)
            throws Ll2SchemaException {
        if (rawJson == null || rawJson.trim().isEmpty()) {
            throw new Ll2SchemaException("Empty LL2 response body");
        }
        final JSONObject root;
        try {
            root = new JSONObject(rawJson);
        } catch (JSONException ex) {
            throw new Ll2SchemaException("Malformed LL2 JSON payload", ex);
        }

        return parsePage(root,fetchedAtUtc);
    }

    public LaunchSnapshot parsePage(JSONObject root,long fetchedAtUtc) throws Ll2SchemaException {
        if (!root.has("results") || root.isNull("results")) {
            throw new Ll2SchemaException("Missing required 'results' array in LL2 payload");
        }
        JSONArray results = root.optJSONArray("results");
        if (results == null) {
            throw new Ll2SchemaException("Field 'results' is not a JSON array");
        }

        int totalResults = results.length();
        if (totalResults == 0) {
            return new LaunchSnapshot(
                    LaunchSnapshot.SCHEMA_VERSION_1,
                    fetchedAtUtc,
                    "LL2",
                    false,
                    false,
                    false,
                    null,
                    null,
                    new ArrayList<Launch>());
        }

        List<Launch> launches = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();
        boolean skippedInvalid = false;

        for (int i = 0; i < totalResults; i++) {
            JSONObject item = results.optJSONObject(i);
            if (item == null) {
                skippedInvalid = true;
                continue;
            }
            Launch parsed = parseSingleLaunch(item);
            if (parsed == null) {
                skippedInvalid = true;
                continue;
            }
            if (!seenIds.add(parsed.getId())) {
                // Deterministic deduplication: preserve first valid entry per ID.
                continue;
            }
            if (launches.size() < MAX_LAUNCHES) {
                launches.add(parsed);
            }
        }

        if (launches.isEmpty()) {
            throw new Ll2SchemaException(
                    "Non-empty LL2 results array contained zero valid launch records");
        }

        return new LaunchSnapshot(
                LaunchSnapshot.SCHEMA_VERSION_1,
                fetchedAtUtc,
                "LL2",
                skippedInvalid,
                false,
                false,
                null,
                null,
                launches);
    }

    private static Launch parseSingleLaunch(JSONObject item) {
        String id = sanitizeString(optStringNullable(item, "id"), MAX_ID_OR_NAME_LENGTH);
        String name = sanitizeString(optStringNullable(item, "name"), MAX_ID_OR_NAME_LENGTH);
        if (id == null || name == null) {
            return null;
        }

        Long netUtc = Iso8601Parser.parseUtcMillis(optStringNullable(item, "net"));

        JSONObject precisionObj = item.optJSONObject("net_precision");
        Integer precisionId = optIntNullable(precisionObj, "id");
        LaunchPrecision precision = Ll2PrecisionMapper.mapPrecisionId(precisionId);
        if (netUtc == null) {
            precision = LaunchPrecision.UNKNOWN;
        }

        Long windowStartUtc = Iso8601Parser.parseUtcMillis(optStringNullable(item, "window_start"));
        Long windowEndUtc = Iso8601Parser.parseUtcMillis(optStringNullable(item, "window_end"));
        if (windowStartUtc != null && windowEndUtc != null && windowStartUtc > windowEndUtc) {
            // Reject inverted launch window pair per API_CONTRACTS.md.
            windowStartUtc = null;
            windowEndUtc = null;
        }

        JSONObject statusObj = item.optJSONObject("status");
        Integer statusId = optIntNullable(statusObj, "id");
        LaunchStatus status = Ll2StatusMapper.mapStatusId(statusId);
        String sourceStatus = sanitizeString(
                firstNonBlank(
                        optStringNullable(statusObj, "name"),
                        optStringNullable(statusObj, "abbrev")),
                MAX_SHORT_LABEL_LENGTH);

        JSONObject providerObj = item.optJSONObject("launch_service_provider");
        String provider = sanitizeString(
                optStringNullable(providerObj, "name"), MAX_SHORT_LABEL_LENGTH);

        JSONObject rocketObj = item.optJSONObject("rocket");
        JSONObject configObj = rocketObj != null ? rocketObj.optJSONObject("configuration") : null;
        String rocket = sanitizeString(
                firstNonBlank(
                        optStringNullable(configObj, "full_name"),
                        optStringNullable(configObj, "name")),
                MAX_SHORT_LABEL_LENGTH);

        JSONObject missionObj = item.optJSONObject("mission");
        String missionName = sanitizeString(
                optStringNullable(missionObj, "name"), MAX_SHORT_LABEL_LENGTH);
        String description = sanitizePlainText(
                optStringNullable(missionObj, "description"), MAX_DESCRIPTION_LENGTH);
        JSONObject orbitObj = missionObj != null ? missionObj.optJSONObject("orbit") : null;
        String orbit = sanitizeString(
                optStringNullable(orbitObj, "name"), MAX_SHORT_LABEL_LENGTH);

        JSONObject padObj = item.optJSONObject("pad");
        String site = sanitizeString(optStringNullable(padObj, "name"), MAX_SHORT_LABEL_LENGTH);
        JSONObject locationObj = padObj != null ? padObj.optJSONObject("location") : null;
        String location = sanitizeString(
                optStringNullable(locationObj, "name"), MAX_SHORT_LABEL_LENGTH);

        Long sourceUpdatedUtc = Iso8601Parser.parseUtcMillis(
                optStringNullable(item, "last_updated"));

        return new Launch(
                id,
                name,
                provider,
                rocket,
                site,
                location,
                missionName,
                description,
                orbit,
                netUtc,
                windowStartUtc,
                windowEndUtc,
                sourceUpdatedUtc,
                precision,
                status,
                sourceStatus);
    }

    private static String optStringNullable(JSONObject obj, String key) {
        if (obj == null || !obj.has(key) || obj.isNull(key)) {
            return null;
        }
        Object val = obj.opt(key);
        if (val instanceof String) {
            return (String) val;
        }
        return null;
    }

    private static Integer optIntNullable(JSONObject obj, String key) {
        if (obj == null || !obj.has(key) || obj.isNull(key)) {
            return null;
        }
        Object val = obj.opt(key);
        if (val instanceof Integer) {
            return (Integer) val;
        }
        if (val instanceof Long) {
            long longVal = (Long) val;
            if (longVal >= Integer.MIN_VALUE && longVal <= Integer.MAX_VALUE) {
                return (int) longVal;
            }
            return null;
        }
        if (val instanceof Short || val instanceof Byte) {
            return ((Number) val).intValue();
        }
        // Reject fractional/floating-point values (Double/Float), out-of-range BigInteger/BigDecimal,
        // strings, booleans, etc. so malformed upstream IDs normalize to UNKNOWN instead of truncating/wrapping.
        return null;
    }

    private static String firstNonBlank(String primary, String fallback) {
        if (primary != null && !primary.trim().isEmpty()) {
            return primary;
        }
        return fallback;
    }

    private static String sanitizeString(String raw, int maxLen) {
        if (raw == null) {
            return null;
        }
        String normalized = raw.replace('\r', ' ').replace('\n', ' ').trim();
        if (normalized.isEmpty()) {
            return null;
        }
        if (normalized.length() > maxLen) {
            return normalized.substring(0, maxLen).trim();
        }
        return normalized;
    }

    private static String sanitizePlainText(String raw, int maxLen) {
        if (raw == null) {
            return null;
        }
        String normalized = raw.replace("\r\n", "\n").replace('\r', '\n').trim();
        if (normalized.isEmpty()) {
            return null;
        }
        if (normalized.length() > maxLen) {
            return normalized.substring(0, maxLen).trim();
        }
        return normalized;
    }
}
