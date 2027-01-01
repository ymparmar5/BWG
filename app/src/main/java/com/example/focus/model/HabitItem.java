package com.example.focus.model;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Collections;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Unified model for a recurring Habit or Goal ("work on this every day / Mon-Wed-Fri / every N days").
 * Supports per-day check-to-finish history, persistent notes, per-day notes, and optional reminder time.
 */
public class HabitItem {

    public static final int KIND_HABIT = 0;
    public static final int KIND_GOAL = 1;

    public static final int REPEAT_DAILY = 0;
    public static final int REPEAT_WEEKDAYS = 1;
    public static final int REPEAT_CUSTOM_DAYS = 2;
    public static final int REPEAT_EVERY_N_DAYS = 3;

    // Bitmask positions matching Calendar.DAY_OF_WEEK - 1 (Sun=0 .. Sat=6)
    public static final int DAY_SUN = 1;
    public static final int DAY_MON = 1 << 1;
    public static final int DAY_TUE = 1 << 2;
    public static final int DAY_WED = 1 << 3;
    public static final int DAY_THU = 1 << 4;
    public static final int DAY_FRI = 1 << 5;
    public static final int DAY_SAT = 1 << 6;
    public static final int WEEKDAYS_MASK = DAY_MON | DAY_TUE | DAY_WED | DAY_THU | DAY_FRI;
    public static final int ALL_DAYS_MASK = 0x7F;

