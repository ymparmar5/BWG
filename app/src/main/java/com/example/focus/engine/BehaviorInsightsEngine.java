package com.example.focus.engine;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Pure-JVM helpers for:
 * 1) 1-tap Mindful Pause urge trigger check-ins (cue awareness / functional analysis)
 * 2) Light-touch Emergency Exit reason tags (no guilt, pure pattern visibility)
 */
public class BehaviorInsightsEngine {

    public static final String TRIGGER_BORED = "Bored";
    public static final String TRIGGER_STRESSED = "Stressed";
    public static final String TRIGGER_AVOIDING = "Avoiding task";
    public static final String TRIGGER_HABIT = "Habit";
    public static final String TRIGGER_NEED_IT = "Need it";

    public static final String[] ALL_TRIGGERS = {
            TRIGGER_BORED,
            TRIGGER_STRESSED,
            TRIGGER_AVOIDING,
            TRIGGER_HABIT,
            TRIGGER_NEED_IT
    };

    public static final String EXIT_WORK = "Work";
    public static final String EXIT_CALL = "Call";
    public static final String EXIT_OTP = "OTP";
    public static final String EXIT_SLIPPED = "Slipped";

    public static final String[] ALL_EXIT_REASONS = {
            EXIT_WORK,
            EXIT_CALL,
            EXIT_OTP,
            EXIT_SLIPPED
    };

    public static final String DEFAULT_IF_THEN_HINT =
            "If I feel bored and reach for a distracting app -> I will drink water or take 5 slow breaths.";

    public static class TriggerSummary {
        public final int totalCount;
        public final String topTrigger;
        public final int topTriggerCount;
        public final int peakHour; // 0..23 or -1 if none
        public final int peakHourCount;
        public final Map<String, Integer> countsByTrigger;

        public TriggerSummary(int totalCount,
                              String topTrigger,
                              int topTriggerCount,
                              int peakHour,
                              int peakHourCount,
                              Map<String, Integer> countsByTrigger) {
            this.totalCount = totalCount;
            this.topTrigger = topTrigger;
            this.topTriggerCount = topTriggerCount;
            this.peakHour = peakHour;
            this.peakHourCount = peakHourCount;
            this.countsByTrigger = countsByTrigger;
        }

        public String getPeakHourLabel() {
            if (peakHour < 0) return "--";
            return String.format(Locale.US, "%02d:00–%02d:59", peakHour, peakHour);
        }
    }

    public static class ExitSummary {
        public final int totalCount;
        public final int slippedCount;
        public final int practicalCount;
        public final Map<String, Integer> countsByReason;

        public ExitSummary(int totalCount,
                           int slippedCount,
                           int practicalCount,
                           Map<String, Integer> countsByReason) {
            this.totalCount = totalCount;
            this.slippedCount = slippedCount;
            this.practicalCount = practicalCount;
            this.countsByReason = countsByReason;
        }

        public String formatCompact() {
            if (totalCount == 0) return "";
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<String, Integer> e : countsByReason.entrySet()) {
                if (e.getValue() > 0) {
                    if (sb.length() > 0) sb.append(" · ");
                    sb.append(e.getKey()).append(": ").append(e.getValue());
                }
            }
            return sb.toString();
        }
    }

    public static JSONObject buildTriggerEntry(String packageName, String trigger, long nowMs) {
        JSONObject obj = new JSONObject();
        try {
            Calendar cal = Calendar.getInstance();
            cal.setTimeInMillis(nowMs);
            obj.put("pkg", packageName != null ? packageName : "");
            obj.put("trigger", trigger != null ? trigger : TRIGGER_HABIT);
            obj.put("ts", nowMs);
            obj.put("hour", cal.get(Calendar.HOUR_OF_DAY));
            obj.put("day", new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(nowMs)));
        } catch (JSONException ignored) {}
        return obj;
    }

    public static TriggerSummary summarizeTriggers(String logsJson, int maxDays, long nowMs) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String t : ALL_TRIGGERS) {
            counts.put(t, 0);
        }
        int[] hours = new int[24];
        int total = 0;
        long cutoffMs = maxDays > 0 ? (nowMs - maxDays * 86_400_000L) : 0L;

        try {
            JSONArray arr = new JSONArray(logsJson != null ? logsJson : "[]");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj == null) continue;
                long ts = obj.optLong("ts", 0L);
                if (cutoffMs > 0L && ts < cutoffMs) continue;
                String trigger = obj.optString("trigger", "");
                if (trigger.isEmpty()) continue;
                counts.put(trigger, counts.getOrDefault(trigger, 0) + 1);
                int hr = obj.optInt("hour", -1);
                if (hr >= 0 && hr < 24) {
                    hours[hr]++;
                }
                total++;
            }
        } catch (JSONException ignored) {}

        String topTrigger = "";
        int topCount = 0;
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            if (e.getValue() > topCount) {
                topCount = e.getValue();
                topTrigger = e.getKey();
            }
        }

        int peakHour = -1;
        int peakHourCount = 0;
        for (int h = 0; h < 24; h++) {
            if (hours[h] > peakHourCount) {
                peakHourCount = hours[h];
                peakHour = h;
            }
        }

        return new TriggerSummary(total, topTrigger, topCount, peakHour, peakHourCount, counts);
    }

    public static JSONObject buildExitEntry(int minutes, String reason, long nowMs) {
        JSONObject obj = new JSONObject();
        try {
            obj.put("min", Math.max(1, minutes));
            obj.put("reason", (reason != null && !reason.trim().isEmpty()) ? reason.trim() : "Untagged");
            obj.put("ts", nowMs);
            obj.put("day", new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(nowMs)));
        } catch (JSONException ignored) {}
        return obj;
    }

    public static ExitSummary summarizeExitsForDay(String logsJson, String dayKey) {
        Map<String, Integer> counts = new HashMap<>();
        int total = 0;
        int slipped = 0;
        int practical = 0;

        try {
            JSONArray arr = new JSONArray(logsJson != null ? logsJson : "[]");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj == null) continue;
                if (dayKey != null && !dayKey.equals(obj.optString("day", ""))) continue;
                String reason = obj.optString("reason", "Untagged");
                counts.put(reason, counts.getOrDefault(reason, 0) + 1);
                total++;
                if (EXIT_SLIPPED.equalsIgnoreCase(reason)) {
                    slipped++;
                } else if (EXIT_WORK.equalsIgnoreCase(reason)
                        || EXIT_CALL.equalsIgnoreCase(reason)
                        || EXIT_OTP.equalsIgnoreCase(reason)) {
                    practical++;
                }
            }
        } catch (JSONException ignored) {}

        return new ExitSummary(total, slipped, practical, counts);
    }
}
