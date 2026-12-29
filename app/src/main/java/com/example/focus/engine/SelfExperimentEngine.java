package com.example.focus.engine;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Pure-JVM 7-Day Self-Experiment engine for personal Before vs. During feedback loops.
 */
public class SelfExperimentEngine {

    public static final String EXP_MORNING_CALM = "exp_morning_calm";
    public static final String EXP_BATCH_NOTIFS = "exp_batch_notifs";
    public static final String EXP_SHORTS_CAP = "exp_shorts_cap";

    public static final int EXPERIMENT_DAYS = 7;

    public static class ExperimentTemplate {
        public final String id;
        public final String title;
        public final String rule;
        public final String metricLabel;

        public ExperimentTemplate(String id, String title, String rule, String metricLabel) {
            this.id = id;
            this.title = title;
            this.rule = rule;
            this.metricLabel = metricLabel;
        }
    }

    public static List<ExperimentTemplate> getTemplates() {
        return Arrays.asList(
                new ExperimentTemplate(
                        EXP_MORNING_CALM,
                        "No phone first 30 min",
                        "Keep Morning Anchor on and avoid social feeds right after waking.",
                        "Daily screen time"
                ),
                new ExperimentTemplate(
                        EXP_BATCH_NOTIFS,
                        "Batch notifications 3x/day",
                        "Receive non-urgent alerts at 12:30, 17:30, and 20:30.",
                        "Daily unlocks"
                ),
                new ExperimentTemplate(
                        EXP_SHORTS_CAP,
                        "<= 20 Shorts/Reels per day",
                        "Stay in the sharp band (<20 clips/day) for 7 straight days.",
                        "Daily Shorts & Reels"
                )
        );
    }

    public static ExperimentTemplate findTemplate(String id) {
        for (ExperimentTemplate t : getTemplates()) {
            if (t.id.equals(id)) return t;
        }
        return null;
    }

    public static class ActiveExperiment {
        public final String id;
        public final String title;
        public final long startMs;
        public final long baselineDailyScreenSec;
        public final float baselineDailyUnlocks;
        public final float baselineDailyClips;

        public ActiveExperiment(String id,
                                String title,
                                long startMs,
                                long baselineDailyScreenSec,
                                float baselineDailyUnlocks,
                                float baselineDailyClips) {
            this.id = id;
            this.title = title;
            this.startMs = startMs;
            this.baselineDailyScreenSec = Math.max(0L, baselineDailyScreenSec);
            this.baselineDailyUnlocks = Math.max(0f, baselineDailyUnlocks);
            this.baselineDailyClips = Math.max(0f, baselineDailyClips);
        }

        public JSONObject toJson() {
            JSONObject obj = new JSONObject();
            try {
                obj.put("id", id);
                obj.put("title", title);
                obj.put("startMs", startMs);
                obj.put("baseScreenSec", baselineDailyScreenSec);
                obj.put("baseUnlocks", baselineDailyUnlocks);
                obj.put("baseClips", baselineDailyClips);
            } catch (JSONException ignored) {}
            return obj;
        }

        public static ActiveExperiment fromJson(String raw) {
            if (raw == null || raw.trim().isEmpty()) return null;
            try {
                JSONObject obj = new JSONObject(raw);
                String id = obj.optString("id", "");
                if (id.isEmpty()) return null;
                return new ActiveExperiment(
                        id,
                        obj.optString("title", id),
                        obj.optLong("startMs", 0L),
                        obj.optLong("baseScreenSec", 0L),
                        (float) obj.optDouble("baseUnlocks", 0.0),
                        (float) obj.optDouble("baseClips", 0.0)
                );
            } catch (JSONException e) {
                return null;
            }
        }
    }

    public static class Evaluation {
        public final int dayNumber; // 1..7
        public final boolean complete;
        public final String comparisonLine;
        public final String deltaSummary;

        public Evaluation(int dayNumber, boolean complete, String comparisonLine, String deltaSummary) {
            this.dayNumber = dayNumber;
            this.complete = complete;
            this.comparisonLine = comparisonLine;
            this.deltaSummary = deltaSummary;
        }
    }

    public static Evaluation evaluate(ActiveExperiment exp,
                                      long nowMs,
                                      long avgDuringScreenSec,
                                      float avgDuringUnlocks,
                                      float avgDuringClips) {
        long elapsedDays = Math.max(0L, (nowMs - exp.startMs) / 86_400_000L);
        int dayNum = (int) Math.min(EXPERIMENT_DAYS, elapsedDays + 1L);
        boolean complete = elapsedDays >= EXPERIMENT_DAYS;

        String line;
        String delta;
        if (EXP_MORNING_CALM.equals(exp.id)) {
            line = "Before: " + UsageTrackerEngine.formatDuration(exp.baselineDailyScreenSec) + "/day"
                    + "  ·  During: " + UsageTrackerEngine.formatDuration(avgDuringScreenSec) + "/day";
            delta = formatDelta(exp.baselineDailyScreenSec, avgDuringScreenSec, "screen time");
        } else if (EXP_BATCH_NOTIFS.equals(exp.id)) {
            line = String.format(Locale.US, "Before: %.0f unlocks/day  ·  During: %.1f unlocks/day",
                    exp.baselineDailyUnlocks, avgDuringUnlocks);
            delta = formatDelta(exp.baselineDailyUnlocks, avgDuringUnlocks, "unlocks");
        } else {
            line = String.format(Locale.US, "Before: %.1f clips/day  ·  During: %.1f clips/day",
                    exp.baselineDailyClips, avgDuringClips);
            delta = formatDelta(exp.baselineDailyClips, avgDuringClips, "clips");
        }
        return new Evaluation(dayNum, complete, line, delta);
    }

    private static String formatDelta(double before, double during, String metric) {
        if (before <= 0.01) {
            return "Baseline collecting — check back tomorrow.";
        }
        double pct = ((during - before) / before) * 100.0;
        if (Math.abs(pct) < 2.0) {
            return "Roughly unchanged " + metric + " so far.";
        }
        if (pct < 0) {
            return String.format(Locale.US, "%.0f%% lower %s during experiment", Math.abs(pct), metric);
        }
        return String.format(Locale.US, "%.0f%% higher %s during experiment", pct, metric);
    }
}
