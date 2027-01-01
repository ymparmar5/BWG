package com.example.focus.receiver;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.text.TextUtils;

import com.example.focus.R;
import com.example.focus.automation.HabitReminderManager;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.HabitTrackerEngine;
import com.example.focus.engine.PointsEngine;
import com.example.focus.model.HabitItem;
import com.example.focus.ui.HabitTrackerActivity;
import com.example.focus.util.NotificationHelper;

/**
 * Posts recurring Habit & Goal reminder notifications, handles inline Mark Done,
 * and automatically schedules the next occurrence.
 */
public class HabitReminderReceiver extends BroadcastReceiver {

    public static final String ACTION_HABIT_ALERT = "com.example.focus.ACTION_HABIT_ALERT";
    public static final String ACTION_HABIT_DONE = "com.example.focus.ACTION_HABIT_DONE";
    public static final String EXTRA_HABIT_ID = "extra_habit_id";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        String habitId = intent.getStringExtra(EXTRA_HABIT_ID);
        if (TextUtils.isEmpty(habitId)) return;

        int notifId = HabitReminderManager.requestCodeForId(habitId);
        FocusPreferences prefs = new FocusPreferences(context);
        HabitItem item = prefs.findHabit(habitId);
        String todayKey = HabitTrackerEngine.dayKey(System.currentTimeMillis());

        if (ACTION_HABIT_DONE.equals(intent.getAction())) {
            if (item != null) {
                boolean newlyCompleted = prefs.setHabitCompleted(habitId, todayKey, true);
                if (newlyCompleted) {
                    PointsEngine.awardHabitCompleted(prefs);
                }
                HabitReminderManager.scheduleReminder(context, item);
            }
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(notifId);
            return;
        }

        if (!ACTION_HABIT_ALERT.equals(intent.getAction())) return;
        if (item == null || !item.isReminderEnabled()) return;

        // Always schedule the next repeating fire time first.
        HabitReminderManager.scheduleReminder(context, item);

        // Skip notifying if user already checked this habit off today.
        if (item.isCompletedOn(todayKey)) return;
        if (!NotificationHelper.hasPostNotificationsPermission(context)) return;

        HabitReminderManager.ensureChannel(context);
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        String title = item.getKindLabel() + ": " + item.getTitle();
        int streak = HabitTrackerEngine.computeCurrentStreak(item, todayKey);
        StringBuilder body = new StringBuilder();
        body.append(item.getScheduleLabel());
        if (streak > 0) {
            body.append(" · Streak ").append(streak).append("d");
        }
        if (!TextUtils.isEmpty(item.getNotes())) {
            body.append("\n").append(item.getNotes());
        }

        Intent openIntent = new Intent(context, HabitTrackerActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(
                context,
                notifId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent doneIntent = new Intent(context, HabitReminderReceiver.class);
        doneIntent.setAction(ACTION_HABIT_DONE);
        doneIntent.putExtra(EXTRA_HABIT_ID, habitId);
        PendingIntent donePi = PendingIntent.getBroadcast(
                context,
                notifId + 1,
                doneIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(context, HabitReminderManager.CHANNEL_HABITS_ID)
                : new Notification.Builder(context).setPriority(Notification.PRIORITY_HIGH);

        Notification notif = builder
                .setSmallIcon(R.drawable.ic_bw_check)
                .setContentTitle(title)
                .setContentText(body.toString())
                .setStyle(new Notification.BigTextStyle().bigText(body.toString()))
                .setContentIntent(openPi)
                .setAutoCancel(true)
                .addAction(0, "Open", openPi)
                .addAction(0, "Mark Done", donePi)
                .build();

        nm.notify(notifId, notif);
    }
}
