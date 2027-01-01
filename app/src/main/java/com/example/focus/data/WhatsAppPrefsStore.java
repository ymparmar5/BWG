package com.example.focus.data;

import android.content.SharedPreferences;
import android.text.TextUtils;

import com.example.focus.model.WhatsAppReplyConfig;
import com.example.focus.model.WhatsAppReplyLogItem;
import com.example.focus.util.AppLogger;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Focused repository for WhatsApp auto-reply configuration, recent senders, and logs.
 * Shares the exact same SharedPreferences file and keys as FocusPreferences.
 */
final class WhatsAppPrefsStore {

    private static final String TAG = "WhatsAppPrefsStore";
    private static volatile WhatsAppReplyConfig cachedConfig = null;

    private final SharedPreferences prefs;
    private final String keyConfig;
    private final String keyRecentSenders;
    private final String keyReplyLogs;

    WhatsAppPrefsStore(SharedPreferences prefs,
                       String keyConfig,
                       String keyRecentSenders,
                       String keyReplyLogs) {
        this.prefs = prefs;
        this.keyConfig = keyConfig;
        this.keyRecentSenders = keyRecentSenders;
        this.keyReplyLogs = keyReplyLogs;
    }

    synchronized WhatsAppReplyConfig getConfig() {
        if (cachedConfig != null) {
            return cachedConfig;
        }
        String raw = prefs.getString(keyConfig, "");
        if (TextUtils.isEmpty(raw)) {
            cachedConfig = new WhatsAppReplyConfig();
            return cachedConfig;
        }
        try {
            cachedConfig = WhatsAppReplyConfig.fromJsonObject(new JSONObject(raw));
        } catch (JSONException e) {
            AppLogger.warn(TAG, "Failed to parse WhatsApp reply config", e);
            cachedConfig = new WhatsAppReplyConfig();
        }
        return cachedConfig;
    }

    synchronized void saveConfig(WhatsAppReplyConfig config) {
        if (config == null) {
            config = new WhatsAppReplyConfig();
        }
        cachedConfig = config;
        try {
            prefs.edit().putString(keyConfig, config.toJsonObject().toString()).apply();
        } catch (JSONException e) {
            AppLogger.warn(TAG, "Failed to serialize WhatsApp reply config", e);
        }
    }

    synchronized List<String> getRecentSenders() {
        List<String> list = new ArrayList<>();
        String raw = prefs.getString(keyRecentSenders, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                String s = arr.optString(i, "").trim();
                if (!s.isEmpty()) list.add(s);
            }
        } catch (JSONException e) {
            AppLogger.warn(TAG, "Failed to parse recent WhatsApp senders", e);
        }
        return list;
    }

    synchronized void addRecentSender(String sender) {
        if (sender == null) return;
        String clean = sender.trim();
        if (clean.isEmpty()) return;

        List<String> list = getRecentSenders();
        if (!list.isEmpty() && list.get(0).equalsIgnoreCase(clean)) {
            return;
        }
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).equalsIgnoreCase(clean)) {
                list.remove(i);
            }
        }
        list.add(0, clean);
        while (list.size() > 30) {
            list.remove(list.size() - 1);
        }
        JSONArray arr = new JSONArray();
        for (String s : list) {
            arr.put(s);
        }
        prefs.edit().putString(keyRecentSenders, arr.toString()).apply();
    }

    synchronized List<WhatsAppReplyLogItem> getReplyLogs() {
        List<WhatsAppReplyLogItem> list = new ArrayList<>();
        String raw = prefs.getString(keyReplyLogs, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj != null) {
                    list.add(WhatsAppReplyLogItem.fromJsonObject(obj));
                }
            }
        } catch (JSONException e) {
            AppLogger.warn(TAG, "Failed to parse WhatsApp reply logs", e);
        }
        return list;
    }

    synchronized void addReplyLog(WhatsAppReplyLogItem item) {
        if (item == null) return;
        List<WhatsAppReplyLogItem> list = getReplyLogs();
        list.add(0, item);
        while (list.size() > 20) {
            list.remove(list.size() - 1);
        }
        JSONArray arr = new JSONArray();
        for (WhatsAppReplyLogItem log : list) {
            try {
                arr.put(log.toJsonObject());
            } catch (JSONException e) {
                AppLogger.warn(TAG, "Failed to serialize WhatsApp reply log", e);
            }
        }
        prefs.edit().putString(keyReplyLogs, arr.toString()).apply();
    }

    synchronized void clearReplyLogs() {
        prefs.edit().putString(keyReplyLogs, "[]").apply();
    }
}
