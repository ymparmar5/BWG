package com.example.focus.automation;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.example.focus.data.FocusPreferences;
import com.example.focus.model.MeetingReminderItem;
import com.example.focus.receiver.MeetingReminderReceiver;

import java.util.List;

/**
 * Schedules, cancels, and restores AlarmManager alerts for Meeting Reminders.
 * Falls back safely to setAndAllowWhileIdle when exact alarms are not permitted.
 */
public class MeetingReminderManager {

    public static final String CHANNEL_MEETINGS_ID = "focus_meeting_reminders";

    public static void ensureChannel(Context context) {
        if (context == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel channel = nm.getNotificationChannel(CHANNEL_MEETINGS_ID);
        if (channel == null) {
            channel = new NotificationChannel(
                    CHANNEL_MEETINGS_ID,
                    "Meeting Reminders",
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("High-priority alerts before your scheduled meetings.");
            channel.enableVibration(true);
            channel.enableLights(true);
            nm.createNotificationChannel(channel);
        }
    }

    public static int requestCodeForId(String meetingId) {
        if (meetingId == null) return 50000;
        return 50000 + (meetingId.hashCode() & 0x0FFFFFFF);
    }

    public static void scheduleReminder(Context context, MeetingReminderItem item) {
        if (context == null || item == null) return;
        cancelReminder(context, item.getId());
        if (item.isCompleted()) return;

        long now = System.currentTimeMillis();
        long triggerMs = item.getTriggerTimeMs();
        if (triggerMs <= now) {
            // If reminder lead time passed but the meeting itself hasn't started yet, notify immediately at +2s
            if (item.getMeetingTimeMs() > now) {
                triggerMs = now + 2_000L;
            } else {
                return;
            }
        }

        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        PendingIntent pi = buildBroadcastPendingIntent(context, item);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (am.canScheduleExactAlarms()) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi);
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi);
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi);
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, triggerMs, pi);
            }
        } catch (SecurityException ignored) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi);
            } else {
                am.set(AlarmManager.RTC_WAKEUP, triggerMs, pi);
            }
        }
    }

    public static void cancelReminder(Context context, String meetingId) {
        if (context == null || meetingId == null) return;
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent intent = new Intent(context, MeetingReminderReceiver.class);
        intent.setAction(MeetingReminderReceiver.ACTION_MEETING_ALERT);
        PendingIntent pi = PendingIntent.getBroadcast(
                context,
                requestCodeForId(meetingId),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        am.cancel(pi);
    }

    public static void rescheduleAll(Context context) {
        if (context == null) return;
        FocusPreferences prefs = new FocusPreferences(context);
        List<MeetingReminderItem> list = prefs.getMeetingReminders();
        for (MeetingReminderItem item : list) {
            if (!item.isCompleted()) {
                scheduleReminder(context, item);
            }
        }
    }

    private static PendingIntent buildBroadcastPendingIntent(Context context, MeetingReminderItem item) {
        Intent intent = new Intent(context, MeetingReminderReceiver.class);
        intent.setAction(MeetingReminderReceiver.ACTION_MEETING_ALERT);
        intent.putExtra(MeetingReminderReceiver.EXTRA_MEETING_ID, item.getId());
        intent.putExtra(MeetingReminderReceiver.EXTRA_TITLE, item.getTitle());
        intent.putExtra(MeetingReminderReceiver.EXTRA_TIME_TEXT, item.getFormattedDateTime());
        intent.putExtra(MeetingReminderReceiver.EXTRA_LOCATION, item.getLocationOrLink());
        intent.putExtra(MeetingReminderReceiver.EXTRA_REMIND_BEFORE, item.getRemindBeforeMinutes());
        return PendingIntent.getBroadcast(
                context,
                requestCodeForId(item.getId()),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }
}
