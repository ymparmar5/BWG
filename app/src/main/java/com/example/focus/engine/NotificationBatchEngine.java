package com.example.focus.engine;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pure-JVM helpers for scheduled notification batch delivery (Kushlev et al., 2016:
 * checking notifications in ~3 scheduled windows per day lowers stress & inattention).
 */
public class NotificationBatchEngine {

    public static final String DEFAULT_BATCH_TIMES = "12:30,17:30,20:30";
    public static final int MAX_WINDOWS = 6;

    public static class QueuedItem {
        public final String packageName;
        public final String appLabel;
        public final String title;
        public final String text;
        public final long postTimeMs;

        public QueuedItem(String packageName, String appLabel, String title, String text, long postTimeMs) {
            this.packageName = packageName != null ? packageName : "";
            this.appLabel = appLabel != null && !appLabel.isEmpty() ? appLabel : this.packageName;
            this.title = title != null ? title : "";
            this.text = text != null ? text : "";
            this.postTimeMs = postTimeMs;
        }

        public JSONObject toJson() {
            JSONObject obj = new JSONObject();
            try {
                obj.put("pkg", packageName);
                obj.put("label", appLabel);
                obj.put("title", title);
                obj.put("text", text);
                obj.put("ts", postTimeMs);
            } catch (JSONException ignored) {}
            return obj;
        }

        public static QueuedItem fromJson(JSONObject obj) {
            return new QueuedItem(
                    obj.optString("pkg", ""),
                    obj.optString("label", ""),
                    obj.optString("title", ""),
                    obj.optString("text", ""),
                    obj.optLong("ts", 0L)
            );
        }
    }

    /**
     * Parses comma-separated HH:mm windows into sorted unique minutes-of-day (0..1439).
     */
    public static List<Integer> parseBatchTimes(String rawTimes) {
        String src = (rawTimes == null || rawTimes.trim().isEmpty()) ? DEFAULT_BATCH_TIMES : rawTimes;
        List<Integer> list = new ArrayList<>();
        String[] parts = src.split(",");
        for (String p : parts) {
            String trimmed = p.trim();
            if (trimmed.isEmpty()) continue;
            String[] hm = trimmed.split(":");
            if (hm.length != 2) continue;
            try {
                int h = Integer.parseInt(hm[0].trim());
                int m = Integer.parseInt(hm[1].trim());
                if (h >= 0 && h < 24 && m >= 0 && m < 60) {
                    int mod = h * 60 + m;
                    if (!list.contains(mod)) {
                        list.add(mod);
                    }
                }
            } catch (NumberFormatException ignored) {}
            if (list.size() >= MAX_WINDOWS) break;
        }
        if (list.isEmpty()) {
            list.add(12 * 60 + 30);
            list.add(17 * 60 + 30);
            list.add(20 * 60 + 30);
        }
        Collections.sort(list);
        return list;
    }

    public static String formatBatchTimes(List<Integer> minutesList) {
        if (minutesList == null || minutesList.isEmpty()) return DEFAULT_BATCH_TIMES;
        StringBuilder sb = new StringBuilder();
        for (int mod : minutesList) {
            if (sb.length() > 0) sb.append(",");
            sb.append(String.format(Locale.US, "%02d:%02d", mod / 60, mod % 60));
        }
        return sb.toString();
    }

    public static long getNextBatchTimeMs(long nowMs, String rawTimes) {
        List<Integer> windows = parseBatchTimes(rawTimes);
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(nowMs);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);

        int nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        for (int mod : windows) {
            if (mod > nowMin) {
                cal.set(Calendar.HOUR_OF_DAY, mod / 60);
                cal.set(Calendar.MINUTE, mod % 60);
                return cal.getTimeInMillis();
            }
        }
        // Tomorrow's first window
        cal.add(Calendar.DAY_OF_YEAR, 1);
        int first = windows.get(0);
        cal.set(Calendar.HOUR_OF_DAY, first / 60);
        cal.set(Calendar.MINUTE, first % 60);
        return cal.getTimeInMillis();
    }

    public static List<QueuedItem> parseQueue(String queueJson) {
        List<QueuedItem> items = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(queueJson != null ? queueJson : "[]");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj != null) items.add(QueuedItem.fromJson(obj));
            }
        } catch (JSONException ignored) {}
        return items;
    }

    public static String serializeQueue(List<QueuedItem> items) {
        JSONArray arr = new JSONArray();
        if (items != null) {
            for (QueuedItem item : items) {
                arr.put(item.toJson());
            }
        }
        return arr.toString();
    }

    public static String buildDigestSummary(List<QueuedItem> items) {
        if (items == null || items.isEmpty()) return "No queued notifications.";
        Map<String, Integer> perApp = new LinkedHashMap<>();
        for (QueuedItem item : items) {
            String key = item.appLabel.isEmpty() ? item.packageName : item.appLabel;
            perApp.put(key, perApp.getOrDefault(key, 0) + 1);
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> e : perApp.entrySet()) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(e.getKey()).append(" (").append(e.getValue()).append(")");
        }
        return sb.toString();
    }
}
