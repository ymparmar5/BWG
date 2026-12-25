package com.example.focus.ui;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;

import com.example.focus.R;
import com.example.focus.SettingsActivity;
import com.example.focus.automation.AutomationManager;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.DailyReflectionEngine;
import com.example.focus.engine.FocusPresetEngine;
import com.example.focus.engine.PointsEngine;
import com.example.focus.engine.UsageTrackerEngine;
import com.example.focus.model.MeetingReminderItem;
import com.example.focus.service.FocusAccessibilityService;
import com.example.focus.util.NotificationHelper;
import com.example.focus.util.ThemeHelper;

/**
 * Unified Focus Control Panel merging Focus Hub and Focus Settings.
 * Every feature has its own distinct icon and opens its focused controls/settings directly.
 * Accessible solely from the Home screen gear icon (never listed inside the app drawer).
 */
public class MenuActivity extends AppCompatActivity {

    private FocusPreferences prefs;
    private boolean isDarkMode;
    private int colorPrimary;
    private int colorSecondary;
    private int colorBg;

    private LinearLayout containerGrid;
    private LinearLayout containerBlocking;
    private LinearLayout containerSystem;

    private TextView btnPermPill;
    private SwitchCompat switchYt;
    private SwitchCompat switchIg;
    private SwitchCompat switchWa;
    private TextView tvPresetSubtitle;
    private Button btnEmergencyExit;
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

        colorPrimary = resolveColor(android.R.attr.textColorPrimary, R.color.theme_text_dark);
        colorSecondary = resolveColor(android.R.attr.textColorSecondary, R.color.theme_subtext_dark);
        colorBg = resolveColor(android.R.attr.colorBackground, R.color.theme_bg_dark);

        ImageView btnBack = findViewById(R.id.btn_menu_back);
        btnBack.setColorFilter(colorPrimary);
        btnBack.setOnClickListener(v -> finish());

        ImageView iconFeeds = findViewById(R.id.icon_menu_feeds);
        iconFeeds.setColorFilter(colorSecondary);

        btnPermPill = findViewById(R.id.btn_menu_perm_pill);
        btnPermPill.setOnClickListener(v -> openSettingsSection(SettingsActivity.SECTION_PERMS));

        containerGrid = findViewById(R.id.container_menu_grid);
        containerBlocking = findViewById(R.id.container_menu_blocking);
        containerSystem = findViewById(R.id.container_menu_system);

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

