package com.apogee.dashboard.data;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.apogee.dashboard.core.domain.LaunchSnapshot;
import com.apogee.dashboard.core.domain.Webcast;
import com.apogee.dashboard.core.flags.FeatureFlags;
import com.apogee.dashboard.core.flags.FeatureFlags.Source;
import com.apogee.dashboard.data.ll2.Updates;
import com.apogee.dashboard.data.network.*;
import java.util.*;
import org.json.*;

/** Serial IO. Keep each section's original check time when a sibling is missing. */
public final class LaunchDetailStore {
    private final MissionArchive archive;
    private final RefreshPolicy budget;
    private final HttpTransport http;
    private final Set<String> pending = Collections.synchronizedSet(new HashSet<>());

    public LaunchDetailStore(MissionArchive archive, RefreshPolicy budget, HttpTransport http) {
        this.archive = archive;
        this.budget = budget;
        this.http = http;
    }

    private SQLiteDatabase open() {
        SQLiteDatabase db = archive.getWritableDatabase();
        db.execSQL("CREATE TABLE IF NOT EXISTS updates_cache(id TEXT PRIMARY KEY, fetched INTEGER, body TEXT)");
        return db;
    }

    static JSONObject decode(String body,long fetched) throws JSONException {
        JSONObject data = body.startsWith("[") ? new JSONObject().put("updates",new JSONArray(body))
                : new JSONObject(body);
        if (data.has("updates") && !data.has("timelineAt")) data.put("timelineAt",fetched);
        if (data.has("official") && !data.has("webcastAt")) data.put("webcastAt",fetched);
        return data;
    }

    private JSONObject cached(SQLiteDatabase db,String id) throws JSONException {
        try (Cursor c = db.rawQuery("SELECT fetched,body FROM updates_cache WHERE id=?",new String[]{id})) {
            return c.moveToFirst() ? decode(c.getString(1),c.getLong(0)) : new JSONObject();
        }
    }

    static String officialAt(String link,long checked,long now) {
        return checked>0 && now>=checked && now-checked<86400000L && Webcast.eligible(true,link)
                ? link : "";
    }

    public UpdateStore.Page read(String id,Source section) throws JSONException {
        boolean timeline = (section==null || section==Source.TIMELINE) && FeatureFlags.permits(Source.TIMELINE);
        boolean webcast = (section==null || section==Source.WEBCAST) && FeatureFlags.permits(Source.WEBCAST);
        if (timeline || webcast) Updates.endpoint(id);
        JSONObject page = timeline || webcast ? cached(open(),id) : new JSONObject();
        long a = timeline ? page.optLong("timelineAt",0) : 0;
        long b = webcast ? page.optLong("webcastAt",0) : 0;
        String link = page.optString("official","");
        return new UpdateStore.Page(a>0 && b>0 ? Math.min(a,b) : Math.max(a,b),
                a>0 ? page.getJSONArray("updates") : new JSONArray(),
                officialAt(link,b,System.currentTimeMillis()),a,b);
    }

    static JSONObject project(String id,JSONObject detail,long done,boolean timeline,boolean webcast)
            throws JSONException {
        if (!id.equals(detail.opt("id"))) throw new JSONException("Wrong mission");
        JSONObject patch = new JSONObject();
        if (timeline && !detail.isNull("updates")) {
            patch.put("updates",Updates.project(id,detail)).put("timelineAt",done);
        }
        if (webcast && !detail.isNull("vid_urls")) {
            JSONArray videos = detail.getJSONArray("vid_urls");
            for (int i=0;i<videos.length();i++) {
                JSONObject video = videos.getJSONObject(i);
                JSONObject type = video.getJSONObject("type");
                if (type.isNull("id") || !(type.opt("name") instanceof String)
                        || !(video.opt("url") instanceof String)) throw new JSONException("Invalid webcast");
                if ("1".equals(type.optString("id")) &&
                        (!"Official Webcast".equals(type.optString("name"))
                        || !Webcast.eligible(true,video.getString("url"))))
                    throw new JSONException("Unverified official link");
            }
            patch.put("official",Updates.official(detail)).put("webcastAt",done);
        }
        return patch;
    }

    static void merge(JSONObject page,JSONObject patch) throws JSONException {
        merge(page,patch,System.currentTimeMillis());
    }

    static void merge(JSONObject page,JSONObject patch,long now) throws JSONException {
        for (String key : new String[]{"timelineAt","webcastAt"}) {
            if (!patch.has(key) || !SecondaryCache.newer(page.optLong(key,0),patch.getLong(key),now)) continue;
            String value = key.equals("timelineAt") ? "updates" : "official";
            page.put(key,patch.getLong(key)).put(value,patch.get(value));
        }
    }

