package com.example.focus.engine;

import com.example.focus.model.HabitItem;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * Pure JVM logic for Habit & Recurring Goal scheduling, streaks, completion rates,
 * reports, recent notes, and next reminder trigger computation.
 */
public final class HabitTrackerEngine {

    private static final long DAY_MS = 86_400_000L;
    private static final String[] SHORT_DAY_LABELS = {"S", "M", "T", "W", "T", "F", "S"};

    private HabitTrackerEngine() {}

    public static class DaySummary {
        public final String dateKey;
        public final String label;
        public final int completed;
        public final int scheduled;

        public DaySummary(String dateKey, String label, int completed, int scheduled) {
            this.dateKey = dateKey;
            this.label = label;
            this.completed = Math.max(0, completed);
            this.scheduled = Math.max(0, scheduled);
        }

        public int getPercent() {
            if (scheduled <= 0) return 0;
            return Math.min(100, Math.round((completed * 100f) / scheduled));
        }
    }

    public static class HabitStat {
        public final HabitItem item;
        public final int currentStreak;
        public final int bestStreak;
        public final int doneInWindow;
        public final int dueInWindow;
        public final int ratePercent;
        public final int totalCompletions;
        public final int goalProgressPercent;
        public final List<Boolean> last7Done;
        public final List<Boolean> last7Scheduled;

        public HabitStat(HabitItem item,
                         int currentStreak,
                         int bestStreak,
                         int doneInWindow,
                         int dueInWindow,
                         int ratePercent,
                         int totalCompletions,
                         int goalProgressPercent,
                         List<Boolean> last7Done,
                         List<Boolean> last7Scheduled) {
            this.item = item;
            this.currentStreak = currentStreak;
            this.bestStreak = bestStreak;
            this.doneInWindow = doneInWindow;
            this.dueInWindow = dueInWindow;
            this.ratePercent = ratePercent;
            this.totalCompletions = totalCompletions;
            this.goalProgressPercent = goalProgressPercent;
            this.last7Done = last7Done;
            this.last7Scheduled = last7Scheduled;
        }
    }

    public static class NoteEntry {
        public final String dateKey;
        public final String habitId;
        public final String habitTitle;
        public final boolean isGoal;
        public final String note;

        public NoteEntry(String dateKey, String habitId, String habitTitle, boolean isGoal, String note) {
            this.dateKey = dateKey;
            this.habitId = habitId;
            this.habitTitle = habitTitle;
            this.isGoal = isGoal;
            this.note = note;
        }
    }

    public static class HabitReport {
        public final int windowDays;
        public final int totalHabits;
        public final int totalGoals;
        public final int scheduledToday;
        public final int completedToday;
        public final int doneInWindow;
        public final int dueInWindow;
        public final int overallPercent;
        public final int bestActiveStreak;
        public final int totalCheckInsAllTime;
        public final List<DaySummary> dailySummaries;
        public final List<HabitStat> habitStats;
        public final List<NoteEntry> recentNotes;

        public HabitReport(int windowDays,
                           int totalHabits,
                           int totalGoals,
                           int scheduledToday,
                           int completedToday,
                           int doneInWindow,
                           int dueInWindow,
                           int overallPercent,
                           int bestActiveStreak,
                           int totalCheckInsAllTime,
                           List<DaySummary> dailySummaries,
                           List<HabitStat> habitStats,
                           List<NoteEntry> recentNotes) {
            this.windowDays = windowDays;
            this.totalHabits = totalHabits;
            this.totalGoals = totalGoals;
            this.scheduledToday = scheduledToday;
            this.completedToday = completedToday;
            this.doneInWindow = doneInWindow;
            this.dueInWindow = dueInWindow;
            this.overallPercent = overallPercent;
            this.bestActiveStreak = bestActiveStreak;
            this.totalCheckInsAllTime = totalCheckInsAllTime;
            this.dailySummaries = dailySummaries;
            this.habitStats = habitStats;
            this.recentNotes = recentNotes;
        }
    }

