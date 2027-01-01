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
import com.example.focus.engine.HabitTrackerEngine;
import com.example.focus.engine.PointsEngine;
import com.example.focus.engine.SubscriptionEngine;
import com.example.focus.engine.UsageTrackerEngine;
import com.example.focus.model.ChatConversation;
import com.example.focus.model.HabitItem;
import com.example.focus.model.MeetingReminderItem;
import com.example.focus.service.FocusAccessibilityService;
import com.example.focus.util.NotificationHelper;
import com.example.focus.util.ThemeHelper;
import com.example.focus.util.WallpaperHelper;

/**
 * Simplified 4-tab Focus Control panel (Today · Block · Insights · Settings).
 * Flat layout using layout_base_page.xml, spacing, and hairline dividers.
 * Zero functionality removed — every tool and rule stays one clear tap away.
 */
public class MenuActivity extends AppCompatActivity {

    public static final int TAB_TODAY = 0;
    public static final int TAB_BLOCK = 1;
    public static final int TAB_INSIGHTS = 2;
    public static final int TAB_SETTINGS = 3;

    private static final String STATE_TAB = "active_ctrl_tab";

    private FocusPreferences prefs;
    private boolean isDarkMode;
    private int activeTab = TAB_TODAY;
    private int colorPrimary;
    private int colorSecondary;
    private int colorDivider;

    private PageLayoutHelper page;
    private View sectionModes;
    private View sectionFeeds;
    private LinearLayout containerRows;
    private SwitchCompat switchYt;
    private SwitchCompat switchIg;
    private SwitchCompat switchWa;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        isDarkMode = prefs.isDarkMode();
        ThemeHelper.applyTheme(this, isDarkMode);
        super.onCreate(savedInstanceState);

        if (savedInstanceState != null) {
            activeTab = savedInstanceState.getInt(STATE_TAB, TAB_TODAY);
        }

        page = PageLayoutHelper.bind(
                this,
                R.layout.activity_menu,
                "Focus Control",
                null,
                v -> openSettingsSection(SettingsActivity.SECTION_PERMS)
        );

        colorPrimary = resolveColor(android.R.attr.textColorPrimary, R.color.theme_text_dark);
        colorSecondary = resolveColor(android.R.attr.textColorSecondary, R.color.theme_subtext_dark);
        colorDivider = resolveColor(R.attr.focusDividerColor, R.color.theme_divider_dark);

        sectionModes = findViewById(R.id.section_ctrl_modes);
        sectionFeeds = findViewById(R.id.section_ctrl_feeds);
        containerRows = findViewById(R.id.container_ctrl_rows);

        switchYt = findViewById(R.id.switch_menu_yt);
        switchIg = findViewById(R.id.switch_menu_ig);
        switchWa = findViewById(R.id.switch_menu_wa);
        switchYt.setOnCheckedChangeListener((b, checked) -> prefs.setBlockYouTubeShortsEnabled(checked));
        switchIg.setOnCheckedChangeListener((b, checked) -> prefs.setBlockInstagramReelsEnabled(checked));
        switchWa.setOnCheckedChangeListener((b, checked) -> prefs.setBlockWhatsAppStatusEnabled(checked));

        findViewById(R.id.tab_ctrl_today).setOnClickListener(v -> switchTab(TAB_TODAY));
        findViewById(R.id.tab_ctrl_block).setOnClickListener(v -> switchTab(TAB_BLOCK));
        findViewById(R.id.tab_ctrl_insights).setOnClickListener(v -> switchTab(TAB_INSIGHTS));
        findViewById(R.id.tab_ctrl_settings).setOnClickListener(v -> switchTab(TAB_SETTINGS));

