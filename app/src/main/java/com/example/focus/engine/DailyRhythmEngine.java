package com.example.focus.engine;

import java.util.Locale;

/**
 * Pure-JVM daily circadian rhythm helper:
 * - Morning Anchor ("First 30 min calm"): gentle start before high-arousal feeds.
 * - Gradual Bedtime Wind-Down: calm cue 45 minutes before hard bedtime starts.
 */
public class DailyRhythmEngine {

    public static final int MODE_NONE = 0;
    public static final int MODE_MORNING_ANCHOR = 1;
    public static final int MODE_WIND_DOWN = 2;
    public static final int MODE_BEDTIME = 3;

    public static final int DEFAULT_MORNING_HOUR = 6;
    public static final int DEFAULT_MORNING_MINUTE = 30;
    public static final int DEFAULT_MORNING_DURATION_MIN = 30;
    public static final int DEFAULT_WIND_DOWN_MINUTES = 45;

    public static class RhythmStatus {
        public final int mode;
        public final String label;
        public final int minutesRemaining;

        public RhythmStatus(int mode, String label, int minutesRemaining) {
            this.mode = mode;
            this.label = label;
            this.minutesRemaining = Math.max(0, minutesRemaining);
        }
    }

    public static RhythmStatus evaluate(int currentHour,
                                        int currentMinute,
                                        boolean morningAnchorEnabled,
                                        int morningStartHour,
                                        int morningStartMinute,
                                        int morningDurationMin,
                                        boolean bedtimeEnabled,
                                        int bedtimeStartHour,
                                        int bedtimeStartMinute,
                                        int bedtimeEndHour,
                                        int bedtimeEndMinute,
                                        boolean windDownEnabled,
                                        int windDownMinutes) {
        int nowMin = toMod(currentHour, currentMinute);

        if (bedtimeEnabled) {
            int bedStart = toMod(bedtimeStartHour, bedtimeStartMinute);
            int bedEnd = toMod(bedtimeEndHour, bedtimeEndMinute);
            if (isInWindow(nowMin, bedStart, bedEnd)) {
                int rem = minutesUntil(nowMin, bedEnd);
                return new RhythmStatus(MODE_BEDTIME,
                        "Bedtime · Rest window (" + formatMins(rem) + " left)", rem);
            }
            if (windDownEnabled && windDownMinutes > 0) {
                int windStart = (bedStart - Math.min(180, windDownMinutes) + 1440) % 1440;
                if (isInWindow(nowMin, windStart, bedStart)) {
                    int rem = minutesUntil(nowMin, bedStart);
                    return new RhythmStatus(MODE_WIND_DOWN,
                            "Wind-down · Bedtime in " + formatMins(rem), rem);
                }
            }
        }

        if (morningAnchorEnabled && morningDurationMin > 0) {
            int mStart = toMod(morningStartHour, morningStartMinute);
            int mEnd = (mStart + Math.min(180, morningDurationMin)) % 1440;
            if (isInWindow(nowMin, mStart, mEnd)) {
                int rem = minutesUntil(nowMin, mEnd);
                return new RhythmStatus(MODE_MORNING_ANCHOR,
                        "Morning calm · " + formatMins(rem) + " left · Calls, Notes & Tasks", rem);
            }
        }

        return new RhythmStatus(MODE_NONE, "", 0);
    }

    public static boolean isEssentialMorningApp(String packageName, String label) {
        String p = packageName != null ? packageName.toLowerCase(Locale.US) : "";
        String l = label != null ? label.toLowerCase(Locale.US) : "";
        return p.contains("dialer") || p.contains("phone") || p.contains("telecom")
                || p.contains("calendar") || p.contains("clock") || p.contains("alarm")
                || p.contains("notes") || p.contains("keep") || p.contains("com.example.focus")
                || l.contains("phone") || l.contains("call") || l.contains("calendar")
                || l.contains("note") || l.contains("clock") || l.contains("task");
    }

    private static int toMod(int h, int m) {
        return (((h % 24) + 24) % 24) * 60 + Math.max(0, Math.min(59, m));
    }

    private static boolean isInWindow(int now, int start, int end) {
        if (start == end) return false;
        if (start < end) {
            return now >= start && now < end;
        }
        // Overnight window
        return now >= start || now < end;
    }

    private static int minutesUntil(int now, int target) {
        int diff = target - now;
        return diff >= 0 ? diff : diff + 1440;
    }

    private static String formatMins(int mins) {
        if (mins < 60) return mins + "m";
        int h = mins / 60;
        int m = mins % 60;
        return m == 0 ? h + "h" : h + "h " + m + "m";
    }
}