    private static final String[] SHORT_DAY_NAMES = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};

    private final String id;
    private int kind;
    private String title;
    private String notes;
    private int repeatMode;
    private int daysMask;
    private int repeatIntervalDays;
    private String startDateKey;
    private int goalTargetDays;
    private boolean reminderEnabled;
    private int reminderHour;
    private int reminderMinute;
    private final long createdAt;
    private final TreeSet<String> completedDates = new TreeSet<>();
    private final TreeMap<String, String> dailyNotes = new TreeMap<>();

    public HabitItem(String title,
                     int kind,
                     int repeatMode,
                     int daysMask,
                     int repeatIntervalDays,
                     String startDateKey,
                     int goalTargetDays,
                     boolean reminderEnabled,
                     int reminderHour,
                     int reminderMinute,
                     String notes) {
        this(UUID.randomUUID().toString(), title, kind, repeatMode, daysMask, repeatIntervalDays,
                startDateKey, goalTargetDays, reminderEnabled, reminderHour, reminderMinute,
                notes, System.currentTimeMillis());
    }

    public HabitItem(String id,
                     String title,
                     int kind,
                     int repeatMode,
                     int daysMask,
                     int repeatIntervalDays,
                     String startDateKey,
                     int goalTargetDays,
                     boolean reminderEnabled,
                     int reminderHour,
                     int reminderMinute,
                     String notes,
                     long createdAt) {
        this.id = (id != null && !id.trim().isEmpty()) ? id : UUID.randomUUID().toString();
        this.title = title != null ? title.trim() : "";
        this.kind = kind == KIND_GOAL ? KIND_GOAL : KIND_HABIT;
        this.repeatMode = sanitizeRepeatMode(repeatMode);
        this.daysMask = (daysMask & ALL_DAYS_MASK) != 0 ? (daysMask & ALL_DAYS_MASK) : ALL_DAYS_MASK;
        this.repeatIntervalDays = Math.max(2, Math.min(90, repeatIntervalDays));
        this.startDateKey = startDateKey != null ? startDateKey.trim() : "";
        this.goalTargetDays = Math.max(0, Math.min(3650, goalTargetDays));
        this.reminderEnabled = reminderEnabled;
        this.reminderHour = Math.max(0, Math.min(23, reminderHour));
        this.reminderMinute = Math.max(0, Math.min(59, reminderMinute));
        this.notes = notes != null ? notes.trim() : "";
        this.createdAt = createdAt;
    }

    private static int sanitizeRepeatMode(int mode) {
        if (mode < REPEAT_DAILY || mode > REPEAT_EVERY_N_DAYS) return REPEAT_DAILY;
        return mode;
    }

    public String getId() {
        return id;
    }

    public int getKind() {
        return kind;
    }

    public void setKind(int kind) {
        this.kind = kind == KIND_GOAL ? KIND_GOAL : KIND_HABIT;
    }

    public boolean isGoal() {
        return kind == KIND_GOAL;
    }

    public String getKindLabel() {
        return isGoal() ? "Goal" : "Habit";
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title != null ? title.trim() : "";
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes != null ? notes.trim() : "";
    }

    public int getRepeatMode() {
        return repeatMode;
    }

    public void setRepeatMode(int repeatMode) {
        this.repeatMode = sanitizeRepeatMode(repeatMode);
    }

    public int getDaysMask() {
        return daysMask;
    }

    public void setDaysMask(int daysMask) {
        this.daysMask = (daysMask & ALL_DAYS_MASK) != 0 ? (daysMask & ALL_DAYS_MASK) : ALL_DAYS_MASK;
    }

    public int getRepeatIntervalDays() {
        return repeatIntervalDays;
    }

    public void setRepeatIntervalDays(int repeatIntervalDays) {
        this.repeatIntervalDays = Math.max(2, Math.min(90, repeatIntervalDays));
    }

    public String getStartDateKey() {
        return startDateKey;
    }

    public void setStartDateKey(String startDateKey) {
        this.startDateKey = startDateKey != null ? startDateKey.trim() : "";
    }

    public int getGoalTargetDays() {
        return goalTargetDays;
    }

    public void setGoalTargetDays(int goalTargetDays) {
        this.goalTargetDays = Math.max(0, Math.min(3650, goalTargetDays));
    }

    public boolean isReminderEnabled() {
        return reminderEnabled;
    }

    public void setReminderEnabled(boolean reminderEnabled) {
        this.reminderEnabled = reminderEnabled;
    }

    public int getReminderHour() {
        return reminderHour;
    }

    public int getReminderMinute() {
        return reminderMinute;
    }

    public void setReminderTime(int hour, int minute) {
        this.reminderHour = Math.max(0, Math.min(23, hour));
        this.reminderMinute = Math.max(0, Math.min(59, minute));
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public Set<String> getCompletedDates() {
        return Collections.unmodifiableSet(completedDates);
    }

    public boolean isCompletedOn(String dateKey) {
        return dateKey != null && completedDates.contains(dateKey);
    }

    public void setCompletedOn(String dateKey, boolean completed) {
        if (dateKey == null || dateKey.trim().isEmpty()) return;
        if (completed) completedDates.add(dateKey.trim());
        else completedDates.remove(dateKey.trim());
    }

    public int getTotalCompletions() {
        return completedDates.size();
    }

    public Map<String, String> getDailyNotes() {
        return Collections.unmodifiableMap(dailyNotes);
    }

    public String getDailyNote(String dateKey) {
        if (dateKey == null) return "";
        String note = dailyNotes.get(dateKey);
        return note != null ? note : "";
    }

    public void setDailyNote(String dateKey, String note) {
        if (dateKey == null || dateKey.trim().isEmpty()) return;
        String clean = note != null ? note.trim() : "";
        if (clean.isEmpty()) dailyNotes.remove(dateKey.trim());
        else dailyNotes.put(dateKey.trim(), clean);
    }

    public String getFormattedReminderTime() {
        if (!reminderEnabled) return "No reminder";
        return String.format(Locale.US, "%02d:%02d", reminderHour, reminderMinute);
    }

    public String getScheduleLabel() {
        switch (repeatMode) {
            case REPEAT_WEEKDAYS:
                return "Mon–Fri";
            case REPEAT_EVERY_N_DAYS:
                return "Every " + repeatIntervalDays + " days";
            case REPEAT_CUSTOM_DAYS: {
                if ((daysMask & ALL_DAYS_MASK) == ALL_DAYS_MASK) return "Every day";
                if ((daysMask & ALL_DAYS_MASK) == WEEKDAYS_MASK) return "Mon–Fri";
                StringBuilder sb = new StringBuilder();
                // Display Mon..Sat..Sun for readability
                int[] order = {1, 2, 3, 4, 5, 6, 0};
                for (int idx : order) {
                    if ((daysMask & (1 << idx)) != 0) {
                        if (sb.length() > 0) sb.append(", ");
                        sb.append(SHORT_DAY_NAMES[idx]);
                    }
                }
                return sb.length() > 0 ? sb.toString() : "Every day";
            }
            case REPEAT_DAILY:
            default:
                return "Every day";
        }
    }

    public JSONObject toJsonObject() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("kind", kind);
        obj.put("title", title);
        obj.put("notes", notes);
        obj.put("repeatMode", repeatMode);
        obj.put("daysMask", daysMask);
        obj.put("repeatIntervalDays", repeatIntervalDays);
        obj.put("startDateKey", startDateKey);
        obj.put("goalTargetDays", goalTargetDays);
        obj.put("reminderEnabled", reminderEnabled);
        obj.put("reminderHour", reminderHour);
        obj.put("reminderMinute", reminderMinute);
        obj.put("createdAt", createdAt);

        JSONArray datesArr = new JSONArray();
        for (String d : completedDates) {
            datesArr.put(d);
        }
        obj.put("completedDates", datesArr);

        JSONObject notesObj = new JSONObject();
        for (Map.Entry<String, String> e : dailyNotes.entrySet()) {
            notesObj.put(e.getKey(), e.getValue());
        }
        obj.put("dailyNotes", notesObj);
        return obj;
    }

    public static HabitItem fromJsonObject(JSONObject obj) {
        String id = obj.optString("id", UUID.randomUUID().toString());
        String title = obj.optString("title", "");
        int kind = obj.optInt("kind", KIND_HABIT);
        int repeatMode = obj.optInt("repeatMode", REPEAT_DAILY);
        int daysMask = obj.optInt("daysMask", ALL_DAYS_MASK);
        int interval = obj.optInt("repeatIntervalDays", 2);
        String startDateKey = obj.optString("startDateKey", "");
        int goalTarget = obj.optInt("goalTargetDays", 0);
        boolean remEnabled = obj.optBoolean("reminderEnabled", false);
        int remH = obj.optInt("reminderHour", 8);
        int remM = obj.optInt("reminderMinute", 0);
        String notes = obj.optString("notes", "");
        long createdAt = obj.optLong("createdAt", System.currentTimeMillis());

        HabitItem item = new HabitItem(id, title, kind, repeatMode, daysMask, interval,
                startDateKey, goalTarget, remEnabled, remH, remM, notes, createdAt);

        JSONArray datesArr = obj.optJSONArray("completedDates");
        if (datesArr != null) {
            for (int i = 0; i < datesArr.length(); i++) {
                String d = datesArr.optString(i, "").trim();
                if (!d.isEmpty()) item.completedDates.add(d);
            }
        }

        JSONObject notesObj = obj.optJSONObject("dailyNotes");
        if (notesObj != null) {
            Iterator<String> keys = notesObj.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                String v = notesObj.optString(k, "").trim();
                if (!k.trim().isEmpty() && !v.isEmpty()) {
                    item.dailyNotes.put(k.trim(), v);
                }
            }
        }
        return item;
    }
}
