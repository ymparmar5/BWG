package com.example.focus.service;

import android.app.Notification;
import android.content.ComponentName;
import android.os.Build;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;

import com.example.focus.automation.NotificationBatchManager;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.NotificationBatchEngine;
import com.example.focus.engine.NotificationFilterEngine;
import com.example.focus.engine.WhatsAppReplyEngine;
import com.example.focus.util.NotificationHelper;

public class FocusNotificationListenerService extends NotificationListenerService {

    private static final String TAG = "FocusNotifListener";
    private FocusPreferences prefs;

    @Override
    public void onCreate() {
        super.onCreate();
        prefs = new FocusPreferences(this);
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || prefs == null) return;

        // Evaluate WhatsApp / WA Business auto-reply BEFORE dismissing filtered notifications
        // so replies still work even when WhatsApp notifications are silenced by Focus mode.
        try {
            WhatsAppReplyEngine.evaluateAndReply(this, sbn, prefs);
        } catch (Exception e) {
            Log.e(TAG, "WhatsApp auto-reply evaluation failed", e);
        }

        // During Emergency Exit, allow urgent OTPs/calls/notifications normally
        if (prefs.isEmergencyExitActive()) {
            return;
        }

        boolean shouldDismiss = NotificationFilterEngine.evaluateStatusBarNotification(sbn, prefs, getPackageName());
        if (shouldDismiss) {
            Notification n = sbn.getNotification();
            CharSequence titleSeq = (n != null && n.extras != null) ? n.extras.getCharSequence(Notification.EXTRA_TITLE) : null;
            CharSequence textSeq = (n != null && n.extras != null) ? n.extras.getCharSequence(Notification.EXTRA_TEXT) : null;
            String title = titleSeq != null ? titleSeq.toString() : "";
            String text = textSeq != null ? textSeq.toString() : "";
            int flags = n != null ? n.flags : 0;

            boolean mirrorSilent = NotificationFilterEngine.shouldMirrorSilently(
                    sbn.getPackageName(),
                    flags,
                    title,
                    text,
                    prefs.getNotificationDeliveryMode(),
                    getPackageName()
            );

            Log.d(TAG, (mirrorSilent ? "Silencing to shade: " : "Dismissing: ") + sbn.getPackageName());
            cancelNotification(sbn.getKey());
            if (prefs.isNotifBatchEnabled()) {
                String label = sbn.getPackageName();
                try {
                    android.content.pm.PackageManager pm = getPackageManager();
                    label = pm.getApplicationLabel(pm.getApplicationInfo(sbn.getPackageName(), 0)).toString();
                } catch (Exception ignored) {}
                prefs.queueBatchedNotification(new NotificationBatchEngine.QueuedItem(
                        sbn.getPackageName(), label, title, text,
                        sbn.getPostTime() > 0L ? sbn.getPostTime() : System.currentTimeMillis()
                ));
                NotificationBatchManager.scheduleNextBatch(this);
            } else if (mirrorSilent) {
                NotificationHelper.postSilentMirroredNotification(this, sbn, title, text);
            }
        }
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
    }

    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                requestRebind(new ComponentName(this, FocusNotificationListenerService.class));
            } catch (Exception e) {
                Log.e(TAG, "Failed to request rebind", e);
            }
        }
    }
}

