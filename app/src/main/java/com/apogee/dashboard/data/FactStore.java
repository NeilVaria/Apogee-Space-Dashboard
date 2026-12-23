package com.apogee.dashboard.data;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.apogee.dashboard.core.domain.*;
import com.apogee.dashboard.core.domain.MissionFacts.*;
import com.apogee.dashboard.core.flags.FeatureFlags;
import com.apogee.dashboard.core.flags.FeatureFlags.Source;
import java.util.*;

/** Normalized rows only. IO executor, no provider access or startup queries. */
public final class FactStore {
    private final MissionArchive archive;
    private final HistoryStore history;

    public FactStore(MissionArchive archive,HistoryStore history) {
        this.archive = archive;
        this.history = history;
    }

    private SQLiteDatabase open() {
        SQLiteDatabase db = archive.getWritableDatabase();
        history.open();
        db.beginTransaction();
        try {
            createTables(db);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
        return db;
    }

    private static void createTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS fact_section(launch TEXT,kind TEXT,source TEXT,fetched INTEGER,updated INTEGER,coverage TEXT,link TEXT,config TEXT,PRIMARY KEY(launch,kind))");
        db.execSQL("CREATE TABLE IF NOT EXISTS payload(launch TEXT,id TEXT,source TEXT,fetched INTEGER,updated INTEGER,name TEXT,orbit TEXT,kg REAL,PRIMARY KEY(launch,id))");
        db.execSQL("CREATE TABLE IF NOT EXISTS booster(id TEXT PRIMARY KEY,source TEXT,fetched INTEGER,updated INTEGER,serial TEXT,status TEXT,flights INTEGER)");
        db.execSQL("CREATE TABLE IF NOT EXISTS stage(launch TEXT,id TEXT,booster TEXT,plan TEXT,outcome TEXT,reused INTEGER,PRIMARY KEY(launch,id))");
        db.execSQL("CREATE TABLE IF NOT EXISTS milestone(id TEXT PRIMARY KEY,source TEXT,fetched INTEGER,updated INTEGER,description TEXT,phase TEXT,time INTEGER,precision TEXT,link TEXT)");
    }

    private static Long number(Cursor c,int column) {
        return c.isNull(column) ? null : c.getLong(column);
    }

    private static Evidence evidence(Cursor c) {
        return new Evidence(c.getString(0),c.getString(1),c.getLong(2),number(c,3));
    }

    private static boolean fresh(SQLiteDatabase db,String sql,String[] args,Evidence next) {
        try (Cursor c = db.rawQuery(sql,args)) {
            if (!c.moveToFirst()) return true;
            return (next.fetched>=c.getLong(0) || c.getLong(0)>System.currentTimeMillis()) && (c.isNull(1)
                    || (next.updated!=null && next.updated>=c.getLong(1)));
        }
    }

    private static boolean section(SQLiteDatabase db,FactBatch batch,String kind) {
        Evidence e = batch.launch;
        if (!fresh(db,"SELECT fetched,updated FROM fact_section WHERE launch=? AND kind=?",
                new String[]{e.id,kind},e)) return false;
        db.execSQL("INSERT OR REPLACE INTO fact_section VALUES(?,?,?,?,?,?,?,?)",
                new Object[]{e.id,kind,e.source,e.fetched,e.updated,batch.coverage,batch.link,
                        kind.equals("configuration") ? batch.configuration : null});
        return true;
    }

    interface PayloadCheck { boolean accepts(Payload payload); }

    // Check every child before updating the slice header or deleting any child.
    static boolean replacePayloads(List<Payload> rows,PayloadCheck check) {
        if (rows==null) return false;
        for (Payload row : rows) if (!check.accepts(row)) return false;
        return true;
    }

