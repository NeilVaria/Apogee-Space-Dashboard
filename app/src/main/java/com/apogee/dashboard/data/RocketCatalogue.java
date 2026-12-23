package com.apogee.dashboard.data;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.apogee.dashboard.core.domain.MissionFacts.*;
import java.util.*;
import com.apogee.dashboard.core.domain.LaunchSnapshot;
import com.apogee.dashboard.data.ll2.ConfigurationAdapter;
import com.apogee.dashboard.data.network.*;
import org.json.*;
import com.apogee.dashboard.core.flags.FeatureFlags;
import com.apogee.dashboard.core.flags.FeatureFlags.Source;

/** Offline configuration catalogue. No table or provider access until invoked on the IO worker. */
public final class RocketCatalogue {
    private final MissionArchive archive;
    private final RefreshPolicy budget;
    private final HttpTransport http;

    public RocketCatalogue(MissionArchive archive) { this(archive,null,null); }

    public RocketCatalogue(MissionArchive archive,RefreshPolicy budget,HttpTransport http) {
        this.archive = archive;
        this.budget = budget;
        this.http = http;
    }

    public String fetch(int page,LaunchSnapshot upcoming,HistoryStore.Screen screen) {
        if (!FeatureFlags.permits(Source.CATALOGUE) || budget==null || http==null)
            return "Catalogue refresh disabled";
        try {
            String url = ConfigurationAdapter.endpoint(page);
            long now = System.currentTimeMillis();
            SQLiteDatabase db = open();
            db.execSQL("CREATE TABLE IF NOT EXISTS catalogue_page(page INTEGER PRIMARY KEY,fetched INTEGER)");
            try (Cursor c = db.rawQuery("SELECT fetched FROM catalogue_page WHERE page=?",
                    new String[]{String.valueOf(page)})) {
                if (c.moveToFirst() && SecondaryCache.recent(now,c.getLong(0))) return "Page already checked";
            }
            if (upcoming==null || upcoming.isPartial() || upcoming.getLaunches().isEmpty()
                    || !screen.visible() || !budget.reserveSecondary(now,upcoming) || !screen.visible())
                return "Upcoming schedule has priority";
            HttpTransport.HttpResponse response = http.get(url);
            long done = System.currentTimeMillis();
            if (response.statusCode!=200) {
                if (response.statusCode==429) budget.recordRateLimited(done,response.retryAfterHeader);
                else if (response.statusCode>=500) budget.recordTransientFailure(done);
                else budget.recordHardFailure(done);
                return "Catalogue unavailable · retained cache";
            }
            List<Rocket> rows = ConfigurationAdapter.page(new JSONObject(response.body),done,true);
            db.beginTransaction();
            try {
                savePage(rows,true);
                db.execSQL("INSERT OR REPLACE INTO catalogue_page VALUES(?,?)",new Object[]{page,done});
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
            return "Checked "+rows.size()+" · partial catalogue";
        } catch (HttpTransport.TransportException failure) {
            if (failure.kind==HttpTransport.TransportException.Kind.TLS_ERROR)
                budget.recordHardFailure(System.currentTimeMillis());
            else budget.recordTransientFailure(System.currentTimeMillis());
        } catch (JSONException | RuntimeException bad) {
            return "Catalogue data unavailable · retained cache";
        }
        return "Connection unavailable";
    }

    private SQLiteDatabase open() {
        SQLiteDatabase db = archive.getWritableDatabase();
        db.execSQL("CREATE TABLE IF NOT EXISTS configurations(id TEXT PRIMARY KEY,name TEXT,service TEXT,"
                +"source TEXT,fetched INTEGER,updated INTEGER,height REAL,definition TEXT,payload REAL,qualification TEXT,touched INTEGER)");
        db.execSQL("CREATE TABLE IF NOT EXISTS detailed_configuration(id TEXT PRIMARY KEY)");
        return db;
    }

    void save(Rocket rocket) {
        savePage(Collections.singletonList(rocket),true);
    }

    void savePage(List<Rocket> rows) { savePage(rows,false); }

    private void savePage(List<Rocket> rows,boolean detailed) {
        if (rows.size()>100) throw new IllegalArgumentException();
        Set<String> ids = new HashSet<>();
        for (Rocket rocket : rows) {
            FactBatch.validate(rocket.configuration);
            if (!ids.add(rocket.configuration.id)) throw new IllegalArgumentException();
            FactBatch.text(rocket.name);
            FactBatch.text(rocket.service);
            FactBatch.text(rocket.payloadDefinition);
            FactBatch.text(rocket.qualification);
        }
        SQLiteDatabase db = open();
        db.beginTransaction();
        try {
            for (Rocket rocket : rows) {
                Evidence e = rocket.configuration;
                if (!detailed) {
                    try (Cursor old = db.rawQuery("SELECT 1 FROM detailed_configuration WHERE id=?",
                            new String[]{e.id})) {
                        if (old.moveToFirst()) continue;
                    }
                }
                db.execSQL("INSERT OR REPLACE INTO configurations SELECT ?,?,?,?,?,?,?,?,?,?,(SELECT coalesce(max(touched),0)+1 FROM configurations) "
                    +"WHERE NOT EXISTS(SELECT 1 FROM configurations WHERE id=? AND ((fetched>? AND fetched<=?) OR updated>coalesce(?,-1)))",
                    new Object[]{e.id,rocket.name,rocket.service,e.source,e.fetched,e.updated,rocket.heightM,
                            rocket.payloadDefinition,rocket.payloadKg,rocket.qualification,e.id,e.fetched,System.currentTimeMillis(),e.updated});
                if (detailed) db.execSQL("INSERT OR IGNORE INTO detailed_configuration "
                        +"SELECT id FROM configurations WHERE id=? AND fetched=?",
                        new Object[]{e.id,e.fetched});
            }
            db.execSQL("DELETE FROM configurations WHERE id NOT IN "
                    +"(SELECT id FROM configurations ORDER BY touched DESC,id LIMIT 100)");
            db.execSQL("DELETE FROM detailed_configuration WHERE id NOT IN (SELECT id FROM configurations)");
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public Map<String,String> search(String term) {
        if (!FeatureFlags.permits(Source.CATALOGUE)) return Collections.emptyMap();
        Map<String,String> hits = new LinkedHashMap<>();
        try (Cursor c = open().rawQuery("SELECT id,name,service FROM configurations "
                +"WHERE instr(lower(name),lower(?))>0 OR instr(lower(id),lower(?))>0 "
                +"ORDER BY name COLLATE NOCASE,id LIMIT 100",new String[]{term.trim(),term.trim()})) {
            while (c.moveToNext()) hits.put(c.getString(0),c.getString(1)+" · "+c.getString(2)+" · "+c.getString(0));
        }
        return Collections.unmodifiableMap(hits);
    }

    public static final class Comparison {
        public final Rocket left,right;
        Comparison(Rocket left,Rocket right) {
            if (left.configuration.id.equals(right.configuration.id)) throw new IllegalArgumentException();
            this.left = left;
            this.right = right;
        }
    }

    public Comparison compare(String first,String second) {
        if (!FeatureFlags.permits(Source.CATALOGUE) || first.equals(second)) return null;
        Rocket a = detail(first), b = detail(second);
        return a==null || b==null ? null : new Comparison(a,b);
    }

    public Rocket detail(String id) {
        if (!FeatureFlags.permits(Source.CONFIGURATION)) return null;
        open().execSQL("UPDATE configurations SET touched=(SELECT max(touched)+1 FROM configurations) WHERE id=?",
                new Object[]{id});
        try (Cursor c = open().rawQuery("SELECT source,fetched,updated,name,height,definition,payload,service,"
                +"qualification FROM configurations WHERE id=?",new String[]{id})) {
            if (!c.moveToFirst()) return null;
            Evidence e = new Evidence(id,c.getString(0),c.getLong(1),c.isNull(2) ? null : c.getLong(2));
            return new Rocket(e,c.getString(3),c.isNull(4) ? null : c.getDouble(4),c.getString(5),
                    c.isNull(6) ? null : c.getDouble(6),c.getString(7),c.getString(8));
        }
    }
}
