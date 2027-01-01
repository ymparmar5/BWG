package com.example.focus.engine;

import com.example.focus.model.BreathingProtocol;
import com.example.focus.model.BreathingProtocol.BreathPhase;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Pure JVM library and timeline evaluator for guided breathing exercises.
 * Computes smooth breath wave heights (0..1), phase labels, voice cues, and countdowns.
 */
public final class BreathingEngine {

    public static final String ID_PHYS_SIGH = "physiological_sigh";
    public static final String ID_BOX = "box_breathing";
    public static final String ID_478 = "relax_478";
    public static final String ID_COHERENT = "coherent_55";
    public static final String ID_EXTENDED_EXHALE = "extended_exhale";
    public static final String ID_ALTERNATE_NOSTRIL = "alternate_nostril";
    public static final String ID_TRIANGLE = "triangle_breath";
    public static final String ID_ENERGIZING = "energizing_cadence";

    public static class PhaseState {
        public final int cycleIndex;
        public final int phaseIndex;
        public final BreathPhase phase;
        public final float phaseProgress; // 0..1
        public final float breathLevel;   // 0..1 eased height
        public final long remainingInPhaseMs;
        public final String displayLabel;
        public final String voiceCue;

        public PhaseState(int cycleIndex,
                          int phaseIndex,
                          BreathPhase phase,
                          float phaseProgress,
                          float breathLevel,
                          long remainingInPhaseMs,
                          String displayLabel,
                          String voiceCue) {
            this.cycleIndex = cycleIndex;
            this.phaseIndex = phaseIndex;
            this.phase = phase;
            this.phaseProgress = phaseProgress;
            this.breathLevel = breathLevel;
            this.remainingInPhaseMs = remainingInPhaseMs;
            this.displayLabel = displayLabel;
            this.voiceCue = voiceCue;
        }
    }

    private BreathingEngine() {}

