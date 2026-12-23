package com.apogee.dashboard.data;
import com.apogee.dashboard.core.flags.FeatureFlags;
import com.apogee.dashboard.core.flags.FeatureFlags.Source;


import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.apogee.dashboard.core.domain.*;
import com.apogee.dashboard.data.cache.SnapshotJsonCodec;
import com.apogee.dashboard.data.ll2.*;
import com.apogee.dashboard.data.network.*;
import java.util.*;

/** On-demand previous launches. All methods run on the same serial IO executor as upcoming. */
public final class HistoryStore {
    private final MissionArchive archive;
    private final RefreshPolicy budget;
    private final HttpTransport http;
    private final LaunchDataSource live;

    public HistoryStore(MissionArchive archive, RefreshPolicy budget, HttpTransport http) {
        this(archive,budget,http,null);
    }

    public HistoryStore(MissionArchive archive,RefreshPolicy budget,HttpTransport http,LaunchDataSource live) {
        this.live = live;
        this.archive = archive;
        this.budget = budget;
        this.http = http;
    }

    public interface Screen { boolean visible(); }

    SQLiteDatabase open() {
        SQLiteDatabase db = archive.getWritableDatabase();
        db.execSQL("CREATE TABLE IF NOT EXISTS history(id TEXT PRIMARY KEY, net INTEGER,"
                + " fetched INTEGER, body BLOB NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS by_net ON history(net)");
        return db;
    }

    public List<Launch> load() {
        return loadThrough(Long.MAX_VALUE);
    }

    List<Launch> loadThrough(long cutoff) {
        if (!FeatureFlags.permits(Source.HISTORY)) return Collections.emptyList();
        List<Launch> list = new ArrayList<>();
        try (Cursor c = open().rawQuery("SELECT body FROM history WHERE fetched<=? ORDER BY net DESC,id LIMIT 200",new String[]{String.valueOf(cutoff)})) {
            while (c.moveToNext()) {
                LaunchSnapshot page = SnapshotJsonCodec.decodeFromUtf8Bytes(c.getBlob(0));
                if (page != null && page.getLaunches().size() == 1) list.add(page.getLaunches().get(0));
            }
        }
        return Collections.unmodifiableList(list);
    }

    public static final class Result {
        public final int total;
        public final List<Launch> rows;
        Result(List<Launch> all,String query,int limit) {
            total = all.size();
            String term = query==null ? "" : query.trim().toLowerCase(Locale.UK);
            List<Launch> hits = new ArrayList<>();
            for (Launch l : all) {
                if (hits.size()>=Math.min(limit,200)) break;
                if (term.isEmpty() || LaunchHistory.row(l).toLowerCase(Locale.UK).contains(term)
                        || l.getId().toLowerCase(Locale.UK).contains(term)) hits.add(l);
            }
            rows = Collections.unmodifiableList(hits);
        }
    }

    public Result search(String query,int limit) {
        return new Result(load(),query,limit);
    }

    static int firstMissingPage(long[] checks,long now) {
        int next = 0;
        while (next<checks.length && SecondaryCache.recent(now,checks[next])) next++;
        return next+1;
    }

    /** UI uses pages 1..10. Return 11 when all ten are fresh. */
    public int nextPage() {
        if (!FeatureFlags.permits(Source.HISTORY)) return 1;
        SQLiteDatabase db = open();
        db.execSQL("CREATE TABLE IF NOT EXISTS history_page(page INTEGER PRIMARY KEY, fetched INTEGER)");
        long[] checks = new long[10];
        try (Cursor c = db.rawQuery("SELECT page,fetched FROM history_page WHERE page BETWEEN 0 AND 9",null)) {
            while (c.moveToNext()) checks[c.getInt(0)] = c.getLong(1);
        }
        return firstMissingPage(checks,System.currentTimeMillis());
    }

    public String fetch(int number,Screen screen) {
        if (!FeatureFlags.permits(Source.HISTORY) || live==null) return "History refresh disabled";
        if (number<1 || number>10) return "Page unavailable";
        if (!screen.visible() || live.currentState().isOffline()) return "Offline or screen hidden";
        return fetch(number-1,live.currentSnapshot(),screen);
    }

    public long oldestFetch() {
        if (!FeatureFlags.permits(Source.HISTORY)) return 0;
        try (Cursor c = open().rawQuery("SELECT MIN(fetched) FROM history", null)) {
            return c.moveToFirst() ? c.getLong(0) : 0;
        }
    }

    static Map<String,LaunchDetailAdapter> projectDetails(org.json.JSONObject root,LaunchSnapshot data,long done) {
        Map<String,LaunchDetailAdapter> details = new HashMap<>();
        Set<String> seen = new HashSet<>();
        org.json.JSONArray rows = root.optJSONArray("results");
        if (rows==null || rows.length()>20) return details;
        for (int i=0;i<rows.length();i++) {
            org.json.JSONObject row = rows.optJSONObject(i);
            if (row==null) continue;
            String id = row.optString("id","");
            if (data.findById(id)==null) continue;
            if (!seen.add(id)) {
                details.remove(id);
                continue;
            }
            try {
                details.put(id,new LaunchDetailAdapter(id,row,done,FeatureFlags.permits(Source.CONFIGURATION),true));
            } catch (org.json.JSONException | IllegalArgumentException invalid) {
                // Keep the normalized history entry even if optional evidence cannot be linked.
            }
        }
        return details;
    }

