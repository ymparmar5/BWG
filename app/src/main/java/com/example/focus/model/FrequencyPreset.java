package com.example.focus.model;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Pure offline stereo frequency preset: binaural beat (distinct L/R carrier Hz)
 * or warm harmonic drone (matching L/R Hz with optional sub-octave overtone).
 */
public class FrequencyPreset {

    public static final int TYPE_BINAURAL = 0;
    public static final int TYPE_HARMONIC_DRONE = 1;
    public static final int TYPE_NOISE_ONLY = 2;

    public static final String GOAL_ALL = "All";
    public static final String GOAL_ANXIETY = "Anxiety";
    public static final String GOAL_FOCUS = "Deep Focus";
    public static final String GOAL_MIND_BLANK = "Mind Blank";
    public static final String GOAL_STRESS = "Stress";
    public static final String GOAL_SLEEP = "Sleep";

    public final String id;
    public final String name;
    public final String badgeHz;
    public final int type;
    public final double leftFreqHz;
    public final double rightFreqHz;
    public final int defaultNoiseMode; // 0=Off, 1=Brown, 2=Pink
    public final List<String> goals;
    public final String summary;
    public final String scienceNote;
    public final boolean requiresHeadphones;

    public FrequencyPreset(String id,
                           String name,
                           String badgeHz,
                           int type,
                           double leftFreqHz,
                           double rightFreqHz,
                           int defaultNoiseMode,
                           List<String> goals,
                           String summary,
                           String scienceNote,
                           boolean requiresHeadphones) {
        this.id = id;
        this.name = name;
        this.badgeHz = badgeHz;
        this.type = type;
        this.leftFreqHz = leftFreqHz;
        this.rightFreqHz = rightFreqHz;
        this.defaultNoiseMode = defaultNoiseMode;
        this.goals = Collections.unmodifiableList(goals);
        this.summary = summary;
        this.scienceNote = scienceNote;
        this.requiresHeadphones = requiresHeadphones;
    }

    public double getBeatFrequencyHz() {
        if (type != TYPE_BINAURAL) return 0.0;
        return Math.abs(rightFreqHz - leftFreqHz);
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

    public String getTechnicalLabel() {
        if (type == TYPE_NOISE_ONLY) return "Pure filtered noise";
        if (type == TYPE_HARMONIC_DRONE) {
            return String.format(Locale.US, "%.0f Hz pure tone + soft sub-octave", leftFreqHz);
        }
        return String.format(Locale.US, "L %.1f Hz · R %.1f Hz (beat %.2f Hz)",
                leftFreqHz, rightFreqHz, getBeatFrequencyHz());
    }
}
