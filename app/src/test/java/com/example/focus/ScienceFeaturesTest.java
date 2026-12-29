package com.example.focus;

import com.example.focus.engine.BehaviorInsightsEngine;
import com.example.focus.engine.BrainRotModel;
import com.example.focus.engine.DailyReflectionEngine;
import com.example.focus.engine.DailyRhythmEngine;
import com.example.focus.engine.DashboardDataProvider;
import com.example.focus.engine.NotificationBatchEngine;
import com.example.focus.engine.PointsEngine;
import com.example.focus.engine.PomodoroEngine;
import com.example.focus.engine.SelfExperimentEngine;
import com.example.focus.model.DashboardData;
import com.example.focus.model.TodoItem;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Assert;
import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.List;

public class ScienceFeaturesTest {

    @Test
    public void testBehaviorInsightsTriggersAndExits() {
        long now = System.currentTimeMillis();
        JSONArray trigArr = new JSONArray();
        trigArr.put(BehaviorInsightsEngine.buildTriggerEntry("com.ig", BehaviorInsightsEngine.TRIGGER_BORED, now));
        trigArr.put(BehaviorInsightsEngine.buildTriggerEntry("com.ig", BehaviorInsightsEngine.TRIGGER_BORED, now));
        trigArr.put(BehaviorInsightsEngine.buildTriggerEntry("com.yt", BehaviorInsightsEngine.TRIGGER_STRESSED, now));

        BehaviorInsightsEngine.TriggerSummary ts =
                BehaviorInsightsEngine.summarizeTriggers(trigArr.toString(), 7, now);
        Assert.assertEquals(3, ts.totalCount);
        Assert.assertEquals(BehaviorInsightsEngine.TRIGGER_BORED, ts.topTrigger);
        Assert.assertEquals(2, ts.topTriggerCount);
        Assert.assertTrue(ts.peakHour >= 0 && ts.peakHour < 24);

        JSONArray exitArr = new JSONArray();
        exitArr.put(BehaviorInsightsEngine.buildExitEntry(5, BehaviorInsightsEngine.EXIT_WORK, now));
        exitArr.put(BehaviorInsightsEngine.buildExitEntry(10, BehaviorInsightsEngine.EXIT_SLIPPED, now));
        String dayKey = PointsEngine.getDayKey(now);
        BehaviorInsightsEngine.ExitSummary es =
                BehaviorInsightsEngine.summarizeExitsForDay(exitArr.toString(), dayKey);
        Assert.assertEquals(2, es.totalCount);
        Assert.assertEquals(1, es.slippedCount);
        Assert.assertEquals(1, es.practicalCount);
        Assert.assertTrue(es.formatCompact().contains("Work: 1"));
        Assert.assertTrue(es.formatCompact().contains("Slipped: 1"));
    }

