package com.example.focus.model;

import java.util.Collections;
import java.util.List;

/**
 * Defines a structured breathing protocol with timed phases and normalized vertical wave targets
 * (0f = lungs empty / bottom of wave, 1f = lungs full / top of wave).
 */
public class BreathingProtocol {

    public static final int PHASE_INHALE = 0;
    public static final int PHASE_TOP_UP = 1;
    public static final int PHASE_HOLD_FULL = 2;
    public static final int PHASE_EXHALE = 3;
    public static final int PHASE_HOLD_EMPTY = 4;

    public static final String GOAL_ALL = "All";
    public static final String GOAL_ANXIETY = "Anxiety";
    public static final String GOAL_STRESS = "Stress";
    public static final String GOAL_FOCUS = "Focus";
    public static final String GOAL_SLEEP = "Sleep";
    public static final String GOAL_ENERGY = "Energy";

    public static class BreathPhase {
        public final int type;
        public final String label;
        public final String voiceCue;
        public final long durationMs;
        public final float startLevel;
        public final float endLevel;

        public BreathPhase(int type, String label, String voiceCue, long durationMs, float startLevel, float endLevel) {
            this.type = type;
            this.label = label;
            this.voiceCue = voiceCue;
            this.durationMs = Math.max(100L, durationMs);
            this.startLevel = clamp01(startLevel);
            this.endLevel = clamp01(endLevel);
        }

        private static float clamp01(float v) {
            return Math.max(0f, Math.min(1f, v));
        }
    }

    public final String id;
    public final String name;
    public final String patternText;
    public final String summary;
    public final String scienceNote;
    public final String safetyNote;
    public final List<String> goals;
    public final int defaultMinutes;
    public final boolean alternatingNostril;
    public final List<BreathPhase> phases;
    public final long cycleDurationMs;

    public BreathingProtocol(String id,
                             String name,
                             String patternText,
                             String summary,
                             String scienceNote,
                             String safetyNote,
                             List<String> goals,
                             int defaultMinutes,
                             boolean alternatingNostril,
                             List<BreathPhase> phases) {
        this.id = id;
        this.name = name;
        this.patternText = patternText;
        this.summary = summary;
        this.scienceNote = scienceNote;
        this.safetyNote = safetyNote;
        this.goals = Collections.unmodifiableList(goals);
        this.defaultMinutes = defaultMinutes;
        this.alternatingNostril = alternatingNostril;
        this.phases = Collections.unmodifiableList(phases);
        long total = 0L;
        for (BreathPhase p : phases) {
            total += p.durationMs;
        }
        this.cycleDurationMs = Math.max(1000L, total);
    }

    public boolean matchesGoal(String goal) {
        if (goal == null || GOAL_ALL.equalsIgnoreCase(goal)) return true;
        for (String g : goals) {
            if (g.equalsIgnoreCase(goal)) return true;
        }
        return false;
    }

    public String getGoalsText() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < goals.size(); i++) {
            if (i > 0) sb.append(" · ");
            sb.append(goals.get(i));
        }
        return sb.toString();
    }
}
