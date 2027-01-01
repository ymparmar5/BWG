package com.example.focus.ui;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.ContextCompat;

import com.example.focus.R;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.FrequencyLibrary;
import com.example.focus.model.FrequencyPreset;
import com.example.focus.util.AmbientNoisePlayer;
import com.example.focus.util.FrequencyAudioPlayer;
import com.example.focus.util.ThemeHelper;

import java.util.List;
import java.util.Locale;

/**
 * Pure offline stereo frequency player (binaural beats, harmonic drones, brown/pink noise).
 * Allows filtering by goal (Anxiety, Deep Focus, Mind Blank, Stress, Sleep), mixing a soft
 * noise bed underneath, adjusting volume, and setting an auto-stop timer.
 */
public class SoundsActivity extends AppCompatActivity {

    public static final String EXTRA_PRESET_ID = "extra_frequency_preset_id";

    private static final String[] GOALS = {
            FrequencyPreset.GOAL_ALL,
            FrequencyPreset.GOAL_ANXIETY,
            FrequencyPreset.GOAL_FOCUS,
            FrequencyPreset.GOAL_MIND_BLANK,
            FrequencyPreset.GOAL_STRESS,
            FrequencyPreset.GOAL_SLEEP
    };
    private static final String[] BED_LABELS = {"Off", "Brown", "Pink"};
    private static final int[] TIMER_MINS = {10, 15, 30, 60, 0}; // 0 = continuous
    private static final String[] TIMER_LABELS = {"10m", "15m", "30m", "60m", "Loop"};

    private FocusPreferences prefs;
    private String activeGoal = FrequencyPreset.GOAL_ALL;
    private FrequencyPreset selectedPreset;
    private int selectedNoiseBed = AmbientNoisePlayer.MODE_OFF;
    private int selectedTimerMins = 30;
    private float volume = 0.55f;

    private int colorPrimary;
    private int colorSecondary;
    private int colorDivider;

    private LinearLayout containerGoals;
    private LinearLayout containerNoiseBed;
    private LinearLayout containerTimers;
    private LinearLayout containerList;
    private TextView tvActiveTitle;
    private TextView tvActiveMeta;
    private TextView tvActiveNote;
    private TextView tvTimerRem;
    private Button btnToggle;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable uiTicker = new Runnable() {
        @Override
        public void run() {
            syncPlaybackUi();
            if (FrequencyAudioPlayer.getInstance().isPlaying()) {
                handler.postDelayed(this, 500L);
            }
        }
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        ThemeHelper.applyTheme(this, prefs.isDarkMode());
        super.onCreate(savedInstanceState);

        FrequencyAudioPlayer player = FrequencyAudioPlayer.getInstance();
        String reqId = getIntent() != null ? getIntent().getStringExtra(EXTRA_PRESET_ID) : null;
        if (reqId != null) {
            selectedPreset = FrequencyLibrary.findById(reqId);
            selectedNoiseBed = selectedPreset.defaultNoiseMode;
        } else if (player.isPlaying() && player.getActivePreset() != null) {
            selectedPreset = player.getActivePreset();
            selectedNoiseBed = player.getNoiseBedMode();
            volume = player.getToneVolume();
        } else {
            selectedPreset = FrequencyLibrary.getAllPresets().get(0);
            selectedNoiseBed = selectedPreset.defaultNoiseMode;
        }

        PageLayoutHelper.bind(this, R.layout.activity_sounds, "Frequencies & Sounds", null, null);

        colorPrimary = resolveColor(android.R.attr.textColorPrimary, R.color.theme_text_dark);
        colorSecondary = resolveColor(android.R.attr.textColorSecondary, R.color.theme_subtext_dark);
        colorDivider = resolveColor(R.attr.focusDividerColor, R.color.theme_divider_dark);

        containerGoals = findViewById(R.id.container_sound_goals);
        containerNoiseBed = findViewById(R.id.container_sound_noise_bed);
        containerTimers = findViewById(R.id.container_sound_timers);
        containerList = findViewById(R.id.container_sound_list);
        tvActiveTitle = findViewById(R.id.tv_sound_active_title);
        tvActiveMeta = findViewById(R.id.tv_sound_active_meta);
        tvActiveNote = findViewById(R.id.tv_sound_active_note);
        tvTimerRem = findViewById(R.id.tv_sound_timer_rem);
        btnToggle = findViewById(R.id.btn_sound_play_toggle);

        SeekBar seekVol = findViewById(R.id.seek_sound_volume);
        seekVol.setProgress(Math.round(volume * 100f));
        seekVol.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                volume = Math.max(0.05f, progress / 100f);
                FrequencyAudioPlayer.getInstance().setToneVolume(volume);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        btnToggle.setOnClickListener(v -> togglePlayback());

        renderAll();
    }

