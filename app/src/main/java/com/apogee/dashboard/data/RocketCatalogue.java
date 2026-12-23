package com.apogee.dashboard.data;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.apogee.dashboard.core.domain.MissionFacts.*;
import java.util.*;

/** Offline configuration catalogue. No table or provider access until invoked on the IO worker. */
public final class RocketCatalogue {
    private final MissionArchive archive;
    public RocketCatalogue(MissionArchive archive) { this.archive = archive; }

    private SQLiteDatabase open() {
        SQLiteDatabase db = archive.getWritableDatabase();
        db.execSQL("CREATE TABLE IF NOT EXISTS configurations(id TEXT PRIMARY KEY,name TEXT,service TEXT,"
                +"source TEXT,fetched INTEGER,updated INTEGER,height REAL,definition TEXT,payload REAL,qualification TEXT,touched INTEGER)");
        return db;
    }

    public void save(Rocket rocket) {
        Evidence e = rocket.configuration;
        SQLiteDatabase db = open();
        db.beginTransaction();
        try {
            db.execSQL("INSERT OR REPLACE INTO configurations SELECT ?,?,?,?,?,?,?,?,?,?,(SELECT coalesce(max(touched),0)+1 FROM configurations) "
                    +"WHERE NOT EXISTS(SELECT 1 FROM configurations WHERE id=? AND (fetched>? OR updated>coalesce(?,-1)))",
                    new Object[]{e.id,rocket.name,rocket.service,e.source,e.fetched,e.updated,rocket.heightM,
                            rocket.payloadDefinition,rocket.payloadKg,rocket.qualification,e.id,e.fetched,e.updated});
            db.execSQL("DELETE FROM configurations WHERE id NOT IN "
                    +"(SELECT id FROM configurations ORDER BY touched DESC,id LIMIT 100)");
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public Map<String,String> search(String term) {
        Map<String,String> hits = new LinkedHashMap<>();
        try (Cursor c = open().rawQuery("SELECT id,name,service FROM configurations "
                +"WHERE instr(lower(name),lower(?))>0 OR instr(lower(id),lower(?))>0 "
                +"ORDER BY name COLLATE NOCASE,id LIMIT 100",new String[]{term.trim(),term.trim()})) {
            while (c.moveToNext()) hits.put(c.getString(0),c.getString(1)+" · "+c.getString(2)+" · "+c.getString(0));
        }
        return hits;
    }

    public Rocket detail(String id) {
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
