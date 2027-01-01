package com.example.focus.engine;

import com.example.focus.data.FocusPreferences;
import com.example.focus.model.AchievementBadge;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Positive-only Focus Points engine with healthy anti-cheat daily caps.
 * Everything good earns points — designed to encourage consistency and prepare
 * aggregated daily/weekly scores for the Phase 2 opt-in community leaderboard.
 */
public class PointsEngine {

    public static final String ACTION_TASK = "task_done";
    public static final String ACTION_KAIZEN_STEP = "kaizen_step";
    public static final String ACTION_POMODORO = "pomodoro";
    public static final String ACTION_URGE_CANCEL = "urge_cancel";
    public static final String ACTION_JOURNAL = "journal";
    public static final String ACTION_GRATITUDE = "gratitude";
    public static final String ACTION_SHARP_MIND = "sharp_mind";
    public static final String ACTION_LOW_SCREEN = "low_screen";
    public static final String ACTION_HABIT = "habit_done";
    public static final String ACTION_MINDFUL_SESSION = "mindful_session";

    public static final int PTS_HABIT = 10;
    public static final int CAP_HABIT = 8;

    public static final int PTS_MINDFUL_SESSION = 5;
    public static final int CAP_MINDFUL_SESSION = 6;

    public static final int PTS_TASK = 10;
    public static final int CAP_TASK = 8;

    public static final int PTS_KAIZEN = 3;
    public static final int CAP_KAIZEN = 10;

    public static final int PTS_POMODORO = 15;
    public static final int CAP_POMODORO = 8;

    public static final int PTS_URGE_CANCEL = 2;
    public static final int CAP_URGE_CANCEL = 10;

    public static final int PTS_JOURNAL = 10;
    public static final int CAP_JOURNAL = 1;

    public static final int PTS_GRATITUDE = 5;
    public static final int CAP_GRATITUDE = 3;

    public static final int PTS_SHARP_MIND = 15;
    public static final int PTS_WARMING_MIND = 5;
    public static final int PTS_LOW_SCREEN = 20;
    public static final int DEFAULT_LOW_SCREEN_GOAL_MINUTES = 120;

    public static class LevelInfo {
        public final int level;
        public final String title;
        public final int totalPoints;
        public final int currentFloor;
        public final int nextCeiling;
        public final float progressToNext;

        public LevelInfo(int level, String title, int totalPoints, int currentFloor, int nextCeiling) {
            this.level = level;
            this.title = title;
            this.totalPoints = Math.max(0, totalPoints);
            this.currentFloor = currentFloor;
            this.nextCeiling = nextCeiling;
            if (nextCeiling <= currentFloor) {
                this.progressToNext = 1f;
            } else {
                this.progressToNext = Math.max(0f, Math.min(1f,
                        (this.totalPoints - currentFloor) / (float) (nextCeiling - currentFloor)));
            }
        }
    }

    public static LevelInfo getLevelInfo(int totalPoints) {
        int pts = Math.max(0, totalPoints);
        if (pts < 100) return new LevelInfo(1, "Seed", pts, 0, 100);
        if (pts < 250) return new LevelInfo(2, "Builder", pts, 100, 250);
        if (pts < 500) return new LevelInfo(3, "Focused", pts, 250, 500);
        if (pts < 1000) return new LevelInfo(4, "Disciplined", pts, 500, 1000);
        if (pts < 2000) return new LevelInfo(5, "Steady Mind", pts, 1000, 2000);
        if (pts < 3500) return new LevelInfo(6, "Deep Thinker", pts, 2000, 3500);
        return new LevelInfo(7, "Mastery", pts, 3500, 3500);
    }

