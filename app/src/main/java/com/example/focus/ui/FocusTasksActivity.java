package com.example.focus.ui;

import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.focus.R;
import com.example.focus.data.DashboardStore;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.PointsEngine;
import com.example.focus.engine.PomodoroEngine;
import com.example.focus.model.JournalNoteItem;
import com.example.focus.model.KaizenStep;
import com.example.focus.model.TodoItem;
import com.example.focus.util.AmbientNoisePlayer;
import com.example.focus.util.ThemeHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class FocusTasksActivity extends AppCompatActivity implements PomodoroEngine.OnPomodoroTickListener {

    private static final int TAB_LIST = 0;
    private static final int TAB_MATRIX = 1;
    private static final int TAB_TIMETABLE = 2;

    private FocusPreferences prefs;
    private PomodoroEngine pomodoro;
    private boolean isDarkMode;
    private int colorBg;
    private int colorPrimary;
    private int colorMuted;
    private int colorDivider;
    private int colorCardAlt;

    private int activeTab = TAB_LIST;

    // Tab views
    private View tabViewList, tabViewMatrix, tabViewTimetable;
    private ImageView iconTabList, iconTabMatrix, iconTabTimetable;
    private TextView labelTabList, labelTabMatrix, labelTabTimetable;
    private View sectionList, sectionMatrix, sectionTimetable;

    // Pomodoro views
    private TextView tvPomodoroMode;
    private TextView tvPomodoroCycles;
    private TextView tvPomodoroTimer;
    private TextView tvPomodoroTask;
    private TextView tvPomodoroDurations;
    private TextView tvPomodoroBreakCue;
    private TextView btnPreset25;
    private TextView btnPreset50;
    private TextView btnPreset90;
    private TextView btnPomoNoise;
    private int lastPomodoroState = PomodoroEngine.STATE_IDLE;
    private TextView btnPomodoroToggle;
    private TextView btnPomodoroBreak;
    private TextView btnPomodoroReset;
    private TextView btnPomodoroSettings;

    // List views
    private LinearLayout containerTaskItems;
    private TextView tvEmptyTasks;

    // Matrix views
    private LinearLayout quadQ1, quadQ2, quadQ3, quadQ4;
    private LinearLayout containerQ1, containerQ2, containerQ3, containerQ4;

    // Timetable views
    private TextView tvTimetableSummary;
    private LinearLayout containerScheduled;
    private TextView tvEmptyTimetable;
    private TextView labelUnscheduled;
    private LinearLayout containerUnscheduled;

    private List<TodoItem> allTasks = new ArrayList<>();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        isDarkMode = prefs.isDarkMode();
        ThemeHelper.applyTheme(this, isDarkMode);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_focus_tasks);

        colorBg = isDarkMode ? Color.BLACK : Color.WHITE;
        colorPrimary = isDarkMode ? Color.WHITE : 0xFF111111;
        colorMuted = isDarkMode ? 0xFF999999 : 0xFF666666;
        colorDivider = isDarkMode ? 0xFF2E2E2E : 0xFFDCDCDC;
        colorCardAlt = isDarkMode ? 0xFF121212 : 0xFFF5F5F5;

        pomodoro = PomodoroEngine.getInstance();
        pomodoro.init(this);

        initViews();
        setupListeners();

        int initialTab = getIntent().getIntExtra("initial_tab", TAB_LIST);
        switchTab(initialTab);
    }

    @Override
    protected void onResume() {
        super.onResume();
        pomodoro.syncFromPrefs(this);
        lastPomodoroState = pomodoro.getCurrentState();
        pomodoro.registerListener(this);
        loadTasks();
        updatePomodoroViews();
    }

    @Override
    protected void onPause() {
        super.onPause();
        pomodoro.unregisterListener(this);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable makeBorderedBox() {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(colorBg);
        gd.setCornerRadius(dp(6));
        gd.setStroke(dp(1), colorDivider);
        return gd;
    }

    private GradientDrawable makeBox(int fillColor, int strokeColor, int strokeDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadius(dp(6));
        gd.setStroke(dp(strokeDp), strokeColor);
        return gd;
    }

    private GradientDrawable makeFilledButton() {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(colorPrimary);
        gd.setCornerRadius(dp(6));
        return gd;
    }

    private int getDialogTheme() {
        return isDarkMode
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
    }

    private void initViews() {
        ImageView btnBack = findViewById(R.id.btn_tasks_back);
        btnBack.setColorFilter(colorPrimary);
        btnBack.setOnClickListener(v -> finish());

        findViewById(R.id.btn_add_task).setOnClickListener(v ->
                showTaskEditorDialog(null, TodoItem.QUADRANT_Q2_SCHEDULE, activeTab == TAB_TIMETABLE));

        // Tabs
        tabViewList = findViewById(R.id.tab_view_list);
        tabViewMatrix = findViewById(R.id.tab_view_matrix);
        tabViewTimetable = findViewById(R.id.tab_view_timetable);
        iconTabList = findViewById(R.id.icon_tab_list);
        iconTabMatrix = findViewById(R.id.icon_tab_matrix);
        iconTabTimetable = findViewById(R.id.icon_tab_timetable);
        labelTabList = findViewById(R.id.label_tab_list);
        labelTabMatrix = findViewById(R.id.label_tab_matrix);
        labelTabTimetable = findViewById(R.id.label_tab_timetable);

        sectionList = findViewById(R.id.section_tasks_list);
        sectionMatrix = findViewById(R.id.section_tasks_matrix);
        sectionTimetable = findViewById(R.id.section_tasks_timetable);

        // Pomodoro
        findViewById(R.id.card_pomodoro).setBackground(makeBorderedBox());
        tvPomodoroMode = findViewById(R.id.tv_pomodoro_mode);
        tvPomodoroCycles = findViewById(R.id.tv_pomodoro_cycles);
        tvPomodoroTimer = findViewById(R.id.tv_pomodoro_timer);
        tvPomodoroTask = findViewById(R.id.tv_pomodoro_task);
        tvPomodoroDurations = findViewById(R.id.tv_pomodoro_durations);
        tvPomodoroBreakCue = findViewById(R.id.tv_pomodoro_break_cue);
        btnPreset25 = findViewById(R.id.btn_pomo_preset_25);
        btnPreset50 = findViewById(R.id.btn_pomo_preset_50);
        btnPreset90 = findViewById(R.id.btn_pomo_preset_90);
        btnPomoNoise = findViewById(R.id.btn_pomo_noise);

        btnPomodoroToggle = findViewById(R.id.btn_pomodoro_toggle);
        btnPomodoroToggle.setBackground(makeFilledButton());
        btnPomodoroToggle.setTextColor(colorBg);

        btnPomodoroBreak = findViewById(R.id.btn_pomodoro_break);
        btnPomodoroBreak.setBackground(makeBorderedBox());

        btnPomodoroReset = findViewById(R.id.btn_pomodoro_reset);
        btnPomodoroReset.setBackground(makeBorderedBox());

        btnPomodoroSettings = findViewById(R.id.btn_pomodoro_settings);
        btnPomodoroSettings.setBackground(makeBorderedBox());

        containerTaskItems = findViewById(R.id.container_task_items);
        tvEmptyTasks = findViewById(R.id.tv_empty_tasks);

        // Matrix quadrants
        quadQ1 = findViewById(R.id.quad_q1);
        quadQ2 = findViewById(R.id.quad_q2);
        quadQ3 = findViewById(R.id.quad_q3);
        quadQ4 = findViewById(R.id.quad_q4);
        containerQ1 = findViewById(R.id.container_q1);
        containerQ2 = findViewById(R.id.container_q2);
        containerQ3 = findViewById(R.id.container_q3);
        containerQ4 = findViewById(R.id.container_q4);

        quadQ1.setBackground(makeBorderedBox());
        quadQ2.setBackground(makeBorderedBox());
        quadQ3.setBackground(makeBorderedBox());
        quadQ4.setBackground(makeBorderedBox());

        // Timetable
        tvTimetableSummary = findViewById(R.id.tv_timetable_summary);
        TextView btnTimetableAdd = findViewById(R.id.btn_timetable_add);
        btnTimetableAdd.setBackground(makeBorderedBox());
        btnTimetableAdd.setOnClickListener(v ->
                showTaskEditorDialog(null, TodoItem.QUADRANT_Q1_DO, true));
        containerScheduled = findViewById(R.id.container_timetable_scheduled);
        tvEmptyTimetable = findViewById(R.id.tv_empty_timetable);
        labelUnscheduled = findViewById(R.id.label_unscheduled);
        containerUnscheduled = findViewById(R.id.container_timetable_unscheduled);
    }

    private void setupListeners() {
        tabViewList.setOnClickListener(v -> switchTab(TAB_LIST));
        tabViewMatrix.setOnClickListener(v -> switchTab(TAB_MATRIX));
        tabViewTimetable.setOnClickListener(v -> switchTab(TAB_TIMETABLE));

        // Drag & drop targets for all 4 Eisenhower Matrix quadrants
        attachQuadrantDropTarget(quadQ1, TodoItem.QUADRANT_Q1_DO);
        attachQuadrantDropTarget(quadQ2, TodoItem.QUADRANT_Q2_SCHEDULE);
        attachQuadrantDropTarget(quadQ3, TodoItem.QUADRANT_Q3_DELEGATE);
        attachQuadrantDropTarget(quadQ4, TodoItem.QUADRANT_Q4_ELIMINATE);

        findViewById(R.id.btn_add_q1).setOnClickListener(v -> showTaskEditorDialog(null, TodoItem.QUADRANT_Q1_DO, false));
        findViewById(R.id.btn_add_q2).setOnClickListener(v -> showTaskEditorDialog(null, TodoItem.QUADRANT_Q2_SCHEDULE, false));
        findViewById(R.id.btn_add_q3).setOnClickListener(v -> showTaskEditorDialog(null, TodoItem.QUADRANT_Q3_DELEGATE, false));
        findViewById(R.id.btn_add_q4).setOnClickListener(v -> showTaskEditorDialog(null, TodoItem.QUADRANT_Q4_ELIMINATE, false));

        btnPomodoroToggle.setOnClickListener(v -> {
            if (pomodoro.isRunning()) {
                pomodoro.pause(this);
                AmbientNoisePlayer.getInstance().stop();
                loadTasks();
            } else {
                if (pomodoro.getCurrentState() == PomodoroEngine.STATE_IDLE) {
                    pomodoro.startWorkSession(this, null, "Focus Session", prefs.getPomodoroFocusMinutes());
                } else {
                    pomodoro.resume(this);
                }
                int desiredNoise = prefs.getAmbientNoiseMode();
                if (pomodoro.getCurrentState() == PomodoroEngine.STATE_WORK && desiredNoise != AmbientNoisePlayer.MODE_OFF) {
                    AmbientNoisePlayer.getInstance().start(desiredNoise, pomodoro.getEndWallMs());
                }
            }
            updatePomodoroViews();
        });

        btnPreset25.setOnClickListener(v -> applyCyclePreset(PomodoroEngine.PRESET_CLASSIC));
        btnPreset50.setOnClickListener(v -> applyCyclePreset(PomodoroEngine.PRESET_ULTRADIAN_50));
        btnPreset90.setOnClickListener(v -> applyCyclePreset(PomodoroEngine.PRESET_ULTRADIAN_90));
        btnPomoNoise.setOnClickListener(v -> {
            int next = (prefs.getAmbientNoiseMode() + 1) % 3;
            prefs.setAmbientNoiseMode(next);
            if (next == AmbientNoisePlayer.MODE_OFF) {
                AmbientNoisePlayer.getInstance().stop();
            } else if (pomodoro.isRunning() && pomodoro.getCurrentState() == PomodoroEngine.STATE_WORK) {
                AmbientNoisePlayer.getInstance().start(next, pomodoro.getEndWallMs());
            } else {
                // Manual preview works anytime user explicitly picks Brown/Pink noise
                AmbientNoisePlayer.getInstance().start(next, 0L);
            }
            updatePomodoroViews();
        });

        btnPomodoroBreak.setOnClickListener(v -> {
            String[] options = {
                    "Short Break (" + prefs.getPomodoroShortBreakMinutes() + "m)",
                    "Long Break (" + prefs.getPomodoroLongBreakMinutes() + "m)"
            };
            new AlertDialog.Builder(this, getDialogTheme())
                    .setTitle("Start Break")
                    .setItems(options, (d, which) -> {
                        boolean isLong = (which == 1);
                        int mins = isLong ? prefs.getPomodoroLongBreakMinutes() : prefs.getPomodoroShortBreakMinutes();
                        pomodoro.startBreak(this, isLong, mins);
                        loadTasks();
                        updatePomodoroViews();
                    })
                    .show();
        });

        btnPomodoroReset.setOnClickListener(v -> {
            AmbientNoisePlayer.getInstance().stop();
            pomodoro.reset(this);
            loadTasks();
            updatePomodoroViews();
        });

        btnPomodoroSettings.setOnClickListener(v -> showDurationSettingsDialog());
    }

    private void switchTab(int tab) {
        activeTab = tab;
        styleTab(tabViewList, iconTabList, labelTabList, tab == TAB_LIST);
        styleTab(tabViewMatrix, iconTabMatrix, labelTabMatrix, tab == TAB_MATRIX);
        styleTab(tabViewTimetable, iconTabTimetable, labelTabTimetable, tab == TAB_TIMETABLE);

        sectionList.setVisibility(tab == TAB_LIST ? View.VISIBLE : View.GONE);
        sectionMatrix.setVisibility(tab == TAB_MATRIX ? View.VISIBLE : View.GONE);
        sectionTimetable.setVisibility(tab == TAB_TIMETABLE ? View.VISIBLE : View.GONE);

        renderAllViews();
    }

    private void styleTab(View tab, ImageView icon, TextView label, boolean selected) {
        if (selected) {
            tab.setBackground(makeFilledButton());
            icon.setColorFilter(colorBg);
            label.setTextColor(colorBg);
        } else {
            tab.setBackground(makeBorderedBox());
            icon.setColorFilter(colorMuted);
            label.setTextColor(colorMuted);
        }
    }

    private void updatePomodoroViews() {
        int state = pomodoro.getCurrentState();
        long secs = pomodoro.getRemainingSeconds();
        tvPomodoroTimer.setText(String.format(Locale.US, "%02d:%02d", secs / 60L, secs % 60L));

        if (state == PomodoroEngine.STATE_WORK) {
            tvPomodoroMode.setText(pomodoro.isRunning() ? "FOCUS SESSION" : "FOCUS PAUSED");
        } else if (state == PomodoroEngine.STATE_SHORT_BREAK) {
            tvPomodoroMode.setText(pomodoro.isRunning() ? "SHORT BREAK" : "SHORT BREAK PAUSED");
        } else if (state == PomodoroEngine.STATE_LONG_BREAK) {
            tvPomodoroMode.setText(pomodoro.isRunning() ? "LONG BREAK" : "LONG BREAK PAUSED");
        } else {
            tvPomodoroMode.setText("READY");
        }

        btnPomodoroToggle.setText(pomodoro.isRunning() ? "PAUSE" : (state == PomodoroEngine.STATE_IDLE ? "START" : "RESUME"));
        tvPomodoroCycles.setText("Cycles: " + pomodoro.getCompletedCycles());
        tvPomodoroTask.setText(state == PomodoroEngine.STATE_IDLE
                ? "Tap Focus on any task to begin"
                : pomodoro.getActiveTaskLabel());

        tvPomodoroDurations.setText(String.format(Locale.US,
                "%dm / %dm / %dm  ·  Strict mode %s",
                prefs.getPomodoroFocusMinutes(),
                prefs.getPomodoroShortBreakMinutes(),
                prefs.getPomodoroLongBreakMinutes(),
                prefs.isPomodoroStrictMode() ? "ON" : "OFF"));

        if (tvPomodoroBreakCue != null) {
            if (state == PomodoroEngine.STATE_SHORT_BREAK || state == PomodoroEngine.STATE_LONG_BREAK) {
                tvPomodoroBreakCue.setText("Break cue: " + PomodoroEngine.getBreakCue(pomodoro.getCompletedCycles()));
                tvPomodoroBreakCue.setVisibility(View.VISIBLE);
            } else {
                tvPomodoroBreakCue.setVisibility(View.GONE);
            }
        }
        int focusMin = prefs.getPomodoroFocusMinutes();
        stylePresetChip(btnPreset25, focusMin == 25);
        stylePresetChip(btnPreset50, focusMin == 50);
        stylePresetChip(btnPreset90, focusMin == 90);
        if (btnPomoNoise != null) {
            int mode = prefs.getAmbientNoiseMode();
            boolean playing = AmbientNoisePlayer.getInstance().isPlaying();
            btnPomoNoise.setText(AmbientNoisePlayer.getModeLabel(mode) + (playing ? " ●" : ""));
            stylePresetChip(btnPomoNoise, playing);
        }
    }

    private void applyCyclePreset(int[] preset) {
        prefs.setPomodoroDurations(preset[0], preset[1], preset[2]);
        if (pomodoro.getCurrentState() == PomodoroEngine.STATE_IDLE && !pomodoro.isRunning()) {
            pomodoro.reset(this);
        }
        updatePomodoroViews();
        Toast.makeText(this, "Preset set: " + preset[0] + "m / " + preset[1] + "m / " + preset[2] + "m", Toast.LENGTH_SHORT).show();
    }

    private void stylePresetChip(TextView tv, boolean active) {
        if (tv == null) return;
        if (active) {
            tv.setBackground(makeFilledButton());
            tv.setTextColor(colorBg);
        } else {
            tv.setBackground(makeBorderedBox());
            tv.setTextColor(colorMuted);
        }
    }

    @Override
    public void onTick(long remainingSeconds, int state, String taskLabel) {
        if (isFinishing() || isDestroyed()) return;
        tvPomodoroTimer.setText(String.format(Locale.US, "%02d:%02d", remainingSeconds / 60L, remainingSeconds % 60L));
    }

    @Override
    public void onStateChanged(int newState, int completedCycles) {
        if (isFinishing() || isDestroyed()) return;
        int prevState = lastPomodoroState;
        lastPomodoroState = newState;
        if (newState != PomodoroEngine.STATE_WORK) {
            AmbientNoisePlayer.getInstance().stop();
        }
        if (prevState == PomodoroEngine.STATE_WORK
                && (newState == PomodoroEngine.STATE_SHORT_BREAK || newState == PomodoroEngine.STATE_LONG_BREAK)) {
            showPostSessionPrompt(pomodoro.getActiveTaskLabel());
        }
        loadTasks();
        updatePomodoroViews();
    }

    private void showPostSessionPrompt(String taskLabel) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(12), dp(20), dp(4));

        layout.addView(makeFieldLabel("Open-Loop Parking (next tiny step to remember)"));
        EditText nextStepInput = new EditText(this);
        nextStepInput.setHint("e.g. Start section 2.3 tomorrow");
        nextStepInput.setTextColor(colorPrimary);
        nextStepInput.setHintTextColor(colorMuted);
        layout.addView(nextStepInput);

        layout.addView(makeFieldLabel("Active Recall (1-min summary of what you learned)"));
        EditText recallInput = new EditText(this);
        recallInput.setHint("Write 1–2 lines from memory...");
        recallInput.setMinLines(2);
        recallInput.setTextColor(colorPrimary);
        recallInput.setHintTextColor(colorMuted);
        layout.addView(recallInput);

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Session Complete · " + (taskLabel != null ? taskLabel : "Focus"))
                .setView(layout)
                .setPositiveButton("Save to Notes", (d, w) -> {
                    String next = nextStepInput.getText() != null ? nextStepInput.getText().toString().trim() : "";
                    String recall = recallInput.getText() != null ? recallInput.getText().toString().trim() : "";
                    if (next.isEmpty() && recall.isEmpty()) return;
                    StringBuilder body = new StringBuilder();
                    if (!next.isEmpty()) body.append("Next step: ").append(next).append("\n");
                    if (!recall.isEmpty()) body.append("Active recall: ").append(recall);
                    JournalNoteItem note = new JournalNoteItem(
                            JournalNoteItem.TYPE_NOTE,
                            "Focus note · " + (taskLabel != null ? taskLabel : "Session"),
                            body.toString().trim(),
                            ""
                    );
                    prefs.upsertJournalNote(note);
                    Toast.makeText(this, "Saved to Journal & Notes", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Skip", null)
                .show();
    }

    @Override
    protected void onDestroy() {
        AmbientNoisePlayer.getInstance().stop();
        super.onDestroy();
    }

    private void loadTasks() {
        allTasks = prefs.getTodoList();
        renderAllViews();
    }

    private void renderAllViews() {
        renderTasksList();
        renderMatrix();
        renderTimetable();
    }

    // ==================== TAB 1: LIST ====================
    private void renderTasksList() {
        containerTaskItems.removeAllViews();
        if (allTasks.isEmpty()) {
            tvEmptyTasks.setVisibility(View.VISIBLE);
            return;
        }
        tvEmptyTasks.setVisibility(View.GONE);
        for (TodoItem item : allTasks) {
            containerTaskItems.addView(createTaskRow(item));
        }
    }

    private View createTaskRow(final TodoItem item) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(makeBorderedBox());
        row.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        row.setLayoutParams(lp);

        row.addView(createTickButton(item));

        LinearLayout contentCol = new LinearLayout(this);
        contentCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams contentLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        contentLp.setMarginStart(dp(10));
        contentLp.setMarginEnd(dp(8));
        contentCol.setLayoutParams(contentLp);
        contentCol.setClickable(true);
        contentCol.setFocusable(true);
        contentCol.setOnClickListener(v -> showTaskEditorDialog(item, item.getEisenhowerQuadrant(), false));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(item.getTitle());
        tvTitle.setTextColor(item.isCompleted() ? colorMuted : colorPrimary);
        tvTitle.setTextSize(15);
        if (item.isCompleted()) {
            tvTitle.setPaintFlags(tvTitle.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        }
        contentCol.addView(tvTitle);

        long actualMs = item.getActualDurationMs() + pomodoro.getCurrentUnsavedElapsedMs(item.getId());
        long plannedMs = item.getPlannedMinutes() * 60_000L;
        String comparison;
        if (actualMs == 0L) {
            comparison = "Est " + item.getPlannedMinutes() + "m  ·  Actual 0m";
        } else if (actualMs <= plannedMs) {
            comparison = "Est " + item.getPlannedMinutes() + "m  ·  Actual " + formatMs(actualMs)
                    + " (" + formatMs(plannedMs - actualMs) + " left)";
        } else {
            comparison = "Est " + item.getPlannedMinutes() + "m  ·  Actual " + formatMs(actualMs)
                    + " (+" + formatMs(actualMs - plannedMs) + " over)";
        }
        String subLine = getShortQuadrantCode(item.getEisenhowerQuadrant())
                + (item.hasScheduledTime() ? "  ·  " + item.getFormattedTimeSlot() : "")
                + "\n" + comparison;

        TextView tvMeta = new TextView(this);
        tvMeta.setText(subLine);
        tvMeta.setTextColor(colorMuted);
        tvMeta.setTextSize(11);
        LinearLayout.LayoutParams metaLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        metaLp.topMargin = dp(4);
        tvMeta.setLayoutParams(metaLp);
        contentCol.addView(tvMeta);

        if (!item.getSteps().isEmpty()) {
            int doneCount = item.getCompletedStepsCount();
            int totalCount = item.getSteps().size();
            int pct = (doneCount * 100) / totalCount;

            TextView tvStepsProgress = new TextView(this);
            tvStepsProgress.setText(String.format(Locale.US, "Steps: %d/%d (%d%%)", doneCount, totalCount, pct));
            tvStepsProgress.setTextColor(colorMuted);
            tvStepsProgress.setTextSize(11);
            LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            spLp.topMargin = dp(4);
            tvStepsProgress.setLayoutParams(spLp);
            contentCol.addView(tvStepsProgress);

            LinearLayout barTrack = new LinearLayout(this);
            barTrack.setOrientation(LinearLayout.HORIZONTAL);
            barTrack.setBackgroundColor(colorDivider);
            LinearLayout.LayoutParams btLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(2));
            btLp.topMargin = dp(3);
            barTrack.setLayoutParams(btLp);
            if (pct > 0) {
                View fill = new View(this);
                fill.setBackgroundColor(colorPrimary);
                fill.setLayoutParams(new LinearLayout.LayoutParams(0, dp(2), pct / 100f));
                barTrack.addView(fill);
            }
            if (pct < 100) {
                View rest = new View(this);
                rest.setLayoutParams(new LinearLayout.LayoutParams(0, dp(2), (100 - pct) / 100f));
                barTrack.addView(rest);
            }
            contentCol.addView(barTrack);
        }

        row.addView(contentCol);

        LinearLayout actionsCol = new LinearLayout(this);
        actionsCol.setOrientation(LinearLayout.VERTICAL);
        actionsCol.setGravity(Gravity.END);

        boolean isActive = item.getId().equals(pomodoro.getActiveTaskId())
                && pomodoro.getCurrentState() == PomodoroEngine.STATE_WORK
                && pomodoro.isRunning();
        TextView btnFocus = new TextView(this);
        btnFocus.setText(isActive ? "ACTIVE" : "FOCUS");
        btnFocus.setTextSize(11);
        btnFocus.setGravity(Gravity.CENTER);
        btnFocus.setPadding(dp(10), dp(6), dp(10), dp(6));
        if (isActive) {
            btnFocus.setBackground(makeFilledButton());
            btnFocus.setTextColor(colorBg);
        } else {
            btnFocus.setBackground(makeBorderedBox());
            btnFocus.setTextColor(colorPrimary);
        }
        btnFocus.setOnClickListener(v -> {
            pomodoro.startWorkSession(this, item.getId(), item.getTitle(), prefs.getPomodoroFocusMinutes());
            loadTasks();
            updatePomodoroViews();
        });
        actionsCol.addView(btnFocus);

        TextView btnSteps = new TextView(this);
        btnSteps.setText(item.getSteps().isEmpty()
                ? "STEPS"
                : "STEPS (" + item.getCompletedStepsCount() + "/" + item.getSteps().size() + ")");
        btnSteps.setTextSize(10);
        btnSteps.setGravity(Gravity.CENTER);
        btnSteps.setTextColor(colorMuted);
        btnSteps.setBackground(makeBorderedBox());
        btnSteps.setPadding(dp(8), dp(4), dp(8), dp(4));
        LinearLayout.LayoutParams stepsBtnLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        stepsBtnLp.topMargin = dp(6);
        btnSteps.setLayoutParams(stepsBtnLp);
        btnSteps.setOnClickListener(v -> showKaizenStepsDialog(item));
        actionsCol.addView(btnSteps);

        row.addView(actionsCol);

        ImageView btnDelete = new ImageView(this);
        btnDelete.setImageResource(R.drawable.ic_close);
        btnDelete.setColorFilter(colorMuted);
        LinearLayout.LayoutParams delLp = new LinearLayout.LayoutParams(dp(28), dp(28));
        delLp.setMarginStart(dp(6));
        btnDelete.setLayoutParams(delLp);
        btnDelete.setPadding(dp(6), dp(6), dp(6), dp(6));
        btnDelete.setOnClickListener(v -> {
            if (item.getId().equals(pomodoro.getActiveTaskId()) && pomodoro.isRunning()) {
                pomodoro.reset(this);
            }
            allTasks.remove(item);
            prefs.saveTodoList(allTasks);
            renderAllViews();
            updatePomodoroViews();
        });
        row.addView(btnDelete);

        return row;
    }

    // Reusable crisp monochrome tick mark box
    private View createTickButton(final TodoItem item) {
        LinearLayout box = new LinearLayout(this);
        box.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(dp(24), dp(24));
        box.setLayoutParams(boxLp);
        if (item.isCompleted()) {
            box.setBackground(makeBox(colorPrimary, colorPrimary, 1));
        } else {
            box.setBackground(makeBox(colorBg, colorMuted, 1));
        }
        ImageView tick = new ImageView(this);
        tick.setImageResource(R.drawable.ic_bw_check);
        tick.setColorFilter(colorBg);
        tick.setVisibility(item.isCompleted() ? View.VISIBLE : View.INVISIBLE);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(dp(16), dp(16));
        tick.setLayoutParams(tLp);
        box.addView(tick);

        box.setClickable(true);
        box.setFocusable(true);
        box.setContentDescription(item.isCompleted() ? "Completed" : "Mark completed");
        box.setOnClickListener(v -> toggleTaskCompletion(item));
        return box;
    }

    private void toggleTaskCompletion(TodoItem item) {
        boolean nowDone = !item.isCompleted();
        item.setCompleted(nowDone);
        if (nowDone) {
            long stoppedMs = item.stopActiveStep(System.currentTimeMillis());
            recordStepTimeIfNoPomodoro(item, stoppedMs);
        }
        prefs.saveTodoList(allTasks);
        if (nowDone) {
            int pts = PointsEngine.awardTaskCompleted(prefs);
            prefs.recordKaizenWinToday();
            if (pts > 0) {
                Toast.makeText(this, "+" + pts + " pts · Streak " + prefs.getKaizenStreak() + "d", Toast.LENGTH_SHORT).show();
            }
        }
        renderAllViews();
        if (nowDone && !item.getSteps().isEmpty()) {
            showKaizenReviewDialog(item);
        }
    }

    // ==================== TAB 2: EISENHOWER MATRIX (DRAG & DROP) ====================
    private void attachQuadrantDropTarget(final LinearLayout quadrantBox, final int targetQuadrant) {
        quadrantBox.setOnDragListener((view, event) -> {
            switch (event.getAction()) {
                case DragEvent.ACTION_DRAG_STARTED:
                    return event.getClipDescription() != null
                            && event.getClipDescription().hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN);
                case DragEvent.ACTION_DRAG_ENTERED:
                    quadrantBox.setBackground(makeBox(colorCardAlt, colorPrimary, 2));
                    return true;
                case DragEvent.ACTION_DRAG_EXITED:
                case DragEvent.ACTION_DRAG_ENDED:
                    quadrantBox.setBackground(makeBorderedBox());
                    return true;
                case DragEvent.ACTION_DROP:
                    quadrantBox.setBackground(makeBorderedBox());
                    ClipData data = event.getClipData();
                    if (data != null && data.getItemCount() > 0 && data.getItemAt(0).getText() != null) {
                        String taskId = data.getItemAt(0).getText().toString();
                        moveTaskToQuadrant(taskId, targetQuadrant);
                        return true;
                    }
                    return false;
                default:
                    return false;
            }
        });
    }

    private void moveTaskToQuadrant(String taskId, int targetQuadrant) {
        for (TodoItem item : allTasks) {
            if (item.getId().equals(taskId)) {
                if (item.getEisenhowerQuadrant() != targetQuadrant) {
                    item.setEisenhowerQuadrant(targetQuadrant);
                    prefs.saveTodoList(allTasks);
                    renderAllViews();
                    Toast.makeText(this, "Moved to " + getShortQuadrantCode(targetQuadrant), Toast.LENGTH_SHORT).show();
                }
                break;
            }
        }
    }

    private void renderMatrix() {
        containerQ1.removeAllViews();
        containerQ2.removeAllViews();
        containerQ3.removeAllViews();
        containerQ4.removeAllViews();

        for (TodoItem item : allTasks) {
            int q = item.getEisenhowerQuadrant();
            if (q == TodoItem.QUADRANT_Q1_DO) {
                containerQ1.addView(createMatrixCard(item));
            } else if (q == TodoItem.QUADRANT_Q3_DELEGATE) {
                containerQ3.addView(createMatrixCard(item));
            } else if (q == TodoItem.QUADRANT_Q4_ELIMINATE) {
                containerQ4.addView(createMatrixCard(item));
            } else {
                // Default QUADRANT_NONE and Q2 into Q2: Schedule
                containerQ2.addView(createMatrixCard(item));
            }
        }

        addEmptyHintIfNeeded(containerQ1);
        addEmptyHintIfNeeded(containerQ2);
        addEmptyHintIfNeeded(containerQ3);
        addEmptyHintIfNeeded(containerQ4);
    }

    private void addEmptyHintIfNeeded(LinearLayout container) {
        if (container.getChildCount() == 0) {
            TextView hint = new TextView(this);
            hint.setText("Drop tasks here");
            hint.setTextColor(colorMuted);
            hint.setTextSize(11);
            hint.setGravity(Gravity.CENTER);
            hint.setPadding(0, dp(20), 0, dp(20));
            container.addView(hint);
        }
    }

    private View createMatrixCard(final TodoItem item) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(makeBox(colorCardAlt, colorDivider, 1));
        card.setPadding(dp(8), dp(8), dp(8), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(6);
        card.setLayoutParams(lp);
        card.setClickable(true);
        card.setLongClickable(true);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(item.getTitle());
        tvTitle.setTextColor(item.isCompleted() ? colorMuted : colorPrimary);
        tvTitle.setTextSize(12);
        tvTitle.setMaxLines(2);
        tvTitle.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        if (item.isCompleted()) {
            tvTitle.setPaintFlags(tvTitle.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        }
        top.addView(tvTitle);

        // Compact tick button inside matrix card
        ImageView miniTick = new ImageView(this);
        miniTick.setImageResource(R.drawable.ic_bw_check);
        miniTick.setColorFilter(item.isCompleted() ? colorPrimary : colorDivider);
        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(dp(18), dp(18));
        mLp.setMarginStart(dp(4));
        miniTick.setLayoutParams(mLp);
        miniTick.setOnClickListener(v -> toggleTaskCompletion(item));
        top.addView(miniTick);
        card.addView(top);

        TextView meta = new TextView(this);
        String metaText = item.getPlannedMinutes() + "m"
                + (item.hasScheduledTime() ? " · " + formatTimeOfDay(item.getStartMinutesOfDay()) : "");
        meta.setText(metaText);
        meta.setTextColor(colorMuted);
        meta.setTextSize(10);
        LinearLayout.LayoutParams metaLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        metaLp.topMargin = dp(3);
        meta.setLayoutParams(metaLp);
        card.addView(meta);

        // Tap to edit
        card.setOnClickListener(v -> showTaskEditorDialog(item, item.getEisenhowerQuadrant(), false));

        // Long-press to drag across Eisenhower quadrants
        card.setOnLongClickListener(v -> {
            ClipData clip = ClipData.newPlainText("task_id", item.getId());
            View.DragShadowBuilder shadow = new View.DragShadowBuilder(v);
            v.startDragAndDrop(clip, shadow, item.getId(), 0);
            return true;
        });

        return card;
    }

    // ==================== TAB 3: DAILY TIMETABLE ====================
    private void renderTimetable() {
        containerScheduled.removeAllViews();
        containerUnscheduled.removeAllViews();

        List<TodoItem> scheduled = new ArrayList<>();
        List<TodoItem> unscheduled = new ArrayList<>();
        int doneTotal = 0;

        for (TodoItem item : allTasks) {
            if (item.isCompleted()) doneTotal++;
            if (item.hasScheduledTime()) {
                scheduled.add(item);
            } else {
                unscheduled.add(item);
            }
        }

        Collections.sort(scheduled, new Comparator<TodoItem>() {
            @Override
            public int compare(TodoItem a, TodoItem b) {
                return Integer.compare(a.getStartMinutesOfDay(), b.getStartMinutesOfDay());
            }
        });

        tvTimetableSummary.setText(doneTotal + " / " + allTasks.size() + " tasks completed today");
        tvEmptyTimetable.setVisibility(scheduled.isEmpty() ? View.VISIBLE : View.GONE);

        for (TodoItem item : scheduled) {
            containerScheduled.addView(createTimetableRow(item, true));
        }

        labelUnscheduled.setVisibility(unscheduled.isEmpty() ? View.GONE : View.VISIBLE);
        for (TodoItem item : unscheduled) {
            containerUnscheduled.addView(createTimetableRow(item, false));
        }
    }

    private View createTimetableRow(final TodoItem item, boolean isScheduled) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(makeBorderedBox());
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        row.setLayoutParams(lp);

        // Time slot column (tap to set/change time)
        LinearLayout timeCol = new LinearLayout(this);
        timeCol.setOrientation(LinearLayout.VERTICAL);
        timeCol.setGravity(Gravity.CENTER_VERTICAL);
        timeCol.setLayoutParams(new LinearLayout.LayoutParams(dp(74), LinearLayout.LayoutParams.WRAP_CONTENT));
        timeCol.setClickable(true);
        timeCol.setFocusable(true);
        timeCol.setOnClickListener(v -> pickStartTimeForTask(item));

        if (isScheduled) {
            int sh = item.getStartMinutesOfDay() / 60;
            int sm = item.getStartMinutesOfDay() % 60;
            int endTotal = (item.getStartMinutesOfDay() + Math.max(1, item.getPlannedMinutes())) % 1440;
            TextView tvStart = new TextView(this);
            tvStart.setText(String.format(Locale.US, "%02d:%02d", sh, sm));
            tvStart.setTextColor(item.isCompleted() ? colorMuted : colorPrimary);
            tvStart.setTextSize(14);
            tvStart.getPaint().setFakeBoldText(true);
            timeCol.addView(tvStart);

            TextView tvEnd = new TextView(this);
            tvEnd.setText(String.format(Locale.US, "to %02d:%02d", endTotal / 60, endTotal % 60));
            tvEnd.setTextColor(colorMuted);
            tvEnd.setTextSize(10);
            timeCol.addView(tvEnd);
        } else {
            TextView tvSet = new TextView(this);
            tvSet.setText("SET TIME");
            tvSet.setTextColor(colorMuted);
            tvSet.setTextSize(10);
            timeCol.addView(tvSet);
        }
        row.addView(timeCol);

        // Vertical hairline divider
        View divider = new View(this);
        divider.setBackgroundColor(colorDivider);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(1), dp(34));
        dLp.setMarginStart(dp(8));
        dLp.setMarginEnd(dp(12));
        divider.setLayoutParams(dLp);
        row.addView(divider);

        // Task details
        LinearLayout infoCol = new LinearLayout(this);
        infoCol.setOrientation(LinearLayout.VERTICAL);
        infoCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        infoCol.setClickable(true);
        infoCol.setFocusable(true);
        infoCol.setOnClickListener(v -> showTaskEditorDialog(item, item.getEisenhowerQuadrant(), false));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(item.getTitle());
        tvTitle.setTextColor(item.isCompleted() ? colorMuted : colorPrimary);
        tvTitle.setTextSize(14);
        if (item.isCompleted()) {
            tvTitle.setPaintFlags(tvTitle.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        }
        infoCol.addView(tvTitle);

        TextView tvSub = new TextView(this);
        tvSub.setText(getShortQuadrantCode(item.getEisenhowerQuadrant())
                + "  ·  " + item.getPlannedMinutes() + "m"
                + (item.isCompleted() ? "  ·  Done" : ""));
        tvSub.setTextColor(colorMuted);
        tvSub.setTextSize(11);
        infoCol.addView(tvSub);
        row.addView(infoCol);

        // Tick mark button on right
        row.addView(createTickButton(item));
        return row;
    }

    private void pickStartTimeForTask(final TodoItem item) {
        int initH = item.hasScheduledTime() ? item.getStartMinutesOfDay() / 60 : 9;
        int initM = item.hasScheduledTime() ? item.getStartMinutesOfDay() % 60 : 0;
        new TimePickerDialog(this, getDialogTheme(), (view, hourOfDay, minute) -> {
            item.setStartMinutesOfDay(hourOfDay * 60 + minute);
            prefs.saveTodoList(allTasks);
            renderAllViews();
        }, initH, initM, true).show();
    }

    // ==================== ADD / EDIT TASK DIALOG ====================
    private void showTaskEditorDialog(@Nullable final TodoItem existing,
                                      int defaultQuadrant,
                                      boolean promptTimeDefault) {
        final int[] chosenStartMin = {
                existing != null ? existing.getStartMinutesOfDay() : (promptTimeDefault ? 9 * 60 : -1)
        };

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(12), dp(20), dp(4));

        EditText editName = new EditText(this);
        editName.setHint("Task name");
        editName.setTextColor(colorPrimary);
        editName.setHintTextColor(colorMuted);
        if (existing != null) editName.setText(existing.getTitle());
        layout.addView(editName);

        layout.addView(makeFieldLabel("Planned Estimate (minutes)"));
        EditText editEstimate = makeNumberField(
                "e.g. 45",
                existing != null ? existing.getPlannedMinutes() : prefs.getPomodoroFocusMinutes());
        layout.addView(editEstimate);

        // Start Time picker row
        layout.addView(makeFieldLabel("Daily Timetable Slot (Optional)"));
        LinearLayout timeRow = new LinearLayout(this);
        timeRow.setOrientation(LinearLayout.HORIZONTAL);
        timeRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        trLp.topMargin = dp(4);
        timeRow.setLayoutParams(trLp);

        TextView btnPickTime = new TextView(this);
        btnPickTime.setText(chosenStartMin[0] >= 0 ? "Start: " + formatTimeOfDay(chosenStartMin[0]) : "Pick start time");
        btnPickTime.setTextColor(colorPrimary);
        btnPickTime.setTextSize(13);
        btnPickTime.setBackground(makeBorderedBox());
        btnPickTime.setPadding(dp(12), dp(8), dp(12), dp(8));
        btnPickTime.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        btnPickTime.setOnClickListener(v -> {
            int initH = chosenStartMin[0] >= 0 ? chosenStartMin[0] / 60 : 9;
            int initM = chosenStartMin[0] >= 0 ? chosenStartMin[0] % 60 : 0;
            new TimePickerDialog(this, getDialogTheme(), (tp, h, m) -> {
                chosenStartMin[0] = h * 60 + m;
                btnPickTime.setText("Start: " + formatTimeOfDay(chosenStartMin[0]));
            }, initH, initM, true).show();
        });
        timeRow.addView(btnPickTime);

        TextView btnClearTime = new TextView(this);
        btnClearTime.setText("Clear");
        btnClearTime.setTextColor(colorMuted);
        btnClearTime.setTextSize(12);
        btnClearTime.setPadding(dp(12), dp(8), dp(4), dp(8));
        btnClearTime.setOnClickListener(v -> {
            chosenStartMin[0] = -1;
            btnPickTime.setText("Pick start time");
        });
        timeRow.addView(btnClearTime);
        layout.addView(timeRow);

        // Eisenhower Quadrant selector
        layout.addView(makeFieldLabel("Eisenhower Matrix Priority"));
        RadioGroup rg = new RadioGroup(this);
        rg.setOrientation(RadioGroup.VERTICAL);
        String[] qLabels = {
                "Q1 · Do First (Urgent & Important)",
                "Q2 · Schedule (Important, Not Urgent)",
                "Q3 · Delegate (Urgent, Not Important)",
                "Q4 · Drop (Not Urgent or Important)"
        };
        int activeQ = (defaultQuadrant >= 1 && defaultQuadrant <= 4)
                ? defaultQuadrant
                : TodoItem.QUADRANT_Q2_SCHEDULE;
        for (int i = 0; i < 4; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(100 + i);
            rb.setText(qLabels[i]);
            rb.setTextColor(colorPrimary);
            rb.setTextSize(13);
            rb.setButtonTintList(ColorStateList.valueOf(colorPrimary));
            if ((i + 1) == activeQ) rb.setChecked(true);
            rg.addView(rb);
        }
        layout.addView(rg);

        // Optional WOOP (Obstacle -> Plan)
        layout.addView(makeFieldLabel("WOOP Obstacle (Optional)"));
        EditText editObstacle = new EditText(this);
        editObstacle.setHint("What might distract or block you?");
        editObstacle.setTextColor(colorPrimary);
        editObstacle.setHintTextColor(colorMuted);
        if (existing != null) editObstacle.setText(existing.getWoopObstacle());
        layout.addView(editObstacle);

        layout.addView(makeFieldLabel("WOOP If–Then Plan (Optional)"));
        EditText editPlan = new EditText(this);
        editPlan.setHint("If that happens -> I will...");
        editPlan.setTextColor(colorPrimary);
        editPlan.setHintTextColor(colorMuted);
        if (existing != null) editPlan.setText(existing.getWoopPlan());
        layout.addView(editPlan);

        ScrollView dialogScroll = new ScrollView(this);
        dialogScroll.addView(layout);

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle(existing == null ? "New Task" : "Edit Task")
                .setView(dialogScroll)
                .setPositiveButton(existing == null ? "Add" : "Save", (d, w) -> {
                    String name = editName.getText() != null ? editName.getText().toString().trim() : "";
                    if (name.isEmpty()) return;
                    int mins = parseMinutes(editEstimate.getText().toString(), prefs.getPomodoroFocusMinutes());
                    int checkedId = rg.getCheckedRadioButtonId();
                    int q = (checkedId >= 100 && checkedId <= 103) ? (checkedId - 99) : TodoItem.QUADRANT_Q2_SCHEDULE;
                    String obstacle = editObstacle.getText() != null ? editObstacle.getText().toString().trim() : "";
                    String plan = editPlan.getText() != null ? editPlan.getText().toString().trim() : "";

                    if (existing == null) {
                        TodoItem item = new TodoItem(name);
                        item.setPlannedMinutes(mins);
                        item.setPomodorosEstimated(Math.max(1, (int) Math.ceil(mins / (double) prefs.getPomodoroFocusMinutes())));
                        item.setEisenhowerQuadrant(q);
                        item.setStartMinutesOfDay(chosenStartMin[0]);
                        item.setWoopObstacle(obstacle);
                        item.setWoopPlan(plan);
                        allTasks.add(0, item);
                    } else {
                        existing.setTitle(name);
                        existing.setPlannedMinutes(mins);
                        existing.setEisenhowerQuadrant(q);
                        existing.setStartMinutesOfDay(chosenStartMin[0]);
                        existing.setWoopObstacle(obstacle);
                        existing.setWoopPlan(plan);
                    }
                    prefs.saveTodoList(allTasks);
                    renderAllViews();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ==================== KAIZEN STEPS & REVIEW ====================
    private void recordStepTimeIfNoPomodoro(TodoItem item, long stoppedMs) {
        if (stoppedMs <= 0L) return;
        boolean pomodoroTrackingThisTask = pomodoro.isRunning()
                && pomodoro.getCurrentState() == PomodoroEngine.STATE_WORK
                && item.getId().equals(pomodoro.getActiveTaskId());
        if (!pomodoroTrackingThisTask) {
            item.addActualDurationMs(stoppedMs);
            DashboardStore.getInstance(this).recordTaskDuration(
                    item.getId(), item.getTitle(), stoppedMs, System.currentTimeMillis());
        }
    }

    private void showKaizenStepsDialog(final TodoItem item) {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(12), dp(16), dp(8));

        TextView tvProgress = new TextView(this);
        tvProgress.setTextColor(colorPrimary);
        tvProgress.setTextSize(13);
        root.addView(tvProgress);

        LinearLayout progressTrack = new LinearLayout(this);
        progressTrack.setOrientation(LinearLayout.HORIZONTAL);
        progressTrack.setBackgroundColor(colorDivider);
        LinearLayout.LayoutParams ptLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(4));
        ptLp.topMargin = dp(6);
        ptLp.bottomMargin = dp(10);
        progressTrack.setLayoutParams(ptLp);
        root.addView(progressTrack);

        ScrollView scroll = new ScrollView(this);
        LinearLayout stepsContainer = new LinearLayout(this);
        stepsContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(stepsContainer);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(260)));
        root.addView(scroll);

        final Runnable[] refreshRef = new Runnable[1];
        refreshRef[0] = () -> {
            List<KaizenStep> steps = item.getSteps();
            int done = item.getCompletedStepsCount();
            int total = steps.size();
            int pct = total > 0 ? (done * 100) / total : 0;
            tvProgress.setText(total == 0
                    ? "Split this task into small estimated steps."
                    : String.format(Locale.US, "Progress: %d / %d steps done (%d%%)", done, total, pct));

            progressTrack.removeAllViews();
            if (pct > 0) {
                View fill = new View(this);
                fill.setBackgroundColor(colorPrimary);
                fill.setLayoutParams(new LinearLayout.LayoutParams(0, dp(4), pct / 100f));
                progressTrack.addView(fill);
            }
            if (pct < 100) {
                View rest = new View(this);
                rest.setLayoutParams(new LinearLayout.LayoutParams(0, dp(4), (100 - pct) / 100f));
                progressTrack.addView(rest);
            }

            stepsContainer.removeAllViews();
            long now = System.currentTimeMillis();
            for (final KaizenStep step : steps) {
                LinearLayout sRow = new LinearLayout(this);
                sRow.setOrientation(LinearLayout.HORIZONTAL);
                sRow.setGravity(Gravity.CENTER_VERTICAL);
                sRow.setBackground(makeBorderedBox());
                sRow.setPadding(dp(8), dp(8), dp(8), dp(8));
                LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                sLp.bottomMargin = dp(6);
                sRow.setLayoutParams(sLp);

                CheckBox cb = new CheckBox(this);
                cb.setChecked(step.isCompleted());
                cb.setButtonTintList(ColorStateList.valueOf(colorPrimary));
                cb.setOnCheckedChangeListener((b, isChecked) -> {
                    step.setCompleted(isChecked);
                    if (isChecked && step.isRunning()) {
                        long stoppedMs = step.stop(System.currentTimeMillis());
                        recordStepTimeIfNoPomodoro(item, stoppedMs);
                    }
                    prefs.saveTodoList(allTasks);
                    if (isChecked) {
                        PointsEngine.awardKaizenStep(prefs);
                        prefs.recordKaizenWinToday();
                    }
                    renderAllViews();
                    refreshRef[0].run();
                    if (isChecked && item.areAllStepsCompleted()) {
                        showKaizenReviewDialog(item);
                    }
                });
                sRow.addView(cb);

                LinearLayout info = new LinearLayout(this);
                info.setOrientation(LinearLayout.VERTICAL);
                info.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                TextView titleTv = new TextView(this);
                titleTv.setText(step.getTitle());
                titleTv.setTextColor(step.isCompleted() ? colorMuted : colorPrimary);
                titleTv.setTextSize(13);
                if (step.isCompleted()) {
                    titleTv.setPaintFlags(titleTv.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
                }
                info.addView(titleTv);

                long stepActualMs = step.getLiveActualMs(now);
                TextView timeTv = new TextView(this);
                timeTv.setText("Est " + step.getEstimatedMinutes() + "m  ·  Actual " + formatMs(stepActualMs)
                        + (step.isRunning() ? " (running)" : ""));
                timeTv.setTextColor(colorMuted);
                timeTv.setTextSize(11);
                info.addView(timeTv);
                sRow.addView(info);

                TextView btnToggle = new TextView(this);
                btnToggle.setText(step.isRunning() ? "STOP" : "START");
                btnToggle.setTextSize(10);
                btnToggle.setPadding(dp(8), dp(5), dp(8), dp(5));
                if (step.isRunning()) {
                    btnToggle.setBackground(makeFilledButton());
                    btnToggle.setTextColor(colorBg);
                } else {
                    btnToggle.setBackground(makeBorderedBox());
                    btnToggle.setTextColor(colorPrimary);
                }
                btnToggle.setOnClickListener(v -> {
                    long clickNow = System.currentTimeMillis();
                    if (step.isRunning()) {
                        long stoppedMs = step.stop(clickNow);
                        recordStepTimeIfNoPomodoro(item, stoppedMs);
                    } else {
                        long stoppedMs = item.startStep(step.getId(), clickNow);
                        recordStepTimeIfNoPomodoro(item, stoppedMs);
                    }
                    prefs.saveTodoList(allTasks);
                    renderAllViews();
                    refreshRef[0].run();
                });
                sRow.addView(btnToggle);

                ImageView btnDel = new ImageView(this);
                btnDel.setImageResource(R.drawable.ic_close);
                btnDel.setColorFilter(colorMuted);
                LinearLayout.LayoutParams delLp = new LinearLayout.LayoutParams(dp(24), dp(24));
                delLp.setMarginStart(dp(4));
                btnDel.setLayoutParams(delLp);
                btnDel.setPadding(dp(4), dp(4), dp(4), dp(4));
                btnDel.setOnClickListener(v -> {
                    if (step.isRunning()) {
                        long stoppedMs = step.stop(System.currentTimeMillis());
                        recordStepTimeIfNoPomodoro(item, stoppedMs);
                    }
                    steps.remove(step);
                    prefs.saveTodoList(allTasks);
                    renderAllViews();
                    refreshRef[0].run();
                });
                sRow.addView(btnDel);

                stepsContainer.addView(sRow);
            }
        };

        refreshRef[0].run();

        AlertDialog dialog = new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Kaizen Breakdown: " + item.getTitle())
                .setView(root)
                .setPositiveButton("+ Add Step", null)
                .setNeutralButton("Review", (d, w) -> showKaizenReviewDialog(item))
                .setNegativeButton("Close", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v ->
                showAddKaizenStepDialog(item, refreshRef[0])));
        dialog.show();
    }

    private void showAddKaizenStepDialog(final TodoItem item, final Runnable onAdded) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(12), dp(20), dp(4));

        EditText editTitle = new EditText(this);
        editTitle.setHint("Step name (e.g. Outline notes)");
        editTitle.setTextColor(colorPrimary);
        editTitle.setHintTextColor(colorMuted);
        layout.addView(editTitle);

        EditText editEst = makeNumberField("Estimated minutes", 5);
        LinearLayout.LayoutParams eLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        eLp.topMargin = dp(10);
        editEst.setLayoutParams(eLp);
        layout.addView(editEst);

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Add Kaizen Step")
                .setView(layout)
                .setPositiveButton("Add", (d, w) -> {
                    String title = editTitle.getText() != null ? editTitle.getText().toString().trim() : "";
                    if (title.isEmpty()) return;
                    int mins = parseMinutes(editEst.getText().toString(), 5);
                    item.getSteps().add(new KaizenStep(title, mins));
                    prefs.saveTodoList(allTasks);
                    renderAllViews();
                    if (onAdded != null) onAdded.run();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showKaizenReviewDialog(TodoItem item) {
        List<KaizenStep> steps = item.getSteps();
        if (steps.isEmpty()) {
            Toast.makeText(this, "No steps added yet for this task.", Toast.LENGTH_SHORT).show();
            return;
        }

        long now = System.currentTimeMillis();
        StringBuilder sb = new StringBuilder();
        long totalEstMs = 0L;
        long totalActMs = 0L;

        for (int i = 0; i < steps.size(); i++) {
            KaizenStep s = steps.get(i);
            long estMs = s.getEstimatedMinutes() * 60_000L;
            long actMs = s.getLiveActualMs(now);
            totalEstMs += estMs;
            totalActMs += actMs;

            long diffMs = actMs - estMs;
            String diffText = Math.abs(diffMs) < 30_000L
                    ? "on time"
                    : (diffMs > 0L ? "+" + formatMs(diffMs) + " over" : "-" + formatMs(-diffMs) + " under");

            sb.append(i + 1).append(". ").append(s.getTitle())
                    .append(s.isCompleted() ? " [done]\n" : "\n")
                    .append("   Est: ").append(s.getEstimatedMinutes()).append("m")
                    .append("  |  Actual: ").append(formatMs(actMs))
                    .append("  (").append(diffText).append(")\n\n");
        }

        long totalDiffMs = totalActMs - totalEstMs;
        String totalDiff = Math.abs(totalDiffMs) < 30_000L
                ? "on time"
                : (totalDiffMs > 0L ? "+" + formatMs(totalDiffMs) + " over" : "-" + formatMs(-totalDiffMs) + " under");

        sb.append("Total Est: ").append(formatMs(totalEstMs))
                .append("  |  Total Actual: ").append(formatMs(totalActMs))
                .append("  (").append(totalDiff).append(")");

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Estimate vs Actual: " + item.getTitle())
                .setMessage(sb.toString())
                .setPositiveButton("OK", null)
                .show();
    }

    // ==================== POMODORO SETTINGS ====================
    private void showDurationSettingsDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(12), dp(20), dp(4));

        EditText editFocus = makeNumberField("Focus session (minutes)", prefs.getPomodoroFocusMinutes());
        EditText editShort = makeNumberField("Short break (minutes)", prefs.getPomodoroShortBreakMinutes());
        EditText editLong = makeNumberField("Long break (minutes)", prefs.getPomodoroLongBreakMinutes());

        layout.addView(makeFieldLabel("Focus Session (min)"));
        layout.addView(editFocus);
        layout.addView(makeFieldLabel("Short Break (min)"));
        layout.addView(editShort);
        layout.addView(makeFieldLabel("Long Break (min)"));
        layout.addView(editLong);

        CheckBox cbStrict = new CheckBox(this);
        cbStrict.setText("Strict mode (send blocked apps to Home during focus)");
        cbStrict.setTextColor(colorPrimary);
        cbStrict.setChecked(prefs.isPomodoroStrictMode());
        cbStrict.setButtonTintList(ColorStateList.valueOf(colorPrimary));
        LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cbLp.topMargin = dp(12);
        cbStrict.setLayoutParams(cbLp);
        layout.addView(cbStrict);

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Pomodoro Settings")
                .setView(layout)
                .setPositiveButton("Save", (d, w) -> {
                    int focusMin = parseMinutes(editFocus.getText().toString(), 25);
                    int shortMin = parseMinutes(editShort.getText().toString(), 5);
                    int longMin = parseMinutes(editLong.getText().toString(), 15);
                    prefs.setPomodoroDurations(focusMin, shortMin, longMin);
                    prefs.setPomodoroStrictMode(cbStrict.isChecked());
                    if (pomodoro.getCurrentState() == PomodoroEngine.STATE_IDLE && !pomodoro.isRunning()) {
                        pomodoro.reset(this);
                    }
                    updatePomodoroViews();
                    Toast.makeText(this, "Timer settings saved", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ==================== HELPERS ====================
    private TextView makeFieldLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(colorMuted);
        tv.setTextSize(12);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        tv.setLayoutParams(lp);
        return tv;
    }

    private EditText makeNumberField(String hint, int value) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setInputType(InputType.TYPE_CLASS_NUMBER);
        et.setText(String.valueOf(value));
        et.setTextColor(colorPrimary);
        et.setHintTextColor(colorMuted);
        return et;
    }

    private int parseMinutes(String raw, int fallback) {
        try {
            int val = Integer.parseInt(raw.trim());
            return Math.max(1, Math.min(val, 240));
        } catch (Exception e) {
            return fallback;
        }
    }

    private static String getShortQuadrantCode(int q) {
        if (q == TodoItem.QUADRANT_Q1_DO) return "Q1 Do First";
        if (q == TodoItem.QUADRANT_Q3_DELEGATE) return "Q3 Delegate";
        if (q == TodoItem.QUADRANT_Q4_ELIMINATE) return "Q4 Drop";
        return "Q2 Schedule";
    }

    private static String formatTimeOfDay(int minutesOfDay) {
        return String.format(Locale.US, "%02d:%02d", minutesOfDay / 60, minutesOfDay % 60);
    }

    private static String formatMs(long ms) {
        if (ms <= 0L) return "0m";
        long sec = ms / 1000L;
        if (sec < 60L) return sec + "s";
        long min = sec / 60L;
        long hrs = min / 60L;
        long remMin = min % 60L;
        if (hrs > 0L) {
            return hrs + "h " + remMin + "m";
        }
        return min + "m";
    }
}
