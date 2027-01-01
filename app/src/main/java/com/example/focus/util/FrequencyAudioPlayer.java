package com.example.focus.util;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import com.example.focus.model.FrequencyPreset;

import java.util.Random;

/**
 * Click-free, zero-asset stereo AudioTrack synthesizer for pure binaural beats,
 * harmonic relaxation drones, and blended brown/pink noise beds.
 *
 * Uses double-precision phase accumulators with smooth fade-in/fade-out and
 * auto-stop timer support. Runs entirely offline with 0 KB APK bloat.
 */
public class FrequencyAudioPlayer {

    private static final int SAMPLE_RATE = 44100;
    private static final int FRAMES_PER_BUFFER = 2048;
    private static final double TWO_PI = Math.PI * 2.0;

    private static volatile FrequencyAudioPlayer instance;

    private Thread worker;
    private volatile boolean running = false;
    private volatile FrequencyPreset activePreset = null;
    private volatile float toneVolume = 0.55f;   // 0..1
    private volatile int noiseBedMode = AmbientNoisePlayer.MODE_OFF;
    private volatile long autoStopAtWallMs = 0L;

    private FrequencyAudioPlayer() {}

    public static synchronized FrequencyAudioPlayer getInstance() {
        if (instance == null) {
            instance = new FrequencyAudioPlayer();
        }
        return instance;
    }

    public boolean isPlaying() {
        return running && activePreset != null;
    }

    public FrequencyPreset getActivePreset() {
        return activePreset;
    }

    public float getToneVolume() {
        return toneVolume;
    }

    public void setToneVolume(float vol) {
        this.toneVolume = Math.max(0f, Math.min(1f, vol));
    }

    public int getNoiseBedMode() {
        return noiseBedMode;
    }

    public void setNoiseBedMode(int mode) {
        this.noiseBedMode = mode;
    }

    public long getAutoStopAtWallMs() {
        return autoStopAtWallMs;
    }

    public synchronized void start(FrequencyPreset preset, int noiseMode, float volume, long autoStopWallMs) {
        if (preset == null) {
            stop();
            return;
        }
        // Stop plain AmbientNoisePlayer so two audio streams never overlap
        AmbientNoisePlayer.getInstance().stop();

        stop();
        this.activePreset = preset;
        this.noiseBedMode = noiseMode;
        this.toneVolume = Math.max(0f, Math.min(1f, volume));
        this.autoStopAtWallMs = autoStopWallMs;
        this.running = true;

        worker = new Thread(() -> runLoop(preset), "focus-frequency-synth");
        worker.setDaemon(true);
        worker.start();
    }

    public synchronized void stop() {
        running = false;
        activePreset = null;
        autoStopAtWallMs = 0L;
        if (worker != null) {
            worker.interrupt();
            worker = null;
        }
    }

