package com.example.focus.util;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;

import com.example.focus.R;
import com.example.focus.ui.NotificationBlockActivity;

public class NotificationHelper {

    public static final String CHANNEL_SILENT_ID = "focus_silent_notifications";
    private static final String GROUP_SILENT = "focus_silent_group";
    private static final int GROUP_SUMMARY_ID = 900100;

    public static boolean hasNotificationListenerPermission(Context context) {
        String pkgName = context.getPackageName();
        final String flat = Settings.Secure.getString(context.getContentResolver(), "enabled_notification_listeners");
        if (!TextUtils.isEmpty(flat)) {
            final String[] names = flat.split(":");
            for (String name : names) {
                final ComponentName cn = ComponentName.unflattenFromString(name);
                if (cn != null && TextUtils.equals(pkgName, cn.getPackageName())) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean hasPostNotificationsPermission(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    public static void openNotificationListenerSettings(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                Intent detail = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS);
                detail.putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                        new ComponentName(context, com.example.focus.service.FocusNotificationListenerService.class).flattenToString());
                detail.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(detail);
                return;
            } catch (Exception ignored) {}
        }
        Intent intent = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
    }

    public static void ensureSilentChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            NotificationChannel channel = nm.getNotificationChannel(CHANNEL_SILENT_ID);
            if (channel == null) {
                // IMPORTANCE_MIN hides heads-up banners AND status bar icons, keeping entries visible only
                // when the user explicitly opens the notification shade.
                channel = new NotificationChannel(
                        CHANNEL_SILENT_ID,
                        "Silent Filtered Notifications",
                        NotificationManager.IMPORTANCE_MIN
                );
                channel.setDescription("Notifications held quietly so they don't pop up on screen.");
                channel.setShowBadge(false);
                channel.enableVibration(false);
                channel.enableLights(false);
                channel.setSound(null, null);
                channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
                nm.createNotificationChannel(channel);
            }
        }
    }

    public static void postSilentMirroredNotification(Context context,
                                                      StatusBarNotification sbn,
                                                      String title,
                                                      String text) {
        if (context == null || sbn == null) return;
        if (!hasPostNotificationsPermission(context)) return;

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        ensureSilentChannel(context);

        String pkg = sbn.getPackageName();
        String appLabel = pkg;
        try {
            PackageManager pm = context.getPackageManager();
            appLabel = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception ignored) {}

        Notification source = sbn.getNotification();
        PendingIntent tapIntent = source != null ? source.contentIntent : null;
        if (tapIntent == null) {
            Intent launch = context.getPackageManager().getLaunchIntentForPackage(pkg);
            if (launch == null) {
                launch = new Intent(context, NotificationBlockActivity.class);
            }
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                piFlags |= PendingIntent.FLAG_IMMUTABLE;
            }
            tapIntent = PendingIntent.getActivity(context, Math.abs(pkg.hashCode()), launch, piFlags);
        }

        String displayTitle = !TextUtils.isEmpty(title) ? appLabel + " · " + title : appLabel;
        String displayText = !TextUtils.isEmpty(text) ? text : "";

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(context, CHANNEL_SILENT_ID)
                : new Notification.Builder(context);

        builder.setSmallIcon(R.drawable.ic_bw_notif)
                .setContentTitle(displayTitle)
                .setContentText(displayText)
                .setStyle(new Notification.BigTextStyle().bigText(displayText))
                .setWhen(sbn.getPostTime() > 0 ? sbn.getPostTime() : System.currentTimeMillis())
                .setShowWhen(true)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(tapIntent)
                .setGroup(GROUP_SILENT)
                .setDefaults(0);

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setPriority(Notification.PRIORITY_MIN);
            builder.setSound(null);
            builder.setVibrate(new long[0]);
        }

        int notifId = 900101 + (Math.abs(sbn.getKey().hashCode()) % 50000);
        try {
            nm.notify(notifId, builder.build());

            // Quiet group summary so multiple filtered notifications stay neatly collapsed in the shade
            Intent digestIntent = new Intent(context, NotificationBlockActivity.class);
            digestIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int sumFlags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                sumFlags |= PendingIntent.FLAG_IMMUTABLE;
            }
            PendingIntent summaryPi = PendingIntent.getActivity(context, GROUP_SUMMARY_ID, digestIntent, sumFlags);

            Notification.Builder summary = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    ? new Notification.Builder(context, CHANNEL_SILENT_ID)
                    : new Notification.Builder(context);
            summary.setSmallIcon(R.drawable.ic_bw_notif)
                    .setContentTitle("Silent Notifications")
                    .setContentText("Held quietly by Focus")
                    .setGroup(GROUP_SILENT)
                    .setGroupSummary(true)
                    .setOnlyAlertOnce(true)
                    .setAutoCancel(true)
                    .setContentIntent(summaryPi)
                    .setDefaults(0);
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                summary.setPriority(Notification.PRIORITY_MIN);
            }
            nm.notify(GROUP_SUMMARY_ID, summary.build());
        } catch (Exception ignored) {}
    }

    public static final String CHANNEL_BATCH_ID = "focus_batch_digest";
    private static final int BATCH_DIGEST_NOTIF_ID = 900200;

    public static void ensureBatchChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (nm.getNotificationChannel(CHANNEL_BATCH_ID) == null) {
                NotificationChannel channel = new NotificationChannel(
                        CHANNEL_BATCH_ID,
                        "Notification Batch Summary",
                        NotificationManager.IMPORTANCE_DEFAULT
                );
                channel.setDescription("Scheduled summary digests (e.g. 12:30, 17:30, 20:30).");
                channel.setShowBadge(true);
                nm.createNotificationChannel(channel);
            }
        }
    }

    public static void postBatchSummaryNotification(Context context,
                                                    int count,
                                                    String summaryLine,
                                                    String detailLines) {
        if (context == null || count <= 0) return;
        if (!hasPostNotificationsPermission(context)) return;

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        ensureBatchChannel(context);

        Intent openIntent = new Intent(context, NotificationBlockActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pi = PendingIntent.getActivity(context, BATCH_DIGEST_NOTIF_ID, openIntent, flags);

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(context, CHANNEL_BATCH_ID)
                : new Notification.Builder(context);

        builder.setSmallIcon(R.drawable.ic_bw_notif)
                .setContentTitle(count + " notification" + (count == 1 ? "" : "s") + " in your batch")
                .setContentText(summaryLine)
                .setStyle(new Notification.BigTextStyle().bigText(
                        detailLines != null && !detailLines.isEmpty() ? detailLines : summaryLine))
                .setAutoCancel(true)
                .setContentIntent(pi);
        try {
            nm.notify(BATCH_DIGEST_NOTIF_ID, builder.build());
        } catch (Exception ignored) {}
    }
}
