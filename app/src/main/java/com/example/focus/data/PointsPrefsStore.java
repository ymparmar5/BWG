package com.example.focus.data;

import android.content.SharedPreferences;

import com.example.focus.util.AppLogger;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Focused repository for the Focus Points ledger, daily anti-cheat action counts,
 * and total urges canceled. Shares the exact same SharedPreferences keys.
 */
final class PointsPrefsStore {

    private static final String TAG = "PointsPrefsStore";

    private final SharedPreferences prefs;
    private final String keyTotal;
    private final String keyDailyKey;
    private final String keyDailyTotal;
    private final String keyDailyCounts;
    private final String keyWeekKey;
    private final String keyWeekTotal;
    private final String keyUrgesCanceledTotal;

    PointsPrefsStore(SharedPreferences prefs,
                     String keyTotal,
                     String keyDailyKey,
                     String keyDailyTotal,
                     String keyDailyCounts,
                     String keyWeekKey,
                     String keyWeekTotal,
                     String keyUrgesCanceledTotal) {
        this.prefs = prefs;
        this.keyTotal = keyTotal;
        this.keyDailyKey = keyDailyKey;
        this.keyDailyTotal = keyDailyTotal;
        this.keyDailyCounts = keyDailyCounts;
        this.keyWeekKey = keyWeekKey;
        this.keyWeekTotal = keyWeekTotal;
        this.keyUrgesCanceledTotal = keyUrgesCanceledTotal;
    }

    int getTotalPoints() {
        return Math.max(0, prefs.getInt(keyTotal, 0));
    }

    int getTodayPoints(String todayKey) {
        if (todayKey == null) return 0;
        String saved = prefs.getString(keyDailyKey, "");
        return todayKey.equals(saved) ? Math.max(0, prefs.getInt(keyDailyTotal, 0)) : 0;
    }

    int getWeeklyPoints(String weekKey) {
        if (weekKey == null) return 0;
        String saved = prefs.getString(keyWeekKey, "");
        return weekKey.equals(saved) ? Math.max(0, prefs.getInt(keyWeekTotal, 0)) : 0;
    }

    int getDailyActionCount(String todayKey, String actionKey) {
        if (todayKey == null || actionKey == null) return 0;
        String saved = prefs.getString(keyDailyKey, "");
        if (!todayKey.equals(saved)) return 0;
        try {
            JSONObject obj = new JSONObject(prefs.getString(keyDailyCounts, "{}"));
            return obj.optInt(actionKey, 0);
        } catch (JSONException e) {
            AppLogger.warn(TAG, "Failed to parse daily action counts", e);
            return 0;
        }
    }

    synchronized void recordPointsAward(String todayKey, String weekKey, String actionKey, int points) {
        if (points <= 0) return;

        int total = getTotalPoints() + points;
        int dayTotal = getTodayPoints(todayKey) + points;
        int weekTotal = getWeeklyPoints(weekKey) + points;

        JSONObject counts;
        String savedDay = prefs.getString(keyDailyKey, "");
        if (todayKey.equals(savedDay)) {
            try {
                counts = new JSONObject(prefs.getString(keyDailyCounts, "{}"));
            } catch (JSONException e) {
                AppLogger.warn(TAG, "Resetting corrupted daily action counts", e);
                counts = new JSONObject();
            }
        } else {
            counts = new JSONObject();
        }
        try {
            counts.put(actionKey, counts.optInt(actionKey, 0) + 1);
        } catch (JSONException e) {
            AppLogger.warn(TAG, "Failed to update daily action count", e);
        }

        prefs.edit()
                .putInt(keyTotal, total)
                .putString(keyDailyKey, todayKey)
                .putInt(keyDailyTotal, dayTotal)
                .putString(keyDailyCounts, counts.toString())
                .putString(keyWeekKey, weekKey)
                .putInt(keyWeekTotal, weekTotal)
                .apply();
    }

    int getTotalUrgesCanceled() {
        return Math.max(0, prefs.getInt(keyUrgesCanceledTotal, 0));
    }

    synchronized void incrementTotalUrgesCanceled() {
        prefs.edit().putInt(keyUrgesCanceledTotal, getTotalUrgesCanceled() + 1).apply();
    }
}