    public static String dayKey(long timeMs) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(timeMs));
    }

    public static String dayKey(Calendar cal) {
        return String.format(Locale.US, "%04d-%02d-%02d",
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH));
    }

    public static Calendar parseDateKeyLocal(String dateKey) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        if (dateKey != null && dateKey.length() >= 10) {
            try {
                int y = Integer.parseInt(dateKey.substring(0, 4));
                int m = Integer.parseInt(dateKey.substring(5, 7)) - 1;
                int d = Integer.parseInt(dateKey.substring(8, 10));
                cal.set(y, m, d, 0, 0, 0);
                cal.set(Calendar.MILLISECOND, 0);
            } catch (NumberFormatException ignored) {
            }
        }
        return cal;
    }

    /**
     * DST-safe whole-day index derived strictly from yyyy-MM-dd in UTC.
     */
    static long utcEpochDay(String dateKey) {
        if (dateKey == null || dateKey.length() < 10) return 0L;
        try {
            int y = Integer.parseInt(dateKey.substring(0, 4));
            int m = Integer.parseInt(dateKey.substring(5, 7)) - 1;
            int d = Integer.parseInt(dateKey.substring(8, 10));
            Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            utc.clear();
            utc.set(y, m, d, 0, 0, 0);
            return utc.getTimeInMillis() / DAY_MS;
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    public static String addDays(String dateKey, int deltaDays) {
        Calendar cal = parseDateKeyLocal(dateKey);
        cal.add(Calendar.DAY_OF_MONTH, deltaDays);
        return dayKey(cal);
    }

    public static boolean isScheduledOn(HabitItem item, String dateKey) {
        if (item == null || dateKey == null || dateKey.length() < 10) return false;
        Calendar cal = parseDateKeyLocal(dateKey);
        int dowZeroBased = cal.get(Calendar.DAY_OF_WEEK) - 1; // Sun=0..Sat=6

        switch (item.getRepeatMode()) {
            case HabitItem.REPEAT_WEEKDAYS:
                return dowZeroBased >= 1 && dowZeroBased <= 5;
            case HabitItem.REPEAT_CUSTOM_DAYS:
                return (item.getDaysMask() & (1 << dowZeroBased)) != 0;
            case HabitItem.REPEAT_EVERY_N_DAYS: {
                String anchor = item.getStartDateKey();
                if (anchor == null || anchor.length() < 10) {
                    anchor = dayKey(item.getCreatedAt());
                }
                long diff = utcEpochDay(dateKey) - utcEpochDay(anchor);
                int interval = Math.max(2, item.getRepeatIntervalDays());
                return diff >= 0 && (diff % interval == 0);
            }
            case HabitItem.REPEAT_DAILY:
            default:
                return true;
        }
    }

    public static int computeCurrentStreak(HabitItem item, String todayKey) {
        if (item == null || todayKey == null || item.getCompletedDates().isEmpty()) return 0;

        String earliest = item.getStartDateKey();
        if (earliest == null || earliest.length() < 10) {
            earliest = dayKey(item.getCreatedAt());
        }
        String firstCompleted = null;
        for (String d : item.getCompletedDates()) {
            firstCompleted = d;
            break;
        }
        if (firstCompleted != null && firstCompleted.compareTo(earliest) < 0) {
            earliest = firstCompleted;
        }

        int streak = 0;
        String cursor = todayKey;
        // If today is scheduled and not completed yet, check from yesterday so the streak stays visible all day.
        if (isScheduledOn(item, cursor) && !item.isCompletedOn(cursor)) {
            cursor = addDays(cursor, -1);
        }

        for (int guard = 0; guard < 1500 && cursor.compareTo(earliest) >= 0; guard++) {
            if (isScheduledOn(item, cursor)) {
                if (item.isCompletedOn(cursor)) {
                    streak++;
                } else {
                    break;
                }
            }
            cursor = addDays(cursor, -1);
        }
        return streak;
    }

    public static int computeBestStreak(HabitItem item, String todayKey) {
        if (item == null || todayKey == null || item.getCompletedDates().isEmpty()) return 0;

        String firstDate = null;
        for (String d : item.getCompletedDates()) {
            firstDate = d;
            break;
        }
        if (firstDate == null || firstDate.compareTo(todayKey) > 0) return 0;

        int best = 0;
        int current = 0;
        String cursor = firstDate;
        for (int guard = 0; guard < 3650 && cursor.compareTo(todayKey) <= 0; guard++) {
            if (isScheduledOn(item, cursor)) {
                if (item.isCompletedOn(cursor)) {
                    current++;
                    if (current > best) best = current;
                } else {
                    current = 0;
                }
            }
            cursor = addDays(cursor, 1);
        }
        return best;
    }

    public static HabitReport computeReport(List<HabitItem> items, String todayKey, int windowDays) {
        int safeWindow = windowDays >= 30 ? 30 : 7;
        List<HabitItem> list = items != null ? items : Collections.emptyList();

        int totalHabits = 0;
        int totalGoals = 0;
        int scheduledToday = 0;
        int completedToday = 0;
        int bestActiveStreak = 0;
        int totalAllTime = 0;
        int totalDoneWindow = 0;
        int totalDueWindow = 0;

        List<DaySummary> daySummaries = new ArrayList<>();
        for (int offset = -(safeWindow - 1); offset <= 0; offset++) {
            String key = addDays(todayKey, offset);
            Calendar cal = parseDateKeyLocal(key);
            int dow = cal.get(Calendar.DAY_OF_WEEK) - 1;
            String label = safeWindow == 7
                    ? SHORT_DAY_LABELS[dow]
                    : String.valueOf(cal.get(Calendar.DAY_OF_MONTH));
            int dayDue = 0;
            int dayDone = 0;
            for (HabitItem item : list) {
                if (isScheduledOn(item, key)) {
                    dayDue++;
                    if (item.isCompletedOn(key)) dayDone++;
                }
            }
            daySummaries.add(new DaySummary(key, label, dayDone, dayDue));
        }

        List<HabitStat> stats = new ArrayList<>();
        List<NoteEntry> notes = new ArrayList<>();

        for (HabitItem item : list) {
            if (item.isGoal()) totalGoals++;
            else totalHabits++;

            if (isScheduledOn(item, todayKey)) {
                scheduledToday++;
                if (item.isCompletedOn(todayKey)) completedToday++;
            }

            int streak = computeCurrentStreak(item, todayKey);
            int best = Math.max(streak, computeBestStreak(item, todayKey));
            if (streak > bestActiveStreak) bestActiveStreak = streak;

            int allTime = item.getTotalCompletions();
            totalAllTime += allTime;

            int doneW = 0;
            int dueW = 0;
            for (int offset = -(safeWindow - 1); offset <= 0; offset++) {
                String key = addDays(todayKey, offset);
                if (isScheduledOn(item, key)) {
                    dueW++;
                    if (item.isCompletedOn(key)) doneW++;
                }
            }
            totalDoneWindow += doneW;
            totalDueWindow += dueW;
            int rate = dueW > 0 ? Math.min(100, Math.round((doneW * 100f) / dueW)) : 0;

            List<Boolean> last7Done = new ArrayList<>(7);
            List<Boolean> last7Sched = new ArrayList<>(7);
            for (int offset = -6; offset <= 0; offset++) {
                String key = addDays(todayKey, offset);
                last7Sched.add(isScheduledOn(item, key));
                last7Done.add(item.isCompletedOn(key));
            }

            int goalPct = 0;
            if (item.isGoal() && item.getGoalTargetDays() > 0) {
                goalPct = Math.min(100, Math.round((allTime * 100f) / item.getGoalTargetDays()));
            }

            stats.add(new HabitStat(item, streak, best, doneW, dueW, rate,
                    allTime, goalPct, last7Done, last7Sched));

            for (Map.Entry<String, String> e : item.getDailyNotes().entrySet()) {
                notes.add(new NoteEntry(e.getKey(), item.getId(), item.getTitle(), item.isGoal(), e.getValue()));
            }
        }

        Collections.sort(notes, (a, b) -> {
            int cmp = b.dateKey.compareTo(a.dateKey);
            if (cmp != 0) return cmp;
            return a.habitTitle.compareToIgnoreCase(b.habitTitle);
        });

        int overallPct = totalDueWindow > 0
                ? Math.min(100, Math.round((totalDoneWindow * 100f) / totalDueWindow))
                : 0;

        return new HabitReport(
                safeWindow, totalHabits, totalGoals,
                scheduledToday, completedToday,
                totalDoneWindow, totalDueWindow, overallPct,
                bestActiveStreak, totalAllTime,
                daySummaries, stats, notes
        );
    }

    /**
     * Finds the next scheduled reminder trigger strictly after nowMs (searches up to 120 days).
     * Returns -1 if reminder is disabled or no future occurrence is found.
     */
    public static long computeNextReminderTriggerMs(HabitItem item, long nowMs) {
        if (item == null || !item.isReminderEnabled()) return -1L;

        Calendar base = Calendar.getInstance();
        base.setTimeInMillis(nowMs);
        base.set(Calendar.SECOND, 0);
        base.set(Calendar.MILLISECOND, 0);

        for (int dayOffset = 0; dayOffset <= 120; dayOffset++) {
            Calendar candidate = (Calendar) base.clone();
            if (dayOffset > 0) {
                candidate.add(Calendar.DAY_OF_MONTH, dayOffset);
            }
            candidate.set(Calendar.HOUR_OF_DAY, item.getReminderHour());
            candidate.set(Calendar.MINUTE, item.getReminderMinute());
            candidate.set(Calendar.SECOND, 0);
            candidate.set(Calendar.MILLISECOND, 0);

            if (candidate.getTimeInMillis() <= nowMs) continue;
            if (isScheduledOn(item, dayKey(candidate))) {
                return candidate.getTimeInMillis();
            }
        }
        return -1L;
    }
}
