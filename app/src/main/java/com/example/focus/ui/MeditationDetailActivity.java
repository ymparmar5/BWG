package com.example.focus.ui;

import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.tts.TextToSpeech;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;

import com.example.focus.R;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.MindMethodsLibrary;
import com.example.focus.engine.PointsEngine;
import com.example.focus.model.MindMethodItem;
import com.example.focus.util.AmbientNoisePlayer;
import com.example.focus.util.ThemeHelper;

import java.util.Locale;

/**
 * Guided meditation detail & live timer screen with monochrome showcase image,
 * authentic step-by-step guide, safety precautions, optional TTS prompts,
 * ambient noise, and a calm Trataka on-screen gaze dot mode.
 */
public class MeditationDetailActivity extends AppCompatActivity {

    public static final String EXTRA_METHOD_ID = "extra_method_id";
    private static final int[] DURATION_MINS = {3, 5, 10, 15, 20};

    private FocusPreferences prefs;
    private MindMethodItem method;
    private int selectedMinutes = 5;
    private boolean voiceEnabled = true;
    private int noiseMode = AmbientNoisePlayer.MODE_OFF;

    private boolean sessionOpen = false;
    private boolean isRunning = false;
    private boolean sessionCompleted = false;
    private long accumulatedMs = 0L;
    private long runStartMs = 0L;
    private boolean spokenIntro = false;
    private boolean spokenMid = false;

    private TextToSpeech tts;
    private boolean ttsReady = false;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private View scrollGuide;
    private View layoutSession;
    private TextView tvTimer;
    private TextView tvPrompt;
    private Button btnPause;

    private int colorPrimary;
    private int colorSecondary;
    private int colorDivider;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (!isRunning || isFinishing() || isDestroyed()) return;
            long elapsed = getCurrentElapsedMs();
            long target = selectedMinutes * 60_000L;
            if (elapsed >= target) {
                finishSession();
                return;
            }
            tvTimer.setText(formatMmSs(target - elapsed));
            if (!spokenMid && elapsed >= target / 2L && !method.voiceMid.isEmpty()) {
                spokenMid = true;
                tvPrompt.setText(method.voiceMid);
                speak(method.voiceMid);
            }
            handler.postDelayed(this, 250L);
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        ThemeHelper.applyTheme(this, prefs.isDarkMode());
        super.onCreate(savedInstanceState);

        String methodId = getIntent() != null ? getIntent().getStringExtra(EXTRA_METHOD_ID) : null;
        method = MindMethodsLibrary.findById(methodId);
        selectedMinutes = Math.max(3, method.defaultMinutes);

        PageLayoutHelper.bind(this, R.layout.activity_meditation_detail, method.title, null, null);

        colorPrimary = resolveColor(android.R.attr.textColorPrimary, R.color.theme_text_dark);
        colorSecondary = resolveColor(android.R.attr.textColorSecondary, R.color.theme_subtext_dark);
        colorDivider = resolveColor(R.attr.focusDividerColor, R.color.theme_divider_dark);

        scrollGuide = findViewById(R.id.scroll_med_guide);
        layoutSession = findViewById(R.id.layout_med_session);
        tvTimer = findViewById(R.id.tv_med_session_timer);
        tvPrompt = findViewById(R.id.tv_med_session_prompt);
        btnPause = findViewById(R.id.btn_med_session_pause);

        int imgRes = resolveShowcaseDrawable(method.imageKey);
        ImageView hero = findViewById(R.id.img_med_hero);
        ImageView sessionBg = findViewById(R.id.img_med_session_bg);
        hero.setImageResource(imgRes);
        sessionBg.setImageResource(imgRes);

