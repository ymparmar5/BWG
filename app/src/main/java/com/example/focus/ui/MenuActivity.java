package com.example.focus.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

import com.example.focus.R;
import com.example.focus.SettingsActivity;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.DailyReflectionEngine;
import com.example.focus.engine.FocusPresetEngine;
import com.example.focus.engine.PointsEngine;
import com.example.focus.service.FocusAccessibilityService;
import com.example.focus.util.ThemeHelper;

public class MenuActivity extends AppCompatActivity {

    private FocusPreferences prefs;
    private boolean isDarkMode;
    private int colorBg;
    private int colorPrimary;
    private int colorMuted;
    private int colorDivider;

    private LinearLayout containerPlanner;
    private LinearLayout containerBlocking;
    private LinearLayout containerSystem;

    private SwitchCompat switchYt;
    private SwitchCompat switchIg;
    private SwitchCompat switchWa;
    private TextView tvPresetSubtitle;
    private TextView btnEmergencyExit;
    private TextView tvReflectionStats;
    private TextView tvReflectionSub;
    private DailyReflectionEngine.ReflectionSummary latestReflection;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        isDarkMode = prefs.isDarkMode();
        ThemeHelper.applyTheme(this, isDarkMode);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_menu);

        colorBg = isDarkMode ? Color.BLACK : Color.WHITE;
        colorPrimary = isDarkMode ? Color.WHITE : 0xFF111111;
        colorMuted = isDarkMode ? 0xFF999999 : 0xFF666666;
        colorDivider = isDarkMode ? 0xFF2E2E2E : 0xFFDCDCDC;

        ImageView btnBack = findViewById(R.id.btn_menu_back);
        btnBack.setColorFilter(colorPrimary);
        btnBack.setOnClickListener(v -> finish());

        containerPlanner = findViewById(R.id.container_menu_planner);
        containerBlocking = findViewById(R.id.container_menu_blocking);
        containerSystem = findViewById(R.id.container_menu_system);
        findViewById(R.id.card_quick_shorts).setBackground(makeBorderedBox());

        switchYt = findViewById(R.id.switch_menu_yt);
        switchIg = findViewById(R.id.switch_menu_ig);
        switchWa = findViewById(R.id.switch_menu_wa);

        switchYt.setOnCheckedChangeListener((b, checked) -> prefs.setBlockYouTubeShortsEnabled(checked));
        switchIg.setOnCheckedChangeListener((b, checked) -> prefs.setBlockInstagramReelsEnabled(checked));
        switchWa.setOnCheckedChangeListener((b, checked) -> prefs.setBlockWhatsAppStatusEnabled(checked));

        tvPresetSubtitle = findViewById(R.id.tv_preset_subtitle);
        btnEmergencyExit = findViewById(R.id.btn_menu_emergency_exit);
        btnEmergencyExit.setBackground(makeBorderedBox());
        btnEmergencyExit.setTextColor(isDarkMode ? 0xFFE6C2C7 : 0xFF662222);
        btnEmergencyExit.setOnClickListener(v -> onEmergencyExitClicked());
        findViewById(R.id.chip_preset_normal).setOnClickListener(v -> selectPreset(FocusPresetEngine.PRESET_NORMAL));
        findViewById(R.id.chip_preset_study).setOnClickListener(v -> selectPreset(FocusPresetEngine.PRESET_STUDY));
        findViewById(R.id.chip_preset_deep).setOnClickListener(v -> selectPreset(FocusPresetEngine.PRESET_DEEP_WORK));
        findViewById(R.id.chip_preset_sleep).setOnClickListener(v -> selectPreset(FocusPresetEngine.PRESET_SLEEP));

        findViewById(R.id.card_daily_reflection).setBackground(makeBorderedBox());
        tvReflectionStats = findViewById(R.id.tv_reflection_stats);
        tvReflectionSub = findViewById(R.id.tv_reflection_sub);
        TextView btnLogRef = findViewById(R.id.btn_log_reflection);
        btnLogRef.setBackground(makeFilledBox());
        btnLogRef.setTextColor(colorBg);
        btnLogRef.setOnClickListener(v -> {
            DailyReflectionEngine.ReflectionSummary s = latestReflection != null
                    ? latestReflection : DailyReflectionEngine.buildToday(this, prefs);
            Intent intent = new Intent(this, JournalNotesActivity.class);
            intent.putExtra(JournalNotesActivity.EXTRA_INITIAL_TAB, 0);
            intent.putExtra(JournalNotesActivity.EXTRA_DRAFT_TITLE, "Evening Reflection · " + s.dateKey);
            intent.putExtra(JournalNotesActivity.EXTRA_DRAFT_BODY, s.buildJournalDraftBody());
            startActivity(intent);
        });
        TextView btnTomorrow = findViewById(R.id.btn_tomorrow_task);
        btnTomorrow.setBackground(makeBorderedBox());
        btnTomorrow.setTextColor(colorPrimary);
        btnTomorrow.setOnClickListener(v -> showTomorrowTaskDialog());
    }

    private void selectPreset(int preset) {
        FocusPresetEngine.applyPreset(this, prefs, preset);
        FocusAccessibilityService svc = FocusAccessibilityService.getInstance();
        if (svc != null) svc.refreshOverlayState();
        syncQuickSwitches();
        renderPresetStrip();
        populateMenuItems();
        Toast.makeText(this, "Mode: " + FocusPresetEngine.getPresetName(preset), Toast.LENGTH_SHORT).show();
    }

    private void renderPresetStrip() {
        int active = prefs.getActiveFocusPreset();
        stylePresetChip(R.id.chip_preset_normal, active == FocusPresetEngine.PRESET_NORMAL);
        stylePresetChip(R.id.chip_preset_study, active == FocusPresetEngine.PRESET_STUDY);
        stylePresetChip(R.id.chip_preset_deep, active == FocusPresetEngine.PRESET_DEEP_WORK);
        stylePresetChip(R.id.chip_preset_sleep, active == FocusPresetEngine.PRESET_SLEEP);
        if (tvPresetSubtitle != null) {
            tvPresetSubtitle.setText(FocusPresetEngine.getPresetName(active) + " — "
                    + FocusPresetEngine.getPresetShortSubtitle(active)
                    + " (Quick Settings tile available)");
        }
    }

    private void stylePresetChip(int id, boolean selected) {
        TextView tv = findViewById(id);
        if (selected) {
            tv.setBackground(makeFilledBox());
            tv.setTextColor(colorBg);
        } else {
            tv.setBackground(makeBorderedBox());
            tv.setTextColor(colorMuted);
        }
    }

    private void renderReflectionCard() {
        latestReflection = DailyReflectionEngine.buildToday(this, prefs);
        if (tvReflectionStats != null) {
            tvReflectionStats.setText(latestReflection.getHeadlineStats());
        }
        if (tvReflectionSub != null) {
            tvReflectionSub.setText(latestReflection.totalBlockedToday + " distractions blocked  ·  "
                    + latestReflection.pomodoroCycles + " Pomodoros  ·  "
                    + (latestReflection.alreadyJournaledToday ? "Journal logged today ✓" : "No journal entry today yet"));
        }
    }

    private void showTomorrowTaskDialog() {
        int dialogTheme = isDarkMode
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
        EditText input = new EditText(this);
        input.setHint("Tomorrow's #1 priority task...");
        input.setTextColor(colorPrimary);
        input.setHintTextColor(colorMuted);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(20), dp(12), dp(20), dp(4));
        box.addView(input);

        new AlertDialog.Builder(this, dialogTheme)
                .setTitle("Tomorrow's #1 Task")
                .setView(box)
                .setPositiveButton("Add", (d, w) -> {
                    String txt = input.getText().toString().trim();
                    if (!txt.isEmpty()) {
                        prefs.addTodo(txt);
                        renderReflectionCard();
                        populateMenuItems();
                        Toast.makeText(this, "Added to Focus Tasks", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private GradientDrawable makeFilledBox() {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(colorPrimary);
        gd.setCornerRadius(dp(6));
        return gd;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isDarkMode != prefs.isDarkMode()) {
            recreate();
            return;
        }
        syncQuickSwitches();
        renderPresetStrip();
        renderEmergencyExitButton();
        renderReflectionCard();
        populateMenuItems();
    }

    private void renderEmergencyExitButton() {
        if (btnEmergencyExit == null) return;
        if (prefs.isEmergencyExitActive()) {
            long rem = prefs.getEmergencyExitUntilMs() - System.currentTimeMillis();
            btnEmergencyExit.setBackground(makeFilledBox());
            btnEmergencyExit.setTextColor(colorBg);
            btnEmergencyExit.setText("EMERGENCY EXIT ACTIVE ("
                    + com.example.focus.engine.UsageTrackerEngine.formatCountdown(rem)
                    + ")  ·  TAP TO RESUME");
        } else {
            btnEmergencyExit.setBackground(makeBorderedBox());
            btnEmergencyExit.setTextColor(isDarkMode ? 0xFFE6C2C7 : 0xFF662222);
            btnEmergencyExit.setText("EMERGENCY EXIT  ·  Pause Focus (5–15m)");
        }
    }

    private void onEmergencyExitClicked() {
        if (prefs.isEmergencyExitActive()) {
            prefs.clearEmergencyExit();
            FocusAccessibilityService svc = FocusAccessibilityService.getInstance();
            if (svc != null) svc.refreshOverlayState();
            renderEmergencyExitButton();
            Toast.makeText(this, "Focus resumed", Toast.LENGTH_SHORT).show();
            return;
        }
        int dialogTheme = isDarkMode
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
        String[] options = {"Pause for 5 minutes", "Pause for 10 minutes", "Pause for 15 minutes"};
        int[] minutes = {5, 10, 15};
        new AlertDialog.Builder(this, dialogTheme)
                .setTitle("Emergency Exit")
                .setMessage("Temporarily pauses blockers, mindful delays, notifications & overlays. Auto-resumes when time ends. 18+ safety stays ON.")
                .setItems(options, (d, which) -> {
                    prefs.startEmergencyExit(minutes[which]);
                    FocusAccessibilityService svc = FocusAccessibilityService.getInstance();
                    if (svc != null) svc.refreshOverlayState();
                    renderEmergencyExitButton();
                    Toast.makeText(this, "Focus paused for " + minutes[which] + "m", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void syncQuickSwitches() {
        switchYt.setChecked(prefs.isBlockYouTubeShortsEnabled());
        switchIg.setChecked(prefs.isBlockInstagramReelsEnabled());
        switchWa.setChecked(prefs.isBlockWhatsAppStatusEnabled());
    }

    private void populateMenuItems() {
        containerPlanner.removeAllViews();
        containerBlocking.removeAllViews();
        containerSystem.removeAllViews();

        // Planner
        containerPlanner.addView(createMenuRow(
                R.drawable.ic_bw_tasks,
                "Tasks & Pomodoro",
                "Focus timer, estimates vs actual, Kaizen steps",
                prefs.getTodoList().size() + " tasks",
                () -> openTasksTab(0)
        ));
        containerPlanner.addView(createMenuRow(
                R.drawable.ic_bw_matrix,
                "Eisenhower Matrix",
                "Drag & drop tasks across Q1 – Q4",
                "Open",
                () -> openTasksTab(1)
        ));
        containerPlanner.addView(createMenuRow(
                R.drawable.ic_bw_timetable,
                "Daily Timetable",
                "Timed task schedule with tick marks",
                "Open",
                () -> openTasksTab(2)
        ));
        containerPlanner.addView(createMenuRow(
                R.drawable.ic_bw_journal,
                "Journal & Notes",
                "Daily reflections, moods & quick pinned notes",
                prefs.getJournalNotes().size() + " saved",
                () -> startActivity(new Intent(this, JournalNotesActivity.class))
        ));
        PointsEngine.LevelInfo lvl = PointsEngine.getLevelInfo(prefs.getTotalPoints());
        containerPlanner.addView(createMenuRow(
                R.drawable.ic_flame,
                "Points, Badges & Gratitude Wins",
                "Rewards for tasks, focus & milestones (Community ready)",
                "L" + lvl.level + " · " + lvl.totalPoints,
                () -> startActivity(new Intent(this, AchievementsActivity.class))
        ));

        // Blocking & Automation
        containerBlocking.addView(createMenuRow(
                R.drawable.ic_bw_block,
                "App Blocker & Schedules",
                "Block apps by schedule, limit, or quick timer",
                prefs.getBlockedApps().size() + " blocked",
                () -> startActivity(new Intent(this, BlockProfileActivity.class))
        ));
        containerBlocking.addView(createMenuRow(
                R.drawable.ic_bw_notif,
                "Notification Blocker",
                "Mute noisy apps, allow calls/SMS, dismissed log",
                prefs.isNotificationFilterEnabled() ? "ON" : "OFF",
                () -> startActivity(new Intent(this, NotificationBlockActivity.class))
        ));
        containerBlocking.addView(createMenuRow(
                R.drawable.ic_bw_whatsapp,
                "WhatsApp Replier",
                "MCQ auto-reply for selected or all numbers",
                prefs.getWhatsAppReplyConfig().isEnabled() ? "ON" : "OFF",
                () -> startActivity(new Intent(this, WhatsAppAutoReplyActivity.class))
        ));

        // Insights & System
        containerSystem.addView(createMenuRow(
                R.drawable.ic_bw_dashboard,
                "Usage Dashboard",
                "Unlocks, screen time, charts & app details",
                "View",
                () -> startActivity(new Intent(this, DashboardActivity.class))
        ));
        containerSystem.addView(createMenuRow(
                R.drawable.ic_bw_menu,
                "Customize Home Screen",
                "Alignment, clock, mantra, brain meter & gestures",
                "Style",
                () -> startActivity(new Intent(this, HomeCustomizationActivity.class))
        ));
        containerSystem.addView(createMenuRow(
                R.drawable.ic_bw_settings,
                "Settings & Permissions",
                "Default launcher, Accessibility, theme & DND",
                "Setup",
                () -> startActivity(new Intent(this, SettingsActivity.class))
        ));
    }

    private void openTasksTab(int tabIndex) {
        Intent intent = new Intent(this, FocusTasksActivity.class);
        intent.putExtra("initial_tab", tabIndex);
        startActivity(intent);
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

    private View createMenuRow(int iconRes, String title, String subtitle, String status, Runnable onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(makeBorderedBox());
        row.setPadding(dp(12), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        row.setLayoutParams(lp);
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> onClick.run());

        // Crisp monochrome icon box
        LinearLayout iconBox = new LinearLayout(this);
        iconBox.setGravity(Gravity.CENTER);
        iconBox.setBackground(makeBorderedBox());
        iconBox.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(colorPrimary);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(20), dp(20)));
        iconBox.addView(icon);
        row.addView(iconBox);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tLp.setMarginStart(dp(12));
        tLp.setMarginEnd(dp(8));
        textCol.setLayoutParams(tLp);

        TextView titleTv = new TextView(this);
        titleTv.setText(title);
        titleTv.setTextColor(colorPrimary);
        titleTv.setTextSize(15);
        titleTv.getPaint().setFakeBoldText(true);
        textCol.addView(titleTv);

        TextView subTv = new TextView(this);
        subTv.setText(subtitle);
        subTv.setTextColor(colorMuted);
        subTv.setTextSize(12);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(2);
        subTv.setLayoutParams(sLp);
        textCol.addView(subTv);
        row.addView(textCol);

        TextView statusTv = new TextView(this);
        statusTv.setText(status);
        statusTv.setTextColor("ON".equals(status) ? colorPrimary : colorMuted);
        statusTv.setTextSize(11);
        statusTv.setPadding(dp(8), dp(4), dp(8), dp(4));
        if ("ON".equals(status)) {
            GradientDrawable activePill = new GradientDrawable();
            activePill.setColor(colorPrimary);
            activePill.setCornerRadius(dp(12));
            statusTv.setBackground(activePill);
            statusTv.setTextColor(colorBg);
        }
        row.addView(statusTv);

        return row;
    }
}
