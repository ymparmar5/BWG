package com.example.focus.ui;

import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.speech.tts.TextToSpeech;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;

import com.example.focus.R;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.BreathingEngine;
import com.example.focus.engine.BreathingEngine.PhaseState;
import com.example.focus.engine.PointsEngine;
import com.example.focus.model.BreathingProtocol;
import com.example.focus.ui.view.BreathWaveView;
import com.example.focus.util.AmbientNoisePlayer;
import com.example.focus.util.ThemeHelper;

import java.util.List;
import java.util.Locale;

/**
 * Interactive guided breathing exercise screen with:
 * - Animated monochrome wave synced smoothly to inhale / sip / hold / exhale
 * - Offline TextToSpeech voice guidance ("Breathe in", "Sip in more", "Hold", "Breathe out")
 * - Optional gentle haptic pulse and Brown/Pink background noise
 */
public class BreathingExerciseActivity extends AppCompatActivity {

    public static final String EXTRA_PROTOCOL_ID = "extra_breath_protocol_id";

    private static final String[] GOALS = {
            BreathingProtocol.GOAL_ALL,
            BreathingProtocol.GOAL_ANXIETY,
            BreathingProtocol.GOAL_STRESS,
            BreathingProtocol.GOAL_FOCUS,
            BreathingProtocol.GOAL_SLEEP,
            BreathingProtocol.GOAL_ENERGY
    };
    private static final int[] DURATION_MINS = {1, 2, 3, 5, 10};

    private FocusPreferences prefs;
    private boolean isDarkMode;
    private String activeGoal = BreathingProtocol.GOAL_ALL;
    private BreathingProtocol activeProtocol;
    private int selectedMinutes = 3;

    private boolean voiceEnabled = true;
    private boolean hapticsEnabled = true;
    private int noiseMode = AmbientNoisePlayer.MODE_OFF;

    private boolean isRunning = false;
    private long accumulatedElapsedMs = 0L;
    private long runStartedRealtimeMs = 0L;
    private int lastCycleIndex = -1;
    private int lastPhaseIndex = -1;
    private boolean completedThisRun = false;

    private TextToSpeech tts;
    private boolean ttsReady = false;

    private LinearLayout containerGoals;
    private LinearLayout containerProtocols;
    private LinearLayout containerDurations;
    private TextView tvProtocolTitle;
    private TextView tvPhase;
    private TextView tvPhaseSec;
    private TextView tvSessionRem;
    private TextView tvCycles;
    private TextView tvAbout;
    private TextView tvSafety;
    private TextView btnNoise;
    private Button btnToggle;
    private BreathWaveView waveView;

