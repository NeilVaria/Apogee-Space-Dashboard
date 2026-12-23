package com.apogee.dashboard.data;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Log;
import com.apogee.dashboard.core.domain.*;
import com.apogee.dashboard.data.cache.*;
import java.io.IOException;

/** IO worker only. Keep feed replacement independent of optional history failure. */
public final class MissionArchive extends SQLiteOpenHelper implements SnapshotStore {
    private final AtomicSnapshotStore live;
    private final Context context;

    public MissionArchive(Context app) {
        super(app, "expansion.db", null, 1);
        context = app;
        live = new AtomicSnapshotStore(app.getFilesDir());
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE changes(id TEXT, observed INTEGER, oldNet INTEGER, newNet INTEGER,"
                + " oldStatus TEXT, newStatus TEXT, updated INTEGER, source TEXT, version INTEGER, summary TEXT)");
        db.execSQL("CREATE INDEX by_launch ON changes(id, observed)");
    }

    @Override public void onConfigure(SQLiteDatabase db) {
        db.setMaximumSize(12L * 1024 * 1024);
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        throw new IllegalStateException("Missing archive migration");
    }

    @Override public LaunchSnapshot readLastGood() { return live.readLastGood(); }

    /** Keep snapshot selection and alarm delivery in one critical section with replacement. */
    public synchronized void reconcileLatest(android.net.Uri fired) {
        MissionAlerts.reconcile(context, live.readLastGood(), fired);
    }

    public enum PreferenceResult { SAVED, LIMIT, UNAVAILABLE, STORAGE_ERROR, SCHEDULE_UNAVAILABLE }

    static boolean canEdit(LaunchSnapshot snapshot,boolean favourite) {
        return snapshot!=null && !snapshot.isSynthetic() && (!favourite || !snapshot.isLoading());
    }

    /** Serial IO only. Pass desired states so queued duplicate taps are idempotent. */
    public synchronized PreferenceResult setMission(Launch launch,LaunchSnapshot snapshot,boolean favourite,
                                                     boolean pinned,boolean alert) {
        if (launch==null || !canEdit(snapshot,favourite))
            return PreferenceResult.UNAVAILABLE;
        String id = launch.getId();
        android.content.SharedPreferences prefs = MissionAlerts.prefs(context);
        java.util.Set<String> ids = new java.util.HashSet<>(
                prefs.getStringSet("ids",java.util.Collections.emptySet()));
        android.content.SharedPreferences.Editor edit = prefs.edit();
        if (favourite) {
            if (!ids.contains(id) && ids.size()>=20) return PreferenceResult.LIMIT;
            String encoded = MissionAlerts.save(launch,snapshot);
            if (encoded==null) return PreferenceResult.STORAGE_ERROR;
            edit.putString("saved."+id,encoded);
            ids.add(id);
            edit.putString("label."+id,launch.getName()).putBoolean("alert."+id,alert);
            if (pinned) edit.putString("pin",id);
        } else {
            ids.remove(id);
            edit.remove("label."+id).remove("saved."+id).remove("alert."+id).remove("armed."+id)
                    .remove("sent."+id);
        }
        if ((!favourite || !pinned) && id.equals(prefs.getString("pin",null))) edit.remove("pin");
        if (!edit.putStringSet("ids",ids).commit()) return PreferenceResult.STORAGE_ERROR;
        try {
            if (!favourite) MissionAlerts.cancel(context,id);
            reconcileLatest(null);
            return PreferenceResult.SAVED;
        } catch (RuntimeException unavailable) {
            return PreferenceResult.SCHEDULE_UNAVAILABLE;
        }
    }

    @Override public void writeAtomic(LaunchSnapshot snapshot) throws IOException {
        LaunchSnapshot before;
        synchronized (this) {
            before = live.readLastGood();
            live.writeAtomic(snapshot);
            try {
                MissionAlerts.reconcile(context, snapshot, null);
            } catch (RuntimeException error) {
                Log.w("MissionArchive", "Alarm reconciliation unavailable");
            }
        }
        // SQLite history work need not hold up a receiver reading the committed snapshot.
        if (before == null || snapshot.getFetchedAtUtc() <= before.getFetchedAtUtc()) return;
        try {
            SQLiteDatabase db = getWritableDatabase();
            db.beginTransaction();
            try {
                for (Launch l : snapshot.getLaunches()) {
                    Launch old = before.findById(l.getId());
                    if (!MissionPolicy.changed(old, l)) continue;
                    String summary = describe(old) + " → " + describe(l);
                    db.execSQL("INSERT INTO changes VALUES(?,?,?,?,?,?,?,?,?,?)", new Object[]{
                            l.getId(), snapshot.getFetchedAtUtc(), old.getNetUtc(), l.getNetUtc(),
                            old.getStatus().name(), l.getStatus().name(), l.getSourceUpdatedUtc(),
                            snapshot.getSource(), snapshot.getSchemaVersion(), summary});
                    db.execSQL("DELETE FROM changes WHERE id=? AND rowid NOT IN "
                            + "(SELECT rowid FROM changes WHERE id=? ORDER BY rowid DESC LIMIT 20)",
                            new Object[]{l.getId(), l.getId()});
                }
                db.execSQL("DELETE FROM changes WHERE rowid NOT IN "
                        + "(SELECT rowid FROM changes ORDER BY rowid DESC LIMIT 500)");
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        } catch (RuntimeException ex) {
            Log.w("MissionArchive", "History unavailable, feed preserved");
        }
    }

    private static String describe(Launch l) {
        return l.getStatus().name() + " · " + TimeFormatter.formatLaunchScheduleSummary(l);
    }

    public String observations(String id) {
        StringBuilder result = new StringBuilder();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT observed,summary FROM changes WHERE id=? ORDER BY rowid DESC LIMIT 20",
                new String[]{id})) {
            while (c.moveToNext()) {
                result.append(TimeFormatter.formatUtcDateTime(c.getLong(0))).append("\n")
                        .append(c.getString(1)).append("\n\n");
            }
        } catch (RuntimeException ex) {
            return "History unavailable";
        }
        return result.length() > 0 ? result.toString() : "No changes observed on this device";
    }
}
