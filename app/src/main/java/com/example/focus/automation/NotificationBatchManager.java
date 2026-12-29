package com.example.focus.automation;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.NotificationBatchEngine;
import com.example.focus.receiver.NotificationBatchReceiver;
import com.example.focus.util.NotificationHelper;

import java.util.List;

/**
 * Schedules scheduled notification batch delivery alarms and delivers queued digests.
 */
public class NotificationBatchManager {

    public static final String ACTION_DELIVER_BATCH = "com.example.focus.ACTION_DELIVER_NOTIF_BATCH";
    private static final int REQ_BATCH_ALARM = 8401;

    public static void scheduleNextBatch(Context context) {
        if (context == null) return;
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        Intent intent = new Intent(context, NotificationBatchReceiver.class);
        intent.setAction(ACTION_DELIVER_BATCH);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pi = PendingIntent.getBroadcast(context, REQ_BATCH_ALARM, intent, flags);

        FocusPreferences prefs = new FocusPreferences(context);
        if (!prefs.isNotifBatchEnabled() || !prefs.isNotificationFilterEnabled()) {
            am.cancel(pi);
            return;
        }

        long triggerAt = NotificationBatchEngine.getNextBatchTimeMs(
                System.currentTimeMillis(), prefs.getNotifBatchTimes());

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
            } else {
                am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi);
            }
        } catch (Exception ignored) {}
    }

    public static int deliverNow(Context context) {
        if (context == null) return 0;
        FocusPreferences prefs = new FocusPreferences(context);
        List<NotificationBatchEngine.QueuedItem> queued = prefs.popBatchedNotifications();
        if (queued.isEmpty()) {
            return 0;
        }
        String summary = NotificationBatchEngine.buildDigestSummary(queued);
        StringBuilder details = new StringBuilder();
        int maxLines = Math.min(queued.size(), 10);
        for (int i = 0; i < maxLines; i++) {
            NotificationBatchEngine.QueuedItem item = queued.get(i);
            if (details.length() > 0) details.append("\n");
            details.append("• ").append(item.appLabel);
            if (!item.title.isEmpty()) details.append(": ").append(item.title);
            if (!item.text.isEmpty()) details.append(" — ").append(item.text);
        }
        if (queued.size() > maxLines) {
            details.append("\n+").append(queued.size() - maxLines).append(" more");
        }
        NotificationHelper.postBatchSummaryNotification(context, queued.size(), summary, details.toString());
        return queued.size();
    }
}