        View tratakaDot = findViewById(R.id.view_trataka_dot);
        if (method.sessionMode == MindMethodItem.SESSION_TRATAKA_DOT) {
            sessionBg.setVisibility(View.GONE);
            tratakaDot.setVisibility(View.VISIBLE);
            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.OVAL);
            gd.setColor(colorPrimary);
            tratakaDot.setBackground(gd);
        }

        TextView sessionTitle = findViewById(R.id.tv_med_session_title);
        sessionTitle.setText(method.title.toUpperCase(Locale.US));

        btnPause.setOnClickListener(v -> {
            if (sessionCompleted) startSession();
            else if (isRunning) pauseSession();
            else resumeSession();
        });
        findViewById(R.id.btn_med_session_end).setOnClickListener(v -> exitSession());

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (sessionOpen) {
                    exitSession();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });

        initTts();
        renderGuideBody();
    }

    private void initTts() {
        try {
            tts = new TextToSpeech(getApplicationContext(), status -> {
                if (status == TextToSpeech.SUCCESS && tts != null) {
                    int lang = tts.setLanguage(Locale.US);
                    ttsReady = lang != TextToSpeech.LANG_MISSING_DATA && lang != TextToSpeech.LANG_NOT_SUPPORTED;
                    tts.setSpeechRate(0.86f);
                    tts.setPitch(0.95f);
                }
            });
        } catch (Throwable ignored) {
            ttsReady = false;
        }
    }

    private void renderGuideBody() {
        LinearLayout body = findViewById(R.id.container_med_body);
        body.removeAllViews();

        TextView tags = new TextView(this);
        tags.setText(method.getGoalsText().toUpperCase(Locale.US));
        tags.setTextAppearance(this, R.style.TextAppearance_Focus_SectionLabel);
        body.addView(tags);

        TextView sub = new TextView(this);
        sub.setText(method.subtitle);
        sub.setTextColor(colorPrimary);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_title_lg));
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(4);
        sub.setLayoutParams(sLp);
        body.addView(sub);

        TextView best = new TextView(this);
        best.setText("Best for: " + method.bestFor + "\n\n" + method.scienceSummary);
        best.setTextColor(colorSecondary);
        best.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bLp.topMargin = dimenPx(R.dimen.space_sm);
        best.setLayoutParams(bLp);
        body.addView(best);

        // Session setup right above the steps so starting takes one tap
        addSectionLabel(body, "SESSION TIMER");
        LinearLayout durRow = new LinearLayout(this);
        durRow.setOrientation(LinearLayout.HORIZONTAL);
        durRow.setBackgroundResource(R.drawable.bg_flat_segment);
        int sp = dimenPx(R.dimen.space_2xs);
        durRow.setPadding(sp, sp, sp, sp);
        TextView[] durChips = new TextView[DURATION_MINS.length];
        Runnable syncDurs = () -> {
            for (int i = 0; i < DURATION_MINS.length; i++) {
                durChips[i].setSelected(DURATION_MINS[i] == selectedMinutes);
            }
        };
        for (int i = 0; i < DURATION_MINS.length; i++) {
            final int mins = DURATION_MINS[i];
            TextView tv = new TextView(this);
            tv.setText(mins + "m");
            tv.setBackgroundResource(R.drawable.bg_flat_segment_item);
            tv.setTextColor(AppCompatResources.getColorStateList(this, R.color.focus_chip_text));
            tv.setGravity(Gravity.CENTER);
            tv.setMinHeight(dimenPx(R.dimen.chip_min_height));
            tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            tv.setOnClickListener(v -> {
                selectedMinutes = mins;
                syncDurs.run();
            });
            durChips[i] = tv;
            durRow.addView(tv);
        }
        syncDurs.run();
        body.addView(durRow);

        SwitchCompat swVoice = new SwitchCompat(this);
        swVoice.setText("Guided voice cues (intro, halfway, close)");
        swVoice.setTextColor(colorPrimary);
        swVoice.setMinHeight(dimenPx(R.dimen.row_min_height));
        swVoice.setChecked(voiceEnabled);
        swVoice.setOnCheckedChangeListener((b, c) -> voiceEnabled = c);
        body.addView(swVoice);
        addDivider(body);

        LinearLayout noiseRow = new LinearLayout(this);
        noiseRow.setOrientation(LinearLayout.HORIZONTAL);
        noiseRow.setGravity(Gravity.CENTER_VERTICAL);
        noiseRow.setMinimumHeight(dimenPx(R.dimen.row_min_height));
        TextView nLabel = new TextView(this);
        nLabel.setText("Ambient background sound");
        nLabel.setTextColor(colorPrimary);
        nLabel.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
        nLabel.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        noiseRow.addView(nLabel);
        TextView btnNoise = new TextView(this);
        btnNoise.setText("Off");
        btnNoise.setBackgroundResource(R.drawable.bg_chip_glass);
        btnNoise.setTextColor(AppCompatResources.getColorStateList(this, R.color.focus_chip_text));
        btnNoise.setPadding(dp(12), dp(7), dp(12), dp(7));
        btnNoise.setOnClickListener(v -> {
            noiseMode = (noiseMode + 1) % 3;
            btnNoise.setText(noiseMode == AmbientNoisePlayer.MODE_OFF ? "Off"
                    : (noiseMode == AmbientNoisePlayer.MODE_BROWN ? "Brown" : "Pink"));
        });
        noiseRow.addView(btnNoise);
        body.addView(noiseRow);

        Button startBtn = new Button(this, null, 0, R.style.Widget_Focus_Button_Primary);
        startBtn.setText(method.actionLabel != null && !method.actionLabel.isEmpty()
                ? method.actionLabel : "Start Session");
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        stLp.topMargin = dimenPx(R.dimen.space_md);
        startBtn.setLayoutParams(stLp);
        startBtn.setOnClickListener(v -> startSession());
        body.addView(startBtn);

        addSectionLabel(body, "POSTURE & SETUP");
        TextView posture = new TextView(this);
        posture.setText(method.posture);
        posture.setTextColor(colorSecondary);
        posture.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
        body.addView(posture);

        addSectionLabel(body, "STEP-BY-STEP GUIDE");
        for (int i = 0; i < method.steps.size(); i++) {
            LinearLayout stepRow = new LinearLayout(this);
            stepRow.setOrientation(LinearLayout.HORIZONTAL);
            int padV = dp(8);
            stepRow.setPadding(0, padV, 0, padV);

            TextView num = new TextView(this);
            num.setText(String.valueOf(i + 1));
            num.setTextColor(colorPrimary);
            num.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
            num.setLayoutParams(new LinearLayout.LayoutParams(dp(26), LinearLayout.LayoutParams.WRAP_CONTENT));
            stepRow.addView(num);

            TextView txt = new TextView(this);
            txt.setText(method.steps.get(i));
            txt.setTextColor(colorPrimary);
            txt.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
            txt.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            stepRow.addView(txt);

            body.addView(stepRow);
            if (i < method.steps.size() - 1) addDivider(body);
        }

        if (method.safetyNote != null && !method.safetyNote.isEmpty()) {
            addSectionLabel(body, "SAFETY & PRECAUTIONS");
            TextView safety = new TextView(this);
            safety.setText(method.safetyNote);
            safety.setTextColor(colorSecondary);
            safety.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
            body.addView(safety);
        }
    }

    private void startSession() {
        sessionOpen = true;
        sessionCompleted = false;
        isRunning = true;
        accumulatedMs = 0L;
        runStartMs = SystemClock.elapsedRealtime();
        spokenIntro = false;
        spokenMid = false;

        scrollGuide.setVisibility(View.GONE);
        layoutSession.setVisibility(View.VISIBLE);
        btnPause.setText("Pause");
        tvTimer.setText(formatMmSs(selectedMinutes * 60_000L));
        tvPrompt.setText(method.voiceIntro);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        if (noiseMode != AmbientNoisePlayer.MODE_OFF) {
            AmbientNoisePlayer.getInstance().start(noiseMode, System.currentTimeMillis() + selectedMinutes * 60_000L);
        }
        if (!spokenIntro && !method.voiceIntro.isEmpty()) {
            spokenIntro = true;
            speak(method.voiceIntro);
        }
        handler.post(ticker);
    }

    private void pauseSession() {
        if (!isRunning) return;
        accumulatedMs = getCurrentElapsedMs();
        isRunning = false;
        handler.removeCallbacks(ticker);
        btnPause.setText("Resume");
        AmbientNoisePlayer.getInstance().stop();
        if (tts != null) tts.stop();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void resumeSession() {
        isRunning = true;
        runStartMs = SystemClock.elapsedRealtime();
        btnPause.setText("Pause");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (noiseMode != AmbientNoisePlayer.MODE_OFF) {
            long rem = Math.max(10_000L, selectedMinutes * 60_000L - accumulatedMs);
            AmbientNoisePlayer.getInstance().start(noiseMode, System.currentTimeMillis() + rem);
        }
        handler.post(ticker);
    }

    private void finishSession() {
        isRunning = false;
        sessionCompleted = true;
        handler.removeCallbacks(ticker);
        AmbientNoisePlayer.getInstance().stop();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        tvTimer.setText("00:00");
        tvPrompt.setText(method.voiceClose);
        btnPause.setText("Again");
        speak(method.voiceClose);
        int pts = PointsEngine.awardMindfulSession(prefs);
        if (pts > 0) {
            Toast.makeText(this, method.title + " complete · +" + pts + " pts", Toast.LENGTH_SHORT).show();
        }
    }

    private void exitSession() {
        sessionOpen = false;
        sessionCompleted = false;
        isRunning = false;
        handler.removeCallbacks(ticker);
        AmbientNoisePlayer.getInstance().stop();
        if (tts != null) tts.stop();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        layoutSession.setVisibility(View.GONE);
        scrollGuide.setVisibility(View.VISIBLE);
    }

    private long getCurrentElapsedMs() {
        if (!isRunning) return accumulatedMs;
        return accumulatedMs + Math.max(0L, SystemClock.elapsedRealtime() - runStartMs);
    }

    private void speak(String text) {
        if (!voiceEnabled || !ttsReady || tts == null || text == null || text.isEmpty()) return;
        try {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "med_cue_" + System.currentTimeMillis());
        } catch (Throwable ignored) {
        }
    }

    static int resolveShowcaseDrawable(String imageKey) {
        if ("med_trataka".equals(imageKey)) return R.drawable.med_trataka;
        if ("med_kundalini".equals(imageKey)) return R.drawable.med_kundalini;
        if ("med_vipassana".equals(imageKey)) return R.drawable.med_vipassana;
        if ("med_yoga_nidra".equals(imageKey)) return R.drawable.med_yoga_nidra;
        if ("med_metta".equals(imageKey)) return R.drawable.med_metta;
        return R.drawable.med_focus_breath;
    }

    private String formatMmSs(long ms) {
        long sec = Math.max(0L, ms / 1000L);
        return String.format(Locale.US, "%02d:%02d", sec / 60L, sec % 60L);
    }

    private void addSectionLabel(LinearLayout parent, String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextAppearance(this, R.style.TextAppearance_Focus_SectionLabel);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dimenPx(R.dimen.section_gap_top);
        lp.bottomMargin = dimenPx(R.dimen.section_gap_bottom);
        tv.setLayoutParams(lp);
        parent.addView(tv);
    }

    private void addDivider(LinearLayout parent) {
        View div = new View(this);
        div.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dimenPx(R.dimen.divider_thickness)));
        div.setBackgroundColor(colorDivider);
        parent.addView(div);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (sessionOpen && isRunning) pauseSession();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(ticker);
        AmbientNoisePlayer.getInstance().stop();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (tts != null) {
            try {
                tts.stop();
                tts.shutdown();
            } catch (Throwable ignored) {
            }
            tts = null;
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private int dimenPx(int dimenRes) {
        return getResources().getDimensionPixelSize(dimenRes);
    }

    private int resolveColor(int attrRes, int fallbackRes) {
        TypedValue tv = new TypedValue();
        if (getTheme().resolveAttribute(attrRes, tv, true)) {
            return tv.resourceId != 0 ? ContextCompat.getColor(this, tv.resourceId) : tv.data;
        }
        return ContextCompat.getColor(this, fallbackRes);
    }
}
