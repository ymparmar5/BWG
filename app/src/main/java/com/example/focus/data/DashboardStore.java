package com.example.focus.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.focus.model.DashboardData.TaskDailySummary;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class DashboardStore extends SQLiteOpenHelper {

    private static final String DB_NAME = "focus_dashboard.db";
    private static final int DB_VERSION = 2;

    private static final String TABLE_BLOCKED = "blocked_counters";
    private static final String TABLE_WATCHED = "watched_counters";
    private static final String COL_DAY_KEY = "day_key";
    private static final String COL_TARGET = "target";
    private static final String COL_COUNT = "count";

    private static final String TABLE_TASK_HISTORY = "task_history";
    private static final String COL_ID = "id";
    private static final String COL_TASK_ID = "task_id";
    private static final String COL_TASK_NAME = "task_name";
    private static final String COL_DURATION_MS = "duration_ms";
    private static final String COL_CREATED_AT = "created_at";

    public static final String TARGET_YT_SHORTS = "yt_shorts";
    public static final String TARGET_IG_REELS = "ig_reels";
    public static final String TARGET_WA_STATUS = "wa_status";

    public static final String TARGET_YT_SHORTS_WATCHED = "yt_shorts_watched";
    public static final String TARGET_IG_REELS_WATCHED = "ig_reels_watched";

    private static volatile DashboardStore instance;

    public static DashboardStore getInstance(Context context) {
        if (instance == null) {
            synchronized (DashboardStore.class) {
                if (instance == null) {
                    instance = new DashboardStore(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    private DashboardStore(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_BLOCKED + " ("
                + COL_DAY_KEY + " TEXT NOT NULL, "
                + COL_TARGET + " TEXT NOT NULL, "
                + COL_COUNT + " INTEGER NOT NULL DEFAULT 0, "
                + "PRIMARY KEY (" + COL_DAY_KEY + ", " + COL_TARGET + "))");

        db.execSQL("CREATE TABLE " + TABLE_TASK_HISTORY + " ("
                + COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_DAY_KEY + " TEXT NOT NULL, "
                + COL_TASK_ID + " TEXT NOT NULL, "
                + COL_TASK_NAME + " TEXT NOT NULL, "
                + COL_DURATION_MS + " INTEGER NOT NULL, "
                + COL_CREATED_AT + " INTEGER NOT NULL)");

        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_WATCHED + " ("
                + COL_DAY_KEY + " TEXT NOT NULL, "
                + COL_TARGET + " TEXT NOT NULL, "
                + COL_COUNT + " INTEGER NOT NULL DEFAULT 0, "
                + "PRIMARY KEY (" + COL_DAY_KEY + ", " + COL_TARGET + "))");

        db.execSQL("CREATE INDEX idx_task_history_day ON " + TABLE_TASK_HISTORY
                + " (" + COL_DAY_KEY + ")");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_WATCHED + " ("
                    + COL_DAY_KEY + " TEXT NOT NULL, "
                    + COL_TARGET + " TEXT NOT NULL, "
                    + COL_COUNT + " INTEGER NOT NULL DEFAULT 0, "
                    + "PRIMARY KEY (" + COL_DAY_KEY + ", " + COL_TARGET + "))");
        }
    }

    public static String formatDayKey(long timestampMs) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(timestampMs));
    }

    public void incrementBlockedCount(String target) {
        incrementBlockedCount(target, System.currentTimeMillis());
    }

    public synchronized void incrementBlockedCount(String target, long timestampMs) {
        if (target == null || target.isEmpty()) return;
        String dayKey = formatDayKey(timestampMs);
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.execSQL("INSERT OR IGNORE INTO " + TABLE_BLOCKED
                    + " (" + COL_DAY_KEY + ", " + COL_TARGET + ", " + COL_COUNT + ") VALUES (?, ?, 0)",
                    new Object[]{dayKey, target});
            db.execSQL("UPDATE " + TABLE_BLOCKED
                    + " SET " + COL_COUNT + " = " + COL_COUNT + " + 1"
                    + " WHERE " + COL_DAY_KEY + " = ? AND " + COL_TARGET + " = ?",
                    new Object[]{dayKey, target});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public int getBlockedCountToday(String target) {
        return getBlockedCountForDay(target, formatDayKey(System.currentTimeMillis()));
    }

    public void incrementWatchedCount(String target) {
        incrementWatchedCount(target, System.currentTimeMillis());
    }

    public synchronized void incrementWatchedCount(String target, long timestampMs) {
        if (target == null || target.isEmpty()) return;
        String dayKey = formatDayKey(timestampMs);
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.execSQL("INSERT OR IGNORE INTO " + TABLE_WATCHED
                            + " (" + COL_DAY_KEY + ", " + COL_TARGET + ", " + COL_COUNT + ") VALUES (?, ?, 0)",
                    new Object[]{dayKey, target});
            db.execSQL("UPDATE " + TABLE_WATCHED
                            + " SET " + COL_COUNT + " = " + COL_COUNT + " + 1"
                            + " WHERE " + COL_DAY_KEY + " = ? AND " + COL_TARGET + " = ?",
                    new Object[]{dayKey, target});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public int getWatchedCountToday(String target) {
        return getWatchedCountForDay(target, formatDayKey(System.currentTimeMillis()));
    }

    public int getWatchedCountForDay(String target, String dayKey) {
        if (target == null || dayKey == null) return 0;
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT " + COL_COUNT + " FROM " + TABLE_WATCHED
                        + " WHERE " + COL_DAY_KEY + " = ? AND " + COL_TARGET + " = ?",
                new String[]{dayKey, target});
        try {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        } finally {
            cursor.close();
        }
    }

    public int getTotalShortsAndReelsWatchedToday() {
        return getWatchedCountToday(TARGET_YT_SHORTS_WATCHED)
                + getWatchedCountToday(TARGET_IG_REELS_WATCHED);
    }

    public int getBlockedCountForDay(String target, String dayKey) {
        if (target == null || dayKey == null) return 0;
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT " + COL_COUNT + " FROM " + TABLE_BLOCKED
                        + " WHERE " + COL_DAY_KEY + " = ? AND " + COL_TARGET + " = ?",
                new String[]{dayKey, target});
        try {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        } finally {
            cursor.close();
        }
    }

    public int getTotalBlockedCount(String target) {
        if (target == null) return 0;
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT COALESCE(SUM(" + COL_COUNT + "), 0) FROM " + TABLE_BLOCKED
                        + " WHERE " + COL_TARGET + " = ?",
                new String[]{target});
        try {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        } finally {
            cursor.close();
        }
    }

    public int getBlockedCountRange(String target, String startDayKey, String endDayKey) {
        if (target == null || startDayKey == null || endDayKey == null) return 0;
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT COALESCE(SUM(" + COL_COUNT + "), 0) FROM " + TABLE_BLOCKED
                        + " WHERE " + COL_TARGET + " = ? AND " + COL_DAY_KEY + " >= ? AND " + COL_DAY_KEY + " <= ?",
                new String[]{target, startDayKey, endDayKey});
        try {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        } finally {
            cursor.close();
        }
    }

    public synchronized void recordTaskDuration(String taskId, String taskName, long durationMs, long timestampMs) {
        if (taskId == null || taskId.isEmpty() || durationMs <= 0L) return;
        ContentValues values = new ContentValues();
        values.put(COL_DAY_KEY, formatDayKey(timestampMs));
        values.put(COL_TASK_ID, taskId);
        values.put(COL_TASK_NAME, taskName != null ? taskName : "");
        values.put(COL_DURATION_MS, durationMs);
        values.put(COL_CREATED_AT, timestampMs);
        getWritableDatabase().insert(TABLE_TASK_HISTORY, null, values);
    }

    public List<TaskDailySummary> getTaskHistoryToday() {
        return getTaskHistoryForDay(formatDayKey(System.currentTimeMillis()));
    }

    public List<TaskDailySummary> getTaskHistoryForDay(String dayKey) {
        List<TaskDailySummary> result = new ArrayList<>();
        if (dayKey == null) return result;
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT " + COL_TASK_ID + ", " + COL_TASK_NAME + ", SUM(" + COL_DURATION_MS + ") AS total_ms"
                        + " FROM " + TABLE_TASK_HISTORY
                        + " WHERE " + COL_DAY_KEY + " = ?"
                        + " GROUP BY " + COL_TASK_ID + ", " + COL_TASK_NAME
                        + " ORDER BY total_ms DESC",
                new String[]{dayKey});
        try {
            while (cursor.moveToNext()) {
                result.add(new TaskDailySummary(
                        cursor.getString(0),
                        cursor.getString(1),
                        cursor.getLong(2)
                ));
            }
        } finally {
            cursor.close();
        }
        return result;
    }

    public List<TaskDailySummary> getTaskHistoryRange(String startDayKey, String endDayKey) {
        List<TaskDailySummary> result = new ArrayList<>();
        if (startDayKey == null || endDayKey == null) return result;
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT " + COL_TASK_ID + ", " + COL_TASK_NAME + ", SUM(" + COL_DURATION_MS + ") AS total_ms"
                        + " FROM " + TABLE_TASK_HISTORY
                        + " WHERE " + COL_DAY_KEY + " >= ? AND " + COL_DAY_KEY + " <= ?"
                        + " GROUP BY " + COL_TASK_ID + ", " + COL_TASK_NAME
                        + " ORDER BY total_ms DESC",
                new String[]{startDayKey, endDayKey});
        try {
            while (cursor.moveToNext()) {
                result.add(new TaskDailySummary(
                        cursor.getString(0),
                        cursor.getString(1),
                        cursor.getLong(2)
                ));
            }
        } finally {
            cursor.close();
        }
        return result;
    }

    public Map<String, Long> getTaskDailyTotalsMap(String startDayKey, String endDayKey) {
        Map<String, Long> map = new HashMap<>();
        if (startDayKey == null || endDayKey == null) return map;
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT " + COL_DAY_KEY + ", SUM(" + COL_DURATION_MS + ") AS total_ms"
                        + " FROM " + TABLE_TASK_HISTORY
                        + " WHERE " + COL_DAY_KEY + " >= ? AND " + COL_DAY_KEY + " <= ?"
                        + " GROUP BY " + COL_DAY_KEY,
                new String[]{startDayKey, endDayKey});
        try {
            while (cursor.moveToNext()) {
                map.put(cursor.getString(0), cursor.getLong(1));
            }
        } finally {
            cursor.close();
        }
        return map;
    }

    public long getTotalTaskDurationToday() {
        String today = formatDayKey(System.currentTimeMillis());
        Map<String, Long> map = getTaskDailyTotalsMap(today, today);
        Long val = map.get(today);
        return val != null ? val : 0L;
    }

    public int getWatchedCountRange(String startDayKey, String endDayKey) {
        if (startDayKey == null || endDayKey == null) return 0;
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT COALESCE(SUM(" + COL_COUNT + "), 0) FROM " + TABLE_WATCHED
                        + " WHERE " + COL_DAY_KEY + " >= ? AND " + COL_DAY_KEY + " <= ?",
                new String[]{startDayKey, endDayKey});
        try {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        } finally {
            cursor.close();
        }
    }
}
