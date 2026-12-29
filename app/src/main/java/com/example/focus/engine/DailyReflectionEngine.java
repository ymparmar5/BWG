package com.example.focus.engine;

import android.content.Context;

import com.example.focus.data.DashboardStore;
import com.example.focus.data.FocusPreferences;
import com.example.focus.model.JournalNoteItem;
import com.example.focus.model.TodoItem;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Combines screen time, unlocks, Shorts/Reels watched, brain fatigue stage,
 * blocks prevented, and completed tasks/Pomodoros into an end-of-day reflection summary.
 */
public class DailyReflectionEngine {

    public static class ReflectionSummary {
        public final String dateKey;
        public final long screenTimeSeconds;
        public final int unlocks;
        public final int ytShortsWatched;
        public final int igReelsWatched;
        public final int totalClipsWatched;
        public final int totalBlockedToday;
        public final int tasksCompleted;
        public final int tasksTotal;
        public final int pomodoroCycles;
        public final BrainRotModel.BrainRotState brainState;
        public final boolean alreadyJournaledToday;
        public final int recoveryMinutes;
        public final String exitSummary;

        public ReflectionSummary(String dateKey,
                                 long screenTimeSeconds,
                                 int unlocks,
                                 int ytShortsWatched,
                                 int igReelsWatched,
                                 int totalBlockedToday,
                                 int tasksCompleted,
                                 int tasksTotal,
                                 int pomodoroCycles,
                                 boolean alreadyJournaledToday) {
            this(dateKey, screenTimeSeconds, unlocks, ytShortsWatched, igReelsWatched,
                    totalBlockedToday, tasksCompleted, tasksTotal, pomodoroCycles,
                    alreadyJournaledToday, 0, "");
        }

        public ReflectionSummary(String dateKey,
                                 long screenTimeSeconds,
                                 int unlocks,
                                 int ytShortsWatched,
                                 int igReelsWatched,
                                 int totalBlockedToday,
                                 int tasksCompleted,
                                 int tasksTotal,
                                 int pomodoroCycles,
                                 boolean alreadyJournaledToday,
                                 int recoveryMinutes,
                                 String exitSummary) {
            this.dateKey = dateKey;
            this.screenTimeSeconds = Math.max(0L, screenTimeSeconds);
            this.unlocks = Math.max(0, unlocks);
            this.ytShortsWatched = Math.max(0, ytShortsWatched);
            this.igReelsWatched = Math.max(0, igReelsWatched);
            this.totalClipsWatched = this.ytShortsWatched + this.igReelsWatched;
            this.totalBlockedToday = Math.max(0, totalBlockedToday);
            this.tasksCompleted = Math.max(0, tasksCompleted);
            this.tasksTotal = Math.max(0, tasksTotal);
            this.pomodoroCycles = Math.max(0, pomodoroCycles);
            this.brainState = BrainRotModel.evaluate(this.totalClipsWatched);
            this.alreadyJournaledToday = alreadyJournaledToday;
            this.recoveryMinutes = Math.max(0, recoveryMinutes);
            this.exitSummary = exitSummary != null ? exitSummary : "";
        }

        public String getHeadlineStats() {
            return "Screen: " + UsageTrackerEngine.formatDuration(screenTimeSeconds)
                    + "  ·  Clips: " + totalClipsWatched + " (" + brainState.stageName + ")"
                    + "  ·  Tasks: " + tasksCompleted + "/" + tasksTotal;
        }

        public String buildJournalDraftBody() {
            StringBuilder sb = new StringBuilder();
            sb.append("Today's Snapshot (").append(dateKey).append(")\n")
                    .append("• Screen time: ").append(UsageTrackerEngine.formatDuration(screenTimeSeconds))
                    .append(" (").append(unlocks).append(" unlocks)\n")
                    .append("• Shorts / Reels watched: ").append(totalClipsWatched)
                    .append(" (YT ").append(ytShortsWatched).append(", IG ").append(igReelsWatched)
                    .append(" — ").append(brainState.stageName).append(")\n")
                    .append("• Distractions blocked: ").append(totalBlockedToday).append("\n")
                    .append("• Tasks completed: ").append(tasksCompleted).append("/").append(tasksTotal)
                    .append("  ·  Pomodoros: ").append(pomodoroCycles).append("\n");
            if (recoveryMinutes > 0) {
                sb.append("• Brain recovery focus: ").append(recoveryMinutes).append(" min phone-free\n");
            }
            if (!exitSummary.isEmpty()) {
                sb.append("• Focus pauses: ").append(exitSummary).append("\n");
            }
            sb.append("\n1. One win from today:\n")
                    .append("\n2. What stole my focus:\n")
                    .append("\n3. Tomorrow's #1 priority:\n");
            return sb.toString();
        }
    }

    public static ReflectionSummary buildToday(Context context, FocusPreferences prefs) {
        String todayKey = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        long screenSec = UsageTrackerEngine.hasUsageAccessPermission(context)
                ? UsageTrackerEngine.getTodayTotalDeviceUsageSeconds(context)
                : 0L;
        int unlocks = UsageTrackerEngine.getTodayUnlockCount(context);

        DashboardStore store = DashboardStore.getInstance(context);
        int ytWatched = store.getWatchedCountToday(DashboardStore.TARGET_YT_SHORTS_WATCHED);
        int igWatched = store.getWatchedCountToday(DashboardStore.TARGET_IG_REELS_WATCHED);
        int blockedToday = store.getBlockedCountToday(DashboardStore.TARGET_YT_SHORTS)
                + store.getBlockedCountToday(DashboardStore.TARGET_IG_REELS)
                + store.getBlockedCountToday(DashboardStore.TARGET_WA_STATUS);

        List<TodoItem> todos = prefs.getTodoList();
        int done = 0;
        for (TodoItem t : todos) {
            if (t.isCompleted()) done++;
        }

        boolean journaledToday = false;
        for (JournalNoteItem j : prefs.getJournalNotes()) {
            if (j.isJournal() && todayKey.equals(j.getDateKey())) {
                journaledToday = true;
                break;
            }
        }

        long focusMsToday = store.getTotalTaskDurationToday();
        int recoveryMin = (int) (focusMsToday / 60_000L);
        String exitSummary = BehaviorInsightsEngine
                .summarizeExitsForDay(prefs.getEmergencyExitLogsJson(), todayKey)
                .formatCompact();

        return new ReflectionSummary(
                todayKey,
                screenSec,
                unlocks,
                ytWatched,
                igWatched,
                blockedToday,
                done,
                todos.size(),
                prefs.getPomodoroCycles(),
                journaledToday,
                recoveryMin,
                exitSummary
        );
    }
}