    private final Runnable frameLoop = new Runnable() {
        @Override
        public void run() {
            if (!isRunning || isFinishing() || isDestroyed() || waveView == null) return;
            long totalMs = getCurrentElapsedMs();
            long targetMs = selectedMinutes * 60_000L;
            if (totalMs >= targetMs) {
                onSessionComplete();
                return;
            }
            updateVisualsAndCues(totalMs, true);
            waveView.postOnAnimation(this);
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        isDarkMode = prefs.isDarkMode();
        ThemeHelper.applyTheme(this, isDarkMode);
        super.onCreate(savedInstanceState);

        String requestedId = getIntent() != null ? getIntent().getStringExtra(EXTRA_PROTOCOL_ID) : null;
        activeProtocol = BreathingEngine.findById(requestedId);
        selectedMinutes = Math.max(1, activeProtocol.defaultMinutes);

        PageLayoutHelper.bind(this, R.layout.activity_breathing_exercise, "Breathing", null, null);

        int colorPrimary = resolveColor(android.R.attr.textColorPrimary, R.color.theme_text_dark);
        int colorSecondary = resolveColor(android.R.attr.textColorSecondary, R.color.theme_subtext_dark);
        int colorDivider = resolveColor(R.attr.focusDividerColor, R.color.theme_divider_dark);

        containerGoals = findViewById(R.id.container_breath_goals);
        containerProtocols = findViewById(R.id.container_breath_protocols);
        containerDurations = findViewById(R.id.container_breath_durations);
        tvProtocolTitle = findViewById(R.id.tv_breath_protocol_title);
        tvPhase = findViewById(R.id.tv_breath_phase);
        tvPhaseSec = findViewById(R.id.tv_breath_phase_sec);
        tvSessionRem = findViewById(R.id.tv_breath_session_rem);
        tvCycles = findViewById(R.id.tv_breath_cycles);
        tvAbout = findViewById(R.id.tv_breath_about);
        tvSafety = findViewById(R.id.tv_breath_safety);
        btnNoise = findViewById(R.id.btn_breath_noise);
        btnToggle = findViewById(R.id.btn_breath_toggle);
        waveView = findViewById(R.id.breath_wave_view);
        waveView.setColors(colorPrimary, colorSecondary, colorDivider);

        SwitchCompat swVoice = findViewById(R.id.sw_breath_voice);
        swVoice.setChecked(voiceEnabled);
        swVoice.setOnCheckedChangeListener((b, checked) -> {
            voiceEnabled = checked;
            if (!checked && tts != null) tts.stop();
        });

        SwitchCompat swHaptics = findViewById(R.id.sw_breath_haptics);
        swHaptics.setChecked(hapticsEnabled);
        swHaptics.setOnCheckedChangeListener((b, checked) -> hapticsEnabled = checked);

        btnNoise.setOnClickListener(v -> {
            noiseMode = (noiseMode + 1) % 3;
            btnNoise.setText(noiseMode == AmbientNoisePlayer.MODE_OFF ? "Off"
                    : (noiseMode == AmbientNoisePlayer.MODE_BROWN ? "Brown" : "Pink"));
            if (isRunning) {
                syncAmbientNoise();
            }
        });

        btnToggle.setOnClickListener(v -> {
            if (isRunning) pauseSession();
            else startSession();
        });
        findViewById(R.id.btn_breath_reset).setOnClickListener(v -> resetSession());

        initTts();
        renderGoalChips();
        renderProtocolChips();
        renderDurationChips();
        bindActiveProtocol();
    }

    private void initTts() {
        try {
            tts = new TextToSpeech(getApplicationContext(), status -> {
                if (status == TextToSpeech.SUCCESS && tts != null) {
                    int langRes = tts.setLanguage(Locale.US);
                    ttsReady = langRes != TextToSpeech.LANG_MISSING_DATA
                            && langRes != TextToSpeech.LANG_NOT_SUPPORTED;
                    tts.setSpeechRate(0.88f);
                    tts.setPitch(0.95f);
                }
            });
        } catch (Throwable ignored) {
            ttsReady = false;
        }
    }

    private void renderGoalChips() {
        containerGoals.removeAllViews();
        for (int i = 0; i < GOALS.length; i++) {
            final String goal = GOALS[i];
            TextView chip = new TextView(this);
            chip.setText(goal);
            chip.setBackgroundResource(R.drawable.bg_chip_glass);
            chip.setTextColor(AppCompatResources.getColorStateList(this, R.color.focus_chip_text));
            chip.setGravity(Gravity.CENTER);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
            int padH = dp(12);
            int padV = dp(7);
            chip.setPadding(padH, padV, padH, padV);
            chip.setSelected(goal.equals(activeGoal));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i < GOALS.length - 1) lp.setMarginEnd(dp(8));
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                activeGoal = goal;
                List<BreathingProtocol> filtered = BreathingEngine.filterByGoal(goal);
                if (!filtered.isEmpty() && !activeProtocol.matchesGoal(goal)) {
                    resetSession();
                    activeProtocol = filtered.get(0);
                    selectedMinutes = activeProtocol.defaultMinutes;
                    bindActiveProtocol();
                    renderDurationChips();
                }
                renderGoalChips();
                renderProtocolChips();
            });
            containerGoals.addView(chip);
        }
    }

    private void renderProtocolChips() {
        containerProtocols.removeAllViews();
        List<BreathingProtocol> filtered = BreathingEngine.filterByGoal(activeGoal);
        for (int i = 0; i < filtered.size(); i++) {
            final BreathingProtocol p = filtered.get(i);
            TextView chip = new TextView(this);
            chip.setText(p.name);
            chip.setBackgroundResource(R.drawable.bg_chip_glass);
            chip.setTextColor(AppCompatResources.getColorStateList(this, R.color.focus_chip_text));
            chip.setGravity(Gravity.CENTER);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
            chip.setPadding(dp(12), dp(7), dp(12), dp(7));
            chip.setSelected(p.id.equals(activeProtocol.id));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i < filtered.size() - 1) lp.setMarginEnd(dp(8));
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                if (!p.id.equals(activeProtocol.id)) {
                    resetSession();
                    activeProtocol = p;
                    selectedMinutes = p.defaultMinutes;
                    renderProtocolChips();
                    renderDurationChips();
                    bindActiveProtocol();
                }
            });
            containerProtocols.addView(chip);
        }
    }

    private void renderDurationChips() {
        containerDurations.removeAllViews();
        for (int mins : DURATION_MINS) {
            TextView tv = new TextView(this);
            tv.setText(mins + "m");
            tv.setBackgroundResource(R.drawable.bg_flat_segment_item);
            tv.setTextColor(AppCompatResources.getColorStateList(this, R.color.focus_chip_text));
            tv.setGravity(Gravity.CENTER);
            tv.setMinHeight(getResources().getDimensionPixelSize(R.dimen.chip_min_height));
            tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
            tv.setSelected(mins == selectedMinutes);
            tv.setLayoutParams(new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            tv.setOnClickListener(v -> {
                selectedMinutes = mins;
                renderDurationChips();
                if (!isRunning) {
                    tvSessionRem.setText(formatMmSs(selectedMinutes * 60_000L - accumulatedElapsedMs));
                }
            });
            containerDurations.addView(tv);
        }
    }

    private void bindActiveProtocol() {
        tvProtocolTitle.setText((activeProtocol.name + " · " + activeProtocol.patternText).toUpperCase(Locale.US));
        tvAbout.setText(activeProtocol.summary + "\n\n" + activeProtocol.scienceNote);
        tvSafety.setText("Safety: " + activeProtocol.safetyNote);
        waveView.setProtocol(activeProtocol);
        waveView.setState(accumulatedElapsedMs, isRunning);
        tvSessionRem.setText(formatMmSs(Math.max(0L, selectedMinutes * 60_000L - accumulatedElapsedMs)));
        tvCycles.setText("0 cycles");
        if (!isRunning) {
            tvPhase.setText("Ready");
            tvPhaseSec.setText("Tap Start · " + activeProtocol.getGoalsText());
        }
    }

    private void startSession() {
        if (completedThisRun) {
            accumulatedElapsedMs = 0L;
            completedThisRun = false;
            lastCycleIndex = -1;
            lastPhaseIndex = -1;
        }
        isRunning = true;
        runStartedRealtimeMs = SystemClock.elapsedRealtime();
        btnToggle.setText("Pause");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        syncAmbientNoise();
        updateVisualsAndCues(accumulatedElapsedMs, true);
        waveView.postOnAnimation(frameLoop);
    }

    private void pauseSession() {
        if (!isRunning) return;
        accumulatedElapsedMs = getCurrentElapsedMs();
        isRunning = false;
        if (waveView != null) waveView.removeCallbacks(frameLoop);
        btnToggle.setText("Resume");
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (tts != null) tts.stop();
        AmbientNoisePlayer.getInstance().stop();
        waveView.setState(accumulatedElapsedMs, false);
        tvPhaseSec.setText("Paused");
    }

    private void resetSession() {
        isRunning = false;
        completedThisRun = false;
        if (waveView != null) waveView.removeCallbacks(frameLoop);
        accumulatedElapsedMs = 0L;
        lastCycleIndex = -1;
        lastPhaseIndex = -1;
        btnToggle.setText("Start");
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (tts != null) tts.stop();
        AmbientNoisePlayer.getInstance().stop();
        waveView.setState(0L, false);
        tvPhase.setText("Ready");
        tvPhaseSec.setText("Tap Start · " + activeProtocol.getGoalsText());
        tvSessionRem.setText(formatMmSs(selectedMinutes * 60_000L));
        tvCycles.setText("0 cycles");
    }

    private void onSessionComplete() {
        isRunning = false;
        completedThisRun = true;
        accumulatedElapsedMs = selectedMinutes * 60_000L;
        btnToggle.setText("Restart");
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        AmbientNoisePlayer.getInstance().stop();
        waveView.setState(accumulatedElapsedMs, false);
        tvPhase.setText("Complete");
        tvPhaseSec.setText("Rest quietly for a breath");
        tvSessionRem.setText("00:00");
        speak("Session complete. Well done.");
        pulseHaptic(100);
        int pts = PointsEngine.awardMindfulSession(prefs);
        if (pts > 0) {
            Toast.makeText(this, "Breathing complete · +" + pts + " pts", Toast.LENGTH_SHORT).show();
        }
    }

    private void updateVisualsAndCues(long totalMs, boolean running) {
        PhaseState st = BreathingEngine.evaluate(activeProtocol, totalMs);
        waveView.setState(totalMs, running);
        tvPhase.setText(st.displayLabel);
        tvPhaseSec.setText(String.format(Locale.US, "%.1fs", Math.max(0.1f, st.remainingInPhaseMs / 1000f)));
        long remMs = Math.max(0L, selectedMinutes * 60_000L - totalMs);
        tvSessionRem.setText(formatMmSs(remMs));
        tvCycles.setText((st.cycleIndex + 1) + (st.cycleIndex == 0 ? " cycle" : " cycles"));

        if (st.cycleIndex != lastCycleIndex || st.phaseIndex != lastPhaseIndex) {
            lastCycleIndex = st.cycleIndex;
            lastPhaseIndex = st.phaseIndex;
            if (st.voiceCue != null && !st.voiceCue.isEmpty()) {
                speak(st.voiceCue);
                pulseHaptic(35);
            }
        }
    }

    private void speak(String text) {
        if (!voiceEnabled || !ttsReady || tts == null || text == null || text.isEmpty()) return;
        try {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "breath_cue_" + System.currentTimeMillis());
        } catch (Throwable ignored) {
        }
    }

    @SuppressWarnings("deprecation")
    private void pulseHaptic(long ms) {
        if (!hapticsEnabled) return;
        try {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null || !v.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(ms, 80));
            } else {
                v.vibrate(ms);
            }
        } catch (Throwable ignored) {
        }
    }

    private void syncAmbientNoise() {
        if (noiseMode == AmbientNoisePlayer.MODE_OFF) {
            AmbientNoisePlayer.getInstance().stop();
        } else {
            long endAt = System.currentTimeMillis() + Math.max(10_000L, selectedMinutes * 60_000L - getCurrentElapsedMs());
            AmbientNoisePlayer.getInstance().start(noiseMode, endAt);
        }
    }

    private long getCurrentElapsedMs() {
        if (!isRunning) return accumulatedElapsedMs;
        return accumulatedElapsedMs + Math.max(0L, SystemClock.elapsedRealtime() - runStartedRealtimeMs);
    }

    private String formatMmSs(long ms) {
        long sec = Math.max(0L, ms / 1000L);
        return String.format(Locale.US, "%02d:%02d", sec / 60L, sec % 60L);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (isRunning) pauseSession();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (waveView != null) waveView.removeCallbacks(frameLoop);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        AmbientNoisePlayer.getInstance().stop();
        if (tts != null) {
            try {
                tts.stop();
                tts.shutdown();
            } catch (Throwable ignored) {
            }
            tts = null;
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private int resolveColor(int attrRes, int fallbackRes) {
        TypedValue tv = new TypedValue();
        if (getTheme().resolveAttribute(attrRes, tv, true)) {
            return tv.resourceId != 0 ? ContextCompat.getColor(this, tv.resourceId) : tv.data;
        }
        return ContextCompat.getColor(this, fallbackRes);
    }
}
