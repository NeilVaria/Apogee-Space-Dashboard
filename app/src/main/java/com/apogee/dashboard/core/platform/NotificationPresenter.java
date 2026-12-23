package com.apogee.dashboard.core.platform;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import com.apogee.dashboard.MainActivity;
import com.apogee.dashboard.R;
import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.TimeFormatter;

/**
 * UI-owned notification presentation seam (P1-01): uses a monochrome transparent PNG
 * status-bar icon (API 22 safe) and attaches a tap PendingIntent opening MainActivity
 * directly to the reminded mission's detail screen.
 */
public final class NotificationPresenter {
    public static final String CHANNEL_REMINDERS = "mission-reminders";
    public static final String EXTRA_OPEN_LAUNCH_ID = "com.apogee.dashboard.EXTRA_OPEN_LAUNCH_ID";

    private NotificationPresenter() {
    }

    @SuppressLint("MissingPermission")
    public static void showLaunchReminder(Context context, Launch launch, long fetchedAtUtc, boolean stale) {
        if (context == null || launch == null) {
            return;
        }
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) {
            return;
        }
        if (Build.VERSION.SDK_INT >= 33
                && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return;
        }

        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_REMINDERS,
                    context.getString(R.string.notification_channel_reminders),
                    NotificationManager.IMPORTANCE_DEFAULT);
            nm.createNotificationChannel(channel);
            builder = new Notification.Builder(context, CHANNEL_REMINDERS);
        } else {
            builder = new Notification.Builder(context);
        }

        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.setAction(Intent.ACTION_VIEW);
        openIntent.setData(android.net.Uri.parse("apogee://launch/" + launch.getId()));
        openIntent.putExtra(EXTRA_OPEN_LAUNCH_ID, launch.getId());
        openIntent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) {
            piFlags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent contentIntent = PendingIntent.getActivity(
                context,
                launch.getId().hashCode(),
                openIntent,
                piFlags);

        String timeText = TimeFormatter.formatClockTimeUk(fetchedAtUtc);
        String body = stale
                ? context.getString(R.string.notification_reminder_body_stale, timeText)
                : context.getString(R.string.notification_reminder_body_fresh, timeText);
        String title = context.getString(R.string.notification_reminder_title, launch.getName());

        Notification notification = builder
                .setSmallIcon(R.drawable.ic_stat_apogee)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .build();

        nm.notify(launch.getId(), 1, notification);
    }
}
