package com.example.focus;

import android.app.AlertDialog;
import android.app.role.RoleManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.AlarmClock;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.GestureDetector;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.focus.automation.AutomationManager;
import com.example.focus.data.DashboardStore;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.AppSessionEngine;
import com.example.focus.engine.BrainRotModel;
import com.example.focus.engine.DailyReflectionEngine;
import com.example.focus.engine.DailyRhythmEngine;
import com.example.focus.engine.PomodoroEngine;
import com.example.focus.engine.ScheduleBlock;
import com.example.focus.engine.UsageTrackerEngine;
import com.example.focus.model.AppItem;
import com.example.focus.model.BlockProfile;
import com.example.focus.model.TodoItem;
import com.example.focus.ui.DashboardActivity;
import com.example.focus.ui.FocusTasksActivity;
import com.example.focus.ui.GestureSettingsActivity;
import com.example.focus.ui.HiddenAppsActivity;
import com.example.focus.ui.HomeCustomizationActivity;
import com.example.focus.ui.JournalNotesActivity;
import com.example.focus.ui.MeetingRemindersActivity;
import com.example.focus.ui.MenuActivity;
import com.example.focus.ui.PermissionGateActivity;
import com.example.focus.ui.view.Brain3DView;
import com.example.focus.service.FocusAccessibilityService;
import com.example.focus.ui.AppControlsActivity;
import com.example.focus.ui.AppDrawerAdapter;
import com.example.focus.ui.BlockedInterceptActivity;
import com.example.focus.ui.FavoritesAdapter;
import com.example.focus.ui.MindfulDelayActivity;
import com.example.focus.util.AppHelper;
import com.example.focus.util.GestureConfig;
import com.example.focus.util.NotificationHelper;
import com.example.focus.util.PermissionGateHelper;
import com.example.focus.util.ThemeHelper;
import com.example.focus.util.WallpaperHelper;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class MainActivity extends AppCompatActivity {

    private FocusPreferences prefs;
    private View rootLayout;
    private View homeLayout;
    private View drawerLayout;
    private EditText searchInput;
    private TextClock textClock;
    private TextClock textClockMeta;
    private TextClock textDate;
    private TextView textHomeGreeting;
    private TextView textScreenTimeHome;
    private TextView textActiveSessionHome;
    private TextView textEveningReflectionHome;
    private TextView textDailyRhythmHome;
    private View brainContainer;
    private Brain3DView brain3DView;
    private TextView textBrainStage;
    private View bottomShortcuts;
    private ImageView btnSettings;
    private ImageView btnTodo;
    private ImageView btnJournal;
    private ImageView btnPhone;
    private ImageView iconDrawerHidden;
    private TextView tvDrawerHiddenLabel;
    private final Handler homeRefreshHandler = new Handler(Looper.getMainLooper());
    private Runnable homeRefreshRunnable;
    private long lastUsageSummaryRefreshMs = 0L;
    private AppDrawerAdapter drawerAdapter;
    private FavoritesAdapter favoritesAdapter;
    private GestureDetector gestureDetector;

    private List<AppItem> allInstalledApps = new ArrayList<>();
    private final Map<String, AppItem> appMap = new HashMap<>();
    private boolean hasPromptedDefaultLauncher = false;
    private boolean isAppsLoaded = false;
    private BroadcastReceiver packageReceiver;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!PermissionGateHelper.areAllRequiredGranted(this)) {
            Intent gate = new Intent(this, PermissionGateActivity.class);
            gate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(gate);
            finish();
            return;
        }
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        setContentView(R.layout.activity_main);

        prefs = new FocusPreferences(this);

        initViews();
        setupEdgeToEdgeInsets();
        setupGestures();
        setupBackPress();

        packageReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                isAppsLoaded = false;
                loadApps();
            }
        };
        IntentFilter pFilter = new IntentFilter();
        pFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
        pFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pFilter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        pFilter.addDataScheme("package");
        ContextCompat.registerReceiver(this, packageReceiver, pFilter, ContextCompat.RECEIVER_NOT_EXPORTED);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (packageReceiver != null) {
            try {
                unregisterReceiver(packageReceiver);
            } catch (Exception ignored) {}
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!PermissionGateHelper.areAllRequiredGranted(this)) {
            Intent gate = new Intent(this, PermissionGateActivity.class);
            gate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(gate);
            finish();
            return;
        }
        // Pause any running timed session (time only counts in foreground on screen),
        // and clear any unlimited pass-through approval once back on Home.
        AppSessionEngine.AppSession cur = prefs.getActiveAppSession();
        if (cur != null && cur.isUnlimited()) {
            AppSessionEngine.clearSession(prefs);
        } else if (cur != null && cur.isRunning()) {
            AppSessionEngine.pauseActiveSession(prefs, System.currentTimeMillis());
        }
        applyCurrentTheme();
        loadApps();
        startHomeTimeTicker();
        if (!hasPromptedDefaultLauncher) {
            hasPromptedDefaultLauncher = true;
            checkDefaultLauncherPrompt();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (homeRefreshRunnable != null) {
            homeRefreshHandler.removeCallbacks(homeRefreshRunnable);
        }
    }

    private void startHomeTimeTicker() {
        if (homeRefreshRunnable != null) {
            homeRefreshHandler.removeCallbacks(homeRefreshRunnable);
        }
        homeRefreshRunnable = new Runnable() {
            @Override
            public void run() {
                updateHomeTimeSummary();
                homeRefreshHandler.postDelayed(this, 1000L);
            }
        };
        updateHomeTimeSummary(true);
        homeRefreshHandler.postDelayed(homeRefreshRunnable, 1000L);
    }

    private void updateHomeTimeSummary() {
        updateHomeTimeSummary(false);
    }

    private void updateHomeTimeSummary(boolean forceUsageRefresh) {
        long now = System.currentTimeMillis();
        boolean periodicDue = forceUsageRefresh || (now - lastUsageSummaryRefreshMs) >= 30_000L;
        if (periodicDue) {
            lastUsageSummaryRefreshMs = now;
        }
        if (textScreenTimeHome != null) {
            if (!prefs.isHomeShowScreenTime()) {
                textScreenTimeHome.setVisibility(View.GONE);
            } else if (periodicDue) {
                if (UsageTrackerEngine.hasUsageAccessPermission(this)) {
                    long[] breakdown = UsageTrackerEngine.getTodayUsageBreakdownSeconds(this);
                    long unprodSec = breakdown[0];
                    long studySec = breakdown[1];
                    long totalSec = breakdown[2];
                    int unlocks = UsageTrackerEngine.getTodayUnlockCount(this);
                    if (studySec > 0L) {
                        textScreenTimeHome.setText("Unprod: " + UsageTrackerEngine.formatDuration(unprodSec)
                                + "  ·  Total: " + UsageTrackerEngine.formatDuration(totalSec)
                                + "\nStudy: " + UsageTrackerEngine.formatDuration(studySec)
                                + "  ·  " + unlocks + " unlocks");
                    } else {
                        textScreenTimeHome.setText("Total: " + UsageTrackerEngine.formatDuration(totalSec)
                                + "  ·  " + unlocks + " unlocks");
                    }
                    textScreenTimeHome.setVisibility(View.VISIBLE);
                } else {
                    textScreenTimeHome.setVisibility(View.GONE);
                }
            }
        }

        if (textActiveSessionHome != null) {
            if (prefs.isEmergencyExitActive()) {
                long rem = prefs.getEmergencyExitUntilMs() - now;
                textActiveSessionHome.setText("Emergency Exit  ·  " + UsageTrackerEngine.formatCountdown(rem) + " left  (tap to resume)");
                textActiveSessionHome.setVisibility(View.VISIBLE);
                textActiveSessionHome.setOnClickListener(v -> {
                    prefs.clearEmergencyExit();
                    FocusAccessibilityService svc = FocusAccessibilityService.getInstance();
                    if (svc != null) svc.refreshOverlayState();
                    updateHomeTimeSummary(true);
                    Toast.makeText(MainActivity.this, "Focus resumed", Toast.LENGTH_SHORT).show();
                });
            } else {
                textActiveSessionHome.setOnClickListener(null);
                AppSessionEngine.AppSession session = prefs.getActiveAppSession();
                if (session != null && !session.isUnlimited() && AppSessionEngine.isSessionActive(session, session.packageName, now)) {
                    String rem = AppSessionEngine.formatRemaining(AppSessionEngine.getRemainingMs(session, now));
                    textActiveSessionHome.setText(session.appLabel + "  ·  " + rem + " left (paused)");
                    textActiveSessionHome.setVisibility(View.VISIBLE);
                } else {
                    textActiveSessionHome.setVisibility(View.GONE);
                }
            }
        }

        if (periodicDue) {
            updateDailyRhythmBanner();
        }
        if (forceUsageRefresh) {
            updateBrainWidget();
            updateEveningReflectionPrompt();
        }
    }

    private void updateDailyRhythmBanner() {
        if (textDailyRhythmHome == null) return;
        java.util.Calendar cal = java.util.Calendar.getInstance();
        DailyRhythmEngine.RhythmStatus status = DailyRhythmEngine.evaluate(
                cal.get(java.util.Calendar.HOUR_OF_DAY),
                cal.get(java.util.Calendar.MINUTE),
                prefs.isMorningAnchorEnabled(),
                prefs.getMorningAnchorStartHour(),
                prefs.getMorningAnchorStartMinute(),
                prefs.getMorningAnchorDurationMinutes(),
                prefs.isBedtimeModeEnabled(),
                prefs.getBedtimeStartHour(),
                prefs.getBedtimeStartMinute(),
                prefs.getBedtimeEndHour(),
                prefs.getBedtimeEndMinute(),
                prefs.isBedtimeWindDownEnabled(),
                prefs.getBedtimeWindDownMinutes()
        );
        if (status.mode == DailyRhythmEngine.MODE_NONE) {
            textDailyRhythmHome.setVisibility(View.GONE);
        } else {
            textDailyRhythmHome.setText(status.label);
            textDailyRhythmHome.setVisibility(View.VISIBLE);
        }
    }

    private void updateEveningReflectionPrompt() {
        if (textEveningReflectionHome == null) return;
        int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        if (hour < 18) {
            textEveningReflectionHome.setVisibility(View.GONE);
            return;
        }
        DailyReflectionEngine.ReflectionSummary summary = DailyReflectionEngine.buildToday(this, prefs);
        if (summary.alreadyJournaledToday) {
            textEveningReflectionHome.setVisibility(View.GONE);
            return;
        }
        textEveningReflectionHome.setText("Evening check-in · " + summary.totalClipsWatched + " clips · Tap to journal");
        textEveningReflectionHome.setVisibility(View.VISIBLE);
    }

    private void updateBrainWidget() {
        if (brainContainer == null || brain3DView == null) return;
        boolean ytUnblocked = !prefs.isBlockerEnabled() || !prefs.isBlockYouTubeShortsEnabled();
        boolean igUnblocked = !prefs.isBlockerEnabled() || !prefs.isBlockInstagramReelsEnabled();
        boolean shouldShow = prefs.isHomeShowBrain() && (ytUnblocked || igUnblocked);
        brainContainer.setVisibility(shouldShow ? View.VISIBLE : View.GONE);
        if (!shouldShow) return;

        int watchedTotal = DashboardStore.getInstance(this).getTotalShortsAndReelsWatchedToday();
        int recoveryMin = (int) (DashboardStore.getInstance(this).getTotalTaskDurationToday() / 60_000L);
        BrainRotModel.RecoveryState rec = BrainRotModel.evaluateWithRecovery(watchedTotal, recoveryMin);
        BrainRotModel.BrainRotState state = rec.base;
        brain3DView.setDarkMode(prefs.isDarkMode());
        brain3DView.setClipCount(watchedTotal);
        if (textBrainStage != null) {
            textBrainStage.setText(recoveryMin >= 15
                    ? state.stageName + " · +" + recoveryMin + "m"
                    : state.stageName);
            textBrainStage.setTextColor(state.stage >= BrainRotModel.STAGE_DECAYING
                    ? (prefs.isDarkMode() ? 0xFFC5C98B : 0xFF5A5D2E)
                    : (prefs.isDarkMode() ? 0xFF888888 : 0xFF666666));
        }
    }

    private void showBrainInfoDialog() {
        DashboardStore store = DashboardStore.getInstance(this);
        int yt = store.getWatchedCountToday(DashboardStore.TARGET_YT_SHORTS_WATCHED);
        int ig = store.getWatchedCountToday(DashboardStore.TARGET_IG_REELS_WATCHED);
        int total = yt + ig;
        int recoveryMin = (int) (store.getTotalTaskDurationToday() / 60_000L);
        BrainRotModel.RecoveryState rec = BrainRotModel.evaluateWithRecovery(total, recoveryMin);
        BrainRotModel.BrainRotState state = rec.base;

        StringBuilder msg = new StringBuilder();
        msg.append("Today's Short-Form Clips: ").append(total).append("\n");
        msg.append("• YouTube Shorts: ").append(yt).append("\n");
        msg.append("• Instagram Reels: ").append(ig).append("\n");
        msg.append("• Est. Watch Time: ~").append(state.estimatedMinutes).append(" min (@30s/clip)\n\n");
        msg.append("Recovery (Phone-Free Focus Today): ").append(recoveryMin).append(" min")
                .append(" (").append(rec.recoveryCredits).append(" credit").append(rec.recoveryCredits == 1 ? "" : "s").append(")\n");
        msg.append("Brain Status: ").append(state.stageName)
                .append(" (").append(state.decayPercent).append("% raw strain");
        if (rec.recoveryCredits > 0) {
            msg.append(" · ").append(rec.effectiveDecayPercent).append("% rested");
        }
        msg.append(")\n");
        if (state.nextThresholdClips > 0) {
            msg.append("Next stage (").append(state.nextStageName).append("): ")
                    .append(state.getClipsToNextStage()).append(" more clips (~")
                    .append(state.nextThresholdClips / 2).append(" min/day band)\n");
        } else {
            msg.append("Highest fatigue band reached (90+ min/day).\n");
        }
        msg.append("\n").append(BrainRotModel.RESEARCH_NOTE);

        int dialogTheme = prefs.isDarkMode()
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;

        new AlertDialog.Builder(this, dialogTheme)
                .setTitle("Shorts & Reels Brain Meter")
                .setMessage(msg.toString())
                .setPositiveButton("Close", null)
                .setNeutralButton("Block Shorts/Reels", (d, w) -> {
                    prefs.setBlockerEnabled(true);
                    prefs.setBlockYouTubeShortsEnabled(true);
                    prefs.setBlockInstagramReelsEnabled(true);
                    updateBrainWidget();
                    FocusAccessibilityService svc = FocusAccessibilityService.getInstance();
                    if (svc != null) svc.refreshOverlayState();
                    Toast.makeText(this, "YouTube Shorts & Instagram Reels blocked", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void applyCurrentTheme() {
        boolean isDark = prefs.isDarkMode();
        ThemeHelper.applyTheme(this, isDark);

        int bgColor = isDark ? prefs.getHomeBgToneDark() : prefs.getHomeBgToneLight();
        int textPrimary = isDark ? Color.WHITE : 0xFF111111;
        int textSecondary = isDark ? 0xB3FFFFFF : 0xFF525252;

        boolean hasWallpaper = prefs.getWallpaperMode() != FocusPreferences.WALLPAPER_NONE;
        WallpaperHelper.applyToActivity(this, prefs, false);
        if (hasWallpaper) {
            rootLayout.setBackgroundColor(Color.TRANSPARENT);
            homeLayout.setBackgroundColor(Color.TRANSPARENT);
            drawerLayout.setBackgroundColor(isDark ? 0xD80D0D0D : 0xE6F2F2F2);
        } else {
            rootLayout.setBackgroundColor(bgColor);
            homeLayout.setBackgroundColor(bgColor);
            drawerLayout.setBackgroundColor(bgColor);
        }

        if (textClock != null) {
            textClock.setTextColor(textPrimary);
            textClock.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, prefs.getHomeClockSizeSp());
            int fmt = prefs.getHomeClockFormat();
            if (fmt == FocusPreferences.CLOCK_FMT_12H) {
                textClock.setFormat12Hour("h:mm");
                textClock.setFormat24Hour("h:mm");
            } else if (fmt == FocusPreferences.CLOCK_FMT_24H) {
                textClock.setFormat12Hour("HH:mm");
                textClock.setFormat24Hour("HH:mm");
            } else {
                textClock.setFormat12Hour("h:mm");
                textClock.setFormat24Hour("HH:mm");
            }
        }
        if (textClockMeta != null) {
            textClockMeta.setTextColor(textSecondary);
            textClockMeta.setVisibility(prefs.isHomeShowClockMeta() ? View.VISIBLE : View.GONE);
            int fmt = prefs.getHomeClockFormat();
            if (fmt == FocusPreferences.CLOCK_FMT_12H) {
                textClockMeta.setFormat12Hour("ss a");
                textClockMeta.setFormat24Hour("ss a");
            } else if (fmt == FocusPreferences.CLOCK_FMT_24H) {
                textClockMeta.setFormat12Hour("ss");
                textClockMeta.setFormat24Hour("ss");
            } else {
                textClockMeta.setFormat12Hour("ss a");
                textClockMeta.setFormat24Hour("ss");
            }
        }
        if (textDate != null) {
            textDate.setTextColor(textSecondary);
            textDate.setVisibility(prefs.isHomeShowDate() ? View.VISIBLE : View.GONE);
        }
        if (textHomeGreeting != null) {
            String greeting = prefs.getHomeGreeting();
            if (!TextUtils.isEmpty(greeting)) {
                textHomeGreeting.setText(greeting);
                textHomeGreeting.setTextColor(textSecondary);
                textHomeGreeting.setVisibility(View.VISIBLE);
            } else {
                textHomeGreeting.setVisibility(View.GONE);
            }
        }
        if (textScreenTimeHome != null) {
            textScreenTimeHome.setTextColor(textSecondary);
            if (!prefs.isHomeShowScreenTime()) textScreenTimeHome.setVisibility(View.GONE);
        }
        if (textActiveSessionHome != null) {
            GradientDrawable pill = new GradientDrawable();
            pill.setColor(isDark ? 0xFF1A1A1A : 0xFFEFEFEF);
            pill.setCornerRadius(12 * getResources().getDisplayMetrics().density);
            pill.setStroke(Math.round(getResources().getDisplayMetrics().density), isDark ? 0xFF3A3A3A : 0xFFD0D0D0);
            textActiveSessionHome.setBackground(pill);
            textActiveSessionHome.setTextColor(textPrimary);
        }
        if (textEveningReflectionHome != null) {
            GradientDrawable pill = new GradientDrawable();
            pill.setColor(isDark ? 0xFF121212 : 0xFFF4F4F4);
            pill.setCornerRadius(12 * getResources().getDisplayMetrics().density);
            pill.setStroke(Math.round(getResources().getDisplayMetrics().density), isDark ? 0xFF343434 : 0xFFD4D4D4);
            textEveningReflectionHome.setBackground(pill);
            textEveningReflectionHome.setTextColor(textPrimary);
        }
        if (textDailyRhythmHome != null) {
            GradientDrawable pill = new GradientDrawable();
            pill.setColor(isDark ? 0xFF121212 : 0xFFF4F4F4);
            pill.setCornerRadius(12 * getResources().getDisplayMetrics().density);
            pill.setStroke(Math.round(getResources().getDisplayMetrics().density), isDark ? 0xFF343434 : 0xFFD4D4D4);
            textDailyRhythmHome.setBackground(pill);
            textDailyRhythmHome.setTextColor(textSecondary);
        }

        if (bottomShortcuts != null) {
            bottomShortcuts.setVisibility(prefs.isHomeShowShortcuts() ? View.VISIBLE : View.GONE);
        }
        if (btnSettings != null) btnSettings.setColorFilter(textPrimary);
        if (btnTodo != null) btnTodo.setColorFilter(textPrimary);
        if (btnJournal != null) btnJournal.setColorFilter(textPrimary);
        if (btnPhone != null) btnPhone.setColorFilter(textPrimary);
        if (iconDrawerHidden != null) iconDrawerHidden.setColorFilter(textSecondary);
        if (tvDrawerHiddenLabel != null) tvDrawerHiddenLabel.setTextColor(textSecondary);

        if (searchInput != null) {
            searchInput.setTextColor(textPrimary);
            searchInput.setHintTextColor(getResources().getColor(R.color.gray_muted));
        }

        if (drawerAdapter != null) drawerAdapter.setDarkMode(isDark);
        if (favoritesAdapter != null) {
            favoritesAdapter.setDarkMode(isDark);
            favoritesAdapter.setStyle(
                    prefs.getHomeAlignment(),
                    prefs.getHomeFavTextSizeSp(),
                    prefs.getHomeFavSpacingDp()
            );
        }
        updateBrainWidget();
    }

    private boolean isDefaultLauncher() {
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_HOME);
        ResolveInfo resolve = getPackageManager().resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY);
        return resolve != null && getPackageName().equals(resolve.activityInfo.packageName);
    }

    private void checkDefaultLauncherPrompt() {
        if (!isDefaultLauncher()) {
            new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("Set Focus as Home Screen")
                    .setMessage("To stop returning to your old launcher and make your Home button stay in Focus, set Focus as your default launcher.")
                    .setPositiveButton("Set Default", (d, w) -> requestDefaultLauncher())
                    .setNegativeButton("Later", null)
                    .show();
        }
    }

    public void requestDefaultLauncher() {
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

    private void setupEdgeToEdgeInsets() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            );
            getWindow().setStatusBarColor(Color.TRANSPARENT);
            getWindow().setNavigationBarColor(Color.TRANSPARENT);
        }

        ViewCompat.setOnApplyWindowInsetsListener(rootLayout, (v, insets) -> {
            int top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top;
            int bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom;

            homeLayout.setPadding(
                    homeLayout.getPaddingLeft(),
                    top + 24,
                    homeLayout.getPaddingRight(),
                    bottom + 16
            );

            drawerLayout.setPadding(
                    drawerLayout.getPaddingLeft(),
                    top + 16,
                    drawerLayout.getPaddingRight(),
                    bottom + 16
            );

            return WindowInsetsCompat.CONSUMED;
        });
    }

    private void initViews() {
        rootLayout = findViewById(R.id.root_layout);
        homeLayout = findViewById(R.id.home_layout);
        drawerLayout = findViewById(R.id.drawer_layout);
        searchInput = findViewById(R.id.search_input);
        textClock = findViewById(R.id.text_clock);
        textClockMeta = findViewById(R.id.text_clock_meta);
        textDate = findViewById(R.id.text_date);
        textHomeGreeting = findViewById(R.id.text_home_greeting);
        textScreenTimeHome = findViewById(R.id.text_screen_time_home);
        textActiveSessionHome = findViewById(R.id.text_active_session_home);
        textEveningReflectionHome = findViewById(R.id.text_evening_reflection_home);
        textDailyRhythmHome = findViewById(R.id.text_daily_rhythm_home);
        textEveningReflectionHome.setOnClickListener(v -> {
            DailyReflectionEngine.ReflectionSummary s = DailyReflectionEngine.buildToday(MainActivity.this, prefs);
            Intent intent = new Intent(MainActivity.this, JournalNotesActivity.class);
            intent.putExtra(JournalNotesActivity.EXTRA_INITIAL_TAB, 0);
            intent.putExtra(JournalNotesActivity.EXTRA_DRAFT_TITLE, "Evening Reflection · " + s.dateKey);
            intent.putExtra(JournalNotesActivity.EXTRA_DRAFT_BODY, s.buildJournalDraftBody());
            startActivity(intent);
        });
        brainContainer = findViewById(R.id.brain_container);
        brain3DView = findViewById(R.id.brain_3d_view);
        textBrainStage = findViewById(R.id.text_brain_stage);
        bottomShortcuts = findViewById(R.id.bottom_shortcuts);
        btnSettings = findViewById(R.id.btn_settings);
        btnTodo = findViewById(R.id.btn_todo);
        btnJournal = findViewById(R.id.btn_journal);
        btnPhone = findViewById(R.id.btn_phone);
        iconDrawerHidden = findViewById(R.id.icon_drawer_hidden);
        tvDrawerHiddenLabel = findViewById(R.id.tv_drawer_hidden_label);
        findViewById(R.id.btn_drawer_hidden_apps).setOnClickListener(v -> {
            closeDrawer();
            startActivity(new Intent(MainActivity.this, HiddenAppsActivity.class));
        });

        brainContainer.setOnClickListener(v -> showBrainInfoDialog());
        homeLayout.setOnLongClickListener(v -> {
            startActivity(new Intent(MainActivity.this, HomeCustomizationActivity.class));
            return true;
        });

        // Clock & Date click handlers
        textClock.setOnClickListener(v -> openClock());
        textClockMeta.setOnClickListener(v -> openClock());
        textDate.setOnClickListener(v -> openCalendar());
        textScreenTimeHome.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, DashboardActivity.class)));
        findViewById(R.id.clock_container).setOnLongClickListener(v -> {
            startActivity(new Intent(MainActivity.this, MenuActivity.class));
            return true;
        });

        // Menu hub on left, Tasks, Journal & Notes, Phone on right
        btnSettings.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, MenuActivity.class)));
        btnTodo.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, FocusTasksActivity.class)));
        btnJournal.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, JournalNotesActivity.class)));
        btnPhone.setOnClickListener(v -> AppHelper.openDialer(this));

        // Tapping search input explicitly opens keyboard
        searchInput.setOnClickListener(v -> {
            searchInput.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT);
            }
        });

        // Favorites RecyclerView
        RecyclerView favoritesRecycler = findViewById(R.id.favorites_recycler);
        favoritesRecycler.setLayoutManager(new LinearLayoutManager(this));
        favoritesAdapter = new FavoritesAdapter(new FavoritesAdapter.OnFavoriteClickListener() {
            @Override
            public void onFavoriteClick(AppItem app) {
                attemptLaunch(app);
            }

            @Override
            public void onFavoriteLongClick(AppItem app) {
                showFavoriteOptionsDialog(app);
            }
        });
        favoritesRecycler.setAdapter(favoritesAdapter);

        // Drawer RecyclerView
        RecyclerView drawerRecycler = findViewById(R.id.drawer_recycler);
        drawerRecycler.setLayoutManager(new LinearLayoutManager(this));
        drawerAdapter = new AppDrawerAdapter(new AppDrawerAdapter.OnAppClickListener() {
            @Override
            public void onAppClick(AppItem app) {
                closeDrawer();
                attemptLaunch(app);
            }

            @Override
            public void onAppLongClick(AppItem app) {
                showAppManagementDialog(app);
            }
        });
        drawerRecycler.setAdapter(drawerAdapter);

        // Search bar click explicitly opens soft keyboard
        searchInput.setOnClickListener(v -> {
            searchInput.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT);
            }
        });

        // Live Search Filter with Auto-Launch
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String query = s != null ? s.toString() : "";
                int countMatches = drawerAdapter.filter(query);

                // Auto-Launch if exactly 1 result and user has typed at least 2 characters
                if (prefs.isAutoLaunchSingle() && countMatches == 1 && query.trim().length() >= 2) {
                    AppItem match = drawerAdapter.getFirstVisibleApp();
                    if (match != null && !"com.example.focus.settings".equals(match.getPackageName())) {
                        closeDrawer();
                        attemptLaunch(match);
                    }
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        searchInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                AppItem first = drawerAdapter.getFirstVisibleApp();
                if (first != null) {
                    closeDrawer();
                    attemptLaunch(first);
                    return true;
                }
            }
            return false;
        });
    }

    private void setupGestures() {
        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            private static final int SWIPE_THRESHOLD = 90;
            private static final int SWIPE_VELOCITY = 100;

            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                // Double-Tap to lock screen
                FocusAccessibilityService service = FocusAccessibilityService.getInstance();
                if (service != null && service.lockScreenDevice()) {
                    return true;
                } else {
                    Toast.makeText(MainActivity.this, "Enable Accessibility to lock screen", Toast.LENGTH_SHORT).show();
                    return true;
                }
            }

            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float vX, float vY) {
                if (e1 == null || e2 == null) return false;
                float diffY = e2.getY() - e1.getY();
                float diffX = e2.getX() - e1.getX();

                if (Math.abs(diffX) > Math.abs(diffY)) {
                    if (Math.abs(diffX) > SWIPE_THRESHOLD && Math.abs(vX) > SWIPE_VELOCITY) {
                        if (diffX > 0) {
                            executeGesture(GestureConfig.DIR_RIGHT);
                        } else {
                            executeGesture(GestureConfig.DIR_LEFT);
                        }
                        return true;
                    }
                } else {
                    if (Math.abs(diffY) > SWIPE_THRESHOLD && Math.abs(vY) > SWIPE_VELOCITY) {
                        if (diffY < 0) {
                            executeGesture(GestureConfig.DIR_UP);
                            return true;
                        } else {
                            if (drawerLayout.getVisibility() == View.VISIBLE) {
                                closeDrawer();
                            } else {
                                executeGesture(GestureConfig.DIR_DOWN);
                            }
                            return true;
                        }
                    }
                }
                return false;
            }
        });
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (drawerLayout.getVisibility() != View.VISIBLE) {
            gestureDetector.onTouchEvent(ev);
        }
        return super.dispatchTouchEvent(ev);
    }

    private void setupBackPress() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    1000,
                    () -> {
                        if (drawerLayout.getVisibility() == View.VISIBLE) {
                            closeDrawer();
                        }
                    }
            );
        }

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawerLayout.getVisibility() == View.VISIBLE) {
                    closeDrawer();
                }
            }
        });
    }

    @Override
    public void onBackPressed() {
        if (drawerLayout.getVisibility() == View.VISIBLE) {
            closeDrawer();
        }
        // Never call super.onBackPressed() on home screen
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (drawerLayout.getVisibility() == View.VISIBLE) {
                closeDrawer();
            }
            return true; // Completely consume KEYCODE_BACK so launcher NEVER exits
        }
        return super.onKeyDown(keyCode, event);
    }

    public void openDrawer() {
        if (drawerLayout.getVisibility() == View.VISIBLE) return;
        drawerLayout.setVisibility(View.VISIBLE);
        searchInput.setText("");
        drawerLayout.requestFocus();
        searchInput.clearFocus();
        // Do NOT open keyboard automatically on swipe up or swipe left
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(drawerLayout.getWindowToken(), 0);
            imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
        }
    }

    public void closeDrawer() {
        if (drawerLayout.getVisibility() != View.VISIBLE) return;
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
        }
        drawerLayout.setVisibility(View.GONE);
        searchInput.clearFocus();
    }

    private void executeGesture(String direction) {
        String action = prefs.getGestureAction(direction);
        switch (action) {
            case GestureConfig.ACTION_NONE:
                break;
            case GestureConfig.ACTION_OPEN_DRAWER:
                openDrawer();
                break;
            case GestureConfig.ACTION_NOTIFICATIONS:
                expandNotificationPanel();
                break;
            case GestureConfig.ACTION_OPEN_MENU:
                startActivity(new Intent(this, MenuActivity.class));
                break;
            case GestureConfig.ACTION_OPEN_SETTINGS:
                startActivity(new Intent(this, MenuActivity.class));
                break;
            case GestureConfig.ACTION_OPEN_MEETINGS:
                startActivity(new Intent(this, MeetingRemindersActivity.class));
                break;
            case GestureConfig.ACTION_OPEN_JOURNAL:
                startActivity(new Intent(this, JournalNotesActivity.class));
                break;
            case GestureConfig.ACTION_OPEN_TASKS:
                startActivity(new Intent(this, FocusTasksActivity.class));
                break;
            case GestureConfig.ACTION_LOCK_SCREEN: {
                FocusAccessibilityService service = FocusAccessibilityService.getInstance();
                if (service == null || !service.lockScreenDevice()) {
                    Toast.makeText(this, "Enable Accessibility to lock screen", Toast.LENGTH_SHORT).show();
                }
                break;
            }
            case GestureConfig.ACTION_OPEN_DIALER:
                AppHelper.openDialer(this);
                break;
            case GestureConfig.ACTION_OPEN_CAMERA: {
                Intent intent = new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    startActivity(intent);
                } catch (Exception ignored) {}
                break;
            }
            case GestureConfig.ACTION_LAUNCH_APP: {
                String pkg = prefs.getGesturePackage(direction);
                if (pkg != null && !pkg.isEmpty()) {
                    AppItem app = appMap.get(pkg);
                    if (app != null) {
                        attemptLaunch(app);
                    } else {
                        AppHelper.launchPackage(this, pkg);
                    }
                }
                break;
            }
            default:
                break;
        }
    }

    private void expandNotificationPanel() {
        FocusAccessibilityService service = FocusAccessibilityService.getInstance();
        if (service != null && service.expandNotificationShade()) {
            return;
        }

        try {
            Object sbservice = getSystemService("statusbar");
            Class<?> statusbarManager = Class.forName("android.app.StatusBarManager");
            Method showsb = statusbarManager.getMethod("expandNotificationsPanel");
            showsb.invoke(sbservice);
        } catch (Exception ignored) {}
    }

    private void openClock() {
        Intent intent = new Intent(AlarmClock.ACTION_SHOW_ALARMS);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
        } catch (Exception ignored) {}
    }

    private void openCalendar() {
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_APP_CALENDAR);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
        } catch (Exception ignored) {}
    }

    private void attemptLaunch(AppItem app) {
        if (app == null) return;

        if ("com.example.focus.settings".equals(app.getPackageName())) {
            startActivity(new Intent(this, SettingsActivity.class));
            return;
        }

        // During Emergency Exit, launch apps immediately (18+ browser safety still stays ON in accessibility service)
        if (prefs.isEmergencyExitActive()) {
            AppHelper.launchApp(this, app);
            return;
        }

        // 1. Check Active Block Profile, Pomodoro Strict Focus, Strict Blocklist & Bedtime
        BlockProfile activeProfile = prefs.getActiveBlockProfileForPackage(this, app.getPackageName());
        if (activeProfile != null && activeProfile.isBlockAppLaunch()) {
            prefs.incrementBlockedAppLaunchesCount();
            long appUsage = UsageTrackerEngine.getTodayAppUsageSeconds(this, app.getPackageName());
            Intent intercept = new Intent(this, BlockedInterceptActivity.class);
            intercept.putExtra(BlockedInterceptActivity.EXTRA_APP_LABEL, app.getDisplayLabel());
            intercept.putExtra(BlockedInterceptActivity.EXTRA_TITLE, activeProfile.getName() + " Active");
            intercept.putExtra(BlockedInterceptActivity.EXTRA_DETAIL, "App is blocked by your '" + activeProfile.getName() + "' block rule.");
            intercept.putExtra(BlockedInterceptActivity.EXTRA_USAGE_TODAY,
                    "Time spent today: " + UsageTrackerEngine.formatDuration(appUsage));
            intercept.putExtra(BlockedInterceptActivity.EXTRA_UNLOCK_TIME, activeProfile.getActiveStatusBanner(this, app.getPackageName()));
            intercept.putExtra(BlockedInterceptActivity.EXTRA_UNLOCK_AT_WALL_MS, activeProfile.getUnlockTimeWallMs(this, app.getPackageName()));
            startActivity(intercept);
            return;
        }

        long strictFocusEndMs = PomodoroEngine.getStrictFocusEndWallMs(this);
        if (strictFocusEndMs > 0L && prefs.isAppBlocked(app.getPackageName())) {
            prefs.incrementBlockedAppLaunchesCount();
            long appUsage = UsageTrackerEngine.getTodayAppUsageSeconds(this, app.getPackageName());
            Intent intercept = new Intent(this, BlockedInterceptActivity.class);
            intercept.putExtra(BlockedInterceptActivity.EXTRA_APP_LABEL, app.getDisplayLabel());
            intercept.putExtra(BlockedInterceptActivity.EXTRA_TITLE, "Focus Session Active");
            intercept.putExtra(BlockedInterceptActivity.EXTRA_DETAIL, "App is blocked during your active Pomodoro focus session.");
            intercept.putExtra(BlockedInterceptActivity.EXTRA_USAGE_TODAY,
                    "Time spent today: " + UsageTrackerEngine.formatDuration(appUsage));
            intercept.putExtra(BlockedInterceptActivity.EXTRA_UNLOCK_TIME, "Blocked until Pomodoro ends");
            intercept.putExtra(BlockedInterceptActivity.EXTRA_UNLOCK_AT_WALL_MS, strictFocusEndMs);
            startActivity(intercept);
            return;
        }

        if (prefs.isAppBlocked(app.getPackageName())) {
            prefs.incrementBlockedAppLaunchesCount();
            long appUsage = UsageTrackerEngine.getTodayAppUsageSeconds(this, app.getPackageName());
            Intent intercept = new Intent(this, BlockedInterceptActivity.class);
            intercept.putExtra(BlockedInterceptActivity.EXTRA_APP_LABEL, app.getDisplayLabel());
            intercept.putExtra(BlockedInterceptActivity.EXTRA_TITLE, "App Blocked");
            intercept.putExtra(BlockedInterceptActivity.EXTRA_DETAIL, "This app is blocked by your Focus Mode configuration.");
            intercept.putExtra(BlockedInterceptActivity.EXTRA_USAGE_TODAY,
                    "Time spent on this app today: " + UsageTrackerEngine.formatDuration(appUsage));
            intercept.putExtra(BlockedInterceptActivity.EXTRA_UNLOCK_TIME, "Blocked by Focus Mode");
            intercept.putExtra(BlockedInterceptActivity.EXTRA_UNLOCK_AT_WALL_MS, 0L);
            startActivity(intercept);
            return;
        }

        if (prefs.isBedtimeModeEnabled() && prefs.isBedtimeActiveNow()
                && !AppSessionEngine.isExemptFromDefaultMindfulDelay(app.getPackageName(), getPackageName())) {
            prefs.incrementBlockedAppLaunchesCount();
            long appUsage = UsageTrackerEngine.getTodayAppUsageSeconds(this, app.getPackageName());
            Intent intercept = new Intent(this, BlockedInterceptActivity.class);
            intercept.putExtra(BlockedInterceptActivity.EXTRA_APP_LABEL, app.getDisplayLabel());
            intercept.putExtra(BlockedInterceptActivity.EXTRA_TITLE, "Bedtime Mode Active");
            intercept.putExtra(BlockedInterceptActivity.EXTRA_DETAIL,
                    String.format(java.util.Locale.US, "It is bedtime (%02d:%02d - %02d:%02d). Time to sleep and recharge.",
                            prefs.getBedtimeStartHour(), prefs.getBedtimeStartMinute(),
                            prefs.getBedtimeEndHour(), prefs.getBedtimeEndMinute()));
            intercept.putExtra(BlockedInterceptActivity.EXTRA_USAGE_TODAY,
                    "Time spent on this app today: " + UsageTrackerEngine.formatDuration(appUsage));
            intercept.putExtra(BlockedInterceptActivity.EXTRA_UNLOCK_TIME,
                    String.format(java.util.Locale.US, "Unlocks at %02d:%02d", prefs.getBedtimeEndHour(), prefs.getBedtimeEndMinute()));
            intercept.putExtra(BlockedInterceptActivity.EXTRA_UNLOCK_AT_WALL_MS, prefs.getNextBedtimeEndWallMs());
            startActivity(intercept);
            return;
        }

        // 2. Check Usage Limits & Schedule Block
        UsageTrackerEngine.ViolationResult violation =
                UsageTrackerEngine.checkLimitOrScheduleViolation(this, prefs, app.getPackageName());
        if (violation != null) {
            Intent intercept = new Intent(this, BlockedInterceptActivity.class);
            intercept.putExtra(BlockedInterceptActivity.EXTRA_APP_LABEL, app.getDisplayLabel());
            intercept.putExtra(BlockedInterceptActivity.EXTRA_TITLE, violation.title);
            intercept.putExtra(BlockedInterceptActivity.EXTRA_DETAIL, violation.detail);
            intercept.putExtra(BlockedInterceptActivity.EXTRA_UNLOCK_TIME, violation.unlockTime);
            intercept.putExtra(BlockedInterceptActivity.EXTRA_UNLOCK_AT_WALL_MS, violation.unlockAtWallMs);
            startActivity(intercept);
            return;
        }

        // 3. Check if an active timed session already exists for this app
        AppSessionEngine.AppSession activeSession = prefs.getActiveAppSession();
        long nowWall = System.currentTimeMillis();
        if (activeSession != null && !activeSession.isUnlimited()
                && AppSessionEngine.isSessionActive(activeSession, app.getPackageName(), nowWall)) {
            AppHelper.launchApp(this, app);
            return;
        }

        // 4. Mindful Launch Delay (opt-in: only on apps selected by user, or if global toggle enabled)
        //    + Intended Time Prompt (off by default unless user enables it)
        int delaySeconds = prefs.getMindfulDelaySeconds(app.getPackageName());
        boolean askTime = prefs.isAppTimePromptEnabled()
                && !AppSessionEngine.isExemptFromDefaultMindfulDelay(app.getPackageName(), getPackageName());
        if (delaySeconds > 0 || askTime) {
            Intent mindfulIntent = new Intent(this, MindfulDelayActivity.class);
            mindfulIntent.putExtra(MindfulDelayActivity.EXTRA_PACKAGE, app.getPackageName());
            mindfulIntent.putExtra(MindfulDelayActivity.EXTRA_LABEL, app.getDisplayLabel());
            mindfulIntent.putExtra(MindfulDelayActivity.EXTRA_SECONDS, delaySeconds);
            mindfulIntent.putExtra(MindfulDelayActivity.EXTRA_ASK_TIME, askTime);
            mindfulIntent.putExtra(MindfulDelayActivity.EXTRA_RETURN_HOME_ON_CANCEL, false);
            startActivity(mindfulIntent);
            return;
        }

        // 5. Normal Launch (if delay disabled and time prompt disabled)
        AppHelper.launchApp(this, app);
    }

    private void loadApps() {
        if (!isAppsLoaded || allInstalledApps.isEmpty()) {
            allInstalledApps = AppHelper.getInstalledApps(this, prefs);
            Collections.sort(allInstalledApps);

            appMap.clear();
            for (AppItem app : allInstalledApps) {
                appMap.put(app.getPackageName(), app);
            }
            isAppsLoaded = true;
        }

        Set<String> hiddenPackages = prefs.getHiddenApps();
        List<AppItem> visibleDrawerApps = new ArrayList<>();
        for (AppItem app : allInstalledApps) {
            if (!hiddenPackages.contains(app.getPackageName())) {
                visibleDrawerApps.add(app);
            }
        }
        drawerAdapter.setApps(visibleDrawerApps);

        // Load Favorites (respects customized max count and hides hidden apps)
        int maxFavs = prefs.getHomeMaxFavorites();
        List<String> favoritePkgs = prefs.getFavorites();
        List<AppItem> favoriteApps = new ArrayList<>();
        for (String pkg : favoritePkgs) {
            if (hiddenPackages.contains(pkg)) continue;
            AppItem app = appMap.get(pkg);
            if (app != null && favoriteApps.size() < maxFavs) {
                favoriteApps.add(app);
            }
        }
        favoritesAdapter.setFavorites(favoriteApps);

        if (tvDrawerHiddenLabel != null) {
            int hiddenCount = hiddenPackages.size();
            tvDrawerHiddenLabel.setText(hiddenCount > 0
                    ? "Hidden Apps (" + hiddenCount + ")"
                    : "Hidden Apps");
        }
    }

    private void showAppManagementDialog(AppItem app) {
        boolean isFav = prefs.isFavorite(app.getPackageName());
        String favAction = isFav ? getString(R.string.remove_from_favorites) : getString(R.string.pin_to_favorites);
        boolean isNotifBlocked = prefs.getBlockedNotificationPackages().contains(app.getPackageName());
        String notifAction = isNotifBlocked ? getString(R.string.unblock_notifications) : getString(R.string.block_notifications);

        CharSequence[] options = new CharSequence[]{
                "App controls",
                favAction,
                getString(R.string.rename_app),
                getString(R.string.set_limits),
                getString(R.string.set_mindful_delay),
                notifAction,
                getString(R.string.hide_app),
                getString(R.string.app_info),
                getString(R.string.uninstall)
        };

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(app.getDisplayLabel())
                .setItems(options, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            Intent ctrlIntent = new Intent(this, AppControlsActivity.class);
                            ctrlIntent.putExtra(AppControlsActivity.EXTRA_PACKAGE, app.getPackageName());
                            startActivity(ctrlIntent);
                            break;
                        case 1:
                            if (isFav) {
                                prefs.removeFavorite(app.getPackageName());
                            } else {
                                boolean added = prefs.addFavorite(app.getPackageName());
                                if (!added) {
                                    Toast.makeText(this, "Maximum " + prefs.getHomeMaxFavorites() + " favorites allowed", Toast.LENGTH_SHORT).show();
                                }
                            }
                            loadApps();
                            break;
                        case 2:
                            showRenameAppDialog(app);
                            break;
                        case 3:
                            showSetLimitsDialog(app);
                            break;
                        case 4:
                            showMindfulDelayDialog(app);
                            break;
                        case 5:
                            toggleNotificationFilter(app);
                            break;
                        case 6:
                            prefs.hideApp(app.getPackageName());
                            loadApps();
                            break;
                        case 7:
                            AppHelper.openAppInfo(this, app.getPackageName());
                            break;
                        case 8:
                            AppHelper.uninstallApp(this, app.getPackageName());
                            break;
                    }
                })
                .show();
    }

    private void showFavoriteOptionsDialog(AppItem app) {
        CharSequence[] options = new CharSequence[]{
                "App controls",
                getString(R.string.remove_from_favorites),
                getString(R.string.rename_app),
                getString(R.string.hide_app)
        };

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(app.getDisplayLabel())
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        Intent ctrlIntent = new Intent(this, AppControlsActivity.class);
                        ctrlIntent.putExtra(AppControlsActivity.EXTRA_PACKAGE, app.getPackageName());
                        startActivity(ctrlIntent);
                    } else if (which == 1) {
                        prefs.removeFavorite(app.getPackageName());
                        loadApps();
                    } else if (which == 2) {
                        showRenameAppDialog(app);
                    } else if (which == 3) {
                        prefs.hideApp(app.getPackageName());
                        loadApps();
                        Toast.makeText(this, app.getDisplayLabel() + " moved to Hidden Apps", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void showRenameAppDialog(AppItem app) {
        final EditText input = new EditText(this);
        input.setText(app.getDisplayLabel());
        input.setTextColor(Color.WHITE);
        input.setSelectAllOnFocus(true);

        LinearLayout container = new LinearLayout(this);
        container.setPadding(60, 20, 60, 20);
        container.addView(input);

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Rename App")
                .setView(container)
                .setPositiveButton("Save", (d, w) -> {
                    String newName = input.getText().toString().trim();
                    prefs.setAppAlias(app.getPackageName(), newName.isEmpty() ? null : newName);
                    isAppsLoaded = false;
                    loadApps();
                })
                .setNeutralButton("Reset", (d, w) -> {
                    prefs.setAppAlias(app.getPackageName(), null);
                    isAppsLoaded = false;
                    loadApps();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showMindfulDelayDialog(AppItem app) {
        int globalDefault = prefs.getDefaultMindfulDelaySeconds();
        CharSequence[] durations = new CharSequence[]{
                "Use Default (" + (prefs.isGlobalMindfulDelayEnabled() ? globalDefault + "s" : "Off") + ")",
                "Disabled (0s)",
                "5 Seconds",
                "10 Seconds",
                "15 Seconds"
        };
        int checked = 0;
        if (prefs.hasCustomMindfulDelay(app.getPackageName())) {
            int custom = prefs.getMindfulDelaySeconds(app.getPackageName());
            checked = custom == 0 ? 1 : (custom == 5 ? 2 : (custom == 10 ? 3 : (custom == 15 ? 4 : 0)));
        }

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Mindful Launch Delay")
                .setSingleChoiceItems(durations, checked, (dialog, which) -> {
                    if (which == 0) {
                        prefs.resetMindfulDelayToDefault(app.getPackageName());
                    } else {
                        int sec = which == 1 ? 0 : (which == 2 ? 5 : (which == 3 ? 10 : 15));
                        prefs.setMindfulDelaySeconds(app.getPackageName(), sec);
                    }
                    dialog.dismiss();
                    Toast.makeText(this, "Mindful delay updated", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void toggleNotificationFilter(AppItem app) {
        if (!NotificationHelper.hasNotificationListenerPermission(this)) {
            new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("Notification Access Required")
                    .setMessage("Please grant Notification Access to filter notifications.")
                    .setPositiveButton("Open Settings", (d, w) -> NotificationHelper.openNotificationListenerSettings(this))
                    .setNegativeButton("Cancel", null)
                    .show();
            return;
        }

        boolean isBlocked = prefs.getBlockedNotificationPackages().contains(app.getPackageName());
        if (isBlocked) {
            prefs.unblockNotification(app.getPackageName());
            Toast.makeText(this, "Notifications allowed", Toast.LENGTH_SHORT).show();
        } else {
            prefs.blockNotification(app.getPackageName());
            Toast.makeText(this, "Notifications blocked", Toast.LENGTH_SHORT).show();
        }
    }

    private void showSetLimitsDialog(AppItem app) {
        if (!UsageTrackerEngine.hasUsageAccessPermission(this)) {
            new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("Usage Access Required")
                    .setMessage("Please grant Usage Access in system settings to enforce app limits.")
                    .setPositiveButton("Open Settings", (d, w) ->
                            startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)))
                    .setNegativeButton("Cancel", null)
                    .show();
            return;
        }

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(60, 20, 60, 20);

        final EditText hourlyInput = new EditText(this);
        hourlyInput.setHint("Hourly limit in minutes (0 for none)");
        hourlyInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        hourlyInput.setTextColor(Color.WHITE);
        hourlyInput.setHintTextColor(getResources().getColor(R.color.gray_muted));
        int currentHourly = prefs.getHourlyLimitMinutes(app.getPackageName());
        if (currentHourly > 0) hourlyInput.setText(String.valueOf(currentHourly));
        layout.addView(hourlyInput);

        final EditText weeklyInput = new EditText(this);
        weeklyInput.setHint("Weekly limit in minutes (0 for none)");
        weeklyInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        weeklyInput.setTextColor(Color.WHITE);
        weeklyInput.setHintTextColor(getResources().getColor(R.color.gray_muted));
        int currentWeekly = prefs.getWeeklyLimitMinutes(app.getPackageName());
        if (currentWeekly > 0) weeklyInput.setText(String.valueOf(currentWeekly));
        layout.addView(weeklyInput);

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(app.getDisplayLabel() + " Limits")
                .setView(layout)
                .setPositiveButton("Save", (d, w) -> {
                    String hStr = hourlyInput.getText().toString().trim();
                    String wStr = weeklyInput.getText().toString().trim();
                    int h = hStr.isEmpty() ? 0 : Integer.parseInt(hStr);
                    int wk = wStr.isEmpty() ? 0 : Integer.parseInt(wStr);
                    prefs.setHourlyLimitMinutes(app.getPackageName(), h);
                    prefs.setWeeklyLimitMinutes(app.getPackageName(), wk);

                    FocusAccessibilityService service = FocusAccessibilityService.getInstance();
                    if (service != null) {
                        service.updateServicePackageFilter();
                    }
                    Toast.makeText(this, "Limits saved", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showTodoDialog() {
        int dialogTheme = prefs.isDarkMode()
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;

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
                    tv = new TextView(MainActivity.this);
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
            new AlertDialog.Builder(MainActivity.this, dialogTheme)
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

        new AlertDialog.Builder(this, dialogTheme)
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
}
