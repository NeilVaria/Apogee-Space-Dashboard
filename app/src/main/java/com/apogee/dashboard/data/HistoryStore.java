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

    public HistoryStore(MissionArchive archive, RefreshPolicy budget, HttpTransport http) {
        this.archive = archive;
        this.budget = budget;
        this.http = http;
    }

    public interface Screen { boolean visible(); }

    private SQLiteDatabase open() {
        SQLiteDatabase db = archive.getWritableDatabase();
        db.execSQL("CREATE TABLE IF NOT EXISTS history(id TEXT PRIMARY KEY, net INTEGER,"
                + " fetched INTEGER, body BLOB NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS by_net ON history(net)");
        return db;
    }

    public List<Launch> load() {
        List<Launch> list = new ArrayList<>();
        try (Cursor c = open().rawQuery("SELECT body FROM history ORDER BY net DESC,id LIMIT 200",null)) {
            while (c.moveToNext()) {
                LaunchSnapshot page = SnapshotJsonCodec.decodeFromUtf8Bytes(c.getBlob(0));
                if (page != null && page.getLaunches().size() == 1) list.add(page.getLaunches().get(0));
            }
        }
        return list;
    }

    public long oldestFetch() {
        try (Cursor c = open().rawQuery("SELECT MIN(fetched) FROM history", null)) {
            return c.moveToFirst() ? c.getLong(0) : 0;
        }
    }

    public String fetch(int page, LaunchSnapshot upcoming, Screen screen) {
        if (!FeatureFlags.permits(Source.HISTORY)) return "History refresh disabled";
        if (page < 0 || page >= 10) return "Page unavailable";
        SQLiteDatabase db = open();
        db.execSQL("CREATE TABLE IF NOT EXISTS history_page(page INTEGER PRIMARY KEY, fetched INTEGER)");
        long now = System.currentTimeMillis();
        try (Cursor c = db.rawQuery("SELECT fetched FROM history_page WHERE page=?",
                new String[]{String.valueOf(page)})) {
            if (c.moveToFirst() && now - c.getLong(0) < 3600000L) return "Page already cached";
        }
        if (!screen.visible() || !budget.reserveSecondary(now, upcoming) || !screen.visible()) return "Upcoming schedule has priority · try later";
        try {
            HttpTransport.HttpResponse response = http.get(
                    "https://ll.thespacedevs.com/2.3.0/launches/previous/?limit=20&ordering=-net&mode=normal&offset="
                    + (page * 20));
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
            LaunchSnapshot data = new Ll2Adapter().parseUpcomingResponse(response.body, done);
            db.beginTransaction();
            try {
                for (Launch l : data.getLaunches()) {
                    LaunchSnapshot single = new LaunchSnapshot(1, done, "LL2", false, false, false,
                            null, null, Collections.singletonList(l));
                    db.execSQL("INSERT OR REPLACE INTO history VALUES(?,?,?,?)",
                            new Object[]{l.getId(), l.getNetUtc(), done, SnapshotJsonCodec.encodeToUtf8Bytes(single)});
                }
                db.execSQL("DELETE FROM history WHERE id NOT IN "
                        + "(SELECT id FROM history ORDER BY net DESC,id LIMIT 200)");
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
