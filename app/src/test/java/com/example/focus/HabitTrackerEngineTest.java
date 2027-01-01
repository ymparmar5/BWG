package com.example.focus;

import com.example.focus.engine.FocusBackupEngine;
import com.example.focus.engine.HabitTrackerEngine;
import com.example.focus.engine.HabitTrackerEngine.HabitReport;
import com.example.focus.engine.HabitTrackerEngine.HabitStat;
import com.example.focus.model.HabitItem;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class HabitTrackerEngineTest {

    @Test
    public void jsonRoundTripPreservesAllFields() throws Exception {
        HabitItem h = new HabitItem(
                "h-1",
                "Work on Thesis",
                HabitItem.KIND_GOAL,
                HabitItem.REPEAT_CUSTOM_DAYS,
                HabitItem.DAY_MON | HabitItem.DAY_WED | HabitItem.DAY_FRI,
                2,
                "2026-12-01",
                30,
                true,
                7,
                45,
                "Write 300 words before email",
                1700000000000L
        );
        h.setCompletedOn("2026-12-02", true);
        h.setCompletedOn("2026-12-04", true);
        h.setDailyNote("2026-12-02", "Drafted intro");
        h.setDailyNote("2026-12-04", "Finished lit review");

        HabitItem restored = HabitItem.fromJsonObject(h.toJsonObject());
        assertEquals("h-1", restored.getId());
        assertTrue(restored.isGoal());
        assertEquals("Work on Thesis", restored.getTitle());
        assertEquals(HabitItem.REPEAT_CUSTOM_DAYS, restored.getRepeatMode());
        assertEquals("Mon, Wed, Fri", restored.getScheduleLabel());
        assertEquals(30, restored.getGoalTargetDays());
        assertTrue(restored.isReminderEnabled());
        assertEquals("07:45", restored.getFormattedReminderTime());
        assertEquals("Write 300 words before email", restored.getNotes());
        assertEquals(2, restored.getTotalCompletions());
        assertTrue(restored.isCompletedOn("2026-12-02"));
        assertEquals("Drafted intro", restored.getDailyNote("2026-12-02"));
        assertEquals("Finished lit review", restored.getDailyNote("2026-12-04"));
    }

    @Test
    public void schedulesMatchExpectedDays() {
        // 2027-01-01 is Friday; 2027-01-02 is Saturday; 2027-01-03 is Sunday; 2027-01-04 is Monday
        HabitItem weekdays = new HabitItem(
                "Journal", HabitItem.KIND_HABIT, HabitItem.REPEAT_WEEKDAYS,
                HabitItem.WEEKDAYS_MASK, 2, "2027-01-01", 0, false, 8, 0, ""
        );
        assertTrue(HabitTrackerEngine.isScheduledOn(weekdays, "2027-01-01"));
        assertFalse(HabitTrackerEngine.isScheduledOn(weekdays, "2027-01-02"));
        assertFalse(HabitTrackerEngine.isScheduledOn(weekdays, "2027-01-03"));
        assertTrue(HabitTrackerEngine.isScheduledOn(weekdays, "2027-01-04"));

        HabitItem every3 = new HabitItem(
                "Long Run", HabitItem.KIND_GOAL, HabitItem.REPEAT_EVERY_N_DAYS,
                HabitItem.ALL_DAYS_MASK, 3, "2027-01-01", 10, false, 6, 30, ""
        );
        assertFalse(HabitTrackerEngine.isScheduledOn(every3, "2026-12-31"));
        assertTrue(HabitTrackerEngine.isScheduledOn(every3, "2027-01-01"));
        assertFalse(HabitTrackerEngine.isScheduledOn(every3, "2027-01-02"));
        assertFalse(HabitTrackerEngine.isScheduledOn(every3, "2027-01-03"));
        assertTrue(HabitTrackerEngine.isScheduledOn(every3, "2027-01-04"));
    }

    @Test
    public void streakSkipsUnscheduledDaysAndKeepsYesterdayAlive() {
        HabitItem mwf = new HabitItem(
                "Gym", HabitItem.KIND_HABIT, HabitItem.REPEAT_CUSTOM_DAYS,
                HabitItem.DAY_MON | HabitItem.DAY_WED | HabitItem.DAY_FRI,
                2, "2026-12-21", 0, false, 7, 0, ""
        );
        // Mon Dec 28, Wed Dec 30 completed; Fri Jan 1 not yet checked
        mwf.setCompletedOn("2026-12-28", true);
        mwf.setCompletedOn("2026-12-30", true);
        assertEquals(2, HabitTrackerEngine.computeCurrentStreak(mwf, "2027-01-01"));

        // Completing Fri Jan 1 advances streak to 3
        mwf.setCompletedOn("2027-01-01", true);
        assertEquals(3, HabitTrackerEngine.computeCurrentStreak(mwf, "2027-01-01"));
        assertEquals(3, HabitTrackerEngine.computeBestStreak(mwf, "2027-01-01"));
    }

    @Test
    public void reportComputesRatesGoalProgressAndSortedNotes() {
        HabitItem habit = new HabitItem(
                "Read", HabitItem.KIND_HABIT, HabitItem.REPEAT_DAILY,
                HabitItem.ALL_DAYS_MASK, 2, "2026-12-26", 0, false, 21, 0, ""
        );
        habit.setCompletedOn("2026-12-29", true);
        habit.setCompletedOn("2026-12-30", true);
        habit.setCompletedOn("2026-12-31", true);
        habit.setCompletedOn("2027-01-01", true);
        habit.setDailyNote("2026-12-30", "Chapter 2");

        HabitItem goal = new HabitItem(
                "Spanish", HabitItem.KIND_GOAL, HabitItem.REPEAT_WEEKDAYS,
                HabitItem.WEEKDAYS_MASK, 2, "2026-12-26", 10, true, 9, 0, ""
        );
        goal.setCompletedOn("2026-12-28", true); // Mon
        goal.setCompletedOn("2026-12-29", true); // Tue
        goal.setCompletedOn("2026-12-30", true); // Wed
        goal.setCompletedOn("2026-12-31", true); // Thu
        goal.setCompletedOn("2027-01-01", true); // Fri
        goal.setDailyNote("2027-01-01", "20 vocab words");

        HabitReport report = HabitTrackerEngine.computeReport(Arrays.asList(habit, goal), "2027-01-01", 7);
        assertEquals(1, report.totalHabits);
        assertEquals(1, report.totalGoals);
        assertEquals(2, report.scheduledToday);
        assertEquals(2, report.completedToday);
        assertEquals(7, report.dailySummaries.size());
        // Last 7 days: Dec 26..Jan 1 (7 due for daily habit + 5 weekdays for goal = 12 due; 4 + 5 = 9 done -> 75%)
        assertEquals(12, report.dueInWindow);
        assertEquals(9, report.doneInWindow);
        assertEquals(75, report.overallPercent);
        assertEquals(2, report.recentNotes.size());
        assertEquals("2027-01-01", report.recentNotes.get(0).dateKey);

        HabitStat goalStat = report.habitStats.get(1);
        assertEquals(50, goalStat.goalProgressPercent);
        assertEquals(100, goalStat.ratePercent);
    }

    @Test
    public void nextReminderSkipsWeekendForWeekdays() {
        HabitItem weekdays = new HabitItem(
                "Deep Work", HabitItem.KIND_GOAL, HabitItem.REPEAT_WEEKDAYS,
                HabitItem.WEEKDAYS_MASK, 2, "2027-01-01", 30, true, 8, 30, ""
        );
        Calendar friEvening = Calendar.getInstance();
        friEvening.set(2027, Calendar.JANUARY, 1, 18, 0, 0); // Friday 18:00
        friEvening.set(Calendar.MILLISECOND, 0);

        long nextMs = HabitTrackerEngine.computeNextReminderTriggerMs(weekdays, friEvening.getTimeInMillis());
        assertTrue(nextMs > friEvening.getTimeInMillis());

        Calendar nextCal = Calendar.getInstance();
        nextCal.setTimeInMillis(nextMs);
        assertEquals(2027, nextCal.get(Calendar.YEAR));
        assertEquals(Calendar.JANUARY, nextCal.get(Calendar.MONTH));
        assertEquals(4, nextCal.get(Calendar.DAY_OF_MONTH)); // Monday
        assertEquals(8, nextCal.get(Calendar.HOUR_OF_DAY));
        assertEquals(30, nextCal.get(Calendar.MINUTE));

        weekdays.setReminderEnabled(false);
        assertEquals(-1L, HabitTrackerEngine.computeNextReminderTriggerMs(weekdays, friEvening.getTimeInMillis()));
    }

    @Test
    public void backupParserReadsHabitsAndStaysBackwardCompatible() throws Exception {
        HabitItem h = new HabitItem(
                "Walk", HabitItem.KIND_HABIT, HabitItem.REPEAT_DAILY,
                HabitItem.ALL_DAYS_MASK, 2, "2027-01-01", 0, true, 7, 0, "15 minutes"
        );
        JSONObject root = new JSONObject();
        root.put("app", "Focus");
        root.put("schemaVersion", FocusBackupEngine.SCHEMA_VERSION);
        root.put("habits", new JSONArray().put(h.toJsonObject()));

        FocusBackupEngine.BackupData parsed = FocusBackupEngine.parseBackupJson(root.toString());
        assertEquals(1, parsed.habits.size());
        assertEquals("Walk", parsed.habits.get(0).getTitle());

        JSONObject legacy = new JSONObject();
        legacy.put("app", "Focus");
        legacy.put("schemaVersion", FocusBackupEngine.SCHEMA_VERSION);
        FocusBackupEngine.BackupData legacyParsed = FocusBackupEngine.parseBackupJson(legacy.toString());
        assertEquals(0, legacyParsed.habits.size());
    }
}