    void save(FactBatch batch) {
        SQLiteDatabase db = open();
        String id = batch.launch.id;
        db.beginTransaction();
        try {
            if (batch.configuration!=null) section(db,batch,"configuration");
            if (replacePayloads(batch.payloads,p -> fresh(db,
                    "SELECT fetched,updated FROM payload WHERE launch=? AND id=?",
                    new String[]{id,p.record.id},p.record)) && section(db,batch,"payload")) {
                db.execSQL("DELETE FROM payload WHERE launch=?",new Object[]{id});
                for (Payload p : batch.payloads) {
                    Evidence e = p.record;
                    db.execSQL("INSERT INTO payload VALUES(?,?,?,?,?,?,?,?)",
                            new Object[]{id,e.id,e.source,e.fetched,e.updated,p.name,p.orbit,p.kilograms});
                }
            }
            if (batch.stages!=null && section(db,batch,"stage")) {
                db.execSQL("DELETE FROM stage WHERE launch=?",new Object[]{id});
                for (Map.Entry<String,Stage> row : batch.stages.entrySet()) {
                    Stage s = row.getValue();
                    Evidence e = s.booster;
                    if (fresh(db,"SELECT fetched,updated FROM booster WHERE id=?",new String[]{e.id},e))
                        db.execSQL("INSERT OR REPLACE INTO booster VALUES(?,?,?,?,?,?,?)",
                                new Object[]{e.id,e.source,e.fetched,e.updated,s.serial,s.status,s.documentedFlights});
                    db.execSQL("INSERT INTO stage VALUES(?,?,?,?,?,?)",new Object[]{id,row.getKey(),e.id,
                            s.plan,s.outcome.name(),s.reused==null ? null : (s.reused ? 1 : 0)});
                }
            }
            trim(db);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    static void trim(SQLiteDatabase db) {
        db.execSQL("DELETE FROM fact_section WHERE launch NOT IN (SELECT launch FROM fact_section GROUP BY launch ORDER BY max(fetched) DESC,launch LIMIT 20) AND (kind!='stage' OR launch NOT IN (SELECT id FROM history))");
        db.execSQL("DELETE FROM payload WHERE launch NOT IN (SELECT launch FROM fact_section WHERE kind='payload')");
        db.execSQL("DELETE FROM stage WHERE launch NOT IN (SELECT launch FROM fact_section WHERE kind='stage')");
        db.execSQL("DELETE FROM booster WHERE id NOT IN (SELECT DISTINCT booster FROM stage)");
        db.execSQL("DELETE FROM booster WHERE id NOT IN (SELECT id FROM booster ORDER BY fetched DESC,id LIMIT 100)");
        db.execSQL("DELETE FROM fact_section WHERE kind='stage' AND launch IN (SELECT launch FROM stage WHERE booster NOT IN (SELECT id FROM booster))");
        db.execSQL("DELETE FROM stage WHERE launch NOT IN (SELECT launch FROM fact_section WHERE kind='stage')");
        db.execSQL("DELETE FROM booster WHERE id NOT IN (SELECT DISTINCT booster FROM stage)");
    }

    public static final class Section {
        public final Evidence record;
        public final String coverage,link;
        Section(Cursor c) {
            record = evidence(c);
            coverage = c.getString(4);
            link = c.getString(5);
        }
    }

    public static final class Mission {
        public final String launchId,configurationId;
        public final List<Payload> payloads;
        public final List<Stage> stages;
        public final Map<String,Section> sections;
        Mission(String id,String config,List<Payload> payloads,List<Stage> stages,Map<String,Section> sections) {
            launchId = id;
            configurationId = config;
            this.payloads = Collections.unmodifiableList(payloads);
            this.stages = Collections.unmodifiableList(stages);
            this.sections = Collections.unmodifiableMap(sections);
        }
    }

    private static List<Stage> stages(SQLiteDatabase db,String id) {
        List<Stage> rows = new ArrayList<>();
        String query = "SELECT b.id,b.source,b.fetched,b.updated,s.launch,s.plan,s.outcome,b.flights,b.serial,b.status,s.reused"
                +" FROM stage s JOIN booster b ON s.booster=b.id"
                +(id==null ? "" : " WHERE s.launch=?")+" ORDER BY s.launch,s.id";
        try (Cursor c = db.rawQuery(query,id==null ? null : new String[]{id})) {
            while (c.moveToNext()) rows.add(new Stage(evidence(c),c.getString(4),c.getString(5),
                    Recovery.valueOf(c.getString(6)),c.isNull(7) ? null : c.getInt(7),
                    c.getString(8),c.getString(9),c.isNull(10) ? null : c.getInt(10)==1));
        }
        return rows;
    }

    public Mission mission(String id) {
        List<Payload> payloads = new ArrayList<>();
        List<Stage> stages = new ArrayList<>();
        Map<String,Section> sections = new LinkedHashMap<>();
        String config = null;
        if (FeatureFlags.permits(Source.DETAIL)) {
            SQLiteDatabase db = open();
            try (Cursor c = db.rawQuery("SELECT launch,source,fetched,updated,coverage,link,kind,config FROM fact_section WHERE launch=? ORDER BY kind",new String[]{id})) {
                while (c.moveToNext()) {
                    String kind = c.getString(6);
                    if (kind.equals("stage") && !FeatureFlags.permits(Source.LAUNCHER)) continue;
                    if (kind.equals("configuration")) {
                        if (!FeatureFlags.permits(Source.CONFIGURATION)) continue;
                        config = c.getString(7);
                    }
                    sections.put(kind,new Section(c));
                }
            }
            try (Cursor c = db.rawQuery("SELECT id,source,fetched,updated,name,orbit,kg FROM payload WHERE launch=? ORDER BY id",new String[]{id})) {
                while (c.moveToNext()) payloads.add(new Payload(evidence(c),id,c.getString(4),
                        c.getString(5),c.isNull(6) ? null : c.getDouble(6)));
            }
            if (sections.containsKey("stage")) stages = stages(db,id);
        }
        return new Mission(id,config,payloads,stages,sections);
    }

    public Fleet fleet(long asOf) {
        List<Launch> launches = Collections.emptyList();
        Long oldest = null;
        List<Stage> boosters = Collections.emptyList();
        if (FeatureFlags.permits(Source.HISTORY)) {
            SQLiteDatabase db = open();
            db.beginTransaction();
            try {
                launches = history.loadThrough(asOf);
                try (Cursor c = db.rawQuery("SELECT min(fetched) FROM history WHERE fetched<=?",
                        new String[]{String.valueOf(asOf)})) {
                    if (c.moveToFirst()) oldest = number(c,0);
                }
                if (FeatureFlags.permits(Source.DETAIL) && FeatureFlags.permits(Source.LAUNCHER))
                    boosters = stages(db,null);
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
        }
        return new Fleet(launches,boosters,asOf,oldest);
    }

    void saveMilestones(List<Event> records,Map<String,String> links,long asOf) {
        List<Event> selected = MissionFacts.milestones(records,asOf);
        SQLiteDatabase db = open();
        db.beginTransaction();
        try {
            for (Event event : selected) {
                Evidence e = event.record;
                FactBatch.validate(e);
                String url = links.get(e.id);
                if (!Webcast.allowed(true,url) || !e.id.matches("[A-Za-z0-9_-]+:[A-Za-z0-9_-]+:[A-Za-z0-9_-]+"))
                    throw new IllegalArgumentException();
                if (fresh(db,"SELECT fetched,updated FROM milestone WHERE id=?",new String[]{e.id},e))
                    db.execSQL("INSERT OR REPLACE INTO milestone VALUES(?,?,?,?,?,?,?,?,?)",new Object[]{
                            e.id,e.source,e.fetched,e.updated,FactBatch.text(event.text),event.phase.name(),
                            event.time,event.precision.name(),url});
            }
            db.execSQL("DELETE FROM milestone WHERE id NOT IN (SELECT id FROM milestone ORDER BY CASE WHEN precision='UNKNOWN' THEN NULL ELSE time END DESC,id DESC LIMIT 50)");
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    public static final class Milestones {
        public final List<Event> events;
        public final Map<String,String> links;
        Milestones(List<Event> events,Map<String,String> links) {
            this.events = Collections.unmodifiableList(events);
            this.links = Collections.unmodifiableMap(links);
        }
    }

    public Milestones milestones(long asOf) {
        List<Event> rows = new ArrayList<>();
        Map<String,String> links = new LinkedHashMap<>();
        if (FeatureFlags.permits(Source.STARSHIP)) {
            try (Cursor c = open().rawQuery("SELECT * FROM milestone WHERE fetched<=? AND (updated IS NULL OR updated<=?)",
                    new String[]{String.valueOf(asOf),String.valueOf(asOf)})) {
                while (c.moveToNext()) {
                    Evidence e = evidence(c);
                    rows.add(new Event(e,c.getString(4),Phase.valueOf(c.getString(5)),number(c,6),
                            LaunchPrecision.fromName(c.getString(7))));
                    links.put(e.id,c.getString(8));
                }
            }
        }
        return new Milestones(MissionFacts.milestones(rows,asOf),links);
    }
}