    public String fetch(int page, LaunchSnapshot upcoming, Screen screen) {
        if (!FeatureFlags.permits(Source.HISTORY)) return "History refresh disabled";
        if (page < 0 || page >= 10) return "Page unavailable";
        SQLiteDatabase db = open();
        db.execSQL("CREATE TABLE IF NOT EXISTS history_page(page INTEGER PRIMARY KEY, fetched INTEGER)");
        long now = System.currentTimeMillis();
        try (Cursor c = db.rawQuery("SELECT fetched FROM history_page WHERE page=?",
                new String[]{String.valueOf(page)})) {
            if (c.moveToFirst() && SecondaryCache.recent(now,c.getLong(0))) return "Page already cached";
        }
        if (upcoming==null || upcoming.isPartial() || upcoming.getLaunches().isEmpty()
                || !screen.visible() || !budget.reserveSecondary(now, upcoming) || !screen.visible()) return "Upcoming schedule has priority · try later";
        try {
            boolean detailed = FeatureFlags.permits(Source.DETAIL) && FeatureFlags.permits(Source.LAUNCHER);
            HttpTransport.HttpResponse response = http.get(
                    "https://ll.thespacedevs.com/2.3.0/launches/previous/?limit=20&ordering=-net&mode="
                    +(detailed ? "detailed" : "normal")+"&offset="+(page*20));
            long done = System.currentTimeMillis();
            if (response.statusCode == 429) {
                budget.recordRateLimited(done, response.retryAfterHeader);
                return "LL2 rate limit · retained cache";
            }
            if (response.statusCode != 200) {
                if (response.statusCode >= 500) budget.recordTransientFailure(done);
                else budget.recordHardFailure(done);
                return "History unavailable · retained cache";
            }
            org.json.JSONObject root = new org.json.JSONObject(response.body);
            LaunchSnapshot data = new Ll2Adapter().parsePage(root,done);
            StarshipAdapter program = FeatureFlags.permits(Source.STARSHIP) ? new StarshipAdapter(root,data) : null;
            Map<String,LaunchDetailAdapter> details = detailed ? projectDetails(root,data,done)
                    : Collections.emptyMap();
            FactStore facts = new FactStore(archive,this);
            db.beginTransaction();
            try {
                for (Launch l : data.getLaunches()) {
                    try (Cursor c = db.rawQuery("SELECT body,fetched FROM history WHERE id=?",new String[]{l.getId()})) {
                        if (c.moveToFirst()) {
                            LaunchSnapshot saved = SnapshotJsonCodec.decodeFromUtf8Bytes(c.getBlob(0));
                            long priorCheck = c.getLong(1);
                            if (priorCheck>done && priorCheck<=System.currentTimeMillis()) continue;
                            Launch prior = saved==null ? null : saved.findById(l.getId());
                            if (prior!=null && prior.getSourceUpdatedUtc()!=null
                                    && (l.getSourceUpdatedUtc()==null
                                    || l.getSourceUpdatedUtc()<prior.getSourceUpdatedUtc())) continue;
                        }
                    }
                    LaunchDetailAdapter detail = details.get(l.getId());
                    if (detail!=null) {
                        facts.save(detail.facts);
                        if (detail.configuration!=null) new RocketCatalogue(archive).save(detail.configuration);
                    }
                    LaunchSnapshot single = new LaunchSnapshot(1, done, "LL2", false, false, false,
                            null, null, Collections.singletonList(l));
                    db.execSQL("INSERT OR REPLACE INTO history VALUES(?,?,?,?)",
                            new Object[]{l.getId(), l.getNetUtc(), done, SnapshotJsonCodec.encodeToUtf8Bytes(single)});
                }
                if (program!=null && !program.events.isEmpty())
                    facts.saveMilestones(program.events,program.links,done);
                db.execSQL("DELETE FROM history WHERE id NOT IN "
                        + "(SELECT id FROM history ORDER BY net DESC,id LIMIT 200)");
                try (Cursor table = db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name='fact_section'",null)) {
                    if (table.moveToFirst()) FactStore.trim(db);
                }
                db.execSQL("INSERT OR REPLACE INTO history_page VALUES(?,?)",new Object[]{page,done});
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
            return "Fetched " + data.getLaunches().size() + " · partial coverage";
        } catch (HttpTransport.TransportException ex) {
            if (ex.kind == HttpTransport.TransportException.Kind.TLS_ERROR) budget.recordHardFailure(System.currentTimeMillis());
            else budget.recordTransientFailure(System.currentTimeMillis());
        } catch (Exception ex) {
            budget.recordHardFailure(System.currentTimeMillis());
        }
        return "History unavailable · retained cache";
    }
}