    private void runLoop(FrequencyPreset preset) {
        AudioTrack track = null;
        try {
            int minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT
            );
            if (minBuf <= 0) return;
            int bufBytes = Math.max(minBuf, FRAMES_PER_BUFFER * 4);

            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build();
            AudioFormat fmt = new AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build();

            track = new AudioTrack(attrs, fmt, bufBytes, AudioTrack.MODE_STREAM, 0);
            track.play();

            short[] pcm = new short[FRAMES_PER_BUFFER * 2];
            Random rng = new Random();

            double phaseL = 0.0;
            double phaseR = 0.0;
            double subPhase = 0.0;
            double incL = TWO_PI * preset.leftFreqHz / SAMPLE_RATE;
            double incR = TWO_PI * preset.rightFreqHz / SAMPLE_RATE;
            double incSub = TWO_PI * (preset.leftFreqHz * 0.5) / SAMPLE_RATE;

            float brownL = 0f, brownR = 0f;
            float b0L = 0f, b1L = 0f, b2L = 0f, b3L = 0f, b4L = 0f, b5L = 0f, b6L = 0f;
            float b0R = 0f, b1R = 0f, b2R = 0f, b3R = 0f, b4R = 0f, b5R = 0f, b6R = 0f;

            float fadeGain = 0f;
            float fadeStep = 1f / (SAMPLE_RATE * 1.2f); // smooth 1.2s fade-in

            while (running && !Thread.currentThread().isInterrupted()) {
                long deadline = autoStopAtWallMs;
                if (deadline > 0L && System.currentTimeMillis() >= deadline) {
                    running = false;
                    activePreset = null;
                    autoStopAtWallMs = 0L;
                    break;
                }

                float vol = toneVolume;
                int bedMode = noiseBedMode;

                for (int i = 0; i < FRAMES_PER_BUFFER; i++) {
                    if (fadeGain < 1f) {
                        fadeGain = Math.min(1f, fadeGain + fadeStep);
                    }

                    double sigL = 0.0;
                    double sigR = 0.0;

                    if (preset.type == FrequencyPreset.TYPE_BINAURAL) {
                        sigL = Math.sin(phaseL) * 0.52;
                        sigR = Math.sin(phaseR) * 0.52;
                        phaseL += incL;
                        phaseR += incR;
                        if (phaseL >= TWO_PI) phaseL -= TWO_PI;
                        if (phaseR >= TWO_PI) phaseR -= TWO_PI;
                    } else if (preset.type == FrequencyPreset.TYPE_HARMONIC_DRONE) {
                        double fund = Math.sin(phaseL) * 0.38;
                        double sub = Math.sin(subPhase) * 0.20;
                        double gentle = fund + sub;
                        sigL = gentle;
                        sigR = gentle;
                        phaseL += incL;
                        subPhase += incSub;
                        if (phaseL >= TWO_PI) phaseL -= TWO_PI;
                        if (subPhase >= TWO_PI) subPhase -= TWO_PI;
                    }

                    double noiseL = 0.0;
                    double noiseR = 0.0;
                    if (bedMode == AmbientNoisePlayer.MODE_BROWN) {
                        float wL = rng.nextFloat() * 2f - 1f;
                        float wR = rng.nextFloat() * 2f - 1f;
                        brownL = (brownL + 0.02f * wL) / 1.02f;
                        brownR = (brownR + 0.02f * wR) / 1.02f;
                        float scale = (preset.type == FrequencyPreset.TYPE_NOISE_ONLY) ? 2.1f : 0.72f;
                        noiseL = brownL * scale;
                        noiseR = brownR * scale;
                    } else if (bedMode == AmbientNoisePlayer.MODE_PINK) {
                        float wL = rng.nextFloat() * 2f - 1f;
                        b0L = 0.99886f * b0L + wL * 0.0555179f;
                        b1L = 0.99332f * b1L + wL * 0.0750759f;
                        b2L = 0.96900f * b2L + wL * 0.1538520f;
                        b3L = 0.86650f * b3L + wL * 0.3104856f;
                        b4L = 0.55000f * b4L + wL * 0.5329522f;
                        b5L = -0.7616f * b5L - wL * 0.0168980f;
                        float pL = b0L + b1L + b2L + b3L + b4L + b5L + b6L + wL * 0.5362f;
                        b6L = wL * 0.115926f;

                        float wR = rng.nextFloat() * 2f - 1f;
                        b0R = 0.99886f * b0R + wR * 0.0555179f;
                        b1R = 0.99332f * b1R + wR * 0.0750759f;
                        b2R = 0.96900f * b2R + wR * 0.1538520f;
                        b3R = 0.86650f * b3R + wR * 0.3104856f;
                        b4R = 0.55000f * b4R + wR * 0.5329522f;
                        b5R = -0.7616f * b5R - wR * 0.0168980f;
                        float pR = b0R + b1R + b2R + b3R + b4R + b5R + b6R + wR * 0.5362f;
                        b6R = wR * 0.115926f;

                        float scale = (preset.type == FrequencyPreset.TYPE_NOISE_ONLY) ? 0.10f : 0.036f;
                        noiseL = pL * scale;
                        noiseR = pR * scale;
                    }

                    double mixL = (sigL * vol + noiseL * Math.max(0.25f, vol)) * fadeGain;
                    double mixR = (sigR * vol + noiseR * Math.max(0.25f, vol)) * fadeGain;

                    int outL = (int) Math.round(mixL * 14000.0);
                    int outR = (int) Math.round(mixR * 14000.0);
                    pcm[i * 2] = clamp16(outL);
                    pcm[i * 2 + 1] = clamp16(outR);
                }

                track.write(pcm, 0, pcm.length);
            }
        } catch (Throwable ignored) {
            // AudioTrack unavailable or interrupted — exit gracefully
        } finally {
            if (track != null) {
                try {
                    track.stop();
                } catch (Throwable ignored) {}
                try {
                    track.release();
                } catch (Throwable ignored) {}
            }
        }
    }

    private static short clamp16(int v) {
        if (v > Short.MAX_VALUE) return Short.MAX_VALUE;
        if (v < Short.MIN_VALUE) return Short.MIN_VALUE;
        return (short) v;
    }
}
