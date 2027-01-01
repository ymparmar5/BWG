package com.example.focus.model;

import java.util.Collections;
import java.util.List;

/**
 * Curated entry in the Mind & Science hub: either a guided meditation practice
 * or an evidence-based focus / habit method linked to its interactive tool.
 */
public class MindMethodItem {

    public static final int CATEGORY_MEDITATION = 0;
    public static final int CATEGORY_SCIENCE = 1;

    public static final int SESSION_STANDARD = 0;
    public static final int SESSION_TRATAKA_DOT = 1;
    public static final int SESSION_BREATHING = 2;

    public static final String TARGET_NONE = "";
    public static final String TARGET_POMODORO = "pomodoro";
    public static final String TARGET_MATRIX = "matrix";
    public static final String TARGET_TIMETABLE = "timetable";
    public static final String TARGET_HABITS = "habits";
    public static final String TARGET_BREATHING = "breathing";
    public static final String TARGET_NOTIF_BATCH = "notif_batch";
    public static final String TARGET_APP_CONTROLS = "app_controls";
    public static final String TARGET_EXPERIMENTS = "experiments";
    public static final String TARGET_JOURNAL = "journal";

    public final String id;
    public final int category;
    public final String title;
    public final String subtitle;
    public final String imageKey;
    public final List<String> goals;
    public final String bestFor;
    public final String scienceSummary;
    public final String posture;
    public final int defaultMinutes;
    public final List<String> steps;
    public final String safetyNote;
    public final int sessionMode;
    public final String voiceIntro;
    public final String voiceMid;
    public final String voiceClose;
    public final String actionTarget;
    public final String actionLabel;

    public MindMethodItem(String id,
                          int category,
                          String title,
                          String subtitle,
                          String imageKey,
                          List<String> goals,
                          String bestFor,
                          String scienceSummary,
                          String posture,
                          int defaultMinutes,
                          List<String> steps,
                          String safetyNote,
                          int sessionMode,
                          String voiceIntro,
                          String voiceMid,
                          String voiceClose,
                          String actionTarget,
                          String actionLabel) {
        this.id = id;
        this.category = category;
        this.title = title;
        this.subtitle = subtitle;
        this.imageKey = imageKey;
        this.goals = Collections.unmodifiableList(goals);
        this.bestFor = bestFor;
        this.scienceSummary = scienceSummary;
        this.posture = posture;
        this.defaultMinutes = defaultMinutes;
        this.steps = Collections.unmodifiableList(steps);
        this.safetyNote = safetyNote;
        this.sessionMode = sessionMode;
        this.voiceIntro = voiceIntro;
        this.voiceMid = voiceMid;
        this.voiceClose = voiceClose;
        this.actionTarget = actionTarget;
        this.actionLabel = actionLabel;
    }

    public boolean matchesGoal(String goal) {
        if (goal == null || BreathingProtocol.GOAL_ALL.equalsIgnoreCase(goal)) return true;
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
