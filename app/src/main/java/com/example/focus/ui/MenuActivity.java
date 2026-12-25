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
import com.example.focus.engine.UsageTrackerEngine;
import com.example.focus.service.FocusAccessibilityService;
import com.example.focus.util.NotificationHelper;
import com.example.focus.util.ThemeHelper;
import com.example.focus.util.WallpaperHelper;

/**
 * Clean, compartmentalised frosted glass Control Panel merging Focus Hub & Focus Settings.
 * Accessible solely from the Home screen gear icon.
 */
public class MenuActivity extends AppCompatActivity {

    private FocusPreferences prefs;
    private boolean isDarkMode;
    private int colorPrimary;
    private int colorSecondary;
    private int colorDivider;

    private LinearLayout containerGrid;
    private LinearLayout containerBlocking;
    private LinearLayout containerSystem;
    private TextView btnPermPill;
    private SwitchCompat switchYt;
    private SwitchCompat switchIg;
    private SwitchCompat switchWa;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        isDarkMode = prefs.isDarkMode();
        ThemeHelper.applyTheme(this, isDarkMode);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_menu);

        colorPrimary = resolveColor(android.R.attr.textColorPrimary, R.color.theme_text_dark);
        colorSecondary = resolveColor(android.R.attr.textColorSecondary, R.color.theme_subtext_dark);
        colorDivider = resolveColor(R.attr.focusDividerColor, R.color.theme_divider_dark);

        ImageView btnBack = findViewById(R.id.btn_menu_back);
        btnBack.setColorFilter(colorPrimary);
        btnBack.setOnClickListener(v -> finish());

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

        findViewById(R.id.chip_preset_normal).setOnClickListener(v -> selectPreset(FocusPresetEngine.PRESET_NORMAL));
        findViewById(R.id.chip_preset_study).setOnClickListener(v -> selectPreset(FocusPresetEngine.PRESET_STUDY));
        findViewById(R.id.chip_preset_deep).setOnClickListener(v -> selectPreset(FocusPresetEngine.PRESET_DEEP_WORK));
        findViewById(R.id.chip_preset_sleep).setOnClickListener(v -> selectPreset(FocusPresetEngine.PRESET_SLEEP));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isDarkMode != prefs.isDarkMode()) {
            recreate();
            return;
        }
        WallpaperHelper.applyToActivity(this, prefs, true);
        syncQuickSwitches();
        renderPresetStrip();
        int ready = countReadyPermissions();
        btnPermPill.setText(ready + "/7");
        populateCompartments(ready);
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
        populateCompartments(countReadyPermissions());
    }

    private void renderPresetStrip() {
        int active = prefs.getActiveFocusPreset();
        findViewById(R.id.chip_preset_normal).setSelected(active == FocusPresetEngine.PRESET_NORMAL);
        findViewById(R.id.chip_preset_study).setSelected(active == FocusPresetEngine.PRESET_STUDY);
        findViewById(R.id.chip_preset_deep).setSelected(active == FocusPresetEngine.PRESET_DEEP_WORK);
        findViewById(R.id.chip_preset_sleep).setSelected(active == FocusPresetEngine.PRESET_SLEEP);
    }

    private void populateCompartments(int readyPerms) {
        containerGrid.removeAllViews();
        containerBlocking.removeAllViews();
        containerSystem.removeAllViews();

        // 4x2 clean launcher-style icon grid (no nested borders, no clutter text)
        LinearLayout row1 = newGridRow();
        row1.addView(createToolIcon(R.drawable.ic_bw_tasks, "Tasks", () -> openTasksTab(0)));
        row1.addView(createToolIcon(R.drawable.ic_bw_matrix, "Matrix", () -> openTasksTab(1)));
        row1.addView(createToolIcon(R.drawable.ic_bw_timetable, "Schedule", () -> openTasksTab(2)));
        row1.addView(createToolIcon(R.drawable.ic_clock, "Meetings",
                () -> startActivity(new Intent(this, MeetingRemindersActivity.class))));
        containerGrid.addView(row1);

        LinearLayout row2 = newGridRow();
        row2.addView(createToolIcon(R.drawable.ic_bw_journal, "Journal",
                () -> startActivity(new Intent(this, JournalNotesActivity.class))));
        row2.addView(createToolIcon(R.drawable.ic_bw_trophy, "Points",
                () -> startActivity(new Intent(this, AchievementsActivity.class))));
        row2.addView(createToolIcon(R.drawable.ic_bw_eye_off, "Hidden",
                () -> startActivity(new Intent(this, HiddenAppsActivity.class))));
        row2.addView(createToolIcon(R.drawable.ic_bw_dashboard, "Stats",
                () -> startActivity(new Intent(this, DashboardActivity.class))));
        containerGrid.addView(row2);

        // Controls compartment (borderless rows + faint hairlines)
        addRow(containerBlocking, R.drawable.ic_bw_block, "Blocked Apps",
                String.valueOf(prefs.getBlockedApps().size()),
                () -> startActivity(new Intent(this, BlockProfileActivity.class)), true);
        addRow(containerBlocking, R.drawable.ic_web, "Blocked Sites",
                String.valueOf(prefs.getCustomBlockedDomains().size()),
                () -> startActivity(new Intent(this, BlockedSitesActivity.class)), true);
        addRow(containerBlocking, R.drawable.ic_bw_shield, "18+ Safety", "ON",
                () -> openSettingsSection(SettingsActivity.SECTION_BLOCKING), true);
        addRow(containerBlocking, R.drawable.ic_hourglass, "Mindful Delay",
                prefs.getSelectedMindfulDelayApps().size() > 0 ? String.valueOf(prefs.getSelectedMindfulDelayApps().size()) : "Off",
                () -> openSettingsSection(SettingsActivity.SECTION_SESSION), true);
        addRow(containerBlocking, R.drawable.ic_bw_notif, "Notifications",
                prefs.isNotificationFilterEnabled() ? "ON" : "Off",
                () -> startActivity(new Intent(this, NotificationBlockActivity.class)), true);
        addRow(containerBlocking, R.drawable.ic_bw_whatsapp, "WhatsApp Replier",
                prefs.getWhatsAppReplyConfig().isEnabled() ? "ON" : "Off",
                () -> startActivity(new Intent(this, WhatsAppAutoReplyActivity.class)), true);
        addRow(containerBlocking, R.drawable.ic_bw_moon, "Bedtime & DND",
                (prefs.isBedtimeModeEnabled() || prefs.isDndAutomationEnabled()) ? "ON" : "Off",
                () -> openSettingsSection(SettingsActivity.SECTION_BEDTIME), false);

        // System compartment
        String emergencyStatus = "Pause";
        if (prefs.isEmergencyExitActive()) {
            long rem = prefs.getEmergencyExitUntilMs() - System.currentTimeMillis();
            emergencyStatus = UsageTrackerEngine.formatCountdown(rem);
        }
        addRow(containerSystem, R.drawable.ic_bw_home_style, "Wallpaper & Home",
                WallpaperHelper.getWallpaperLabel(prefs.getWallpaperMode()),
                () -> startActivity(new Intent(this, HomeCustomizationActivity.class)), true);
        addRow(containerSystem, R.drawable.ic_touch, "Gestures", "",
                () -> startActivity(new Intent(this, GestureSettingsActivity.class)), true);
        addRow(containerSystem, R.drawable.ic_bar_chart, "Weekly Report", "",
                () -> startActivity(new Intent(this, WeeklyReportActivity.class)), true);
        addRow(containerSystem, R.drawable.ic_bw_journal, "Daily Reflection", "Log",
                () -> openReflectionJournal(), true);
        addRow(containerSystem, R.drawable.ic_bw_check, "Permissions", readyPerms + "/7",
                () -> openSettingsSection(SettingsActivity.SECTION_PERMS), true);
        addRow(containerSystem, R.drawable.ic_bw_backup, "Backup", "",
                () -> openSettingsSection(SettingsActivity.SECTION_BACKUP), true);
        addRow(containerSystem, R.drawable.ic_pause, "Emergency Exit", emergencyStatus,
                this::onEmergencyExitClicked, true);
        addRow(containerSystem, R.drawable.ic_bw_settings, "Advanced", "",
                () -> openSettingsSection(null), false);
    }

    private LinearLayout newGridRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        row.setLayoutParams(lp);
        return row;
    }

    private View createToolIcon(int iconRes, String label, Runnable onClick) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setBackgroundResource(R.drawable.bg_glass_row_press);
        item.setPadding(dp(4), dp(10), dp(4), dp(10));
        item.setClickable(true);
        item.setFocusable(true);
        item.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        item.setOnClickListener(v -> onClick.run());

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(colorPrimary);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(24), dp(24)));
        item.addView(icon);

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(colorPrimary);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tLp.topMargin = dp(6);
        tv.setLayoutParams(tLp);
        item.addView(tv);
        return item;
    }

    private void addRow(LinearLayout parent,
                        int iconRes,
                        String title,
                        String value,
                        Runnable onClick,
                        boolean addDivider) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_glass_row_press);
        row.setPadding(dp(4), dp(13), dp(4), dp(13));
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> onClick.run());

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(colorPrimary);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(20), dp(20)));
        row.addView(icon);

        TextView titleTv = new TextView(this);
        titleTv.setText(title);
        titleTv.setTextColor(colorPrimary);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tLp.setMarginStart(dp(14));
        titleTv.setLayoutParams(tLp);
        row.addView(titleTv);

        if (value != null && !value.isEmpty()) {
            TextView valTv = new TextView(this);
            valTv.setText(value);
            valTv.setTextColor(colorSecondary);
            valTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            valTv.setPadding(0, 0, dp(8), 0);
            row.addView(valTv);
        }

        TextView chevron = new TextView(this);
        chevron.setText("›");
        chevron.setTextColor(colorSecondary);
        chevron.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        row.addView(chevron);

        parent.addView(row);

        if (addDivider) {
            View div = new View(this);
            div.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
            div.setBackgroundColor(colorDivider);
            parent.addView(div);
        }
    }

    private void openReflectionJournal() {
        DailyReflectionEngine.ReflectionSummary s = DailyReflectionEngine.buildToday(this, prefs);
        Intent intent = new Intent(this, JournalNotesActivity.class);
        intent.putExtra(JournalNotesActivity.EXTRA_INITIAL_TAB, 0);
        intent.putExtra(JournalNotesActivity.EXTRA_DRAFT_TITLE, "Evening Reflection · " + s.dateKey);
        intent.putExtra(JournalNotesActivity.EXTRA_DRAFT_BODY, s.buildJournalDraftBody());
        startActivity(intent);
    }

    private void onEmergencyExitClicked() {
        if (prefs.isEmergencyExitActive()) {
            prefs.clearEmergencyExit();
            FocusAccessibilityService svc = FocusAccessibilityService.getInstance();
            if (svc != null) svc.refreshOverlayState();
            populateCompartments(countReadyPermissions());
            Toast.makeText(this, "Focus resumed", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] options = {"5 minutes", "10 minutes", "15 minutes"};
        int[] minutes = {5, 10, 15};
        new AlertDialog.Builder(this, R.style.Theme_Focus_Dialog)
                .setTitle("Emergency Exit")
                .setItems(options, (d, which) -> {
                    prefs.startEmergencyExit(minutes[which]);
                    FocusAccessibilityService svc = FocusAccessibilityService.getInstance();
                    if (svc != null) svc.refreshOverlayState();
                    populateCompartments(countReadyPermissions());
                })
                .setNegativeButton("Cancel", null)
                .show();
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