    @Test
    public void testNotificationBatchSchedulingAndSummary() {
        List<Integer> parsed = NotificationBatchEngine.parseBatchTimes("20:30, 12:30, bad, 17:30");
        Assert.assertEquals(Arrays.asList(12 * 60 + 30, 17 * 60 + 30, 20 * 60 + 30), parsed);
        Assert.assertEquals("12:30,17:30,20:30", NotificationBatchEngine.formatBatchTimes(parsed));

        Calendar cal = Calendar.getInstance();
        cal.set(2026, Calendar.DECEMBER, 29, 13, 0, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long nextMs = NotificationBatchEngine.getNextBatchTimeMs(cal.getTimeInMillis(), "12:30,17:30,20:30");
        Calendar next = Calendar.getInstance();
        next.setTimeInMillis(nextMs);
        Assert.assertEquals(17, next.get(Calendar.HOUR_OF_DAY));
        Assert.assertEquals(30, next.get(Calendar.MINUTE));

        // After last window -> wraps to tomorrow's first window
        cal.set(Calendar.HOUR_OF_DAY, 21);
        long wrapMs = NotificationBatchEngine.getNextBatchTimeMs(cal.getTimeInMillis(), "12:30,17:30,20:30");
        next.setTimeInMillis(wrapMs);
        Assert.assertEquals(30, next.get(Calendar.DAY_OF_MONTH));
        Assert.assertEquals(12, next.get(Calendar.HOUR_OF_DAY));

        String summary = NotificationBatchEngine.buildDigestSummary(Arrays.asList(
                new NotificationBatchEngine.QueuedItem("a", "Chat", "Hi", "yo", 1L),
                new NotificationBatchEngine.QueuedItem("a", "Chat", "Ping", "ok", 2L),
                new NotificationBatchEngine.QueuedItem("b", "Mail", "Subj", "body", 3L)
        ));
        Assert.assertEquals("Chat (2) · Mail (1)", summary);
    }

    @Test
    public void testDailyRhythmWindows() {
        DailyRhythmEngine.RhythmStatus morning = DailyRhythmEngine.evaluate(
                6, 45, true, 6, 30, 30,
                false, 22, 0, 7, 0, true, 45);
        Assert.assertEquals(DailyRhythmEngine.MODE_MORNING_ANCHOR, morning.mode);
        Assert.assertEquals(15, morning.minutesRemaining);

        DailyRhythmEngine.RhythmStatus wind = DailyRhythmEngine.evaluate(
                21, 30, true, 6, 30, 30,
                true, 22, 0, 7, 0, true, 45);
        Assert.assertEquals(DailyRhythmEngine.MODE_WIND_DOWN, wind.mode);
        Assert.assertEquals(30, wind.minutesRemaining);

        DailyRhythmEngine.RhythmStatus bed = DailyRhythmEngine.evaluate(
                23, 15, true, 6, 30, 30,
                true, 22, 0, 7, 0, true, 45);
        Assert.assertEquals(DailyRhythmEngine.MODE_BEDTIME, bed.mode);

        Assert.assertTrue(DailyRhythmEngine.isEssentialMorningApp("com.android.dialer", "Phone"));
        Assert.assertFalse(DailyRhythmEngine.isEssentialMorningApp("com.instagram.android", "Instagram"));
    }

    @Test
    public void testSelfExperimentRoundTripAndDelta() {
        long start = 1766966400000L;
        SelfExperimentEngine.ActiveExperiment exp = new SelfExperimentEngine.ActiveExperiment(
                SelfExperimentEngine.EXP_SHORTS_CAP, "<= 20 Shorts/Reels per day", start, 7200L, 40f, 30f);
        SelfExperimentEngine.ActiveExperiment parsed =
                SelfExperimentEngine.ActiveExperiment.fromJson(exp.toJson().toString());
        Assert.assertNotNull(parsed);
        Assert.assertEquals(SelfExperimentEngine.EXP_SHORTS_CAP, parsed.id);

        SelfExperimentEngine.Evaluation ev = SelfExperimentEngine.evaluate(
                parsed, start + 3 * 86_400_000L, 5400L, 28f, 15f);
        Assert.assertEquals(4, ev.dayNumber);
        Assert.assertFalse(ev.complete);
        Assert.assertTrue(ev.deltaSummary.contains("50% lower clips"));
    }

    @Test
    public void testBrainRecoveryAndGraceStreakAndWoopAndReflection() throws Exception {
        // Recovery offsets strain gently (capped at 50%)
        BrainRotModel.RecoveryState rec = BrainRotModel.evaluateWithRecovery(60, 75);
        Assert.assertEquals(3, rec.recoveryCredits);
        Assert.assertTrue(rec.effectiveRotProgress < rec.base.rotProgress);
        Assert.assertTrue(rec.effectiveRotProgress >= rec.base.rotProgress * 0.5f - 0.001f);

        // Forgiving grace streak: 1 missed day in a new week keeps streak alive
        PointsEngine.StreakResult grace = PointsEngine.evaluateStreakWithGrace(
                "2026-10", 5, "", "2026-12", "2026-11", "2026-10", "2026-W52");
        Assert.assertEquals(6, grace.newStreak);
        Assert.assertTrue(grace.usedGraceDay);
        Assert.assertEquals("2026-W52", grace.graceUsedWeekKey);

        // Second missed day in the same week resets streak to 1
        PointsEngine.StreakResult reset = PointsEngine.evaluateStreakWithGrace(
                "2026-10", 6, "2026-W52", "2026-12", "2026-11", "2026-10", "2026-W52");
        Assert.assertEquals(1, reset.newStreak);
        Assert.assertFalse(reset.usedGraceDay);

        // Ultradian presets & break cues
        Assert.assertEquals(50, PomodoroEngine.PRESET_ULTRADIAN_50[0]);
        Assert.assertEquals(90, PomodoroEngine.PRESET_ULTRADIAN_90[0]);
        Assert.assertFalse(PomodoroEngine.getBreakCue(0).isEmpty());
        Assert.assertNotEquals(PomodoroEngine.getBreakCue(0), PomodoroEngine.getBreakCue(1));

        // WOOP JSON round-trip on TodoItem
        TodoItem item = new TodoItem("Finish chapter 4");
        item.setWoopObstacle("Phone notifications");
        item.setWoopPlan("Put phone in another room");
        JSONObject json = item.toJsonObject();
        TodoItem restored = TodoItem.fromJsonObject(json);
        Assert.assertEquals("Phone notifications", restored.getWoopObstacle());
        Assert.assertEquals("Put phone in another room", restored.getWoopPlan());

        // Extended Evening Reflection draft includes recovery + focus pauses
        DailyReflectionEngine.ReflectionSummary s = new DailyReflectionEngine.ReflectionSummary(
                "2026-12-29", 3600L, 18, 5, 5, 4, 2, 4, 2, false, 50, "Work: 1 · Slipped: 1");
        String draft = s.buildJournalDraftBody();
        Assert.assertTrue(draft.contains("50 min phone-free"));
        Assert.assertTrue(draft.contains("Work: 1 · Slipped: 1"));
    }

    @Test
    public void testWhitelistAndUnproductiveScreenTime() {
        java.util.Set<String> customWhitelist = new java.util.HashSet<>();
        customWhitelist.add("com.prep.videos");
        java.util.Set<String> unmarked = new java.util.HashSet<>();
        unmarked.add("com.kindle.fake");
        java.util.Set<String> blocked = new java.util.HashSet<>();
        blocked.add("com.prep.videos"); // Explicit whitelist still beats distracting/blocked lists

        Assert.assertEquals(
                DashboardData.CAT_PRODUCTIVE,
                DashboardDataProvider.classifyApp("com.prep.videos", "Exam Prep", customWhitelist, unmarked, blocked)
        );
        // No auto-whitelisting by keyword — only explicitly added apps are whitelisted
        Assert.assertEquals(
                DashboardData.CAT_OTHER,
                DashboardDataProvider.classifyApp("com.amazon.kindle", "Kindle", customWhitelist, unmarked, new java.util.HashSet<>())
        );
        Assert.assertEquals(
                DashboardData.CAT_OTHER,
                DashboardDataProvider.classifyApp("com.kindle.fake", "Kindle", customWhitelist, unmarked, new java.util.HashSet<>())
        );

        Assert.assertEquals(3600_000L, DashboardDataProvider.computeUnproductiveMs(5400_000L, 1800_000L));
        Assert.assertEquals(0L, DashboardDataProvider.computeUnproductiveMs(1200_000L, 1800_000L));
    }
}
