package com.example.focus.service;

import android.content.ComponentName;
import android.os.Build;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;

import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.NotificationFilterEngine;
import com.example.focus.engine.WhatsAppReplyEngine;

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

        boolean shouldDismiss = NotificationFilterEngine.evaluateStatusBarNotification(sbn, prefs, getPackageName());
        if (shouldDismiss) {
            Log.d(TAG, "Dismissing filtered notification from: " + sbn.getPackageName());
            cancelNotification(sbn.getKey());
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

