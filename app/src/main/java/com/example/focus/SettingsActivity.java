package com.example.focus;

import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.app.role.RoleManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

import com.example.focus.automation.AutomationManager;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.BlocklistUpdateEngine;
import com.example.focus.engine.FocusBackupEngine;
import com.example.focus.engine.RuleModel;
import com.example.focus.engine.ScheduleBlock;
import com.example.focus.engine.UsageTrackerEngine;
import com.example.focus.model.AppItem;
import com.example.focus.model.AppUsageStat;
import com.example.focus.model.NotificationDigestItem;
import com.example.focus.model.TodoItem;
import com.example.focus.service.FocusAccessibilityService;
import com.example.focus.ui.AchievementsActivity;
import com.example.focus.ui.BlockProfileActivity;
import com.example.focus.ui.BlockedInterceptActivity;
import com.example.focus.ui.BlockedSitesActivity;
import com.example.focus.ui.DashboardActivity;
import com.example.focus.ui.FocusTasksActivity;
import com.example.focus.ui.GestureSettingsActivity;
import com.example.focus.ui.HiddenAppsActivity;
import com.example.focus.ui.HomeCustomizationActivity;
import com.example.focus.ui.JournalNotesActivity;
import com.example.focus.ui.MeetingRemindersActivity;
import com.example.focus.ui.NotificationBlockActivity;
import com.example.focus.ui.WeeklyReportActivity;
import com.example.focus.ui.WhatsAppAutoReplyActivity;
import com.example.focus.util.AppExecutors;
import com.example.focus.util.AppHelper;
import com.example.focus.util.NotificationHelper;
import com.example.focus.util.PrivateDnsHelper;
import com.example.focus.util.ThemeHelper;
import com.example.focus.util.WallpaperHelper;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class SettingsActivity extends AppCompatActivity {

    public static final String EXTRA_SECTION = "extra_settings_section";
    public static final String SECTION_PERMS = "perms";
    public static final String SECTION_HOME = "home";
    public static final String SECTION_BLOCKING = "blocking";
    public static final String SECTION_SESSION = "session";
    public static final String SECTION_BEDTIME = "bedtime";
    public static final String SECTION_NOTIFS = "notifs";
    public static final String SECTION_BACKUP = "backup";
    public static final String SECTION_ADVANCED = "advanced";

    private FocusPreferences prefs;

    private final ActivityResultLauncher<Intent> exportBackupLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                Intent data = result.getData();
                if (result.getResultCode() != RESULT_OK || data == null || data.getData() == null) return;
                Uri uri = data.getData();
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    String json = FocusBackupEngine.exportToJson(prefs, System.currentTimeMillis());
                    if (os != null) {
                        os.write(json.getBytes(StandardCharsets.UTF_8));
                        os.flush();
                    }
                    Toast.makeText(this, "Backup exported successfully", Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    Toast.makeText(this, "Export failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            });

    private final ActivityResultLauncher<Intent> importBackupLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                Intent data = result.getData();
                if (result.getResultCode() != RESULT_OK || data == null || data.getData() == null) return;
                Uri uri = data.getData();
                try {
                    String json = readTextFromUri(uri);
                    new AlertDialog.Builder(this, getDialogTheme())
                            .setTitle("Import Backup")
                            .setMessage("Merge with existing entries or replace Journal/Notes/Tasks/Profiles?\n(18+ safety blocks are always additive.)")
                            .setPositiveButton("Merge", (d, w) -> {
                                FocusBackupEngine.ImportResult res = FocusBackupEngine.applyBackup(prefs, json, false);
                                Toast.makeText(this, res.message, Toast.LENGTH_LONG).show();
                                if (res.success) recreate();
                            })
                            .setNeutralButton("Replace", (d, w) -> {
                                FocusBackupEngine.ImportResult res = FocusBackupEngine.applyBackup(prefs, json, true);
                                Toast.makeText(this, res.message, Toast.LENGTH_LONG).show();
                                if (res.success) recreate();
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                } catch (Exception e) {
                    Toast.makeText(this, "Could not read backup: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            });

    private final ActivityResultLauncher<Intent> importRulePackLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                Intent data = result.getData();
                if (result.getResultCode() != RESULT_OK || data == null || data.getData() == null) return;
                Uri uri = data.getData();
                try {
                    String json = readTextFromUri(uri);
                    BlocklistUpdateEngine.UpdateResult res =
                            BlocklistUpdateEngine.applyRulePackJson(prefs, json, prefs.getBlocklistPinnedSha256());
                    updateBlocklistPackStatus();
                    Toast.makeText(this, res.message, Toast.LENGTH_LONG).show();
                } catch (Exception e) {
                    Toast.makeText(this, "Could not read rule pack: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            });

    private boolean isDarkMode;
    private int colorBg;
    private int colorCard;
    private int colorPrimary;
    private int colorMuted;
    private int colorDivider;
    private final Map<String, String> appNameMap = new HashMap<>();
    private List<AppItem> installedApps = new ArrayList<>();

    // Header & Counts
    private TextView tvPermPill;
    private TextView tvHiddenCount;
    private TextView tvMindfulAppsCount;

    // Permissions
    private TextView statusLauncher;
    private TextView statusAccessibility;
    private TextView statusOverlay;
    private TextView statusUsage;
    private TextView statusNotif;
    private TextView statusDnd;
    private TextView statusBattery;
    private TextView tickLauncher;
    private TextView tickAccessibility;
    private TextView tickOverlay;
    private TextView tickUsage;
    private TextView tickNotif;
    private TextView tickDnd;
    private TextView tickBattery;
    private TextView tickPrivateDns;

    // Home & Appearance
    private SwitchCompat switchDarkMode;
    private SwitchCompat switchAutoLaunch;

    // Blocker
    private SwitchCompat switchBlocker;
    private SwitchCompat switchBlockYt;
    private SwitchCompat switchBlockIg;
    private SwitchCompat switchBlockWa;
    private SwitchCompat switchBlockerDebug;
    private TextView statusPrivateDns;
    private TextView statusBlocklistPack;

    // Bedtime & Daily Rhythm
    private SwitchCompat switchBedtime;
    private TextView textBedtimeStart;
    private TextView textBedtimeEnd;
    private SwitchCompat switchBedtimeWindDown;
    private SwitchCompat switchMorningAnchor;
    private TextView textMorningAnchorStart;

    // Mindfulness Continuous Timer
    private SwitchCompat switchMindfulness;
    private TextView textMindfulnessDuration;

    // Mindful Delay & App Session Timer
    private SwitchCompat switchGlobalMindfulDelay;
    private TextView textDefaultMindfulDelay;
    private SwitchCompat switchAppTimePrompt;
    private TextView textTimeExpiredAction;
    private SwitchCompat switchDisplayClockOverlay;
    private SwitchCompat switchHapticBreathing;

    // Notifications
    private SwitchCompat switchNotifFilter;
    private TextView textNotifMode;

    // DND
    private SwitchCompat switchDnd;
    private TextView textDndStart;
    private TextView textDndEnd;

    private boolean isScreenTimeSortLowToHigh = false;

    private int getDialogTheme() {
        return prefs != null && prefs.isDarkMode()
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        isDarkMode = prefs.isDarkMode();
        ThemeHelper.applyTheme(this, isDarkMode);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        colorBg = isDarkMode ? Color.BLACK : Color.WHITE;
        colorCard = isDarkMode ? 0xFF0E0E0E : 0xFFF6F6F6;
        colorPrimary = isDarkMode ? Color.WHITE : 0xFF111111;
        colorMuted = isDarkMode ? 0xFF999999 : 0xFF666666;
        colorDivider = isDarkMode ? 0xFF2E2E2E : 0xFFDCDCDC;

        loadAppList();
        initViews();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isDarkMode != prefs.isDarkMode()) {
            recreate();
            return;
        }
        WallpaperHelper.applyToActivity(this, prefs, true);
        updatePermissionStatuses();
        updatePrivateDnsStatus();
        updateBlocklistPackStatus();
        updateHiddenCountLabel();
        updateNotifModeLabel();
        updateBedtimeLabels();
        updateMindfulnessLabel();
        updateMindfulSessionLabels();
        updateDndTimeLabels();
    }

    private void loadAppList() {
        installedApps = AppHelper.getInstalledApps(this, prefs);
        appNameMap.clear();
        for (AppItem app : installedApps) {
            appNameMap.put(app.getPackageName(), app.getDisplayLabel());
        }
    }

    private String getAppLabel(String packageName) {
        String label = appNameMap.get(packageName);
        return label != null ? label : packageName;
    }

    private void initViews() {
        findViewById(R.id.btn_settings_back).setOnClickListener(v -> finish());
        tvPermPill = findViewById(R.id.tv_settings_perm_pill);
        tvHiddenCount = findViewById(R.id.tv_settings_hidden_count);
        tvMindfulAppsCount = findViewById(R.id.tv_settings_mindful_apps_count);

        // 1. Permissions
        statusLauncher = findViewById(R.id.status_perm_launcher);
        statusAccessibility = findViewById(R.id.status_perm_accessibility);
        statusOverlay = findViewById(R.id.status_perm_overlay);
        statusUsage = findViewById(R.id.status_perm_usage);
        statusNotif = findViewById(R.id.status_perm_notif);
        statusDnd = findViewById(R.id.status_perm_dnd);
        statusBattery = findViewById(R.id.status_perm_battery);
        tickLauncher = findViewById(R.id.tick_perm_launcher);
        tickAccessibility = findViewById(R.id.tick_perm_accessibility);
        tickOverlay = findViewById(R.id.tick_perm_overlay);
        tickUsage = findViewById(R.id.tick_perm_usage);
        tickNotif = findViewById(R.id.tick_perm_notif);
        tickDnd = findViewById(R.id.tick_perm_dnd);
        tickBattery = findViewById(R.id.tick_perm_battery);
        tickPrivateDns = findViewById(R.id.tick_private_dns);

        findViewById(R.id.btn_perm_launcher).setOnClickListener(v -> requestDefaultLauncher());
        findViewById(R.id.btn_perm_accessibility).setOnClickListener(v -> openAccessibilitySettingsExact());
        findViewById(R.id.btn_perm_overlay).setOnClickListener(v -> requestOverlayPermission());
        findViewById(R.id.btn_perm_usage).setOnClickListener(v -> openUsageAccessSettingsExact());
        findViewById(R.id.btn_perm_notif).setOnClickListener(v -> {
            Toast.makeText(this, "Turn ON 'Focus' under Notification access", Toast.LENGTH_LONG).show();
            NotificationHelper.openNotificationListenerSettings(this);
        });
        findViewById(R.id.btn_perm_dnd).setOnClickListener(v -> {
            Toast.makeText(this, "Find 'Focus' → Allow Do Not Disturb access", Toast.LENGTH_LONG).show();
            AutomationManager.openDndSettings(this);
        });
        findViewById(R.id.btn_perm_battery).setOnClickListener(v -> requestIgnoreBatteryOptimization());

        // 2. Home Screen & Appearance
        switchDarkMode = findViewById(R.id.switch_dark_mode);
        switchDarkMode.setChecked(prefs.isDarkMode());
        switchDarkMode.setOnCheckedChangeListener((btn, isChecked) -> {
            prefs.setDarkMode(isChecked);
            recreate();
        });

        switchAutoLaunch = findViewById(R.id.switch_auto_launch);
        switchAutoLaunch.setChecked(prefs.isAutoLaunchSingle());
        switchAutoLaunch.setOnCheckedChangeListener((btn, isChecked) -> prefs.setAutoLaunchSingle(isChecked));

        findViewById(R.id.btn_open_home_customization).setOnClickListener(v ->
                startActivity(new Intent(SettingsActivity.this, HomeCustomizationActivity.class)));
        findViewById(R.id.btn_open_gesture_settings).setOnClickListener(v ->
                startActivity(new Intent(SettingsActivity.this, GestureSettingsActivity.class)));
        findViewById(R.id.btn_open_meetings).setOnClickListener(v ->
                startActivity(new Intent(SettingsActivity.this, MeetingRemindersActivity.class)));
        findViewById(R.id.btn_manage_favorites).setOnClickListener(v -> showManageFavoritesDialog());
        findViewById(R.id.btn_manage_hidden).setOnClickListener(v ->
                startActivity(new Intent(SettingsActivity.this, HiddenAppsActivity.class)));
        findViewById(R.id.btn_manage_renamed).setOnClickListener(v -> showManageRenamedAppsDialog());
        findViewById(R.id.btn_manage_todo).setOnClickListener(v ->
                startActivity(new Intent(SettingsActivity.this, FocusTasksActivity.class)));
        findViewById(R.id.btn_open_journal_notes).setOnClickListener(v ->
                startActivity(new Intent(SettingsActivity.this, JournalNotesActivity.class)));
        findViewById(R.id.btn_open_achievements).setOnClickListener(v ->
                startActivity(new Intent(SettingsActivity.this, AchievementsActivity.class)));
        switchDisplayClockOverlay = findViewById(R.id.switch_display_clock_overlay);
        switchDisplayClockOverlay.setChecked(prefs.isDisplayClockOverlayEnabled());
        switchDisplayClockOverlay.setOnCheckedChangeListener((btn, isChecked) -> {
            prefs.setDisplayClockOverlayEnabled(isChecked);
            if (isChecked && !hasOverlayPermission()) {
                Toast.makeText(this, "Grant Display Over Other Apps permission to show floating clock", Toast.LENGTH_SHORT).show();
            }
            FocusAccessibilityService service = FocusAccessibilityService.getInstance();
            if (service != null) {
                service.refreshOverlayState();
            }
        });
        findViewById(R.id.btn_open_dashboard).setOnClickListener(v ->
                startActivity(new Intent(SettingsActivity.this, DashboardActivity.class)));
        findViewById(R.id.btn_view_screentime_report).setOnClickListener(v ->
                startActivity(new Intent(SettingsActivity.this, WeeklyReportActivity.class)));

        // 3. Blocking UI & Distraction Controls
        switchBlocker = findViewById(R.id.switch_blocker);
        switchBlocker.setChecked(prefs.isBlockerEnabled());
        switchBlocker.setOnCheckedChangeListener((btn, isChecked) -> prefs.setBlockerEnabled(isChecked));

        switchBlockYt = findViewById(R.id.switch_block_yt);
        switchBlockYt.setChecked(prefs.isBlockYouTubeShortsEnabled());
        switchBlockYt.setOnCheckedChangeListener((btn, isChecked) -> prefs.setBlockYouTubeShortsEnabled(isChecked));

        switchBlockIg = findViewById(R.id.switch_block_ig);
        switchBlockIg.setChecked(prefs.isBlockInstagramReelsEnabled());
        switchBlockIg.setOnCheckedChangeListener((btn, isChecked) -> prefs.setBlockInstagramReelsEnabled(isChecked));

        switchBlockWa = findViewById(R.id.switch_block_wa);
        switchBlockWa.setChecked(prefs.isBlockWhatsAppStatusEnabled());
        switchBlockWa.setOnCheckedChangeListener((btn, isChecked) -> prefs.setBlockWhatsAppStatusEnabled(isChecked));

        findViewById(R.id.btn_preview_blocking).setOnClickListener(v -> previewBlockingScreen());
        findViewById(R.id.btn_open_block_profile).setOnClickListener(v ->
                startActivity(new Intent(SettingsActivity.this, BlockProfileActivity.class)));
        findViewById(R.id.btn_manage_blocked_apps).setOnClickListener(v -> showManageBlockedAppsDialog());

        statusPrivateDns = findViewById(R.id.status_private_dns);
        findViewById(R.id.btn_private_dns_check).setOnClickListener(v -> showPrivateDnsSetupDialog());
        findViewById(R.id.btn_custom_blocked_domains).setOnClickListener(v ->
                startActivity(new Intent(SettingsActivity.this, BlockedSitesActivity.class)));
        statusBlocklistPack = findViewById(R.id.status_blocklist_pack);
        findViewById(R.id.btn_update_blocklist_https).setOnClickListener(v -> showRulePackHttpsDialog());
        findViewById(R.id.btn_import_rule_pack).setOnClickListener(v -> openJsonDocument(importRulePackLauncher));
        updatePrivateDnsStatus();
        updateBlocklistPackStatus();

        switchBlockerDebug = findViewById(R.id.switch_blocker_debug);
        switchBlockerDebug.setChecked(prefs.isBlockerDebugMode());
        switchBlockerDebug.setOnCheckedChangeListener((btn, isChecked) -> prefs.setBlockerDebugMode(isChecked));

        findViewById(R.id.btn_view_inspector_logs).setOnClickListener(v -> showInspectorLogsDialog());
        findViewById(R.id.btn_edit_json_rules).setOnClickListener(v -> showEditJsonRulesDialog());

        // 4. Bedtime ("Bad Time") Downtime Blocker
        switchBedtime = findViewById(R.id.switch_bedtime);
        switchBedtime.setChecked(prefs.isBedtimeModeEnabled());
        switchBedtime.setOnCheckedChangeListener((btn, isChecked) -> prefs.setBedtimeModeEnabled(isChecked));

        textBedtimeStart = findViewById(R.id.text_bedtime_start);
        textBedtimeEnd = findViewById(R.id.text_bedtime_end);
        updateBedtimeLabels();

        findViewById(R.id.btn_bedtime_start).setOnClickListener(v -> {
            new TimePickerDialog(this, getDialogTheme(), (tp, h, m) -> {
                prefs.setBedtimeStartTime(h, m);
                updateBedtimeLabels();
            }, prefs.getBedtimeStartHour(), prefs.getBedtimeStartMinute(), true).show();
        });

        findViewById(R.id.btn_bedtime_end).setOnClickListener(v -> {
            new TimePickerDialog(this, getDialogTheme(), (tp, h, m) -> {
                prefs.setBedtimeEndTime(h, m);
                updateBedtimeLabels();
            }, prefs.getBedtimeEndHour(), prefs.getBedtimeEndMinute(), true).show();
        });

        switchBedtimeWindDown = findViewById(R.id.switch_bedtime_wind_down);
        switchBedtimeWindDown.setChecked(prefs.isBedtimeWindDownEnabled());
        switchBedtimeWindDown.setOnCheckedChangeListener((btn, isChecked) -> prefs.setBedtimeWindDownEnabled(isChecked));

        switchMorningAnchor = findViewById(R.id.switch_morning_anchor);
        switchMorningAnchor.setChecked(prefs.isMorningAnchorEnabled());
        switchMorningAnchor.setOnCheckedChangeListener((btn, isChecked) -> prefs.setMorningAnchorEnabled(isChecked));

        textMorningAnchorStart = findViewById(R.id.text_morning_anchor_start);
        findViewById(R.id.btn_morning_anchor_start).setOnClickListener(v -> {
            new TimePickerDialog(this, getDialogTheme(), (tp, h, m) -> {
                prefs.setMorningAnchorStartTime(h, m);
                updateBedtimeLabels();
            }, prefs.getMorningAnchorStartHour(), prefs.getMorningAnchorStartMinute(), true).show();
        });
        updateBedtimeLabels();

        // 5. Mindfulness Continuous Screen Timer
        switchMindfulness = findViewById(R.id.switch_mindfulness_reminder);
        switchMindfulness.setChecked(prefs.isMindfulnessReminderEnabled());
        switchMindfulness.setOnCheckedChangeListener((btn, isChecked) -> prefs.setMindfulnessReminderEnabled(isChecked));

        textMindfulnessDuration = findViewById(R.id.text_mindfulness_duration);
        updateMindfulnessLabel();

        findViewById(R.id.btn_mindfulness_duration).setOnClickListener(v -> showMindfulnessIntervalDialog());

        // 5B. Mindful Delay & App Session Timer
        switchGlobalMindfulDelay = findViewById(R.id.switch_global_mindful_delay);
        switchGlobalMindfulDelay.setChecked(prefs.isGlobalMindfulDelayEnabled());
        switchGlobalMindfulDelay.setOnCheckedChangeListener((btn, isChecked) -> prefs.setGlobalMindfulDelayEnabled(isChecked));

        findViewById(R.id.btn_manage_mindful_apps).setOnClickListener(v -> showManageMindfulDelayAppsDialog());

        textDefaultMindfulDelay = findViewById(R.id.text_default_mindful_delay);
        findViewById(R.id.btn_default_mindful_delay).setOnClickListener(v -> showDefaultDelayDialog());

        switchAppTimePrompt = findViewById(R.id.switch_app_time_prompt);
        switchAppTimePrompt.setChecked(prefs.isAppTimePromptEnabled());
        switchAppTimePrompt.setOnCheckedChangeListener((btn, isChecked) -> prefs.setAppTimePromptEnabled(isChecked));

        textTimeExpiredAction = findViewById(R.id.text_time_expired_action);
        findViewById(R.id.btn_time_expired_action).setOnClickListener(v -> showTimeExpiredActionDialog());
        switchHapticBreathing = findViewById(R.id.switch_haptic_breathing);
        switchHapticBreathing.setChecked(prefs.isHapticBreathingEnabled());
        switchHapticBreathing.setOnCheckedChangeListener((btn, isChecked) -> prefs.setHapticBreathingEnabled(isChecked));
        updateMindfulSessionLabels();

        // 9. Backup & Restore
        findViewById(R.id.btn_export_backup).setOnClickListener(v -> launchExportBackup());
        findViewById(R.id.btn_import_backup).setOnClickListener(v -> openJsonDocument(importBackupLauncher));

        // 6. Usage Limits & Schedules
        findViewById(R.id.btn_manage_limits).setOnClickListener(v ->
                startActivity(new Intent(SettingsActivity.this, BlockProfileActivity.class)));

        // 7. Notification Filter
        switchNotifFilter = findViewById(R.id.switch_notif_filter);
        switchNotifFilter.setChecked(prefs.isNotificationFilterEnabled());
        switchNotifFilter.setOnCheckedChangeListener((btn, isChecked) -> prefs.setNotificationFilterEnabled(isChecked));

        textNotifMode = findViewById(R.id.btn_toggle_notif_mode);
        View.OnClickListener toggleNotifModeListener = v -> {
            int current = prefs.getNotificationFilterMode();
            int next = current == FocusPreferences.NOTIF_MODE_BLOCKLIST ?
                    FocusPreferences.NOTIF_MODE_STRICT_ALLOWLIST : FocusPreferences.NOTIF_MODE_BLOCKLIST;
            prefs.setNotificationFilterMode(next);
            updateNotifModeLabel();
        };
        textNotifMode.setOnClickListener(toggleNotifModeListener);
        findViewById(R.id.row_toggle_notif_mode).setOnClickListener(toggleNotifModeListener);

        findViewById(R.id.btn_manage_notifs).setOnClickListener(v ->
                startActivity(new Intent(SettingsActivity.this, NotificationBlockActivity.class)));
        findViewById(R.id.btn_view_safety_digest).setOnClickListener(v -> showSafetyDigestDialog());
        findViewById(R.id.btn_open_wa_auto_reply).setOnClickListener(v ->
                startActivity(new Intent(SettingsActivity.this, WhatsAppAutoReplyActivity.class)));

        // 8. Automation (DND)
        switchDnd = findViewById(R.id.switch_dnd);
        switchDnd.setChecked(prefs.isDndAutomationEnabled());
        switchDnd.setOnCheckedChangeListener((btn, isChecked) -> {
            if (isChecked && !AutomationManager.hasDndPermission(this)) {
                switchDnd.setChecked(false);
                Toast.makeText(this, "Grant DND permission first", Toast.LENGTH_SHORT).show();
                AutomationManager.openDndSettings(this);
                return;
            }
            prefs.setDndAutomationEnabled(isChecked);
            AutomationManager.scheduleAlarms(this);
        });

        textDndStart = findViewById(R.id.text_dnd_start_time);
        textDndEnd = findViewById(R.id.text_dnd_end_time);
        updateDndTimeLabels();

        findViewById(R.id.btn_dnd_start_time).setOnClickListener(v -> {
            new TimePickerDialog(this, getDialogTheme(), (tp, h, m) -> {
                prefs.setDndStartTime(h, m);
                updateDndTimeLabels();
                AutomationManager.scheduleAlarms(this);
            }, prefs.getDndStartHour(), prefs.getDndStartMinute(), true).show();
        });

        findViewById(R.id.btn_dnd_end_time).setOnClickListener(v -> {
            new TimePickerDialog(this, getDialogTheme(), (tp, h, m) -> {
                prefs.setDndEndTime(h, m);
                updateDndTimeLabels();
                AutomationManager.scheduleAlarms(this);
            }, prefs.getDndEndHour(), prefs.getDndEndMinute(), true).show();
        });

        applySettingsChrome(getWindow().getDecorView());
        applySectionFilter();
        updateHiddenCountLabel();
    }

    private void applySectionFilter() {
        String section = getIntent() != null ? getIntent().getStringExtra(EXTRA_SECTION) : null;
        TextView titleTv = findViewById(R.id.tv_settings_title);
        if (TextUtils.isEmpty(section)) {
            if (titleTv != null) titleTv.setText("All Settings");
            return;
        }

        Set<Integer> keepCards = new HashSet<>();
        String title = "All Settings";
        if (SECTION_PERMS.equals(section)) {
            title = "Setup & Permissions";
            keepCards.add(R.id.card_settings_perms);
        } else if (SECTION_HOME.equals(section)) {
            title = "Home & Appearance";
            keepCards.add(R.id.card_settings_home);
        } else if (SECTION_BLOCKING.equals(section)) {
            title = "18+ Safety & Sites";
            keepCards.add(R.id.card_settings_blocking);
            Set<Integer> blockingRows = new HashSet<>();
            blockingRows.add(R.id.switch_blocker);
            blockingRows.add(R.id.switch_block_yt);
            blockingRows.add(R.id.switch_block_ig);
            blockingRows.add(R.id.switch_block_wa);
            blockingRows.add(R.id.card_adult_blocker_always_on);
            blockingRows.add(R.id.btn_private_dns_check);
            blockingRows.add(R.id.btn_open_block_profile);
            blockingRows.add(R.id.btn_manage_blocked_apps);
            blockingRows.add(R.id.btn_custom_blocked_domains);
            filterCardRows(findViewById(R.id.card_settings_blocking), blockingRows);
        } else if (SECTION_SESSION.equals(section)) {
            title = "Pause & Timers";
            keepCards.add(R.id.card_settings_session);
            keepCards.add(R.id.card_settings_mindfulness);
        } else if (SECTION_BEDTIME.equals(section)) {
            title = "Bedtime & Silent Hours";
            keepCards.add(R.id.card_settings_bedtime);
            keepCards.add(R.id.card_settings_dnd);
        } else if (SECTION_NOTIFS.equals(section)) {
            title = "Notifications & Auto-Reply";
            keepCards.add(R.id.card_settings_notifs);
        } else if (SECTION_BACKUP.equals(section)) {
            title = "Backup & Restore";
            keepCards.add(R.id.card_settings_backup);
        } else if (SECTION_ADVANCED.equals(section)) {
            title = "Advanced";
            keepCards.add(R.id.card_settings_home);
            keepCards.add(R.id.card_settings_blocking);

            Set<Integer> advancedHomeRows = new HashSet<>();
            advancedHomeRows.add(R.id.switch_dark_mode);
            advancedHomeRows.add(R.id.switch_auto_launch);
            advancedHomeRows.add(R.id.switch_display_clock_overlay);
            advancedHomeRows.add(R.id.btn_manage_favorites);
            advancedHomeRows.add(R.id.btn_manage_renamed);
            filterCardRows(findViewById(R.id.card_settings_home), advancedHomeRows);

            Set<Integer> advancedBlockRows = new HashSet<>();
            advancedBlockRows.add(R.id.btn_update_blocklist_https);
            advancedBlockRows.add(R.id.btn_import_rule_pack);
            advancedBlockRows.add(R.id.btn_preview_blocking);
            advancedBlockRows.add(R.id.switch_blocker_debug);
            advancedBlockRows.add(R.id.btn_view_inspector_logs);
            advancedBlockRows.add(R.id.btn_edit_json_rules);
            filterCardRows(findViewById(R.id.card_settings_blocking), advancedBlockRows);
        } else {
            return;
        }

        if (titleTv != null) titleTv.setText(title);
        LinearLayout root = findViewById(R.id.container_settings_root);
        if (root == null) return;
        for (int i = 0; i + 1 < root.getChildCount(); i += 2) {
            View header = root.getChildAt(i);
            View card = root.getChildAt(i + 1);
            int vis = keepCards.contains(card.getId()) ? View.VISIBLE : View.GONE;
            header.setVisibility(vis);
            card.setVisibility(vis);
            if (SECTION_ADVANCED.equals(section) && header instanceof ViewGroup) {
                ViewGroup hg = (ViewGroup) header;
                if (hg.getChildCount() > 1 && hg.getChildAt(1) instanceof TextView) {
                    TextView label = (TextView) hg.getChildAt(1);
                    if (card.getId() == R.id.card_settings_home) {
                        label.setText("LAUNCHER OPTIONS");
                    } else if (card.getId() == R.id.card_settings_blocking) {
                        label.setText("DEVELOPER & RULE TOOLS");
                    }
                }
            }
        }
    }

    private void filterCardRows(LinearLayout card, Set<Integer> visibleIds) {
        if (card == null) return;
        int count = card.getChildCount();
        for (int i = 0; i < count; i++) {
            View child = card.getChildAt(i);
            if (child.getId() != View.NO_ID) {
                child.setVisibility(visibleIds.contains(child.getId()) ? View.VISIBLE : View.GONE);
            }
        }
        // Keep a divider only when there is a visible row before and after it.
        View lastVisibleDivider = null;
        boolean seenVisibleRow = false;
        for (int i = 0; i < count; i++) {
            View child = card.getChildAt(i);
            if (child.getId() == View.NO_ID) {
                if (seenVisibleRow) {
                    child.setVisibility(View.VISIBLE);
                    if (lastVisibleDivider != null) {
                        lastVisibleDivider.setVisibility(View.GONE);
                    }
                    lastVisibleDivider = child;
                } else {
                    child.setVisibility(View.GONE);
                }
            } else if (child.getVisibility() == View.VISIBLE) {
                seenVisibleRow = true;
                lastVisibleDivider = null;
            }
        }
        if (lastVisibleDivider != null) {
            lastVisibleDivider.setVisibility(View.GONE);
        }
    }

    private void updateHiddenCountLabel() {
        if (tvHiddenCount != null) {
            tvHiddenCount.setText(prefs.getHiddenApps().size() + " hidden");
        }
        if (tvMindfulAppsCount != null) {
            tvMindfulAppsCount.setText(prefs.getSelectedMindfulDelayApps().size() + " selected");
        }
    }

    private void applySettingsChrome(View view) {
        if (view == null) return;
        Object tag = view.getTag();
        if ("settings_card".equals(tag)) {
            view.setBackgroundResource(R.drawable.bg_glass_card);
        } else if ("settings_icon".equals(tag) && view instanceof ImageView) {
            ((ImageView) view).setColorFilter(colorPrimary);
        } else if ("settings_section_icon".equals(tag) && view instanceof ImageView) {
            ((ImageView) view).setColorFilter(colorMuted);
        } else if ("settings_pill".equals(tag) && view instanceof TextView) {
            view.setBackground(makeFilledBox(12));
            ((TextView) view).setTextColor(colorBg);
        } else if ("settings_value_pill".equals(tag) && view instanceof TextView) {
            view.setBackground(makeBorderedBox(colorBg, 6));
            ((TextView) view).setTextColor(colorPrimary);
        }
        if (view instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) view;
            for (int i = 0; i < vg.getChildCount(); i++) {
                applySettingsChrome(vg.getChildAt(i));
            }
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable makeBorderedBox(int bgColor, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(bgColor);
        gd.setCornerRadius(dp(radiusDp));
        gd.setStroke(dp(1), colorDivider);
        return gd;
    }

    private GradientDrawable makeFilledBox(int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(colorPrimary);
        gd.setCornerRadius(dp(radiusDp));
        return gd;
    }

    private void styleTickBox(TextView tick, boolean ok) {
        if (tick == null) return;
        if (ok) {
            tick.setText("✓");
            tick.setTextColor(colorBg);
            tick.setBackground(makeFilledBox(6));
        } else {
            tick.setText("!");
            tick.setTextColor(colorPrimary);
            tick.setBackground(makeBorderedBox(colorBg, 6));
        }
    }

    private void updateBedtimeLabels() {
        if (textBedtimeStart != null) {
            textBedtimeStart.setText(String.format(Locale.US, "%02d:%02d", prefs.getBedtimeStartHour(), prefs.getBedtimeStartMinute()));
        }
        if (textBedtimeEnd != null) {
            textBedtimeEnd.setText(String.format(Locale.US, "%02d:%02d", prefs.getBedtimeEndHour(), prefs.getBedtimeEndMinute()));
        }
        if (textMorningAnchorStart != null) {
            textMorningAnchorStart.setText(String.format(Locale.US, "%02d:%02d", prefs.getMorningAnchorStartHour(), prefs.getMorningAnchorStartMinute()));
        }
    }

    private void updateMindfulnessLabel() {
        if (textMindfulnessDuration != null) {
            textMindfulnessDuration.setText("Every " + prefs.getMindfulnessReminderMinutes() + " Minutes");
        }
    }

    private void updateMindfulSessionLabels() {
        if (textDefaultMindfulDelay != null) {
            textDefaultMindfulDelay.setText(prefs.getDefaultMindfulDelaySeconds() + " Seconds");
        }
        if (textTimeExpiredAction != null) {
            textTimeExpiredAction.setText(
                    prefs.getTimeExpiredAction() == FocusPreferences.TIME_EXPIRED_ACTION_AUTO_CLOSE
                            ? "Auto-Close App"
                            : "Ask to Extend"
            );
        }
    }

    private void showDefaultDelayDialog() {
        String[] labels = {"3 Seconds", "5 Seconds (Default)", "10 Seconds", "15 Seconds"};
        int[] values = {3, 5, 10, 15};
        int cur = prefs.getDefaultMindfulDelaySeconds();
        int idx = 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == cur) {
                idx = i;
                break;
            }
        }
        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Default Mindful Delay")
                .setSingleChoiceItems(labels, idx, (dialog, which) -> {
                    prefs.setDefaultMindfulDelaySeconds(values[which]);
                    updateMindfulSessionLabels();
                    dialog.dismiss();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showTimeExpiredActionDialog() {
        String[] options = {
                "Ask to Extend Time (show quote & +2/+5/+10m)",
                "Automatically Close App (return Home)"
        };
        int checked = prefs.getTimeExpiredAction() == FocusPreferences.TIME_EXPIRED_ACTION_AUTO_CLOSE ? 1 : 0;
        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("When App Time Ends")
                .setSingleChoiceItems(options, checked, (dialog, which) -> {
                    prefs.setTimeExpiredAction(which == 1
                            ? FocusPreferences.TIME_EXPIRED_ACTION_AUTO_CLOSE
                            : FocusPreferences.TIME_EXPIRED_ACTION_ASK_EXTEND);
                    updateMindfulSessionLabels();
                    dialog.dismiss();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void updateNotifModeLabel() {
        int mode = prefs.getNotificationFilterMode();
        textNotifMode.setText("Filter Mode: " + (mode == FocusPreferences.NOTIF_MODE_BLOCKLIST ? "Blocklist (Noisy Apps)" : "Strict Allowlist (Calls/SMS only)"));
    }

    private void updateDndTimeLabels() {
        if (textDndStart != null) {
            textDndStart.setText(String.format(Locale.US, "%02d:%02d", prefs.getDndStartHour(), prefs.getDndStartMinute()));
        }
        if (textDndEnd != null) {
            textDndEnd.setText(String.format(Locale.US, "%02d:%02d", prefs.getDndEndHour(), prefs.getDndEndMinute()));
        }
    }

    private void updatePrivateDnsStatus() {
        if (statusPrivateDns == null) return;
        PrivateDnsHelper.DnsStatus dns = PrivateDnsHelper.getStatus(this);
        styleTickBox(tickPrivateDns, dns.isFamilyDnsActive);
        if (dns.isFamilyDnsActive) {
            statusPrivateDns.setText("Active · " + dns.hostname + " (adult filter + SafeSearch)");
            statusPrivateDns.setTextColor(colorPrimary);
        } else if (dns.isCustomDnsSet) {
            statusPrivateDns.setText("Custom DNS active (" + dns.hostname + "). Tap for family filter.");
            statusPrivateDns.setTextColor(colorMuted);
        } else {
            statusPrivateDns.setText("Action required · Tap to copy Family DNS & open Settings");
            statusPrivateDns.setTextColor(colorMuted);
        }
    }

    private void showPrivateDnsSetupDialog() {
        String[] options = {
                "AdGuard Family (Recommended — ads + adult + SafeSearch)\n" + PrivateDnsHelper.DNS_ADGUARD_FAMILY,
                "CleanBrowsing Adult Filter (strict 18+ + SafeSearch)\n" + PrivateDnsHelper.DNS_CLEANBROWSING_ADULT,
                "Cloudflare for Families (adult + malware)\n" + PrivateDnsHelper.DNS_CLOUDFLARE_FAMILY,
                "OpenDNS FamilyShield\n" + PrivateDnsHelper.DNS_OPENDNS_FAMILY
        };
        String[] hosts = {
                PrivateDnsHelper.DNS_ADGUARD_FAMILY,
                PrivateDnsHelper.DNS_CLEANBROWSING_ADULT,
                PrivateDnsHelper.DNS_CLOUDFLARE_FAMILY,
                PrivateDnsHelper.DNS_OPENDNS_FAMILY
        };

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Enable System-Wide Family Private DNS")
                .setItems(options, (d, which) -> PrivateDnsHelper.copyHostnameAndOpenSettings(this, hosts[which]))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showAddCustomBlockedDomainDialog() {
        Set<String> current = prefs.getCustomBlockedDomains();
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 16, 48, 8);

        if (!current.isEmpty()) {
            TextView existingTv = new TextView(this);
            List<String> sorted = new ArrayList<>(current);
            Collections.sort(sorted);
            existingTv.setText("Added (" + sorted.size() + "): " + TextUtils.join(", ", sorted));
            existingTv.setTextSize(12);
            existingTv.setTextColor(getResources().getColor(R.color.gray_muted));
            existingTv.setPadding(0, 0, 0, 16);
            layout.addView(existingTv);
        }

        EditText input = new EditText(this);
        input.setHint("Domain or keyword (e.g. example.com)");
        input.setTextColor(prefs.isDarkMode() ? Color.WHITE : 0xFF111111);
        input.setHintTextColor(getResources().getColor(R.color.gray_muted));
        layout.addView(input);

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Add Blocked Site / Keyword")
                .setMessage("Add extra domains or keywords to block permanently (built-in 18+ list cannot be removed).")
                .setView(layout)
                .setPositiveButton("Add", (d, w) -> {
                    String val = input.getText().toString().trim();
                    if (!val.isEmpty()) {
                        prefs.addCustomBlockedDomain(val);
                        Toast.makeText(this, "Added to permanent blocklist", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void updateBlocklistPackStatus() {
        if (statusBlocklistPack == null) return;
        int ver = prefs.getDynamicBlocklistVersion();
        int count = prefs.getDynamicBlocklistDomains().size();
        long updatedAt = prefs.getDynamicBlocklistUpdatedAt();
        if (ver <= 0 && count == 0) {
            statusBlocklistPack.setText("Built-in 18+ list active. Tap to set HTTPS update URL.");
        } else {
            String when = updatedAt > 0L
                    ? new SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(new Date(updatedAt))
                    : "imported";
            statusBlocklistPack.setText("Pack v" + ver + " · " + count + " extra domains (" + when + ")");
        }
    }

    private void showRulePackHttpsDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 16, 48, 8);

        EditText urlInput = new EditText(this);
        urlInput.setHint("https://example.com/focus-blocklist.json");
        urlInput.setText(prefs.getBlocklistFeedUrl());
        urlInput.setTextColor(prefs.isDarkMode() ? Color.WHITE : 0xFF111111);
        urlInput.setHintTextColor(getResources().getColor(R.color.gray_muted));
        layout.addView(urlInput);

        EditText shaInput = new EditText(this);
        shaInput.setHint("Optional pinned SHA-256 checksum (hex)");
        shaInput.setText(prefs.getBlocklistPinnedSha256());
        shaInput.setTextColor(prefs.isDarkMode() ? Color.WHITE : 0xFF111111);
        shaInput.setHintTextColor(getResources().getColor(R.color.gray_muted));
        layout.addView(shaInput);

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("HTTPS Blocklist Rule Updates")
                .setMessage("Additively merges new 18+ domains (HTTPS only, optional SHA-256 integrity pin). Cannot remove built-in rules.")
                .setView(layout)
                .setPositiveButton("Save & Sync", (d, w) -> {
                    String url = urlInput.getText().toString().trim();
                    String sha = shaInput.getText().toString().trim();
                    prefs.setBlocklistFeedUrl(url);
                    prefs.setBlocklistPinnedSha256(sha);
                    if (url.isEmpty()) {
                        Toast.makeText(this, "Enter an HTTPS URL first", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Toast.makeText(this, "Checking for rule updates...", Toast.LENGTH_SHORT).show();
                    AppExecutors.io(() -> {
                        try {
                            String json = BlocklistUpdateEngine.fetchHttpsText(url);
                            BlocklistUpdateEngine.UpdateResult res =
                                    BlocklistUpdateEngine.applyRulePackJson(prefs, json, sha);
                            runOnUiThread(() -> {
                                updateBlocklistPackStatus();
                                Toast.makeText(this, res.message, Toast.LENGTH_LONG).show();
                            });
                        } catch (Exception e) {
                            runOnUiThread(() -> Toast.makeText(this,
                                    "Update failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
                        }
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void launchExportBackup() {
        String date = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "focus-backup-" + date + ".json");
        try {
            exportBackupLauncher.launch(intent);
        } catch (Exception e) {
            Toast.makeText(this, "No file picker available", Toast.LENGTH_SHORT).show();
        }
    }

    private void openJsonDocument(ActivityResultLauncher<Intent> launcher) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain"});
        try {
            launcher.launch(intent);
        } catch (Exception e) {
            Toast.makeText(this, "No file picker available", Toast.LENGTH_SHORT).show();
        }
    }

    private String readTextFromUri(Uri uri) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(getContentResolver().openInputStream(uri), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }

    private void updatePermissionStatuses() {
        boolean pLauncher = isDefaultLauncher();
        boolean pAcc = isAccessibilityServiceEnabled();
        boolean pOverlay = hasOverlayPermission();
        boolean pUsage = UsageTrackerEngine.hasUsageAccessPermission(this);
        boolean pNotif = NotificationHelper.hasNotificationListenerPermission(this);
        boolean pDnd = AutomationManager.hasDndPermission(this);
        boolean pBattery = isIgnoringBatteryOptimizations();

        setPermStatus(statusLauncher, tickLauncher, pLauncher, true, "Default home active", "Tap to set as default");
        setPermStatus(statusAccessibility, tickAccessibility, pAcc, true, "Service active", "Tap to enable in Settings");
        setPermStatus(statusOverlay, tickOverlay, pOverlay, false, "Overlay allowed", "Tap to allow floating screen");
        setPermStatus(statusUsage, tickUsage, pUsage, false, "Access enabled", "Tap to enable app usage limits");
        setPermStatus(statusNotif, tickNotif, pNotif, false, "Access enabled", "Tap to filter notifications");
        setPermStatus(statusDnd, tickDnd, pDnd, false, "Access enabled", "Tap to enable silent hours");
        setPermStatus(statusBattery, tickBattery, pBattery, false, "Unrestricted", "Tap to keep running smoothly");

        int reqReady = (pLauncher ? 1 : 0) + (pAcc ? 1 : 0);
        int ready = reqReady + (pOverlay ? 1 : 0) + (pUsage ? 1 : 0)
                + (pNotif ? 1 : 0) + (pDnd ? 1 : 0) + (pBattery ? 1 : 0);
        if (tvPermPill != null) {
            tvPermPill.setText(reqReady < 2
                    ? "REQ " + reqReady + "/2 · " + ready + "/7"
                    : ready + " / 7 READY");
            if (ready == 7) {
                tvPermPill.setBackground(makeFilledBox(12));
                tvPermPill.setTextColor(colorBg);
            } else {
                tvPermPill.setBackground(makeBorderedBox(colorCard, 12));
                tvPermPill.setTextColor(colorPrimary);
            }
        }
    }

    private void setPermStatus(TextView view, TextView tick, boolean granted, boolean required, String textGranted, String textMissing) {
        styleTickBox(tick, granted);
        if (view == null) return;
        String prefix = required ? "Required · " : "Optional · ";
        view.setText(granted ? "Allowed · " + textGranted : prefix + textMissing);
        view.setTextColor(granted ? colorPrimary : colorMuted);
    }

    private boolean isDefaultLauncher() {
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_HOME);
        ResolveInfo resolve = getPackageManager().resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY);
        return resolve != null && getPackageName().equals(resolve.activityInfo.packageName);
    }

    private void requestDefaultLauncher() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            RoleManager roleManager = getSystemService(RoleManager.class);
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                startActivity(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME));
                return;
            }
        }
        Intent intent = new Intent(Settings.ACTION_HOME_SETTINGS);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    private void openAccessibilitySettingsExact() {
        Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
        try {
            String component = getPackageName() + "/" + FocusAccessibilityService.class.getName();
            Bundle bundle = new Bundle();
            bundle.putString(":settings:fragment_args_key", component);
            intent.putExtra(":settings:fragment_args_key", component);
            intent.putExtra(":settings:show_fragment_args", bundle);
        } catch (Exception ignored) {}
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        Toast.makeText(this, "Accessibility → Downloaded/Installed apps → Focus → Turn ON", Toast.LENGTH_LONG).show();
        startActivity(intent);
    }

    private void openUsageAccessSettingsExact() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                Intent exact = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS,
                        Uri.parse("package:" + getPackageName()));
                exact.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                Toast.makeText(this, "Turn ON 'Permit usage access' for Focus", Toast.LENGTH_LONG).show();
                startActivity(exact);
                return;
            } catch (Exception ignored) {}
        }
        Intent fallback = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
        fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        Toast.makeText(this, "Find 'Focus' → Turn ON Usage access", Toast.LENGTH_LONG).show();
        startActivity(fallback);
    }

    private boolean hasOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return Settings.canDrawOverlays(this);
        }
        return true;
    }

    private void requestOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } else {
            Toast.makeText(this, "Overlay permission not required on this Android version", Toast.LENGTH_SHORT).show();
        }
    }

    private boolean isAccessibilityServiceEnabled() {
        return FocusAccessibilityService.getInstance() != null;
    }

    private boolean isIgnoringBatteryOptimizations() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        }
        return true;
    }

    private void requestIgnoreBatteryOptimization() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                intent.setData(Uri.parse("package:" + getPackageName()));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
            } catch (Exception e) {
                Intent fallback = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(fallback);
            }
        }
    }

    private void previewBlockingScreen() {
        Intent preview = new Intent(this, BlockedInterceptActivity.class);
        preview.putExtra(BlockedInterceptActivity.EXTRA_APP_LABEL, "YouTube Shorts");
        preview.putExtra(BlockedInterceptActivity.EXTRA_TITLE, "Distraction Blocked");
        preview.putExtra(BlockedInterceptActivity.EXTRA_DETAIL, "Short-form video feeds are blocked to keep you focused.");
        preview.putExtra(BlockedInterceptActivity.EXTRA_USAGE_TODAY, "Today's YouTube usage: 42m");
        preview.putExtra(BlockedInterceptActivity.EXTRA_UNLOCK_TIME, "Stay Mindful");
        preview.putExtra(BlockedInterceptActivity.EXTRA_IS_MINDFUL_ALERT, false);
        preview.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(preview);
    }

    // --- MINDFULNESS INTERVAL DIALOG ---
    private void showMindfulnessIntervalDialog() {
        String[] options = {"Every 15 Minutes", "Every 30 Minutes (Recommended)", "Every 45 Minutes", "Every 60 Minutes"};
        int[] minutes = {15, 30, 45, 60};

        int selectedIndex = 1;
        int currentMin = prefs.getMindfulnessReminderMinutes();
        for (int i = 0; i < minutes.length; i++) {
            if (minutes[i] == currentMin) {
                selectedIndex = i;
                break;
            }
        }

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Continuous Screen Time Reminder")
                .setSingleChoiceItems(options, selectedIndex, (dialog, which) -> {
                    prefs.setMindfulnessReminderMinutes(minutes[which]);
                    updateMindfulnessLabel();
                    dialog.dismiss();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // --- SCREEN TIME & UNLOCK COUNT REPORT DIALOG ---
    private void showScreenTimeReportDialog() {
        if (!UsageTrackerEngine.hasUsageAccessPermission(this)) {
            new AlertDialog.Builder(this, getDialogTheme())
                    .setTitle("Usage Access Required")
                    .setMessage("To view screen time and unlock reports, grant Usage Access permission in Settings.")
                    .setPositiveButton("Grant Access", (d, w) -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)))
                    .setNegativeButton("Cancel", null)
                    .show();
            return;
        }

        long totalScreenTimeSec = UsageTrackerEngine.getTodayTotalDeviceUsageSeconds(this);
        int unlockCount = UsageTrackerEngine.getTodayUnlockCount(this);
        List<AppUsageStat> stats = UsageTrackerEngine.getTodayAppUsageStats(this, isScreenTimeSortLowToHigh);

        StringBuilder sb = new StringBuilder();
        sb.append("Total Screen Time Today: ").append(UsageTrackerEngine.formatDuration(totalScreenTimeSec)).append("\n");
        sb.append("Device Unlocks Today: ").append(unlockCount).append(" times\n\n");
        sb.append("--- App Breakdown (").append(isScreenTimeSortLowToHigh ? "Lowest to Highest" : "Highest to Lowest").append(") ---\n");

        if (stats.isEmpty()) {
            sb.append("No app usage recorded today yet.");
        } else {
            for (AppUsageStat stat : stats) {
                sb.append("• ").append(stat.getAppLabel()).append(": ")
                        .append(UsageTrackerEngine.formatDuration(stat.getUsageSeconds()))
                        .append(" (").append(stat.getPercentage()).append("%)\n");
            }
        }

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Screen Time & Unlock Report")
                .setMessage(sb.toString())
                .setPositiveButton("OK", null)
                .setNeutralButton(isScreenTimeSortLowToHigh ? "Sort: High to Low" : "Sort: Low to High", (d, w) -> {
                    isScreenTimeSortLowToHigh = !isScreenTimeSortLowToHigh;
                    showScreenTimeReportDialog();
                })
                .show();
    }

    // --- MINIMALIST TO-DO LIST DIALOG ---
    private void showTodoDialog() {
        List<TodoItem> list = prefs.getTodoList();

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(36, 16, 36, 16);

        EditText input = new EditText(this);
        input.setHint("Add new focus task...");
        int textColor = prefs.isDarkMode() ? Color.WHITE : 0xFF111111;
        input.setTextColor(textColor);
        input.setHintTextColor(getResources().getColor(R.color.gray_muted));
        container.addView(input);

        ListView listView = new ListView(this);
        container.addView(listView);

        BaseAdapter adapter = new BaseAdapter() {
            @Override
            public int getCount() {
                return list.size();
            }

            @Override
            public Object getItem(int position) {
                return list.get(position);
            }

            @Override
            public long getItemId(int position) {
                return position;
            }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView tv = (TextView) convertView;
                if (tv == null) {
                    tv = new TextView(SettingsActivity.this);
                    tv.setTextSize(16);
                    tv.setPadding(12, 20, 12, 20);
                }
                TodoItem item = list.get(position);
                tv.setText((item.isCompleted() ? "[✓] " : "[ ] ") + item.getText());
                tv.setTextColor(item.isCompleted() ? getResources().getColor(R.color.gray_muted) : textColor);
                if (item.isCompleted()) {
                    tv.setPaintFlags(tv.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
                } else {
                    tv.setPaintFlags(tv.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
                }
                return tv;
            }
        };
        listView.setAdapter(adapter);

        listView.setOnItemClickListener((parent, view, position, id) -> {
            TodoItem item = list.get(position);
            prefs.toggleTodo(item.getId());
            item.setCompleted(!item.isCompleted());
            adapter.notifyDataSetChanged();
        });

        listView.setOnItemLongClickListener((parent, view, position, id) -> {
            TodoItem item = list.get(position);
            new AlertDialog.Builder(SettingsActivity.this, getDialogTheme())
                    .setTitle("Delete Task")
                    .setMessage("Delete \"" + item.getText() + "\"?")
                    .setPositiveButton("Delete", (d, w) -> {
                        prefs.deleteTodo(item.getId());
                        list.remove(position);
                        adapter.notifyDataSetChanged();
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
            return true;
        });

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Focus Tasks & To-Do List")
                .setView(container)
                .setPositiveButton("Add Task", (d, w) -> {
                    String text = input.getText().toString().trim();
                    if (!TextUtils.isEmpty(text)) {
                        prefs.addTodo(text);
                        Toast.makeText(this, "Task added", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    // --- MANAGE MINDFUL DELAY APPS (OPT-IN) ---
    private void showManageMindfulDelayAppsDialog() {
        loadAppList();
        Set<String> selectedSet = prefs.getSelectedMindfulDelayApps();

        String[] labels = new String[installedApps.size()];
        boolean[] checked = new boolean[installedApps.size()];

        for (int i = 0; i < installedApps.size(); i++) {
            AppItem app = installedApps.get(i);
            labels[i] = app.getDisplayLabel();
            checked[i] = selectedSet.contains(app.getPackageName());
        }

        int defaultSec = Math.max(1, prefs.getDefaultMindfulDelaySeconds());
        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Mindful Delay Apps (" + defaultSec + "s default)")
                .setMultiChoiceItems(labels, checked, (dialog, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton("Save", (dialog, which) -> {
                    Set<String> next = new HashSet<>();
                    for (int i = 0; i < installedApps.size(); i++) {
                        if (checked[i]) {
                            next.add(installedApps.get(i).getPackageName());
                        }
                    }
                    prefs.setSelectedMindfulDelayApps(next, defaultSec);
                    updateHiddenCountLabel();
                    Toast.makeText(this, next.size() + " app(s) will show a mindful delay", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // --- MANAGE BLOCKED APPS (STRICT APP BLOCKER) ---
    private void showManageBlockedAppsDialog() {
        loadAppList();
        Set<String> blockedSet = prefs.getBlockedApps();

        String[] labels = new String[installedApps.size()];
        boolean[] checked = new boolean[installedApps.size()];

        for (int i = 0; i < installedApps.size(); i++) {
            AppItem app = installedApps.get(i);
            labels[i] = app.getDisplayLabel();
            checked[i] = blockedSet.contains(app.getPackageName());
        }

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Manage Blocked Apps")
                .setMultiChoiceItems(labels, checked, (dialog, which, isChecked) -> {
                    checked[which] = isChecked;
                })
                .setPositiveButton("Save", (dialog, which) -> {
                    Set<String> newBlocked = new HashSet<>();
                    for (int i = 0; i < installedApps.size(); i++) {
                        if (checked[i]) {
                            newBlocked.add(installedApps.get(i).getPackageName());
                        }
                    }
                    prefs.setBlockedApps(newBlocked);
                    Toast.makeText(this, newBlocked.size() + " apps blocked", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // --- FAVORITES, HIDDEN & RENAMED APPS ---
    private void showManageFavoritesDialog() {
        loadAppList();
        List<String> favs = prefs.getFavorites();

        String[] labels = new String[installedApps.size()];
        boolean[] checked = new boolean[installedApps.size()];

        for (int i = 0; i < installedApps.size(); i++) {
            AppItem app = installedApps.get(i);
            labels[i] = app.getDisplayLabel();
            checked[i] = favs.contains(app.getPackageName());
        }

        int maxFavs = prefs.getHomeMaxFavorites();
        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Manage Favorites (Max " + maxFavs + ")")
                .setMultiChoiceItems(labels, checked, (dialog, which, isChecked) -> {
                    checked[which] = isChecked;
                })
                .setPositiveButton("Save", (dialog, which) -> {
                    List<String> newFavs = new ArrayList<>();
                    for (int i = 0; i < installedApps.size(); i++) {
                        if (checked[i]) {
                            newFavs.add(installedApps.get(i).getPackageName());
                            if (newFavs.size() == maxFavs) break;
                        }
                    }
                    prefs.setFavorites(newFavs);
                    Toast.makeText(this, "Favorites updated (" + newFavs.size() + "/" + maxFavs + ")", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showManageHiddenAppsDialog() {
        loadAppList();
        Set<String> hidden = prefs.getHiddenApps();

        String[] labels = new String[installedApps.size()];
        boolean[] checked = new boolean[installedApps.size()];

        for (int i = 0; i < installedApps.size(); i++) {
            AppItem app = installedApps.get(i);
            labels[i] = app.getDisplayLabel();
            checked[i] = hidden.contains(app.getPackageName());
        }

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Manage Hidden Apps")
                .setMultiChoiceItems(labels, checked, (dialog, which, isChecked) -> {
                    checked[which] = isChecked;
                })
                .setPositiveButton("Save", (dialog, which) -> {
                    Set<String> newHidden = new HashSet<>();
                    for (int i = 0; i < installedApps.size(); i++) {
                        if (checked[i]) {
                            newHidden.add(installedApps.get(i).getPackageName());
                        }
                    }
                    prefs.setHiddenApps(newHidden);
                    Toast.makeText(this, "Hidden apps updated (" + newHidden.size() + ")", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showManageRenamedAppsDialog() {
        Map<String, String> aliases = prefs.getAppAliases();
        if (aliases.isEmpty()) {
            Toast.makeText(this, "No renamed apps. Long-press an app in the drawer to rename it.", Toast.LENGTH_LONG).show();
            return;
        }

        String[] items = new String[aliases.size()];
        String[] pkgs = new String[aliases.size()];
        int idx = 0;
        for (Map.Entry<String, String> e : aliases.entrySet()) {
            pkgs[idx] = e.getKey();
            items[idx] = e.getValue() + " (" + getAppLabel(e.getKey()) + ")";
            idx++;
        }

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Reset Renamed Aliases")
                .setItems(items, (dialog, which) -> {
                    String pkg = pkgs[which];
                    prefs.removeAlias(pkg);
                    Toast.makeText(this, "Alias removed", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Close", null)
                .show();
    }

    // --- USAGE LIMITS & SCHEDULES ---
    private void showManageLimitsDialog() {
        loadAppList();
        String[] labels = new String[installedApps.size()];
        for (int i = 0; i < installedApps.size(); i++) {
            AppItem app = installedApps.get(i);
            labels[i] = app.getDisplayLabel();
        }

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Select App to Configure Limits")
                .setItems(labels, (dialog, which) -> {
                    AppItem app = installedApps.get(which);
                    showConfigureLimitDialog(app);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showConfigureLimitDialog(AppItem app) {
        String pkg = app.getPackageName();
        int hourly = prefs.getHourlyLimitMinutes(pkg);
        int weekly = prefs.getWeeklyLimitMinutes(pkg);
        ScheduleBlock schedule = prefs.getScheduleBlock(pkg);

        String message = "Current Limits:\n" +
                "• Hourly: " + (hourly > 0 ? hourly + "m" : "None") + "\n" +
                "• Weekly: " + (weekly > 0 ? weekly + "m" : "None") + "\n" +
                "• Focus Window: " + (schedule != null ? schedule.getFormattedWindow() : "None");

        String[] options = {"Set Hourly Limit", "Set Weekly Limit", "Set Schedule Block", "Clear All Limits"};

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle(app.getDisplayLabel())
                .setMessage(message)
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        showSetMinutesDialog(app.getDisplayLabel(), "Hourly Limit (Minutes)", hourly, mins -> prefs.setHourlyLimitMinutes(pkg, mins));
                    } else if (which == 1) {
                        showSetMinutesDialog(app.getDisplayLabel(), "Weekly Limit (Minutes)", weekly, mins -> prefs.setWeeklyLimitMinutes(pkg, mins));
                    } else if (which == 2) {
                        showSetScheduleDialog(app);
                    } else if (which == 3) {
                        prefs.removeHourlyLimit(pkg);
                        prefs.removeWeeklyLimit(pkg);
                        prefs.removeScheduleBlock(pkg);
                        Toast.makeText(this, "Limits cleared for " + app.getDisplayLabel(), Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private interface OnMinutesSetListener {
        void onMinutesSet(int minutes);
    }

    private void showSetMinutesDialog(String title, String hint, int currentVal, OnMinutesSetListener listener) {
        EditText input = new EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        if (currentVal > 0) input.setText(String.valueOf(currentVal));

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle(title)
                .setMessage(hint)
                .setView(input)
                .setPositiveButton("Save", (dialog, which) -> {
                    try {
                        int val = Integer.parseInt(input.getText().toString().trim());
                        listener.onMinutesSet(val);
                        Toast.makeText(this, "Limit saved: " + val + "m", Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Toast.makeText(this, "Invalid number", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showSetScheduleDialog(AppItem app) {
        new TimePickerDialog(this, getDialogTheme(), (tp1, startH, startM) -> {
            new TimePickerDialog(this, getDialogTheme(), (tp2, endH, endM) -> {
                ScheduleBlock block = new ScheduleBlock(app.getPackageName(), startH, startM, endH, endM);
                prefs.setScheduleBlock(app.getPackageName(), block);
                Toast.makeText(this, "Schedule saved: " + block.getFormattedWindow(), Toast.LENGTH_SHORT).show();
            }, 17, 0, true).show();
        }, 9, 0, true).show();
    }

    // --- NOTIFICATION FILTER ---
    private void showManageNotifAppsDialog() {
        loadAppList();
        int mode = prefs.getNotificationFilterMode();
        boolean isBlocklist = mode == FocusPreferences.NOTIF_MODE_BLOCKLIST;

        Set<String> targetSet = isBlocklist ? prefs.getBlockedNotificationPackages() : prefs.getAllowedNotificationPackages();

        String[] labels = new String[installedApps.size()];
        boolean[] checked = new boolean[installedApps.size()];

        for (int i = 0; i < installedApps.size(); i++) {
            AppItem app = installedApps.get(i);
            labels[i] = app.getDisplayLabel();
            checked[i] = targetSet.contains(app.getPackageName());
        }

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle(isBlocklist ? "Manage Blocked Notifications (Noisy Apps)" : "Manage Allowed Notifications (Strict Allowlist)")
                .setMultiChoiceItems(labels, checked, (dialog, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton("Save", (dialog, which) -> {
                    Set<String> newSet = new HashSet<>();
                    for (int i = 0; i < installedApps.size(); i++) {
                        if (checked[i]) {
                            newSet.add(installedApps.get(i).getPackageName());
                        }
                    }
                    if (isBlocklist) {
                        prefs.setBlockedNotificationPackages(newSet);
                    } else {
                        prefs.setAllowedNotificationPackages(newSet);
                    }
                    Toast.makeText(this, "Notification rules updated (" + newSet.size() + ")", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showSafetyDigestDialog() {
        List<NotificationDigestItem> items = prefs.getDigestItems();
        if (items.isEmpty()) {
            Toast.makeText(this, "Safety Digest is empty (0 notifications dismissed)", Toast.LENGTH_SHORT).show();
            return;
        }

        String[] lines = new String[items.size()];
        for (int i = 0; i < items.size(); i++) {
            NotificationDigestItem it = items.get(i);
            lines[i] = "[" + it.getFormattedTime() + "] " + getAppLabel(it.getPackageName()) + ": " + it.getTitle() + " - " + it.getText();
        }

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Safety Digest (Last " + items.size() + " Dismissed)")
                .setItems(lines, null)
                .setPositiveButton("Clear Digest", (dialog, which) -> {
                    prefs.clearDigest();
                    Toast.makeText(this, "Digest cleared", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Close", null)
                .show();
    }

    // --- RULE INSPECTOR & JSON STORE ---
    private void showInspectorLogsDialog() {
        String lastCrash = FocusApplication.readLastCrash(this);
        List<String> logs = prefs.getInspectorLogs();
        if (lastCrash.isEmpty() && logs.isEmpty()) {
            Toast.makeText(this, "No crash or inspector logs yet.", Toast.LENGTH_LONG).show();
            return;
        }

        List<String> combined = new ArrayList<>();
        if (!lastCrash.isEmpty()) {
            combined.add("LAST CRASH TRACE:\n" + lastCrash);
        }
        combined.addAll(logs);
        String[] items = combined.toArray(new String[0]);
        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Inspector & Crash Logs (" + items.length + ")")
                .setItems(items, null)
                .setPositiveButton("Clear Logs", (dialog, which) -> {
                    prefs.clearInspectorLogs();
                    FocusApplication.clearLastCrash(this);
                    Toast.makeText(this, "Logs cleared", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showEditJsonRulesDialog() {
        EditText input = new EditText(this);
        input.setText(prefs.getRulesJson());
        input.setTextSize(13);

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("JSON Rule Store Editor")
                .setView(input)
                .setPositiveButton("Save", (dialog, which) -> {
                    String raw = input.getText().toString().trim();
                    try {
                        org.json.JSONArray arr = new org.json.JSONArray(raw);
                        prefs.setRulesJson(arr.toString());
                        Toast.makeText(this, "Rules updated successfully", Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Toast.makeText(this, "Invalid JSON: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .setNeutralButton("Reset to Defaults", (dialog, which) -> {
                    prefs.resetRulesToDefault();
                    Toast.makeText(this, "Rules reset to default", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