    @Override
    protected void onResume() {
        super.onResume();
        syncPlaybackUi();
        if (FrequencyAudioPlayer.getInstance().isPlaying()) {
            handler.removeCallbacks(uiTicker);
            handler.post(uiTicker);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(uiTicker);
    }

    private void renderAll() {
        renderGoalChips();
        renderNoiseBedChips();
        renderTimerChips();
        renderActiveHeader();
        renderList();
        syncPlaybackUi();
    }

    private void renderGoalChips() {
        containerGoals.removeAllViews();
        for (int i = 0; i < GOALS.length; i++) {
            final String goal = GOALS[i];
            TextView chip = new TextView(this);
            chip.setText(goal);
            chip.setBackgroundResource(R.drawable.bg_chip_glass);
            chip.setTextColor(AppCompatResources.getColorStateList(this, R.color.focus_chip_text));
            chip.setPadding(dp(12), dp(7), dp(12), dp(7));
            chip.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
            chip.setSelected(goal.equals(activeGoal));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i < GOALS.length - 1) lp.setMarginEnd(dp(8));
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                activeGoal = goal;
                renderGoalChips();
                renderList();
            });
            containerGoals.addView(chip);
        }
    }

    private void renderNoiseBedChips() {
        containerNoiseBed.removeAllViews();
        for (int mode = 0; mode < 3; mode++) {
            final int m = mode;
            TextView tv = makeSegmentItem(BED_LABELS[m], selectedNoiseBed == m, () -> {
                selectedNoiseBed = m;
                FrequencyAudioPlayer.getInstance().setNoiseBedMode(m);
                renderNoiseBedChips();
            });
            containerNoiseBed.addView(tv);
        }
    }

    private void renderTimerChips() {
        containerTimers.removeAllViews();
        for (int i = 0; i < TIMER_MINS.length; i++) {
            final int mins = TIMER_MINS[i];
            TextView tv = makeSegmentItem(TIMER_LABELS[i], selectedTimerMins == mins, () -> {
                selectedTimerMins = mins;
                renderTimerChips();
                if (FrequencyAudioPlayer.getInstance().isPlaying()) {
                    startSelected();
                } else {
                    syncPlaybackUi();
                }
            });
            containerTimers.addView(tv);
        }
    }

    private void renderActiveHeader() {
        tvActiveTitle.setText(selectedPreset.name);
        String meta = selectedPreset.getTechnicalLabel();
        if (selectedPreset.requiresHeadphones) {
            meta += " · Headphones recommended";
        }
        tvActiveMeta.setText(meta);
        tvActiveNote.setText(selectedPreset.scienceNote);
    }

    private void renderList() {
        containerList.removeAllViews();
        List<FrequencyPreset> list = FrequencyLibrary.filterByGoal(activeGoal);
        for (int i = 0; i < list.size(); i++) {
            final FrequencyPreset p = list.get(i);
            boolean isSelected = p.id.equals(selectedPreset.id);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setBackgroundResource(R.drawable.bg_flat_row_press);
            int padV = dimenPx(R.dimen.space_md);
            row.setPadding(0, padV, 0, padV);
            row.setOnClickListener(v -> {
                selectedPreset = p;
                selectedNoiseBed = p.defaultNoiseMode;
                renderNoiseBedChips();
                renderActiveHeader();
                renderList();
                startSelected();
            });

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            TextView title = new TextView(this);
            title.setText(p.name + (isSelected ? "  ·" : ""));
            title.setTextColor(colorPrimary);
            title.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
            title.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(title);

            TextView hz = new TextView(this);
            hz.setText(p.badgeHz);
            hz.setBackgroundResource(R.drawable.bg_flat_segment);
            hz.setTextColor(isSelected ? colorPrimary : colorSecondary);
            hz.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_caption));
            hz.setPadding(dp(8), dp(4), dp(8), dp(4));
            top.addView(hz);
            row.addView(top);

            TextView sub = new TextView(this);
            sub.setText(p.summary);
            sub.setTextColor(colorSecondary);
            sub.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            sLp.topMargin = dp(4);
            sub.setLayoutParams(sLp);
            row.addView(sub);

            TextView meta = new TextView(this);
            String hp = p.requiresHeadphones ? " · HEADPHONES" : " · SPEAKER OK";
            meta.setText((p.getGoalsText() + hp).toUpperCase(Locale.US));
            meta.setTextAppearance(this, R.style.TextAppearance_Focus_SectionLabel);
            LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            mLp.topMargin = dp(6);
            meta.setLayoutParams(mLp);
            row.addView(meta);

            containerList.addView(row);
            if (i < list.size() - 1) {
                View div = new View(this);
                div.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dimenPx(R.dimen.divider_thickness)));
                div.setBackgroundColor(colorDivider);
                containerList.addView(div);
            }
        }
    }

    private void togglePlayback() {
        FrequencyAudioPlayer player = FrequencyAudioPlayer.getInstance();
        if (player.isPlaying() && player.getActivePreset() != null
                && selectedPreset.id.equals(player.getActivePreset().id)) {
            player.stop();
            handler.removeCallbacks(uiTicker);
            syncPlaybackUi();
        } else {
            startSelected();
        }
    }

    private void startSelected() {
        long stopAt = selectedTimerMins > 0
                ? System.currentTimeMillis() + selectedTimerMins * 60_000L
                : 0L;
        FrequencyAudioPlayer.getInstance().start(selectedPreset, selectedNoiseBed, volume, stopAt);
        handler.removeCallbacks(uiTicker);
        handler.post(uiTicker);
        syncPlaybackUi();
    }

    private void syncPlaybackUi() {
        FrequencyAudioPlayer player = FrequencyAudioPlayer.getInstance();
        boolean playingThis = player.isPlaying() && player.getActivePreset() != null
                && selectedPreset.id.equals(player.getActivePreset().id);
        btnToggle.setText(playingThis ? "Stop" : "Play " + selectedPreset.badgeHz);

        if (playingThis && player.getAutoStopAtWallMs() > 0L) {
            long remSec = Math.max(0L, (player.getAutoStopAtWallMs() - System.currentTimeMillis()) / 1000L);
            tvTimerRem.setText(String.format(Locale.US, "%02d:%02d", remSec / 60L, remSec % 60L));
        } else if (playingThis) {
            tvTimerRem.setText("Live");
        } else {
            tvTimerRem.setText(selectedTimerMins > 0 ? selectedTimerMins + "m" : "Loop");
        }
    }

    private TextView makeSegmentItem(String text, boolean selected, Runnable onClick) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setBackgroundResource(R.drawable.bg_flat_segment_item);
        tv.setTextColor(AppCompatResources.getColorStateList(this, R.color.focus_chip_text));
        tv.setGravity(Gravity.CENTER);
        tv.setMinHeight(dimenPx(R.dimen.chip_min_height));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
        tv.setSelected(selected);
        tv.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        tv.setOnClickListener(v -> onClick.run());
        return tv;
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
