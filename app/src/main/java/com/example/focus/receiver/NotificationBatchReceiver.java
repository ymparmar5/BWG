package com.example.focus.receiver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.example.focus.automation.NotificationBatchManager;

public class NotificationBatchReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null) return;
        NotificationBatchManager.deliverNow(context);
        NotificationBatchManager.scheduleNextBatch(context);
    }
}
