package com.example.focus.receiver;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;

import com.example.focus.R;
import com.example.focus.automation.MeetingReminderManager;
import com.example.focus.data.FocusPreferences;
import com.example.focus.ui.MeetingRemindersActivity;
import com.example.focus.util.NotificationHelper;

/**
 * Posts high-priority meeting reminder notifications and handles the Mark Done action.
 */
public class MeetingReminderReceiver extends BroadcastReceiver {

    public static final String ACTION_MEETING_ALERT = "com.example.focus.ACTION_MEETING_ALERT";
    public static final String ACTION_MEETING_DONE = "com.example.focus.ACTION_MEETING_DONE";

    public static final String EXTRA_MEETING_ID = "extra_meeting_id";
    public static final String EXTRA_TITLE = "extra_meeting_title";
    public static final String EXTRA_TIME_TEXT = "extra_meeting_time_text";
    public static final String EXTRA_LOCATION = "extra_meeting_location";
    public static final String EXTRA_REMIND_BEFORE = "extra_meeting_remind_before";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        String meetingId = intent.getStringExtra(EXTRA_MEETING_ID);
        int notifId = MeetingReminderManager.requestCodeForId(meetingId);

        if (ACTION_MEETING_DONE.equals(intent.getAction())) {
            if (!TextUtils.isEmpty(meetingId)) {
                FocusPreferences prefs = new FocusPreferences(context);
                prefs.setMeetingCompleted(meetingId, true);
                MeetingReminderManager.cancelReminder(context, meetingId);
            }
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.cancel(notifId);
            }
            return;
        }

        if (!ACTION_MEETING_ALERT.equals(intent.getAction())) return;
        if (!NotificationHelper.hasPostNotificationsPermission(context)) return;

        MeetingReminderManager.ensureChannel(context);
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        String title = intent.getStringExtra(EXTRA_TITLE);
        String timeText = intent.getStringExtra(EXTRA_TIME_TEXT);
        String location = intent.getStringExtra(EXTRA_LOCATION);
        int remindBefore = intent.getIntExtra(EXTRA_REMIND_BEFORE, 0);

        String displayTitle = !TextUtils.isEmpty(title) ? title : "Upcoming Meeting";
        StringBuilder body = new StringBuilder();
        if (!TextUtils.isEmpty(timeText)) {
            body.append(timeText);
        }
        if (remindBefore > 0) {
            if (body.length() > 0) body.append(" · ");
            body.append(remindBefore == 60 ? "starts in 1h" : "starts in " + remindBefore + "m");
        }
        if (!TextUtils.isEmpty(location)) {
            if (body.length() > 0) body.append("\n");
            body.append(location);
        }

        Intent openIntent = new Intent(context, MeetingRemindersActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(
                context,
                notifId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent doneIntent = new Intent(context, MeetingReminderReceiver.class);
        doneIntent.setAction(ACTION_MEETING_DONE);
        doneIntent.putExtra(EXTRA_MEETING_ID, meetingId);
        PendingIntent donePi = PendingIntent.getBroadcast(
                context,
                notifId + 1,
                doneIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Notification.Builder builder;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            builder = new Notification.Builder(context, MeetingReminderManager.CHANNEL_MEETINGS_ID);
        } else {
            builder = new Notification.Builder(context);
            builder.setPriority(Notification.PRIORITY_HIGH);
        }

        Notification notif = builder
                .setSmallIcon(R.drawable.ic_clock)
                .setContentTitle("Meeting: " + displayTitle)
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
