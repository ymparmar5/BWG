package com.example.focus.automation;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.HabitTrackerEngine;
import com.example.focus.model.HabitItem;
import com.example.focus.receiver.HabitReminderReceiver;

/**
 * Schedules, cancels, and restores recurring AlarmManager reminders for Habits & Goals.
 * Uses a dedicated request-code namespace (60000+) separate from Meeting Reminders (50000+).
 */
public class HabitReminderManager {

    public static final String CHANNEL_HABITS_ID = "focus_habit_reminders";

    public static void ensureChannel(Context context) {
        if (context == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (nm.getNotificationChannel(CHANNEL_HABITS_ID) == null) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_HABITS_ID,
                    "Habit & Goal Reminders",
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Scheduled reminders to check in on your habits and goals.");
            channel.enableVibration(true);
            nm.createNotificationChannel(channel);
        }
    }

    public static int requestCodeForId(String habitId) {
        if (habitId == null) return 60000;
        return 60000 + (habitId.hashCode() & 0x0FFFFFFF);
    }

    public static void scheduleReminder(Context context, HabitItem item) {
        if (context == null || item == null) return;
        cancelReminder(context, item.getId());
        if (!item.isReminderEnabled()) return;

        long triggerMs = HabitTrackerEngine.computeNextReminderTriggerMs(item, System.currentTimeMillis());
        if (triggerMs <= 0L) return;

        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        PendingIntent pi = buildPendingIntent(context, item);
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

    public static void cancelReminder(Context context, String habitId) {
        if (context == null || habitId == null) return;
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent intent = new Intent(context, HabitReminderReceiver.class);
        intent.setAction(HabitReminderReceiver.ACTION_HABIT_ALERT);
        PendingIntent pi = PendingIntent.getBroadcast(
                context,
                requestCodeForId(habitId),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        am.cancel(pi);
    }

    public static void rescheduleAll(Context context) {
        if (context == null) return;
        FocusPreferences prefs = new FocusPreferences(context);
        for (HabitItem item : prefs.getHabits()) {
            if (item.isReminderEnabled()) {
                scheduleReminder(context, item);
            }
        }
    }

    private static PendingIntent buildPendingIntent(Context context, HabitItem item) {
        Intent intent = new Intent(context, HabitReminderReceiver.class);
        intent.setAction(HabitReminderReceiver.ACTION_HABIT_ALERT);
        intent.putExtra(HabitReminderReceiver.EXTRA_HABIT_ID, item.getId());
        return PendingIntent.getBroadcast(
                context,
                requestCodeForId(item.getId()),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }
}