    public static String getDayKey(long nowMs) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(nowMs));
    }

    public static String getWeekKey(long nowMs) {
        Calendar cal = Calendar.getInstance();
        cal.setFirstDayOfWeek(Calendar.MONDAY);
        cal.setTimeInMillis(nowMs);
        int year = cal.get(Calendar.YEAR);
        int week = cal.get(Calendar.WEEK_OF_YEAR);
        return String.format(Locale.US, "%d-W%02d", year, week);
    }

    /**
     * Forgiving streak evaluation ("Never Miss Twice" — Lally et al., 2010):
     * Allows 1 automatic Rest / Grace Day per week so a single sick or busy day
     * does not reset the user's streak and trigger abandonment.
     */
    public static class StreakResult {
        public final int newStreak;
        public final boolean usedGraceDay;
        public final String graceUsedWeekKey;

        public StreakResult(int newStreak, boolean usedGraceDay, String graceUsedWeekKey) {
            this.newStreak = Math.max(0, newStreak);
            this.usedGraceDay = usedGraceDay;
            this.graceUsedWeekKey = graceUsedWeekKey != null ? graceUsedWeekKey : "";
        }
    }

    public static StreakResult evaluateStreakWithGrace(String lastDateKey,
                                                       int currentStreak,
                                                       String graceUsedWeekKey,
                                                       String todayKey,
                                                       String yesterdayKey,
                                                       String twoDaysAgoKey,
                                                       String currentWeekKey) {
        String safeGraceWeek = graceUsedWeekKey != null ? graceUsedWeekKey : "";
        if (todayKey != null && todayKey.equals(lastDateKey)) {
            return new StreakResult(currentStreak, false, safeGraceWeek);
        }
        if (yesterdayKey != null && yesterdayKey.equals(lastDateKey)) {
            return new StreakResult(Math.max(0, currentStreak) + 1, false, safeGraceWeek);
        }
        if (twoDaysAgoKey != null && twoDaysAgoKey.equals(lastDateKey)
                && currentStreak > 0
                && currentWeekKey != null
                && !currentWeekKey.equals(safeGraceWeek)) {
            return new StreakResult(currentStreak + 1, true, currentWeekKey);
        }
        return new StreakResult(1, false, safeGraceWeek);
    }

    public static int awardAction(FocusPreferences prefs, String actionKey, int points, int dailyCap) {
        if (prefs == null || points <= 0 || dailyCap <= 0) return 0;
        long now = System.currentTimeMillis();
        String today = getDayKey(now);
        String week = getWeekKey(now);
        int usedToday = prefs.getDailyActionCount(today, actionKey);
        if (usedToday >= dailyCap) {
            return 0;
        }
        prefs.recordPointsAward(today, week, actionKey, points);
        return points;
    }

    public static int awardTaskCompleted(FocusPreferences prefs) {
        return awardAction(prefs, ACTION_TASK, PTS_TASK, CAP_TASK);
    }

    public static int awardKaizenStep(FocusPreferences prefs) {
        return awardAction(prefs, ACTION_KAIZEN_STEP, PTS_KAIZEN, CAP_KAIZEN);
    }

    public static int awardPomodoro(FocusPreferences prefs) {
        return awardAction(prefs, ACTION_POMODORO, PTS_POMODORO, CAP_POMODORO);
    }

    public static int awardUrgeCanceled(FocusPreferences prefs) {
        if (prefs == null) return 0;
        prefs.incrementTotalUrgesCanceled();
        return awardAction(prefs, ACTION_URGE_CANCEL, PTS_URGE_CANCEL, CAP_URGE_CANCEL);
    }

    public static int awardJournalEntry(FocusPreferences prefs) {
        return awardAction(prefs, ACTION_JOURNAL, PTS_JOURNAL, CAP_JOURNAL);
    }

    public static int awardGratitudeWin(FocusPreferences prefs) {
        return awardAction(prefs, ACTION_GRATITUDE, PTS_GRATITUDE, CAP_GRATITUDE);
    }

    public static int awardHabitCompleted(FocusPreferences prefs) {
        return awardAction(prefs, ACTION_HABIT, PTS_HABIT, CAP_HABIT);
    }

    public static int awardMindfulSession(FocusPreferences prefs) {
        return awardAction(prefs, ACTION_MINDFUL_SESSION, PTS_MINDFUL_SESSION, CAP_MINDFUL_SESSION);
    }

    public static int evaluateDailyBonuses(FocusPreferences prefs, int clipsWatchedToday, long screenTimeSecondsToday, boolean hasUsageAccess) {
        if (prefs == null) return 0;
        int awarded = 0;

        BrainRotModel.BrainRotState brain = BrainRotModel.evaluate(clipsWatchedToday);
        if (brain.stage == BrainRotModel.STAGE_FRESH) {
            awarded += awardAction(prefs, ACTION_SHARP_MIND, PTS_SHARP_MIND, 1);
        } else if (brain.stage == BrainRotModel.STAGE_MILD_FATIGUE) {
            awarded += awardAction(prefs, ACTION_SHARP_MIND, PTS_WARMING_MIND, 1);
        }

        if (hasUsageAccess && screenTimeSecondsToday > 0L
                && screenTimeSecondsToday <= DEFAULT_LOW_SCREEN_GOAL_MINUTES * 60L) {
            awarded += awardAction(prefs, ACTION_LOW_SCREEN, PTS_LOW_SCREEN, 1);
        }
        return awarded;
    }

    public static List<AchievementBadge> buildBadges(int totalPoints,
                                                     int totalUrgesCanceled,
                                                     int journalEntriesCount,
                                                     int gratitudeWinsCount,
                                                     int pomodoroCycles,
                                                     int kaizenStreak,
                                                     int completedTasksCount) {
        List<AchievementBadge> list = new ArrayList<>();
        list.add(new AchievementBadge("first_task", "First Step", "Complete your first Focus task", completedTasksCount, 1));
        list.add(new AchievementBadge("urge_tamer", "Urge Tamer", "Cancel 10 impulses on Mindful Delay", totalUrgesCanceled, 10));
        list.add(new AchievementBadge("first_journal", "First Reflection", "Write your first Journal entry", journalEntriesCount, 1));
        list.add(new AchievementBadge("grateful_heart", "Grateful Heart", "Share 3 Gratitude or Life Wins", gratitudeWinsCount, 3));
        list.add(new AchievementBadge("deep_worker", "Deep Worker", "Complete 10 Pomodoro focus sessions", pomodoroCycles, 10));
        list.add(new AchievementBadge("week_streak", "Week of Discipline", "Reach a 7-day Kaizen streak", kaizenStreak, 7));
        list.add(new AchievementBadge("century", "Century Club", "Earn 100 total Focus Points", totalPoints, 100));
        list.add(new AchievementBadge("thousand", "Thousand Strong", "Earn 1,000 total Focus Points", totalPoints, 1000));
        return list;
    }
}