    public static List<BreathingProtocol> getAllProtocols() {
        List<BreathingProtocol> list = new ArrayList<>();

        // 1. Physiological Sigh (Balban et al., 2023 — Stanford / Cell Reports Medicine)
        list.add(new BreathingProtocol(
                ID_PHYS_SIGH,
                "Physiological Sigh",
                "Double in · 6s out",
                "Two nasal inhales followed by one long, slow exhale to rapidly drop stress.",
                "Balban et al. (2023) found 5 minutes of cyclic sighing improved mood and lowered resting breath rate more than mindfulness alone.",
                "Keep the second sip gentle. Stop and breathe normally if you feel lightheaded.",
                Arrays.asList(BreathingProtocol.GOAL_ANXIETY, BreathingProtocol.GOAL_STRESS),
                3,
                false,
                Arrays.asList(
                        new BreathPhase(BreathingProtocol.PHASE_INHALE, "Breathe In", "Breathe in", 2400L, 0f, 0.72f),
                        new BreathPhase(BreathingProtocol.PHASE_HOLD_FULL, "Pause", "", 200L, 0.72f, 0.72f),
                        new BreathPhase(BreathingProtocol.PHASE_TOP_UP, "Sip In More", "Sip in more", 1000L, 0.72f, 1.0f),
                        new BreathPhase(BreathingProtocol.PHASE_EXHALE, "Breathe Out", "Breathe out slowly", 6000L, 1.0f, 0f)
                )
        ));

        // 2. Box Breathing (4-4-4-4)
        list.add(new BreathingProtocol(
                ID_BOX,
                "Box Breathing",
                "4 · 4 · 4 · 4",
                "Four equal sides to steady your mind, attention, and nerves under pressure.",
                "Balanced symmetrical pacing provides a cognitive anchor while calming sympathetic spikes.",
                "If a 4-second hold feels tight, shorten the breath rather than straining.",
                Arrays.asList(BreathingProtocol.GOAL_FOCUS, BreathingProtocol.GOAL_STRESS),
                4,
                false,
                Arrays.asList(
                        new BreathPhase(BreathingProtocol.PHASE_INHALE, "Breathe In", "Breathe in", 4000L, 0f, 1f),
                        new BreathPhase(BreathingProtocol.PHASE_HOLD_FULL, "Hold", "Hold", 4000L, 1f, 1f),
                        new BreathPhase(BreathingProtocol.PHASE_EXHALE, "Breathe Out", "Breathe out", 4000L, 1f, 0f),
                        new BreathPhase(BreathingProtocol.PHASE_HOLD_EMPTY, "Rest", "Hold", 4000L, 0f, 0f)
                )
        ));

        // 3. 4-7-8 Breathing
        list.add(new BreathingProtocol(
                ID_478,
                "4-7-8 Relaxing Breath",
                "4 · 7 · 8",
                "Long hold and slow exhale designed for unwinding at night and easing racing thoughts.",
                "Prolonging expiration increases vagal tone and shifts the nervous system toward rest.",
                "Go gently for the first 4 rounds. Stop if you feel dizzy from the 7-second hold.",
                Arrays.asList(BreathingProtocol.GOAL_SLEEP, BreathingProtocol.GOAL_ANXIETY),
                3,
                false,
                Arrays.asList(
                        new BreathPhase(BreathingProtocol.PHASE_INHALE, "Breathe In", "Breathe in", 4000L, 0f, 1f),
                        new BreathPhase(BreathingProtocol.PHASE_HOLD_FULL, "Hold", "Hold", 7000L, 1f, 1f),
                        new BreathPhase(BreathingProtocol.PHASE_EXHALE, "Breathe Out", "Breathe out slowly", 8000L, 1f, 0f)
                )
        ));

        // 4. Coherent / Resonance Breathing (5.5s in, 5.5s out)
        list.add(new BreathingProtocol(
                ID_COHERENT,
                "Coherent Breathing",
                "5.5 · 5.5",
                "Smooth ~5.5 breaths per minute to harmonize breathing and heart rhythm.",
                "Resonance-frequency breathing maximizes Heart Rate Variability (HRV) and emotional resilience.",
                "Keep the breath effortless and soft through the nose.",
                Arrays.asList(BreathingProtocol.GOAL_STRESS, BreathingProtocol.GOAL_ANXIETY, BreathingProtocol.GOAL_FOCUS),
                5,
                false,
                Arrays.asList(
                        new BreathPhase(BreathingProtocol.PHASE_INHALE, "Breathe In", "Breathe in", 5500L, 0f, 1f),
                        new BreathPhase(BreathingProtocol.PHASE_EXHALE, "Breathe Out", "Breathe out", 5500L, 1f, 0f)
                )
        ));

        // 5. Extended Exhale (4-8)
        list.add(new BreathingProtocol(
                ID_EXTENDED_EXHALE,
                "Extended Exhale",
                "4 · 8",
                "Simple double-length exhale without holds — ideal for acute anxiety.",
                "Longer exhalations slow heart rate via respiratory sinus arrhythmia without the pressure of breath holds.",
                "Safe for most beginners; exhale smoothly without forcing air out.",
                Arrays.asList(BreathingProtocol.GOAL_ANXIETY, BreathingProtocol.GOAL_SLEEP, BreathingProtocol.GOAL_STRESS),
                3,
                false,
                Arrays.asList(
                        new BreathPhase(BreathingProtocol.PHASE_INHALE, "Breathe In", "Breathe in", 4000L, 0f, 1f),
                        new BreathPhase(BreathingProtocol.PHASE_EXHALE, "Breathe Out", "Breathe out slowly", 8000L, 1f, 0f)
                )
        ));

        // 6. Alternate Nostril (Nadi Shodhana)
        list.add(new BreathingProtocol(
                ID_ALTERNATE_NOSTRIL,
                "Alternate Nostril",
                "4 · 2 · 4 · 2",
                "Gentle alternating nasal breath (Nadi Shodhana) for calm clarity and focus.",
                "Traditional pranayama paired with gentle nasal pacing; studies associate it with lower perceived stress and steadier attention.",
                "Skip if your nose is congested. Never force the airflow.",
                Arrays.asList(BreathingProtocol.GOAL_FOCUS, BreathingProtocol.GOAL_STRESS),
                4,
                true,
                Arrays.asList(
                        new BreathPhase(BreathingProtocol.PHASE_INHALE, "Breathe In", "Breathe in", 4000L, 0f, 1f),
                        new BreathPhase(BreathingProtocol.PHASE_HOLD_FULL, "Switch", "Pause", 2000L, 1f, 1f),
                        new BreathPhase(BreathingProtocol.PHASE_EXHALE, "Breathe Out", "Breathe out", 4000L, 1f, 0f),
                        new BreathPhase(BreathingProtocol.PHASE_HOLD_EMPTY, "Rest", "Rest", 2000L, 0f, 0f)
                )
        ));

        // 7. Triangle Breath (4-4-4)
        list.add(new BreathingProtocol(
                ID_TRIANGLE,
                "Triangle Breath",
                "4 · 4 · 4",
                "An approachable three-part rhythm to center scattered attention quickly.",
                "Adding a brief pause at the top steadies focus before releasing tension on the exhale.",
                "Breathe comfortably through your nose; adjust depth if needed.",
                Arrays.asList(BreathingProtocol.GOAL_FOCUS, BreathingProtocol.GOAL_ANXIETY),
                3,
                false,
                Arrays.asList(
                        new BreathPhase(BreathingProtocol.PHASE_INHALE, "Breathe In", "Breathe in", 4000L, 0f, 1f),
                        new BreathPhase(BreathingProtocol.PHASE_HOLD_FULL, "Hold", "Hold", 4000L, 1f, 1f),
                        new BreathPhase(BreathingProtocol.PHASE_EXHALE, "Breathe Out", "Breathe out", 4000L, 1f, 0f)
                )
        ));

        // 8. Energizing Cadence (safe gentle nasal rhythm, no hyperventilation)
        list.add(new BreathingProtocol(
                ID_ENERGIZING,
                "Clarity Refresh",
                "4 · 2 · 3",
                "Slightly longer inhale cadence for gentle alertness without over-breathing.",
                "Favoring the inhale mildly lifts alertness and helps shake off afternoon sluggishness safely.",
                "Avoid forceful hyperventilation. Stay seated if prone to dizziness.",
                Arrays.asList(BreathingProtocol.GOAL_ENERGY, BreathingProtocol.GOAL_FOCUS),
                2,
                false,
                Arrays.asList(
                        new BreathPhase(BreathingProtocol.PHASE_INHALE, "Breathe In", "Breathe in", 4000L, 0f, 1f),
                        new BreathPhase(BreathingProtocol.PHASE_HOLD_FULL, "Lift", "Hold gently", 2000L, 1f, 1f),
                        new BreathPhase(BreathingProtocol.PHASE_EXHALE, "Release", "Breathe out", 3000L, 1f, 0f)
                )
        ));

        return Collections.unmodifiableList(list);
    }

