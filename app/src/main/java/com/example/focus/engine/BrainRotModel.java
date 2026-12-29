package com.example.focus.engine;

/**
 * Maps daily watched short-form video count (YouTube Shorts + Instagram Reels)
 * to a transparent, research-grounded cognitive-fatigue visualization model.
 *
 * Scientific basis (disclosed transparently inside the app):
 * - No single clinical clip count causes physical brain damage; this is an
 *   educational behavioral-strain meter, NOT a medical diagnosis.
 * - 2025 APA Psychological Bulletin meta-analysis ("Feeds, Feelings, and Focus",
 *   71 studies, n = 98,299) found heavier short-form video use correlates with
 *   lower attention (r = -0.38), lower inhibitory control (r = -0.41), and
 *   lower overall cognition (r = -0.34). (Cross-sectional / correlational.)
 * - Behavioral studies report cognitive fatigue accelerating around 30-60 min/day,
 *   with 60+ min/day characterizing sustained heavy exposure.
 * - Cross-platform high-engagement Shorts/Reels average ~15-30s per clip; using
 *   30s/clip (2 clips/min) maps those daily-minute benchmarks cleanly to clip counts.
 */
public class BrainRotModel {

    public static final int SECONDS_PER_CLIP_ESTIMATE = 30;

    public static final int THRESHOLD_FATIGUE_CLIPS = 20;    // ~10 min/day
    public static final int THRESHOLD_STRAINED_CLIPS = 60;   // ~30 min/day (fatigue onset band)
    public static final int THRESHOLD_DECAYING_CLIPS = 120;  // ~60 min/day (heavy-use band)
    public static final int THRESHOLD_ROTTEN_CLIPS = 180;    // ~90 min/day (sustained heavy exposure)
    public static final int THRESHOLD_MAX_CLIPS = 240;       // ~120 min/day (100% scale cap)

    public static final int STAGE_FRESH = 0;
    public static final int STAGE_MILD_FATIGUE = 1;
    public static final int STAGE_STRAINED = 2;
    public static final int STAGE_DECAYING = 3;
    public static final int STAGE_ROTTEN = 4;

    public static final String RESEARCH_NOTE =
            "Basis: 2025 APA Psychological Bulletin meta-analysis (71 studies, n=98,299) "
                    + "linked heavier short-form video use with lower attention (r = -0.38), "
                    + "inhibitory control (r = -0.41), and cognition (r = -0.34). "
                    + "Mapped from the 30–60+ min/day heavy-use benchmark at ~30s/clip. "
                    + "Correlational behavioral meter — not a medical diagnosis.";

    public static class BrainRotState {
        public final int clipCount;
        public final int estimatedMinutes;
        public final int stage;
        public final String stageName;
        public final float rotProgress;     // 0.0 (fresh) -> 1.0 (fully rotten)
        public final int decayPercent;      // 0 -> 100
        public final int nextThresholdClips;
        public final String nextStageName;

        public BrainRotState(int clipCount,
                             int estimatedMinutes,
                             int stage,
                             String stageName,
                             float rotProgress,
                             int nextThresholdClips,
                             String nextStageName) {
            this.clipCount = clipCount;
            this.estimatedMinutes = estimatedMinutes;
            this.stage = stage;
            this.stageName = stageName;
            this.rotProgress = Math.max(0f, Math.min(1f, rotProgress));
            this.decayPercent = Math.round(this.rotProgress * 100f);
            this.nextThresholdClips = nextThresholdClips;
            this.nextStageName = nextStageName;
        }

        public int getClipsToNextStage() {
            if (nextThresholdClips <= 0) return 0;
            return Math.max(0, nextThresholdClips - clipCount);
        }
    }

    public static BrainRotState evaluate(int rawClips) {
        int clips = Math.max(0, rawClips);
        int estMinutes = Math.round((clips * SECONDS_PER_CLIP_ESTIMATE) / 60f);

        if (clips < THRESHOLD_FATIGUE_CLIPS) {
            float p = (clips / (float) THRESHOLD_FATIGUE_CLIPS) * 0.15f;
            return new BrainRotState(clips, estMinutes, STAGE_FRESH, "SHARP", p,
                    THRESHOLD_FATIGUE_CLIPS, "MILD FATIGUE");
        }
        if (clips < THRESHOLD_STRAINED_CLIPS) {
            float frac = (clips - THRESHOLD_FATIGUE_CLIPS) / (float) (THRESHOLD_STRAINED_CLIPS - THRESHOLD_FATIGUE_CLIPS);
            float p = 0.15f + frac * 0.25f;
            return new BrainRotState(clips, estMinutes, STAGE_MILD_FATIGUE, "WARMING", p,
                    THRESHOLD_STRAINED_CLIPS, "STRAINED");
        }
        if (clips < THRESHOLD_DECAYING_CLIPS) {
            float frac = (clips - THRESHOLD_STRAINED_CLIPS) / (float) (THRESHOLD_DECAYING_CLIPS - THRESHOLD_STRAINED_CLIPS);
            float p = 0.40f + frac * 0.35f;
            return new BrainRotState(clips, estMinutes, STAGE_STRAINED, "STRAINED", p,
                    THRESHOLD_DECAYING_CLIPS, "DECAYING");
        }
        if (clips < THRESHOLD_ROTTEN_CLIPS) {
            float frac = (clips - THRESHOLD_DECAYING_CLIPS) / (float) (THRESHOLD_ROTTEN_CLIPS - THRESHOLD_DECAYING_CLIPS);
            float p = 0.75f + frac * 0.20f;
            return new BrainRotState(clips, estMinutes, STAGE_DECAYING, "DECAYING", p,
                    THRESHOLD_ROTTEN_CLIPS, "ROTTEN");
        }
        float frac = Math.min(1f, (clips - THRESHOLD_ROTTEN_CLIPS) / (float) (THRESHOLD_MAX_CLIPS - THRESHOLD_ROTTEN_CLIPS));
        float p = 0.95f + frac * 0.05f;
        return new BrainRotState(clips, estMinutes, STAGE_ROTTEN, "ROTTEN", p, 0, "");
    }

    /**
     * Pairs honest clip strain with calm Recovery credits earned from phone-free focus / Pomodoros.
     * Each 25 min of deep focus adds 1 recovery credit (up to 6 clips offset), capped at 50% visual offset
     * so daily exposure stays transparent rather than fear-only.
     */
    public static class RecoveryState {
        public final BrainRotState base;
        public final int recoveryMinutes;
        public final int recoveryCredits;
        public final float effectiveRotProgress;
        public final int effectiveDecayPercent;
        public final String summary;

        public RecoveryState(BrainRotState base, int recoveryMinutes) {
            this.base = base;
            this.recoveryMinutes = Math.max(0, recoveryMinutes);
            this.recoveryCredits = this.recoveryMinutes / 25;
            float offset = Math.min(base.rotProgress * 0.5f, this.recoveryCredits * 0.04f);
            this.effectiveRotProgress = Math.max(0f, base.rotProgress - offset);
            this.effectiveDecayPercent = Math.round(this.effectiveRotProgress * 100f);
            if (this.recoveryMinutes > 0) {
                this.summary = base.stageName + " · +" + this.recoveryMinutes + "m rested";
            } else {
                this.summary = base.stageName;
            }
        }
    }

    public static RecoveryState evaluateWithRecovery(int rawClips, int recoveryMinutes) {
        return new RecoveryState(evaluate(rawClips), recoveryMinutes);
    }
}
