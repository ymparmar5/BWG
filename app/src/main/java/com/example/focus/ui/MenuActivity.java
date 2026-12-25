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
import com.example.focus.engine.UsageTrackerEngine;
import com.example.focus.service.FocusAccessibilityService;
import com.example.focus.util.ThemeHelper;

public class MenuActivity extends AppCompatActivity {

    private FocusPreferences prefs;
    private boolean isDarkMode;
    private int colorBg;
    private int colorCard;
    private int colorPrimary;
    private int colorMuted;
    private int colorDivider;

    private LinearLayout containerGrid;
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
        colorCard = isDarkMode ? 0xFF0E0E0E : 0xFFF6F6F6;
        colorPrimary = isDarkMode ? Color.WHITE : 0xFF111111;
        colorMuted = isDarkMode ? 0xFF999999 : 0xFF666666;
        colorDivider = isDarkMode ? 0xFF2E2E2E : 0xFFDCDCDC;

        ImageView btnBack = findViewById(R.id.btn_menu_back);
        btnBack.setColorFilter(colorPrimary);
        btnBack.setOnClickListener(v -> finish());

        ImageView btnQuickSettings = findViewById(R.id.btn_menu_settings_quick);
        btnQuickSettings.setColorFilter(colorPrimary);
        btnQuickSettings.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));

        containerGrid = findViewById(R.id.container_menu_grid);
        containerBlocking = findViewById(R.id.container_menu_blocking);
        containerSystem = findViewById(R.id.container_menu_system);
        findViewById(R.id.card_quick_shorts).setBackground(makeBorderedBox(colorCard));

        switchYt = findViewById(R.id.switch_menu_yt);
        switchIg = findViewById(R.id.switch_menu_ig);
        switchWa = findViewById(R.id.switch_menu_wa);

        switchYt.setOnCheckedChangeListener((b, checked) -> prefs.setBlockYouTubeShortsEnabled(checked));
        switchIg.setOnCheckedChangeListener((b, checked) -> prefs.setBlockInstagramReelsEnabled(checked));
        switchWa.setOnCheckedChangeListener((b, checked) -> prefs.setBlockWhatsAppStatusEnabled(checked));

        tvPresetSubtitle = findViewById(R.id.tv_preset_subtitle);
        btnEmergencyExit = findViewById(R.id.btn_menu_emergency_exit);
        btnEmergencyExit.setOnClickListener(v -> onEmergencyExitClicked());

        findViewById(R.id.chip_preset_normal).setOnClickListener(v -> selectPreset(FocusPresetEngine.PRESET_NORMAL));
        findViewById(R.id.chip_preset_study).setOnClickListener(v -> selectPreset(FocusPresetEngine.PRESET_STUDY));
        findViewById(R.id.chip_preset_deep).setOnClickListener(v -> selectPreset(FocusPresetEngine.PRESET_DEEP_WORK));
        findViewById(R.id.chip_preset_sleep).setOnClickListener(v -> selectPreset(FocusPresetEngine.PRESET_SLEEP));

        findViewById(R.id.card_daily_reflection).setBackground(makeBorderedBox(colorCard));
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
        btnTomorrow.setBackground(makeBorderedBox(colorBg));
        btnTomorrow.setTextColor(colorPrimary);
        btnTomorrow.setOnClickListener(v -> showTomorrowTaskDialog());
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

    private void syncQuickSwitches() {
        switchYt.setChecked(prefs.isBlockYouTubeShortsEnabled());
        switchIg.setChecked(prefs.isBlockInstagramReelsEnabled());
        switchWa.setChecked(prefs.isBlockWhatsAppStatusEnabled());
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
            tv.setBackground(makeBorderedBox(colorCard));
            tv.setTextColor(colorMuted);
        }
    }

    private void renderEmergencyExitButton() {
        if (btnEmergencyExit == null) return;
        if (prefs.isEmergencyExitActive()) {
            long rem = prefs.getEmergencyExitUntilMs() - System.currentTimeMillis();
            btnEmergencyExit.setBackground(makeFilledBox());
            btnEmergencyExit.setTextColor(colorBg);
            btnEmergencyExit.setText("EMERGENCY EXIT ACTIVE ("
                    + UsageTrackerEngine.formatCountdown(rem) + ")  ·  TAP TO RESUME");
        } else {
            btnEmergencyExit.setBackground(makeBorderedBox(colorCard));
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

    private void populateMenuItems() {
        containerGrid.removeAllViews();
        containerBlocking.removeAllViews();
        containerSystem.removeAllViews();

        PointsEngine.LevelInfo lvl = PointsEngine.getLevelInfo(prefs.getTotalPoints());

        // Row 1 of icon tile grid
        containerGrid.addView(createTileRow(
                createTile(R.drawable.ic_bw_tasks, "Tasks", prefs.getTodoList().size() + " items",
                        () -> openTasksTab(0)),
                createTile(R.drawable.ic_bw_matrix, "Matrix", "Q1 – Q4",
                        () -> openTasksTab(1))
        ));
        // Row 2
        containerGrid.addView(createTileRow(
                createTile(R.drawable.ic_bw_journal, "Journal", prefs.getJournalNotes().size() + " entries",
                        () -> startActivity(new Intent(this, JournalNotesActivity.class))),
                createTile(R.drawable.ic_bw_trophy, "Points & Wins", "L" + lvl.level + " · " + lvl.totalPoints,
                        () -> startActivity(new Intent(this, AchievementsActivity.class)))
        ));
        // Row 3
        containerGrid.addView(createTileRow(
                createTile(R.drawable.ic_bw_eye_off, "Hidden Apps", prefs.getHiddenApps().size() + " hidden",
                        () -> startActivity(new Intent(this, HiddenAppsActivity.class))),
                createTile(R.drawable.ic_bw_dashboard, "Dashboard", "Charts",
                        () -> startActivity(new Intent(this, DashboardActivity.class)))
        ));

        int upcomingMeetings = 0;
        for (com.example.focus.model.MeetingReminderItem m : prefs.getMeetingReminders()) {
            if (!m.isCompleted()) upcomingMeetings++;
        }

        // Row 4
        containerGrid.addView(createTileRow(
                createTile(R.drawable.ic_clock, "Meetings", upcomingMeetings + " upcoming",
                        () -> startActivity(new Intent(this, MeetingRemindersActivity.class))),
                createTile(R.drawable.ic_touch, "Gestures", "4 swipes",
                        () -> startActivity(new Intent(this, GestureSettingsActivity.class)))
        ));

        // Controls & Safety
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
                "Silent in shade, allow calls & digest log",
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
        containerBlocking.addView(createMenuRow(
                R.drawable.ic_bw_timetable,
                "Daily Timetable",
                "Timed task schedule with tick marks",
                "Open ›",
                () -> openTasksTab(2)
        ));

        // Launcher & System
        containerSystem.addView(createMenuRow(
                R.drawable.ic_bw_home_style,
                "Customize Home Screen",
                "Alignment, clock, mantra, 3D brain & gestures",
                "Style ›",
                () -> startActivity(new Intent(this, HomeCustomizationActivity.class))
        ));
        containerSystem.addView(createMenuRow(
                R.drawable.ic_bar_chart,
                "Weekly Usage Report",
                "7-day screen time & focus breakdown",
                "View ›",
                () -> startActivity(new Intent(this, WeeklyReportActivity.class))
        ));
        containerSystem.addView(createMenuRow(
                R.drawable.ic_bw_settings,
                "Settings & Permissions",
                "Access checklist, 18+ safety, DNS & backup",
                "Setup ›",
                () -> startActivity(new Intent(this, SettingsActivity.class))
        ));
    }

    private LinearLayout createTileRow(View left, View right) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rLp.bottomMargin = dp(8);
        row.setLayoutParams(rLp);

        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        leftLp.setMarginEnd(dp(4));
        left.setLayoutParams(leftLp);
        row.addView(left);

        LinearLayout.LayoutParams rightLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        rightLp.setMarginStart(dp(4));
        right.setLayoutParams(rightLp);
        row.addView(right);
        return row;
    }

    private View createTile(int iconRes, String title, String badge, Runnable onClick) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setBackground(makeBorderedBox(colorCard));
        tile.setPadding(dp(14), dp(12), dp(14), dp(12));
        tile.setClickable(true);
        tile.setFocusable(true);
        tile.setOnClickListener(v -> onClick.run());

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout iconBox = new LinearLayout(this);
        iconBox.setGravity(Gravity.CENTER);
        iconBox.setBackground(makeBorderedBox(colorBg));
        iconBox.setLayoutParams(new LinearLayout.LayoutParams(dp(34), dp(34)));
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(colorPrimary);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(18), dp(18)));
        iconBox.addView(icon);
        top.addView(iconBox);

        View spacer = new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        top.addView(spacer);

        TextView badgeTv = new TextView(this);
        badgeTv.setText(badge);
        badgeTv.setTextSize(10);
        badgeTv.setTextColor(colorMuted);
        top.addView(badgeTv);
        tile.addView(top);

        TextView titleTv = new TextView(this);
        titleTv.setText(title);
        titleTv.setTextColor(colorPrimary);
        titleTv.setTextSize(14);
        titleTv.getPaint().setFakeBoldText(true);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tLp.topMargin = dp(10);
        titleTv.setLayoutParams(tLp);
        tile.addView(titleTv);

        return tile;
    }

    private void openTasksTab(int tabIndex) {
        Intent intent = new Intent(this, FocusTasksActivity.class);
        intent.putExtra("initial_tab", tabIndex);
        startActivity(intent);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable makeBorderedBox(int bgColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(bgColor);
        gd.setCornerRadius(dp(8));
        gd.setStroke(dp(1), colorDivider);
        return gd;
    }

    private GradientDrawable makeFilledBox() {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(colorPrimary);
        gd.setCornerRadius(dp(6));
        return gd;
    }

    private View createMenuRow(int iconRes, String title, String subtitle, String status, Runnable onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(makeBorderedBox(colorBg));
        row.setPadding(dp(12), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        row.setLayoutParams(lp);
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> onClick.run());

        LinearLayout iconBox = new LinearLayout(this);
        iconBox.setGravity(Gravity.CENTER);
        iconBox.setBackground(makeBorderedBox(colorCard));
        iconBox.setLayoutParams(new LinearLayout.LayoutParams(dp(38), dp(38)));
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(colorPrimary);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(19), dp(19)));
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
        titleTv.setTextSize(14);
        titleTv.getPaint().setFakeBoldText(true);
        textCol.addView(titleTv);

        TextView subTv = new TextView(this);
        subTv.setText(subtitle);
        subTv.setTextColor(colorMuted);
        subTv.setTextSize(11);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(2);
        subTv.setLayoutParams(sLp);
        textCol.addView(subTv);
        row.addView(textCol);

        TextView statusTv = new TextView(this);
        statusTv.setText(status);
        statusTv.setTextColor("ON".equals(status) ? colorBg : colorMuted);
        statusTv.setTextSize(11);
        statusTv.setPadding(dp(8), dp(4), dp(8), dp(4));
        if ("ON".equals(status)) {
            GradientDrawable activePill = new GradientDrawable();
            activePill.setColor(colorPrimary);
            activePill.setCornerRadius(dp(12));
            statusTv.setBackground(activePill);
        }
        row.addView(statusTv);

        return row;
    }
}
