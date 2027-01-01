package com.example.focus.util;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import java.util.Random;

/**
 * Zero-asset offline ambient Brown / Pink noise synthesizer using Android AudioTrack.
 * Helps mask jarring noises during Pomodoro focus without opening YouTube/Spotify.
 */
public class AmbientNoisePlayer {

    public static final int MODE_OFF = 0;
    public static final int MODE_BROWN = 1;
    public static final int MODE_PINK = 2;

    private static final int SAMPLE_RATE = 22050;
    private static final int BUFFER_SAMPLES = 2048;

    private static volatile AmbientNoisePlayer instance;

    private Thread worker;
    private volatile boolean running = false;
    private volatile int activeMode = MODE_OFF;
    private volatile long autoStopAtWallMs = 0L;

    private AmbientNoisePlayer() {}

    public static synchronized AmbientNoisePlayer getInstance() {
        if (instance == null) {
            instance = new AmbientNoisePlayer();
        }
        return instance;
    }

    public int getActiveMode() {
        return activeMode;
    }

    public boolean isPlaying() {
        return running && activeMode != MODE_OFF;
    }

    public static String getModeLabel(int mode) {
        if (mode == MODE_BROWN) return "Brown Noise";
        if (mode == MODE_PINK) return "Pink Noise";
        return "Noise Off";
    }

    public synchronized void start(int mode) {
        start(mode, 0L);
    }

    /**
     * Starts synthesized noise. If autoStopAtWallMs > 0, stops automatically at that timestamp
     * even if the launching Activity is paused or in the background.
     */
    public synchronized void start(int mode, long autoStopAtWallMs) {
        if (mode == MODE_OFF) {
            stop();
            return;
        }
        if (running && activeMode == mode) {
            this.autoStopAtWallMs = autoStopAtWallMs;
            return;
        }
        stop();
        activeMode = mode;
        this.autoStopAtWallMs = autoStopAtWallMs;
        running = true;

        worker = new Thread(() -> runLoop(mode), "focus-ambient-noise");
        worker.setDaemon(true);
        worker.start();
    }

    public synchronized void stop() {
        running = false;
        activeMode = MODE_OFF;
        autoStopAtWallMs = 0L;
        if (worker != null) {
            worker.interrupt();
            worker = null;
        }
    }

    private void runLoop(int mode) {
        AudioTrack track = null;
        try {
            int minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
            );
            if (minBuf <= 0) return;
            int bufBytes = Math.max(minBuf, BUFFER_SAMPLES * 2);

            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build();
            AudioFormat fmt = new AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build();

            track = new AudioTrack(attrs, fmt, bufBytes, AudioTrack.MODE_STREAM, 0);
            track.play();

            short[] pcm = new short[BUFFER_SAMPLES];
            Random rng = new Random();

            // Brown noise state (leaky integrator)
            float brown = 0f;
            // Pink noise state (Paul Kellet's economical filter)
            float b0 = 0f, b1 = 0f, b2 = 0f, b3 = 0f, b4 = 0f, b5 = 0f, b6 = 0f;

            while (running && !Thread.currentThread().isInterrupted()) {
                long deadline = autoStopAtWallMs;
                if (deadline > 0L && System.currentTimeMillis() >= deadline) {
                    running = false;
                    activeMode = MODE_OFF;
                    autoStopAtWallMs = 0L;
                    break;
                }
                for (int i = 0; i < BUFFER_SAMPLES; i++) {
                    float white = rng.nextFloat() * 2f - 1f;
                    float sample;
                    if (mode == MODE_BROWN) {
                        brown = (brown + 0.02f * white) / 1.02f;
                        sample = brown * 1.9f;
                    } else {
                        b0 = 0.99886f * b0 + white * 0.0555179f;
                        b1 = 0.99332f * b1 + white * 0.0750759f;
                        b2 = 0.96900f * b2 + white * 0.1538520f;
                        b3 = 0.86650f * b3 + white * 0.3104856f;
                        b4 = 0.55000f * b4 + white * 0.5329522f;
                        b5 = -0.7616f * b5 - white * 0.0168980f;
                        float pink = b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362f;
                        b6 = white * 0.115926f;
                        sample = pink * 0.09f;
                    }
                    // Gentle listening level (~35% peak)
                    int val = Math.round(sample * 11500f);
                    if (val > Short.MAX_VALUE) val = Short.MAX_VALUE;
                    if (val < Short.MIN_VALUE) val = Short.MIN_VALUE;
                    pcm[i] = (short) val;
                }
                track.write(pcm, 0, pcm.length);
            }
        } catch (Throwable ignored) {
            // AudioTrack unavailable or interrupted — fail silently without crashing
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
}
