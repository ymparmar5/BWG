package com.example.focus.engine;

import com.example.focus.model.FrequencyPreset;
import com.example.focus.util.AmbientNoisePlayer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Pure JVM catalog of scientifically grounded binaural beat frequencies,
 * calm harmonic drones, and filtered ambient noise presets — synthesized live offline
 * for zero copyright risk, zero APK bloat, and exact click-free sine precision.
 */
public final class FrequencyLibrary {

    public static final String ID_GAMMA_40 = "gamma_40hz";
    public static final String ID_BETA_16 = "beta_16hz";
    public static final String ID_ALPHA_10 = "alpha_10hz";
    public static final String ID_THETA_6 = "theta_6hz";
    public static final String ID_MIND_BLANK_45 = "theta_mind_blank_4_5hz";
    public static final String ID_DELTA_25 = "delta_2_5hz";
    public static final String ID_SCHUMANN_783 = "schumann_7_83hz";
    public static final String ID_TONE_432 = "tone_432hz";
    public static final String ID_TONE_528 = "tone_528hz";
    public static final String ID_BROWN_NOISE = "pure_brown_noise";
    public static final String ID_PINK_NOISE = "pure_pink_noise";

    private FrequencyLibrary() {}

    public static List<FrequencyPreset> getAllPresets() {
        List<FrequencyPreset> list = new ArrayList<>();

        list.add(new FrequencyPreset(
                ID_GAMMA_40,
                "Deep Focus (Gamma)",
                "40 Hz",
                FrequencyPreset.TYPE_BINAURAL,
                200.0,
                240.0,
                AmbientNoisePlayer.MODE_BROWN,
                Arrays.asList(FrequencyPreset.GOAL_FOCUS),
                "High-concentration stereo beat paired with warm brown noise for intense study or coding.",
                "40 Hz gamma stimulation has active research around attention and working memory. Use headphones at low, comfortable volume.",
                true
        ));

        list.add(new FrequencyPreset(
                ID_BETA_16,
                "Active Alertness (Beta)",
                "16 Hz",
                FrequencyPreset.TYPE_BINAURAL,
                210.0,
                226.0,
                AmbientNoisePlayer.MODE_BROWN,
                Arrays.asList(FrequencyPreset.GOAL_FOCUS),
                "Gentle mid-beta cadence to support analytical work and clear morning drowsiness.",
                "Mid-beta (13–20 Hz) aligns with alert focus without pushing into high-beta tension.",
                true
        ));

        list.add(new FrequencyPreset(
                ID_ALPHA_10,
                "Calm Flow (Alpha)",
                "10 Hz",
                FrequencyPreset.TYPE_BINAURAL,
                200.0,
                210.0,
                AmbientNoisePlayer.MODE_PINK,
                Arrays.asList(FrequencyPreset.GOAL_FOCUS, FrequencyPreset.GOAL_STRESS),
                "Relaxed alertness for reading, writing, brainstorming, and steady flow.",
                "Alpha (8–12 Hz) corresponds to calm wakefulness and light meditative focus.",
                true
        ));

        list.add(new FrequencyPreset(
                ID_THETA_6,
                "Anxiety Ease (Theta)",
                "6 Hz",
                FrequencyPreset.TYPE_BINAURAL,
                180.0,
                186.0,
                AmbientNoisePlayer.MODE_PINK,
                Arrays.asList(FrequencyPreset.GOAL_ANXIETY, FrequencyPreset.GOAL_STRESS),
                "Soft low-frequency pulse blended with pink noise to quiet nervous restlessness.",
                "Several small trials report lower subjective anxiety with theta/delta binaural audio. Relaxation aid — not medical treatment.",
                true
        ));

        list.add(new FrequencyPreset(
                ID_MIND_BLANK_45,
                "Mind Blank / Quiet (Low Theta)",
                "4.5 Hz",
                FrequencyPreset.TYPE_BINAURAL,
                150.0,
                154.5,
                AmbientNoisePlayer.MODE_BROWN,
                Arrays.asList(FrequencyPreset.GOAL_MIND_BLANK, FrequencyPreset.GOAL_ANXIETY, FrequencyPreset.GOAL_STRESS),
                "Deeply muted tone bed designed to reduce mental chatter and help your mind go blank.",
                "Low theta (4–5 Hz) sits between waking and deep rest; best seated or lying down, never while driving.",
                true
        ));

        list.add(new FrequencyPreset(
                ID_DELTA_25,
                "Deep Sleep (Delta)",
                "2.5 Hz",
                FrequencyPreset.TYPE_BINAURAL,
                120.0,
                122.5,
                AmbientNoisePlayer.MODE_BROWN,
                Arrays.asList(FrequencyPreset.GOAL_SLEEP, FrequencyPreset.GOAL_MIND_BLANK),
                "Ultra-slow deep-rest drone over heavy brown noise for bedtime wind-down.",
                "Delta (1–4 Hz) matches slow-wave sleep rhythms. Small studies suggest subjective sleep-onset comfort.",
                true
        ));

        list.add(new FrequencyPreset(
                ID_SCHUMANN_783,
                "Grounded Stillness",
                "7.83 Hz",
                FrequencyPreset.TYPE_BINAURAL,
                174.0,
                181.83,
                AmbientNoisePlayer.MODE_PINK,
                Arrays.asList(FrequencyPreset.GOAL_STRESS, FrequencyPreset.GOAL_MIND_BLANK),
                "Gentle alpha-theta border tone for meditation, grounding, and nervous-system reset.",
                "Sits at the border of calm alpha and deep theta relaxation bands.",
                true
        ));

        list.add(new FrequencyPreset(
                ID_TONE_432,
                "432 Hz Warm Drone",
                "432 Hz",
                FrequencyPreset.TYPE_HARMONIC_DRONE,
                432.0,
                432.0,
                AmbientNoisePlayer.MODE_OFF,
                Arrays.asList(FrequencyPreset.GOAL_STRESS, FrequencyPreset.GOAL_MIND_BLANK),
                "Smooth sustained 432 Hz sine tone with a soft octave beneath it — works on speakers or headphones.",
                "Note: 432 Hz is a subjective relaxation tuning, not clinically proven to outperform 440 Hz medically.",
                false
        ));

        list.add(new FrequencyPreset(
                ID_TONE_528,
                "528 Hz Soft Tone",
                "528 Hz",
                FrequencyPreset.TYPE_HARMONIC_DRONE,
                528.0,
                528.0,
                AmbientNoisePlayer.MODE_OFF,
                Arrays.asList(FrequencyPreset.GOAL_ANXIETY, FrequencyPreset.GOAL_STRESS),
                "Clear, calm meditative backdrop tone for breathing, journaling, or unwinding.",
                "Note: Enjoyed widely as relaxation sound; claims like 'DNA repair' are not clinically validated.",
                false
        ));

        list.add(new FrequencyPreset(
                ID_BROWN_NOISE,
                "Brown Noise Mask",
                "Noise",
                FrequencyPreset.TYPE_NOISE_ONLY,
                0.0,
                0.0,
                AmbientNoisePlayer.MODE_BROWN,
                Arrays.asList(FrequencyPreset.GOAL_FOCUS, FrequencyPreset.GOAL_MIND_BLANK, FrequencyPreset.GOAL_SLEEP),
                "Deep waterfall-like low rumble that masks background voices and traffic.",
                "Steady broadband noise reduces jarring sudden sounds during deep focus or sleep.",
                false
        ));

        list.add(new FrequencyPreset(
                ID_PINK_NOISE,
                "Pink Noise Mask",
                "Noise",
                FrequencyPreset.TYPE_NOISE_ONLY,
                0.0,
                0.0,
                AmbientNoisePlayer.MODE_PINK,
                Arrays.asList(FrequencyPreset.GOAL_ANXIETY, FrequencyPreset.GOAL_SLEEP, FrequencyPreset.GOAL_STRESS),
                "Soft rain-like balanced noise for gentle background calm and sleep comfort.",
                "Energy tapers gently across higher octaves so it sounds softer and warmer than white noise.",
                false
        ));

        return Collections.unmodifiableList(list);
    }

    public static FrequencyPreset findById(String id) {
        List<FrequencyPreset> all = getAllPresets();
        if (id != null) {
            for (FrequencyPreset p : all) {
                if (id.equals(p.id)) return p;
            }
        }
        return all.get(0);
    }

    public static List<FrequencyPreset> filterByGoal(String goal) {
        List<FrequencyPreset> out = new ArrayList<>();
        for (FrequencyPreset p : getAllPresets()) {
            if (p.matchesGoal(goal)) out.add(p);
        }
        return out;
    }
}