    public String refresh(String id,LaunchSnapshot upcoming,HistoryStore.Screen screen,Source section) {
        if ((section!=Source.TIMELINE && section!=Source.WEBCAST && section!=Source.DETAIL) || !FeatureFlags.permits(section))
            return "Detail refresh disabled";
        if (!pending.add(id)) return "Already checking";
        try {
            String url = Updates.endpoint(id);
            long now = System.currentTimeMillis();
            long checked = section==Source.DETAIL ? cached(open(),id).optLong("detailAt",0)
                    : read(id,section).fetched;
            if (SecondaryCache.recent(now,checked)) return "Already checked within one hour";
            if (upcoming==null || upcoming.isPartial() || upcoming.getLaunches().isEmpty()
                    || !screen.visible() || !budget.reserveSecondary(now,upcoming) || !screen.visible())
                return "Upcoming schedule has priority";
            HttpTransport.HttpResponse result = http.get(url);
            long done = System.currentTimeMillis();
            if (result.statusCode==429) {
                budget.recordRateLimited(done,result.retryAfterHeader);
                return "LL2 rate limit";
            }
            if (result.statusCode!=200) {
                if (result.statusCode>=500) budget.recordTransientFailure(done);
                else budget.recordHardFailure(done);
                return "LL2 unavailable";
            }
            JSONObject detail = new JSONObject(result.body);
            Long revision = com.apogee.dashboard.core.domain.Iso8601Parser.parseUtcMillis(
                    detail.optString("last_updated",""));
            if ((!detail.isNull("last_updated") && revision==null) || (revision!=null && revision>done))
                return "Unexpected revision · retained cache";
            LaunchDetailAdapter adapter = FeatureFlags.permits(Source.DETAIL) && !detail.isNull("rocket")
                    ? new LaunchDetailAdapter(id,detail,done,FeatureFlags.permits(Source.CONFIGURATION),
                    FeatureFlags.permits(Source.LAUNCHER)) : null;
            JSONObject patch = project(id,detail,done,
                    FeatureFlags.permits(Source.TIMELINE),FeatureFlags.permits(Source.WEBCAST));
            if (adapter!=null && (adapter.configuration!=null || adapter.facts.payloads!=null
                    || adapter.facts.stages!=null)) patch.put("detailAt",done);
            if (patch.length()==0) return "Section unavailable";
            SQLiteDatabase db = open();
            db.beginTransaction();
            try {
                JSONObject page = cached(db,id);
                if (!page.isNull("revision") && (revision==null || revision<page.getLong("revision")))
                    return "Earlier revision · retained cache";
                if (revision!=null) page.put("revision",revision);
                merge(page,patch,done);
                if (patch.has("detailAt") && SecondaryCache.newer(page.optLong("detailAt",0),done,done)
                        && (page.isNull("detailUpdated") || (adapter.facts.launch.updated!=null
                        && adapter.facts.launch.updated>=page.getLong("detailUpdated")))) {
                    new FactStore(archive,new HistoryStore(archive,budget,http)).save(adapter.facts);
                    if (adapter.configuration!=null) new RocketCatalogue(archive).save(adapter.configuration);
                    page.put("detailAt",done).put("detailUpdated",adapter.facts.launch.updated);
                } else patch.remove("detailAt");
                long latest = Math.max(page.optLong("detailAt",0),
                        Math.max(page.optLong("timelineAt",0),page.optLong("webcastAt",0)));
                db.execSQL("INSERT OR REPLACE INTO updates_cache VALUES(?,?,?)",new Object[]{id,latest,page.toString()});
                db.execSQL("DELETE FROM updates_cache WHERE id NOT IN "
                        +"(SELECT id FROM updates_cache ORDER BY fetched DESC,id LIMIT 20)");
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
            if (section==Source.DETAIL) return patch.has("detailAt") ? "Checked · partial coverage" : "Section unavailable";
            return patch.has(section==Source.TIMELINE ? "timelineAt" : "webcastAt")
                    ? "Updated" : "Section unavailable";
        } catch (HttpTransport.TransportException failure) {
            if (failure.kind==HttpTransport.TransportException.Kind.TLS_ERROR)
                budget.recordHardFailure(System.currentTimeMillis());
            else budget.recordTransientFailure(System.currentTimeMillis());
            return "Connection unavailable";
        } catch (JSONException | RuntimeException invalid) {
            return "Detail unavailable · retained cache";
        } finally {
            pending.remove(id);
        }
    }
}