        tvReflectionStats = findViewById(R.id.tv_reflection_stats);
        tvReflectionSub = findViewById(R.id.tv_reflection_sub);
        findViewById(R.id.btn_log_reflection).setOnClickListener(v -> {
            DailyReflectionEngine.ReflectionSummary s = latestReflection != null
                    ? latestReflection : DailyReflectionEngine.buildToday(this, prefs);
            Intent intent = new Intent(this, JournalNotesActivity.class);
            intent.putExtra(JournalNotesActivity.EXTRA_INITIAL_TAB, 0);
            intent.putExtra(JournalNotesActivity.EXTRA_DRAFT_TITLE, "Evening Reflection · " + s.dateKey);
            intent.putExtra(JournalNotesActivity.EXTRA_DRAFT_BODY, s.buildJournalDraftBody());
            startActivity(intent);
        });
        findViewById(R.id.btn_tomorrow_task).setOnClickListener(v -> showTomorrowTaskDialog());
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
        int ready = countReadyPermissions();
        btnPermPill.setText(ready + " / 7 READY");
        btnPermPill.setSelected(ready == 7);
        populateMenuItems(ready);
    }

    private void openSettingsSection(@Nullable String section) {
        Intent intent = new Intent(this, SettingsActivity.class);
        if (section != null) {
            intent.putExtra(SettingsActivity.EXTRA_SECTION, section);
        }
        startActivity(intent);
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
        populateMenuItems(countReadyPermissions());
        Toast.makeText(this, "Mode: " + FocusPresetEngine.getPresetName(preset), Toast.LENGTH_SHORT).show();
    }

    private void renderPresetStrip() {
        int active = prefs.getActiveFocusPreset();
        findViewById(R.id.chip_preset_normal).setSelected(active == FocusPresetEngine.PRESET_NORMAL);
        findViewById(R.id.chip_preset_study).setSelected(active == FocusPresetEngine.PRESET_STUDY);
        findViewById(R.id.chip_preset_deep).setSelected(active == FocusPresetEngine.PRESET_DEEP_WORK);
        findViewById(R.id.chip_preset_sleep).setSelected(active == FocusPresetEngine.PRESET_SLEEP);
        if (tvPresetSubtitle != null) {
            tvPresetSubtitle.setText(FocusPresetEngine.getPresetName(active) + " — "
                    + FocusPresetEngine.getPresetShortSubtitle(active)
                    + " (Quick Settings tile available)");
        }
    }

    private void renderEmergencyExitButton() {
        if (btnEmergencyExit == null) return;
        if (prefs.isEmergencyExitActive()) {
            long rem = prefs.getEmergencyExitUntilMs() - System.currentTimeMillis();
            btnEmergencyExit.setText("Emergency Exit Active ("
                    + UsageTrackerEngine.formatCountdown(rem) + ") · Tap to Resume");
        } else {
            btnEmergencyExit.setText("Emergency Exit · Pause Focus (5–15m)");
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
        String[] options = {"Pause for 5 minutes", "Pause for 10 minutes", "Pause for 15 minutes"};
        int[] minutes = {5, 10, 15};
        new AlertDialog.Builder(this, R.style.Theme_Focus_Dialog)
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
        EditText input = new EditText(this);
        input.setHint("Tomorrow's #1 priority task...");
        LinearLayout box = new LinearLayout(this);
        int padH = getResources().getDimensionPixelSize(R.dimen.space_lg);
        int padV = getResources().getDimensionPixelSize(R.dimen.space_sm);
        box.setPadding(padH, padV, padH, padV / 2);
        box.addView(input);

        new AlertDialog.Builder(this, R.style.Theme_Focus_Dialog)
                .setTitle("Tomorrow's #1 Task")
                .setView(box)
                .setPositiveButton("Add", (d, w) -> {
                    String txt = input.getText().toString().trim();
                    if (!txt.isEmpty()) {
                        prefs.addTodo(txt);
                        renderReflectionCard();
                        populateMenuItems(countReadyPermissions());
                        Toast.makeText(this, "Added to Focus Tasks", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void populateMenuItems(int readyPerms) {
        containerGrid.removeAllViews();
        containerBlocking.removeAllViews();
        containerSystem.removeAllViews();

        PointsEngine.LevelInfo lvl = PointsEngine.getLevelInfo(prefs.getTotalPoints());
        int upcomingMeetings = 0;
        for (MeetingReminderItem m : prefs.getMeetingReminders()) {
            if (!m.isCompleted()) upcomingMeetings++;
        }

        // Core Tools & Productivity (unique icon per tile)
        containerGrid.addView(createTileRow(
                createTile(R.drawable.ic_bw_tasks, "Tasks", prefs.getTodoList().size() + " items",
                        () -> openTasksTab(0)),
                createTile(R.drawable.ic_bw_matrix, "Matrix", "Q1 – Q4",
                        () -> openTasksTab(1))
        ));
        containerGrid.addView(createTileRow(
                createTile(R.drawable.ic_bw_timetable, "Timetable", "Schedule",
                        () -> openTasksTab(2)),
                createTile(R.drawable.ic_clock, "Meetings", upcomingMeetings + " upcoming",
                        () -> startActivity(new Intent(this, MeetingRemindersActivity.class)))
        ));
        containerGrid.addView(createTileRow(
                createTile(R.drawable.ic_bw_journal, "Journal", prefs.getJournalNotes().size() + " entries",
                        () -> startActivity(new Intent(this, JournalNotesActivity.class))),
                createTile(R.drawable.ic_bw_trophy, "Points & Wins", "L" + lvl.level + " · " + lvl.totalPoints,
                        () -> startActivity(new Intent(this, AchievementsActivity.class)))
        ));
        containerGrid.addView(createTileRow(
                createTile(R.drawable.ic_bw_eye_off, "Hidden Apps", prefs.getHiddenApps().size() + " hidden",
                        () -> startActivity(new Intent(this, HiddenAppsActivity.class))),
                createTile(R.drawable.ic_bw_dashboard, "Dashboard", "Charts",
                        () -> startActivity(new Intent(this, DashboardActivity.class)))
        ));

        // Controls & Safety (settings directly under each feature icon)
        containerBlocking.addView(createMenuRow(
                R.drawable.ic_bw_block,
                "App Blocker & Schedules",
                "Block selected apps, daily limits & profiles",
                prefs.getBlockedApps().size() + " blocked",
                false,
                () -> startActivity(new Intent(this, BlockProfileActivity.class))
        ));
        containerBlocking.addView(createMenuRow(
                R.drawable.ic_web,
                "Blocked Sites",
                "Select sites (Instagram, Facebook, WhatsApp & custom)",
                prefs.getCustomBlockedDomains().size() + " sites",
                false,
                () -> startActivity(new Intent(this, BlockedSitesActivity.class))
        ));
        containerBlocking.addView(createMenuRow(
                R.drawable.ic_bw_shield,
                "18+ Safety & Private DNS",
                "Always-on adult filter, custom domains & rule packs",
                "ALWAYS ON",
                true,
                () -> openSettingsSection(SettingsActivity.SECTION_BLOCKING)
        ));
        containerBlocking.addView(createMenuRow(
                R.drawable.ic_hourglass,
                "Mindful Delay & Timers",
                "Choose delayed apps, time prompt & break reminder",
                prefs.getSelectedMindfulDelayApps().size() + " apps",
                false,
                () -> openSettingsSection(SettingsActivity.SECTION_SESSION)
        ));
        containerBlocking.addView(createMenuRow(
                R.drawable.ic_bw_moon,
                "Bedtime & Night DND",
                "Optional nighttime schedule & silent automation",
                (prefs.isBedtimeModeEnabled() || prefs.isDndAutomationEnabled()) ? "ON" : "OFF",
                prefs.isBedtimeModeEnabled() || prefs.isDndAutomationEnabled(),
                () -> openSettingsSection(SettingsActivity.SECTION_BEDTIME)
        ));
        containerBlocking.addView(createMenuRow(
                R.drawable.ic_bw_notif,
                "Notification Filter",
                "Hold noisy apps quietly in shade, allow calls",
                prefs.isNotificationFilterEnabled() ? "ON" : "OFF",
                prefs.isNotificationFilterEnabled(),
                () -> startActivity(new Intent(this, NotificationBlockActivity.class))
        ));
        containerBlocking.addView(createMenuRow(
                R.drawable.ic_bw_whatsapp,
                "WhatsApp Auto-Replier",
                "MCQ auto-reply for selected or all contacts",
                prefs.getWhatsAppReplyConfig().isEnabled() ? "ON" : "OFF",
                prefs.getWhatsAppReplyConfig().isEnabled(),
                () -> startActivity(new Intent(this, WhatsAppAutoReplyActivity.class))
        ));

        // Launcher, Display & System
        containerSystem.addView(createMenuRow(
                R.drawable.ic_bw_home_style,
                "Home & Appearance",
                "Alignment, clock, mantra, 3D brain & dark/light",
                "Style ›",
                false,
                () -> startActivity(new Intent(this, HomeCustomizationActivity.class))
        ));
        containerSystem.addView(createMenuRow(
                R.drawable.ic_touch,
                "Gestures (4 Swipes)",
                "Configure up, down, left → right & right → left",
                "Edit ›",
                false,
                () -> startActivity(new Intent(this, GestureSettingsActivity.class))
        ));
        containerSystem.addView(createMenuRow(
                R.drawable.ic_bar_chart,
                "Weekly Usage Report",
                "7-day screen time & focus breakdown",
                "View ›",
                false,
                () -> startActivity(new Intent(this, WeeklyReportActivity.class))
        ));
        containerSystem.addView(createMenuRow(
                R.drawable.ic_bw_check,
                "Permissions & Access",
                "Exact settings links & step-by-step paths",
                readyPerms + " / 7",
                readyPerms == 7,
                () -> openSettingsSection(SettingsActivity.SECTION_PERMS)
        ));
        containerSystem.addView(createMenuRow(
                R.drawable.ic_bw_backup,
                "Backup & Restore",
                "Export or import Journal, Notes, Tasks & rules",
                "JSON ›",
                false,
                () -> openSettingsSection(SettingsActivity.SECTION_BACKUP)
        ));
        containerSystem.addView(createMenuRow(
                R.drawable.ic_bw_settings,
                "All Settings & Advanced",
                "Dark/light switch, aliases, debug inspector & JSON rules",
                "Open ›",
                false,
                () -> openSettingsSection(null)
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
        tile.setBackgroundResource(R.drawable.bg_list_row_glass);
        tile.setPadding(dp(14), dp(12), dp(14), dp(12));
        tile.setClickable(true);
        tile.setFocusable(true);
        tile.setOnClickListener(v -> onClick.run());

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout iconBox = new LinearLayout(this);
        iconBox.setGravity(Gravity.CENTER);
        iconBox.setBackgroundResource(R.drawable.bg_time_pill_glass);
        iconBox.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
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
        badgeTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        badgeTv.setTextColor(colorSecondary);
        top.addView(badgeTv);
        tile.addView(top);

        TextView titleTv = new TextView(this);
        titleTv.setText(title);
        titleTv.setTextColor(colorPrimary);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        titleTv.getPaint().setFakeBoldText(true);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tLp.topMargin = dp(10);
        titleTv.setLayoutParams(tLp);
        tile.addView(titleTv);

        return tile;
    }

    private View createMenuRow(int iconRes,
                               String title,
                               String subtitle,
                               String status,
                               boolean highlightPill,
                               Runnable onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_list_row_glass);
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
        iconBox.setBackgroundResource(R.drawable.bg_time_pill_glass);
        iconBox.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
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
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        titleTv.getPaint().setFakeBoldText(true);
        textCol.addView(titleTv);

        TextView subTv = new TextView(this);
        subTv.setText(subtitle);
        subTv.setTextColor(colorSecondary);
        subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(2);
        subTv.setLayoutParams(sLp);
        textCol.addView(subTv);
        row.addView(textCol);

        TextView statusTv = new TextView(this);
        statusTv.setText(status);
        statusTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        statusTv.setPadding(dp(8), dp(4), dp(8), dp(4));
        if (highlightPill) {
            statusTv.setBackgroundResource(R.drawable.bg_chip_glass);
            statusTv.setSelected(true);
            statusTv.setTextColor(ContextCompat.getColorStateList(this, R.color.focus_chip_text));
        } else {
            statusTv.setTextColor(colorSecondary);
        }
        row.addView(statusTv);

        return row;
    }

    private void openTasksTab(int tabIndex) {
        Intent intent = new Intent(this, FocusTasksActivity.class);
        intent.putExtra("initial_tab", tabIndex);
        startActivity(intent);
    }

    private int countReadyPermissions() {
        int count = 0;
        if (isDefaultLauncher()) count++;
        if (FocusAccessibilityService.getInstance() != null) count++;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)) count++;
        if (UsageTrackerEngine.hasUsageAccessPermission(this)) count++;
        if (NotificationHelper.hasNotificationListenerPermission(this)) count++;
        if (AutomationManager.hasDndPermission(this)) count++;
        if (isIgnoringBatteryOptimizations()) count++;
        return count;
    }

    private boolean isDefaultLauncher() {
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_HOME);
        ResolveInfo resolve = getPackageManager().resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY);
        return resolve != null && getPackageName().equals(resolve.activityInfo.packageName);
    }

    private boolean isIgnoringBatteryOptimizations() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        }
        return true;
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