    public static BreathingProtocol findById(String id) {
        List<BreathingProtocol> all = getAllProtocols();
        if (id != null) {
            for (BreathingProtocol p : all) {
                if (id.equals(p.id)) return p;
            }
        }
        return all.get(0);
    }

    public static List<BreathingProtocol> filterByGoal(String goal) {
        List<BreathingProtocol> out = new ArrayList<>();
        for (BreathingProtocol p : getAllProtocols()) {
            if (p.matchesGoal(goal)) out.add(p);
        }
        return out;
    }

    /**
     * Smooth sinusoidal ease-in-out so the visual breath wave rises and falls naturally.
     */
    public static float easeInOutSine(float t) {
        float clamped = Math.max(0f, Math.min(1f, t));
        return (float) (0.5 - 0.5 * Math.cos(Math.PI * clamped));
    }

    public static PhaseState evaluate(BreathingProtocol protocol, long totalElapsedMs) {
        long safeElapsed = Math.max(0L, totalElapsedMs);
        long cycleMs = protocol.cycleDurationMs;
        int cycleIndex = (int) (safeElapsed / cycleMs);
        long inCycle = safeElapsed % cycleMs;

        long acc = 0L;
        for (int i = 0; i < protocol.phases.size(); i++) {
            BreathPhase p = protocol.phases.get(i);
            if (inCycle < acc + p.durationMs || i == protocol.phases.size() - 1) {
                long phaseElapsed = Math.max(0L, inCycle - acc);
                float progress = Math.min(1f, phaseElapsed / (float) p.durationMs);
                float eased = easeInOutSine(progress);
                float level = p.startLevel + (p.endLevel - p.startLevel) * eased;
                long remaining = Math.max(0L, p.durationMs - phaseElapsed);

                String label = p.label;
                String voice = p.voiceCue;
                if (protocol.alternatingNostril) {
                    boolean leftIn = (cycleIndex % 2 == 0);
                    if (p.type == BreathingProtocol.PHASE_INHALE) {
                        label = leftIn ? "Inhale Left" : "Inhale Right";
                        voice = leftIn ? "Breathe in left" : "Breathe in right";
                    } else if (p.type == BreathingProtocol.PHASE_EXHALE) {
                        label = leftIn ? "Exhale Right" : "Exhale Left";
                        voice = leftIn ? "Breathe out right" : "Breathe out left";
                    }
                }
                return new PhaseState(cycleIndex, i, p, progress, level, remaining, label, voice);
            }
            acc += p.durationMs;
        }
        BreathPhase first = protocol.phases.get(0);
        return new PhaseState(0, 0, first, 0f, 0f, first.durationMs, first.label, first.voiceCue);
    }

    /**
     * Samples the normalized wave height at any arbitrary elapsed timestamp (used to draw smooth preview curve).
     */
    public static float sampleLevel(BreathingProtocol protocol, long totalElapsedMs) {
        if (totalElapsedMs < 0L) {
            long wrapped = ((totalElapsedMs % protocol.cycleDurationMs) + protocol.cycleDurationMs) % protocol.cycleDurationMs;
            return evaluate(protocol, wrapped).breathLevel;
        }
        return evaluate(protocol, totalElapsedMs).breathLevel;
    }
}
