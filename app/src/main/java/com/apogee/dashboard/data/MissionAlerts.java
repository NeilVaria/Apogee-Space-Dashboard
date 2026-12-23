package com.apogee.dashboard.data;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.util.Base64;
import android.util.Log;
import com.apogee.dashboard.ApogeeApplication;
import com.apogee.dashboard.R;
import com.apogee.dashboard.core.domain.*;
import com.apogee.dashboard.data.cache.*;
import java.util.*;

/** Local only. Never poll from this receiver. ID and NET together identify an armed reminder. */
public final class MissionAlerts extends BroadcastReceiver {
    private static final String CHANNEL = "mission-reminders";
    private static final String FIRE = "com.apogee.dashboard.REMINDER";

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("missions", Context.MODE_PRIVATE);
    }

    public static Launch readSaved(Context c, String id) {
        String body = prefs(c).getString("saved." + id, null);
        if (body == null) return null;
        try {
            LaunchSnapshot s = SnapshotJsonCodec.decodeFromUtf8Bytes(Base64.decode(body, Base64.NO_WRAP));
            return s == null ? null : s.findById(id);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public static String save(Launch l, LaunchSnapshot s) {
        if (s.isSynthetic()) return null;
        try {
            return Base64.encodeToString(SnapshotJsonCodec.encodeToUtf8Bytes(new LaunchSnapshot(
                    1, s.getFetchedAtUtc(), s.getSource(), false, false, false, null, null,
                    Collections.singletonList(l))), Base64.NO_WRAP);
        } catch (Exception badRecord) {
            return null;
        }
    }

    // Separate from network IO so a slow request cannot consume the receiver deadline.
    private static final java.util.concurrent.ExecutorService alarms =
            new java.util.concurrent.ThreadPoolExecutor(1,1,30,java.util.concurrent.TimeUnit.SECONDS,
                    new java.util.concurrent.ArrayBlockingQueue<>(32),r -> new Thread(r,"mission-reconcile"));

    public static void restore(ApogeeApplication app) {
        enqueue(app,null,() -> {});
    }

    private static void enqueue(ApogeeApplication app,Uri fired,Runnable finish) {
        try {
            AlarmWork.submit(alarms,() -> {
                try {
                    if (!prefs(app).getStringSet("ids",Collections.emptySet()).isEmpty())
                        app.getArchive().reconcileLatest(fired);
                } catch (RuntimeException failure) {
                    Log.w("MissionAlerts","Local alarm unavailable");
                }
            },finish);
        } catch (RuntimeException busy) {
            Log.w("MissionAlerts","Local alarm worker unavailable");
        }
    }

    @Override public void onReceive(Context context,Intent intent) {
        ApogeeApplication app = (ApogeeApplication) context.getApplicationContext();
        Uri fired = FIRE.equals(intent.getAction()) ? intent.getData() : null;
        PendingResult pending = goAsync();
        enqueue(app,fired,pending::finish);
    }

    public static void cancel(Context c, String id) {
        Uri key = Uri.parse("apogee://reminder").buildUpon().appendPath(id).build();
        Intent alarm = new Intent(c, MissionAlerts.class).setAction(FIRE).setData(key);
        AlarmManager manager = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (manager != null) manager.cancel(PendingIntent.getBroadcast(c, 0, alarm, flags()));
    }

    private static int flags() {
        return Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
    }

    static void reconcile(Context c, LaunchSnapshot s, Uri fired) {
        if (s != null && s.isSynthetic()) return;
        SharedPreferences p = prefs(c);
        AlarmManager manager = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (manager == null) return;
        long now = System.currentTimeMillis();
        SharedPreferences.Editor edit = p.edit();
        List<Runnable> effects = new ArrayList<>();
        Set<String> ids = new HashSet<>(p.getStringSet("ids",Collections.emptySet()));
        if (ids.isEmpty()) return;
        for (String id : ids) {
            Uri key = Uri.parse("apogee://reminder").buildUpon().appendPath(id).build();
            // Only startup and schedule changes reconcile every mission. A fired token owns one ID.
            if (fired!=null && !key.equals(fired)) continue;
            Launch l = s==null ? null : s.findById(id);
            long age = s==null ? Long.MAX_VALUE : now-s.getFetchedAtUtc();
            if (l!=null && fired==null) {
                String body = save(l,s);
                if (body!=null) edit.putString("saved."+id,body);
            }
            String armed = "armed."+id;
            String sent = "sent."+id;
            AlarmWork.Action action = AlarmWork.decide(l,age,now,p.getLong(armed,-1),
                    p.getLong(sent,-1),p.getBoolean("alert."+id,false),fired!=null);
            edit.remove(armed);
            if (action==AlarmWork.Action.CANCEL) {
                effects.add(() -> cancel(c,id));
                continue;
            }
            long net = l.getNetUtc();
            if (action==AlarmWork.Action.DELIVER) {
                if (c.getSystemService(Context.NOTIFICATION_SERVICE)==null ||
                        (Build.VERSION.SDK_INT>=33 && c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                                !=android.content.pm.PackageManager.PERMISSION_GRANTED)) continue;
                // At most once per armed NET. A crash after this durable claim can lose an alert.
                edit.putLong(sent,net);
                effects.add(() -> {
                    if (enabled(p,id) && p.getLong(sent,-1)==net && System.currentTimeMillis()<net)
                        notifyUser(c,l,s.getFetchedAtUtc(),age>1800000);
                });
            } else {
                edit.putLong(armed,net);
                effects.add(() -> {
                    if (!enabled(p,id) || p.getLong(armed,-1)!=net) return;
                    Intent alarm = new Intent(c,MissionAlerts.class).setAction(FIRE).setData(key);
                    PendingIntent token = PendingIntent.getBroadcast(c,0,alarm,flags());
                    // Replacing an identical token removes its previous schedule without a cancellation gap.
                    if (action==AlarmWork.Action.ARM)
                        manager.setWindow(AlarmManager.RTC_WAKEUP,net-MissionPolicy.LEAD,60000L,token);
                    else manager.set(AlarmManager.RTC_WAKEUP,now+1000,token);
                });
            }
        }
        AlarmWork.afterCommit(edit::commit,() -> {
            RuntimeException failure = null;
            for (Runnable effect : effects) {
                try { effect.run(); }
                catch (RuntimeException unavailable) { failure = unavailable; }
            }
            if (failure!=null) throw failure;
        });
    }

    private static boolean enabled(SharedPreferences p,String id) {
        return p.getBoolean("alert."+id,false)
                && p.getStringSet("ids",Collections.emptySet()).contains(id);
    }

    @android.annotation.SuppressLint("MissingPermission")
    private static void notifyUser(Context c, Launch l, long fetched, boolean stale) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null || (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(
                android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)) return;
        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Launch reminders",
                    NotificationManager.IMPORTANCE_DEFAULT));
            builder = new Notification.Builder(c, CHANNEL);
        } else {
            builder = new Notification.Builder(c);
        }
        String text = "Last checked " + TimeFormatter.formatClockTimeUk(fetched)
                + (stale ? " UK · schedule may have changed" : " UK · check APOGEE for current status");
        nm.notify(l.getId(), 1, builder.setSmallIcon(R.drawable.ic_launcher_apogee)
                .setContentTitle("Scheduled reminder · " + l.getName()).setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text)).setAutoCancel(true).build());
    }
}