        findViewById(R.id.chip_preset_normal).setOnClickListener(v -> selectPreset(FocusPresetEngine.PRESET_NORMAL));
        findViewById(R.id.chip_preset_study).setOnClickListener(v -> selectPreset(FocusPresetEngine.PRESET_STUDY));
        findViewById(R.id.chip_preset_deep).setOnClickListener(v -> selectPreset(FocusPresetEngine.PRESET_DEEP_WORK));
        findViewById(R.id.chip_preset_sleep).setOnClickListener(v -> selectPreset(FocusPresetEngine.PRESET_SLEEP));
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_TAB, activeTab);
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
        updateRequiredSetupBadge();
        renderActiveTab();
    }

    private void switchTab(int tab) {
        activeTab = tab;
        renderActiveTab();
    }

    private void updateRequiredSetupBadge() {
        int req = countRequiredPermissions();
        if (req < 2) {
            page.setActionText("Setup " + req + "/2");
        } else {
            page.setActionText(null);
        }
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
        renderActiveTab();
    }

    private void renderPresetStrip() {
        int active = prefs.getActiveFocusPreset();
        findViewById(R.id.chip_preset_normal).setSelected(active == FocusPresetEngine.PRESET_NORMAL);
        findViewById(R.id.chip_preset_study).setSelected(active == FocusPresetEngine.PRESET_STUDY);
        findViewById(R.id.chip_preset_deep).setSelected(active == FocusPresetEngine.PRESET_DEEP_WORK);
        findViewById(R.id.chip_preset_sleep).setSelected(active == FocusPresetEngine.PRESET_SLEEP);
    }

    private void renderActiveTab() {
        findViewById(R.id.tab_ctrl_today).setSelected(activeTab == TAB_TODAY);
        findViewById(R.id.tab_ctrl_block).setSelected(activeTab == TAB_BLOCK);
        findViewById(R.id.tab_ctrl_insights).setSelected(activeTab == TAB_INSIGHTS);
        findViewById(R.id.tab_ctrl_settings).setSelected(activeTab == TAB_SETTINGS);

        sectionModes.setVisibility(activeTab == TAB_TODAY ? View.VISIBLE : View.GONE);
        sectionFeeds.setVisibility(activeTab == TAB_BLOCK ? View.VISIBLE : View.GONE);
        containerRows.removeAllViews();

        if (activeTab == TAB_TODAY) {
            addSectionLabel("DAILY TOOLS");
            addRow(R.drawable.ic_bw_tasks, "Tasks & Timer",
                    prefs.getTodoList().size() + " items",
                    () -> openTasksTab(0), true);
            String todayKey = HabitTrackerEngine.dayKey(System.currentTimeMillis());
            int habitDue = 0;
            int habitDone = 0;
            for (HabitItem h : prefs.getHabits()) {
                if (HabitTrackerEngine.isScheduledOn(h, todayKey)) {
                    habitDue++;
                    if (h.isCompletedOn(todayKey)) habitDone++;
                }
            }
            addRow(R.drawable.ic_bw_check, "Habits & Goals",
                    habitDue > 0 ? habitDone + "/" + habitDue + " today" : "",
                    () -> startActivity(new Intent(this, HabitTrackerActivity.class)), true);
            addRow(R.drawable.ic_bw_matrix, "Priorities",
                    "Q1 – Q4",
                    () -> openTasksTab(1), true);
            addRow(R.drawable.ic_bw_timetable, "Daily Schedule",
                    "",
                    () -> openTasksTab(2), true);

            int upcomingMeetings = 0;
            for (MeetingReminderItem m : prefs.getMeetingReminders()) {
                if (!m.isCompleted()) upcomingMeetings++;
            }
            addRow(R.drawable.ic_clock, "Meetings",
                    upcomingMeetings > 0 ? upcomingMeetings + " upcoming" : "",
                    () -> startActivity(new Intent(this, MeetingRemindersActivity.class)), true);
            addRow(R.drawable.ic_bw_journal, "Journal & Notes",
                    prefs.getJournalNotes().size() > 0 ? String.valueOf(prefs.getJournalNotes().size()) : "",
                    () -> startActivity(new Intent(this, JournalNotesActivity.class)), true);
            addRow(R.drawable.ic_bw_journal, "Evening Reflection",
                    "Write",
                    this::openReflectionJournal, false);

            addSectionLabel("CALM & SCIENTIFIC METHODS");
            addRow(R.drawable.ic_bw_moon, "Meditation Guides",
                    "Trataka · Kundalini · 7",
                    () -> {
                        Intent intent = new Intent(this, MindMethodsActivity.class);
                        intent.putExtra(MindMethodsActivity.EXTRA_INITIAL_TAB, MindMethodsActivity.TAB_MEDITATION);
                        startActivity(intent);
                    }, true);
            addRow(R.drawable.ic_hourglass, "Guided Breathing",
                    "Voice & wave",
                    () -> startActivity(new Intent(this, BreathingExerciseActivity.class)), true);
            addRow(R.drawable.ic_bw_moon, "Frequencies & Sounds",
                    "40 Hz · 6 Hz · 432 Hz",
                    () -> startActivity(new Intent(this, SoundsActivity.class)), true);
            addRow(R.drawable.ic_bw_dashboard, "Scientific Methods",
                    "10 tools",
                    () -> {
                        Intent intent = new Intent(this, MindMethodsActivity.class);
                        intent.putExtra(MindMethodsActivity.EXTRA_INITIAL_TAB, MindMethodsActivity.TAB_METHODS);
                        startActivity(intent);
                    }, false);

            addSectionLabel("COMMUNITY");
            addRow(R.drawable.ic_bw_trophy, "Profiles & Top Scorers",
                    "Goals · Email lookup",
                    () -> startActivity(new Intent(this, CommunityProfileActivity.class)), true);
            int incomingReqs = 0;
            for (ChatConversation c : prefs.getChatConversations()) {
                if (c.isIncomingPending()) incomingReqs++;
            }
            addRow(R.drawable.ic_message, "Messages (Permission Only)",
                    incomingReqs > 0 ? incomingReqs + " pending"
                            : (prefs.isAllowChatRequests() ? "Open" : "Off"),
                    () -> startActivity(new Intent(this, ChatActivity.class)), false);

        } else if (activeTab == TAB_BLOCK) {
            addSectionLabel("APPS & SITES");
            int blockedCount = prefs.getBlockedApps().size();
            int pausedCount = prefs.getSelectedMindfulDelayApps().size();
            String appSummary = blockedCount + " blocked";
            if (pausedCount > 0) appSummary += " · " + pausedCount + " paused";
            addRow(R.drawable.ic_bw_block, "Manage Apps",
                    appSummary,
                    () -> startActivity(new Intent(this, AppControlsActivity.class)), true);
            int whitelistCount = prefs.getProductiveApps().size();
            addRow(R.drawable.ic_bw_check, "Study & Reading Whitelist",
                    whitelistCount > 0 ? whitelistCount + " apps" : "None added",
                    () -> {
                        Intent intent = new Intent(this, AppControlsActivity.class);
                        intent.putExtra(AppControlsActivity.EXTRA_INITIAL_FILTER, AppControlsActivity.FILTER_STUDY);
                        startActivity(intent);
                    }, true);
            addRow(R.drawable.ic_web, "Blocked Websites",
                    String.valueOf(prefs.getCustomBlockedDomains().size()),
                    () -> startActivity(new Intent(this, BlockedSitesActivity.class)), true);
            addRow(R.drawable.ic_bw_shield, "18+ Safety",
                    "Always On",
                    () -> openSettingsSection(SettingsActivity.SECTION_BLOCKING), true);

            addSectionLabel("MESSAGES & RULES");
            addRow(R.drawable.ic_bw_notif, "Notification Filter",
                    prefs.isNotificationFilterEnabled() ? "On" : "Off",
                    () -> startActivity(new Intent(this, NotificationBlockActivity.class)), true);
            addRow(R.drawable.ic_bw_whatsapp, "WhatsApp Auto-Reply",
                    prefs.getWhatsAppReplyConfig().isEnabled() ? "On" : "Off",
                    () -> startActivity(new Intent(this, WhatsAppAutoReplyActivity.class)), true);
            addRow(R.drawable.ic_lock, "Schedules & Rules",
                    String.valueOf(prefs.getBlockProfiles().size()),
                    () -> startActivity(new Intent(this, BlockProfileActivity.class)), true);

            String pauseLabel = "5–15 min";
            if (prefs.isEmergencyExitActive()) {
                long rem = prefs.getEmergencyExitUntilMs() - System.currentTimeMillis();
                pauseLabel = UsageTrackerEngine.formatCountdown(rem);
            }
            addRow(R.drawable.ic_pause, "Pause Focus",
                    pauseLabel,
                    this::onEmergencyExitClicked, false);

        } else if (activeTab == TAB_INSIGHTS) {
            addSectionLabel("PROGRESS");
            addRow(R.drawable.ic_bw_dashboard, "Today's Summary",
                    "Charts",
                    () -> startActivity(new Intent(this, DashboardActivity.class)), true);
            addRow(R.drawable.ic_bar_chart, "Weekly Report",
                    "7 days",
                    () -> startActivity(new Intent(this, WeeklyReportActivity.class)), true);
            addRow(R.drawable.ic_bw_check, "Habit Report",
                    prefs.getHabits().size() > 0 ? prefs.getHabits().size() + " tracked" : "Start",
                    () -> {
                        Intent intent = new Intent(this, HabitTrackerActivity.class);
                        intent.putExtra(HabitTrackerActivity.EXTRA_INITIAL_TAB, HabitTrackerActivity.TAB_REPORT);
                        startActivity(intent);
                    }, true);
            PointsEngine.LevelInfo lvl = PointsEngine.getLevelInfo(prefs.getTotalPoints());
            addRow(R.drawable.ic_bw_trophy, "Points & Wins",
                    "Level " + lvl.level + " · " + lvl.totalPoints,
                    () -> startActivity(new Intent(this, AchievementsActivity.class)), true);
            addRow(R.drawable.ic_hourglass, "7-Day Experiments",
                    !prefs.getActiveExperimentJson().isEmpty() ? "Running" : "Start",
                    () -> startActivity(new Intent(this, SelfExperimentActivity.class)), false);

        } else {
            addSectionLabel("ACCOUNT");
            SubscriptionEngine.SubscriptionState sub = prefs.getSubscriptionState();
            String subValue = sub.isActive(System.currentTimeMillis())
                    ? "Paid · " + sub.getDisplayHandle()
                    : "Free · Upgrade";
            addRow(R.drawable.ic_bw_trophy, "Subscription & Username",
                    subValue,
                    () -> startActivity(new Intent(this, SubscriptionActivity.class)), false);

            addSectionLabel("SETUP & APPEARANCE");
            int req = countRequiredPermissions();
            int all = countReadyPermissions();
            addRow(R.drawable.ic_bw_check, "Setup & Permissions",
                    req < 2 ? "Required " + req + "/2" : all + "/7 ready",
                    () -> openSettingsSection(SettingsActivity.SECTION_PERMS), true);
            addRow(R.drawable.ic_bw_home_style, "Appearance & Wallpaper",
                    WallpaperHelper.getWallpaperLabel(prefs.getWallpaperMode()),
                    () -> startActivity(new Intent(this, HomeCustomizationActivity.class)), true);
            addRow(R.drawable.ic_touch, "Gestures",
                    "4 swipes",
                    () -> startActivity(new Intent(this, GestureSettingsActivity.class)), true);

            addSectionLabel("PREFERENCES");
            addRow(R.drawable.ic_hourglass, "Pause & Timers",
                    prefs.isGlobalMindfulDelayEnabled() ? "All apps" : "Selected",
                    () -> openSettingsSection(SettingsActivity.SECTION_SESSION), true);
            addRow(R.drawable.ic_bw_moon, "Bedtime & Silent Hours",
                    (prefs.isBedtimeModeEnabled() || prefs.isDndAutomationEnabled()) ? "On" : "Off",
                    () -> openSettingsSection(SettingsActivity.SECTION_BEDTIME), true);
            addRow(R.drawable.ic_bw_eye_off, "Hidden Apps",
                    String.valueOf(prefs.getHiddenApps().size()),
                    () -> startActivity(new Intent(this, HiddenAppsActivity.class)), true);
            addRow(R.drawable.ic_bw_backup, "Backup & Restore",
                    "JSON",
                    () -> openSettingsSection(SettingsActivity.SECTION_BACKUP), true);
            addRow(R.drawable.ic_bw_settings, "Advanced",
                    "Developer tools",
                    () -> openSettingsSection(SettingsActivity.SECTION_ADVANCED), false);
        }
    }

    private void addSectionLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextAppearance(this, R.style.TextAppearance_Focus_SectionLabel);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dimenPx(R.dimen.section_gap_top);
        lp.bottomMargin = dimenPx(R.dimen.section_gap_bottom);
        tv.setLayoutParams(lp);
        containerRows.addView(tv);
    }

    private void addRow(int iconRes,
                        String title,
                        String value,
                        Runnable onClick,
                        boolean addDivider) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_flat_row_press);
        row.setMinimumHeight(dimenPx(R.dimen.row_min_height));
        int padV = dimenPx(R.dimen.row_padding_v);
        row.setPadding(0, padV, 0, padV);
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> onClick.run());

        int iconSize = dimenPx(R.dimen.icon_sm);
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(colorPrimary);
        icon.setLayoutParams(new LinearLayout.LayoutParams(iconSize, iconSize));
        row.addView(icon);

        TextView titleTv = new TextView(this);
        titleTv.setText(title);
        titleTv.setTextColor(colorPrimary);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tLp.setMarginStart(dimenPx(R.dimen.space_md));
        titleTv.setLayoutParams(tLp);
        row.addView(titleTv);

        if (value != null && !value.isEmpty()) {
            TextView valTv = new TextView(this);
            valTv.setText(value);
            valTv.setTextColor(colorSecondary);
            valTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
            valTv.setPadding(0, 0, dimenPx(R.dimen.space_xs), 0);
            row.addView(valTv);
        }

        TextView chevron = new TextView(this);
        chevron.setText("›");
        chevron.setTextColor(colorSecondary);
        chevron.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_title_lg));
        row.addView(chevron);

        containerRows.addView(row);

        if (addDivider) {
            View div = new View(this);
            div.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dimenPx(R.dimen.divider_thickness)));
            div.setBackgroundColor(colorDivider);
            containerRows.addView(div);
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
            renderActiveTab();
            Toast.makeText(this, "Focus resumed", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] options = {"Pause for 5 minutes", "Pause for 10 minutes", "Pause for 15 minutes"};
        int[] minutes = {5, 10, 15};
        new AlertDialog.Builder(this, R.style.Theme_Focus_Dialog)
                .setTitle("Pause Focus")
                .setItems(options, (d, which) -> {
                    int mins = minutes[which];
                    String[] reasons = {"Work", "Call", "OTP", "Slipped", "Skip tag"};
                    new AlertDialog.Builder(this, R.style.Theme_Focus_Dialog)
                            .setTitle("Quick reason (optional)")
                            .setItems(reasons, (d2, rIdx) -> {
                                if (rIdx < 4) {
                                    prefs.recordEmergencyExitReason(mins, reasons[rIdx], System.currentTimeMillis());
                                }
                                prefs.startEmergencyExit(mins);
                                FocusAccessibilityService svc = FocusAccessibilityService.getInstance();
                                if (svc != null) svc.refreshOverlayState();
                                renderActiveTab();
                            })
                            .setOnCancelListener(c -> {
                                prefs.startEmergencyExit(mins);
                                FocusAccessibilityService svc = FocusAccessibilityService.getInstance();
                                if (svc != null) svc.refreshOverlayState();
                                renderActiveTab();
                            })
                            .show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void openTasksTab(int tabIndex) {
        Intent intent = new Intent(this, FocusTasksActivity.class);
        intent.putExtra("initial_tab", tabIndex);
        startActivity(intent);
    }

    private int countRequiredPermissions() {
        int count = 0;
        if (isDefaultLauncher()) count++;
        if (FocusAccessibilityService.getInstance() != null) count++;
        return count;
    }

    private int countReadyPermissions() {
        int count = countRequiredPermissions();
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
