package com.example.focus.service;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import com.example.focus.data.DashboardStore;
import com.example.focus.util.AppLogger;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.AppSessionEngine;
import com.example.focus.engine.PomodoroEngine;
import com.example.focus.engine.RuleMatcherEngine;
import com.example.focus.engine.RuleModel;
import com.example.focus.engine.ShortsReelCounterEngine;
import com.example.focus.engine.UsageTrackerEngine;
import com.example.focus.engine.WebBlockerEngine;
import com.example.focus.model.BlockProfile;
import com.example.focus.ui.BlockedInterceptActivity;
import com.example.focus.ui.MindfulDelayActivity;

import java.lang.ref.WeakReference;
import java.util.Locale;
import java.util.Map;

public class FocusAccessibilityService extends AccessibilityService {

    public static final String TAG = "FOCUS_INSPECTOR";
    private static final long ACTION_DEBOUNCE_MS = 1200;
    private static final long SCAN_THROTTLE_MS = 200; // Fast response inside YT/IG/WA only; bypassed for all other apps

    private static WeakReference<FocusAccessibilityService> instanceRef;
    private FocusPreferences prefs;
    private long lastActionTime = 0;
    private long lastContentScanTime = 0;
    private long continuousSessionStartTime = 0;
    private long lastMindfulAlertTime = 0;
    private volatile boolean isScreenOn = true;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private ScreenStateReceiver screenReceiver;
    private OverlayTimeController overlayTimeController;
    private final ShortsReelCounterEngine shortsReelCounter = new ShortsReelCounterEngine();
    private String currentForegroundPkg = "";
    private Runnable sessionExpiryRunnable;

    private class ScreenStateReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || intent.getAction() == null) return;
            String action = intent.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                isScreenOn = false;
                continuousSessionStartTime = 0;
                cancelSessionExpiryTimer();
                AppSessionEngine.pauseActiveSession(prefs, System.currentTimeMillis());
                if (overlayTimeController != null) overlayTimeController.onScreenOff();
            } else if (Intent.ACTION_SCREEN_ON.equals(action) || Intent.ACTION_USER_PRESENT.equals(action)) {
                isScreenOn = true;
                continuousSessionStartTime = SystemClock.elapsedRealtime();
                if (Intent.ACTION_USER_PRESENT.equals(action) && prefs != null) {
                    prefs.incrementTodayUnlockCount();
                }
                if (overlayTimeController != null) overlayTimeController.refreshVisibility();
                checkAndScheduleSessionTimer(currentForegroundPkg);
            }
        }
    }

    public static FocusAccessibilityService getInstance() {
        return instanceRef != null ? instanceRef.get() : null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instanceRef = new WeakReference<>(this);
        prefs = new FocusPreferences(this);
        overlayTimeController = new OverlayTimeController(this, prefs);
        continuousSessionStartTime = SystemClock.elapsedRealtime();

        screenReceiver = new ScreenStateReceiver();
        registerScreenReceiverSafe();
    }

    private void registerScreenReceiverSafe() {
        try {
            ContextCompat.registerReceiver(this, screenReceiver, buildScreenFilter(), ContextCompat.RECEIVER_NOT_EXPORTED);
        } catch (Exception e) {
            AppLogger.warn(TAG, "Failed to register screen receiver", e);
        }
    }

    private IntentFilter buildScreenFilter() {
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        return filter;
    }

    private static void safeRecycle(AccessibilityNodeInfo node) {
        if (node == null) return;
        if (Build.VERSION.SDK_INT >= 34) return;
        try {
            node.recycle();
        } catch (IllegalStateException ignored) {
        }
    }

    private void safeStartActivity(Intent intent) {
        try {
            startActivity(intent);
        } catch (Exception e) {
            AppLogger.warn(TAG, "Failed to start activity", e);
        }
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instanceRef = new WeakReference<>(this);
        updateServicePackageFilter();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        cancelSessionExpiryTimer();
        if (overlayTimeController != null) {
            overlayTimeController.hide();
        }
        if (screenReceiver != null) {
            try {
                unregisterReceiver(screenReceiver);
            } catch (Exception ignored) {}
        }
        if (instanceRef != null && instanceRef.get() == this) {
            instanceRef = null;
        }
    }

    public void updateServicePackageFilter() {
        AccessibilityServiceInfo info = getServiceInfo();
        if (info == null) return;

        // Monitor all packages so bed time, limits, and continuous mindfulness work across the OS
        info.packageNames = null;
        setServiceInfo(info);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || prefs == null || !isScreenOn) return;

        CharSequence pkgSeq = event.getPackageName();
        if (pkgSeq == null) return;
        String packageName = pkgSeq.toString();

        if (packageName.equals(getPackageName())) {
            shortsReelCounter.onLeftApp(currentForegroundPkg);
            currentForegroundPkg = packageName;
            cancelSessionExpiryTimer();
            AppSessionEngine.pauseActiveSession(prefs, System.currentTimeMillis());
            if (overlayTimeController != null) {
                overlayTimeController.onForegroundPackageChanged(packageName);
            }
            return;
        }

        int eventType = event.getEventType();
        long now = SystemClock.elapsedRealtime();

        // FAST PATH: For content/click/selection/scroll events, completely bypass processing
        // unless it is an active content-blocking or unblocked Shorts/Reels counting target.
        boolean isScrollEvent = eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED;
        if (eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            if (!isContentInspectionTarget(packageName)) {
                return; // Zero CPU/RAM overhead for 99% of apps on the phone
            }
            long throttle = isActiveBlockingTarget(packageName) ? SCAN_THROTTLE_MS : 450L;
            if (now - lastContentScanTime < throttle) {
                return;
            }
        } else if (eventType == AccessibilityEvent.TYPE_VIEW_CLICKED
                || eventType == AccessibilityEvent.TYPE_VIEW_SELECTED
                || isScrollEvent) {
            if (!isContentInspectionTarget(packageName)) {
                return;
            }
            if (isScrollEvent && !isActiveBlockingTarget(packageName) && (now - lastContentScanTime < 350L)) {
                return;
            }
        }

        if (continuousSessionStartTime == 0) {
            continuousSessionStartTime = now;
        }

        // FAST PATH: Never interfere with GPay, UPI, wallet, or banking apps (hide overlays immediately)
        if (AppSessionEngine.isPaymentOrBankingApp(packageName)) {
            currentForegroundPkg = packageName;
            cancelSessionExpiryTimer();
            AppSessionEngine.pauseActiveSession(prefs, System.currentTimeMillis());
            if (overlayTimeController != null) {
                overlayTimeController.hide();
            }
            return;
        }

        // EMERGENCY EXIT: Temporarily pause blockers, timers, delays & overlays (auto-resumes).
        // Always-on 18+ safety protection stays enforced on browsers & WebViews!
        if (prefs.isEmergencyExitActive()) {
            currentForegroundPkg = packageName;
            cancelSessionExpiryTimer();
            if (overlayTimeController != null) {
                overlayTimeController.hide();
            }
            if (WebBlockerEngine.shouldInspectForAdultContent(packageName)) {
                AccessibilityNodeInfo adultRoot = getRootInActiveWindow();
                if (adultRoot != null) {
                    try {
                        String detectedUrl = WebBlockerEngine.extractBrowserUrl(adultRoot);
                        java.util.Set<String> safetyDomains = prefs.getDynamicBlocklistDomains();
                        if (detectedUrl != null && WebBlockerEngine.isBlockedUrl(detectedUrl, safetyDomains)) {
                            prefs.incrementBlockedAppLaunchesCount();
                            String category = WebBlockerEngine.getMatchedCategory(detectedUrl, safetyDomains);
                            performGlobalAction(GLOBAL_ACTION_BACK);
                            launchTakeoverScreen(
                                    "Safe Browsing Protection",
                                    "Blocked: " + category,
                                    "18+ sites, explicit images/GIFs, adult dating, and gambling content are always blocked.",
                                    "Stay Focused & Safe",
                                    "Always-On 18+ Protection",
                                    false,
                                    0L
                            );
                        }
                    } finally {
                        safeRecycle(adultRoot);
                    }
                }
            }
            return;
        }

        // 1. Continuous Screen Time Mindfulness Alert (Evaluated on window changes)
        if (prefs.isMindfulnessReminderEnabled() && eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            long continuousMs = now - continuousSessionStartTime;
            long reminderThresholdMs = prefs.getMindfulnessReminderMinutes() * 60 * 1000L;
            if (continuousMs >= reminderThresholdMs && (now - lastMindfulAlertTime) >= reminderThresholdMs) {
                lastMindfulAlertTime = now;
                long totalScreenTime = UsageTrackerEngine.getTodayTotalDeviceUsageSeconds(this);
                launchTakeoverScreen(
                        "Mindfulness Reminder",
                        prefs.getMindfulnessReminderMinutes() + "-Minute Screen Time Alert",
                        "You have been using your phone continuously for " + prefs.getMindfulnessReminderMinutes() + " minutes.\nTake a mindful breath, relax your posture, and rest your eyes.",
                        "Total device screen time today: " + UsageTrackerEngine.formatDuration(totalScreenTime),
                        "Continuous session: " + UsageTrackerEngine.formatDuration(continuousMs / 1000),
                        true
                );
                return;
            }
        }

        // 2-5. App Blocklist, Bedtime, Limits & Block Profiles (Only on window state changed)
        if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            // Never interrupt active WhatsApp voice/video calls with any blocker
            if (RuleMatcherEngine.isActiveWhatsAppCallScreen(packageName, event.getClassName())) {
                return;
            }

            // Named Block Profiles Check
            BlockProfile activeProfile = prefs.getActiveBlockProfileForPackage(this, packageName);
            if (activeProfile != null && activeProfile.isBlockAppLaunch()) {
                prefs.incrementBlockedAppLaunchesCount();
                long appUsage = UsageTrackerEngine.getTodayAppUsageSeconds(this, packageName);
                long unlockAt = activeProfile.getUnlockTimeWallMs(this, packageName);
                launchTakeoverScreen(
                        getAppDisplayName(packageName),
                        activeProfile.getName() + " Active",
                        "App is blocked by your '" + activeProfile.getName() + "' block rule.",
                        "Time spent today: " + UsageTrackerEngine.formatDuration(appUsage),
                        activeProfile.getActiveStatusBanner(this, packageName),
                        false,
                        unlockAt,
                        packageName
                );
                return;
            }

            // Strict Pomodoro Focus Mode: show intercept with live remaining unlock time
            long strictFocusEndMs = PomodoroEngine.getStrictFocusEndWallMs(this);
            if (strictFocusEndMs > 0L && prefs.isAppBlocked(packageName)) {
                prefs.incrementBlockedAppLaunchesCount();
                long appUsage = UsageTrackerEngine.getTodayAppUsageSeconds(this, packageName);
                launchTakeoverScreen(
                        getAppDisplayName(packageName),
                        "Focus Session Active",
                        "App is blocked during your active Pomodoro focus session.",
                        "Time spent today: " + UsageTrackerEngine.formatDuration(appUsage),
                        "Blocked until Pomodoro ends",
                        false,
                        strictFocusEndMs,
                        packageName
                );
                return;
            }

            // Strict App Blocklist Check
            if (prefs.isAppBlocked(packageName)) {
                prefs.incrementBlockedAppLaunchesCount();
                long appUsage = UsageTrackerEngine.getTodayAppUsageSeconds(this, packageName);
                launchTakeoverScreen(
                        getAppDisplayName(packageName),
                        "App Blocked",
                        "This app is blocked by your Focus Mode configuration.",
                        "Time spent on this app today: " + UsageTrackerEngine.formatDuration(appUsage),
                        "Blocked by Focus Mode",
                        false,
                        0L,
                        packageName
                );
                return;
            }

            // Bedtime ("Bad Time") Schedule Check
            if (prefs.isBedtimeModeEnabled() && prefs.isBedtimeActiveNow()) {
                if (!isAllowedDuringBedtime(packageName)) {
                    prefs.incrementBlockedAppLaunchesCount();
                    long appUsage = UsageTrackerEngine.getTodayAppUsageSeconds(this, packageName);
                    long bedtimeUnlockAt = prefs.getNextBedtimeEndWallMs();
                    launchTakeoverScreen(
                            getAppDisplayName(packageName),
                            "Bedtime Mode Active",
                            String.format(Locale.US, "It is bedtime (%02d:%02d - %02d:%02d). Time to sleep and recharge.",
                                    prefs.getBedtimeStartHour(), prefs.getBedtimeStartMinute(),
                                    prefs.getBedtimeEndHour(), prefs.getBedtimeEndMinute()),
                            "Time spent on this app today: " + UsageTrackerEngine.formatDuration(appUsage),
                            String.format(Locale.US, "Unlocks at %02d:%02d", prefs.getBedtimeEndHour(), prefs.getBedtimeEndMinute()),
                            false,
                            bedtimeUnlockAt,
                            packageName
                    );
                    return;
                }
            }

            // Usage Limits & Focus Schedules
            UsageTrackerEngine.ViolationResult violation =
                    UsageTrackerEngine.checkLimitOrScheduleViolation(this, prefs, packageName);
            if (violation != null) {
                prefs.incrementBlockedAppLaunchesCount();
                long appUsage = UsageTrackerEngine.getTodayAppUsageSeconds(this, packageName);
                launchTakeoverScreen(
                        getAppDisplayName(packageName),
                        violation.title,
                        violation.detail,
                        "Time spent today: " + UsageTrackerEngine.formatDuration(appUsage),
                        violation.unlockTime,
                        false,
                        violation.unlockAtWallMs,
                        packageName
                );
                return;
            }

            // Track foreground app for floating time display + foreground-only session timer / mindful delay
            currentForegroundPkg = packageName;
            if (!AppSessionEngine.isExemptFromAccessibilityPrompt(this, packageName)) {
                long wallNow = System.currentTimeMillis();
                AppSessionEngine.AppSession activeSession = prefs.getActiveAppSession();

                // Pause any DIFFERENT app's session immediately when switching away
                if (activeSession != null && activeSession.isRunning()
                        && !packageName.equals(activeSession.packageName)) {
                    AppSessionEngine.pauseActiveSession(prefs, wallNow);
                    activeSession = prefs.getActiveAppSession();
                }

                if (AppSessionEngine.isSessionExpired(activeSession, packageName, wallNow)) {
                    enforceSessionExpired(packageName, activeSession);
                    return;
                } else if (AppSessionEngine.isSessionActive(activeSession, packageName, wallNow)) {
                    // Resume timer only while this exact app is in the foreground on screen
                    AppSessionEngine.resumeActiveSessionIfMatches(prefs, packageName, wallNow);
                    activeSession = prefs.getActiveAppSession();
                    scheduleSessionExpiryTimer(packageName, activeSession);
                } else {
                    int delaySec = prefs.getMindfulDelaySeconds(packageName);
                    boolean askTime = prefs.isAppTimePromptEnabled();
                    if (delaySec > 0 || askTime) {
                        cancelSessionExpiryTimer();
                        if (now - lastActionTime >= ACTION_DEBOUNCE_MS) {
                            lastActionTime = now;
                            launchMindfulDelayScreen(packageName, delaySec, askTime);
                        }
                        return;
                    }
                }
            } else {
                cancelSessionExpiryTimer();
                AppSessionEngine.pauseActiveSession(prefs, System.currentTimeMillis());
            }

            if (overlayTimeController != null) {
                overlayTimeController.onForegroundPackageChanged(packageName);
            }
        }

        // Record content scan timestamp to enforce rate-limiting
        lastContentScanTime = now;

        // 6. Always-On 18+ Adult, Image/GIF Search, Dating & Gambling Blocker + User-Selected Blocked Websites
        if (WebBlockerEngine.shouldInspectForAdultContent(packageName)) {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root != null) {
                try {
                    String detectedUrl = WebBlockerEngine.extractBrowserUrl(root);
                    if (detectedUrl != null) {
                        java.util.Set<String> safetyDomains = prefs.getDynamicBlocklistDomains();
                        if (WebBlockerEngine.isBlockedUrl(detectedUrl, safetyDomains)) {
                            prefs.incrementBlockedAppLaunchesCount();
                            String category = WebBlockerEngine.getMatchedCategory(detectedUrl, safetyDomains);
                            performGlobalAction(GLOBAL_ACTION_BACK);
                            launchTakeoverScreen(
                                    "Safe Browsing Protection",
                                    "Blocked: " + category,
                                    "18+ sites, explicit images/GIFs, adult dating, and gambling content are always blocked.",
                                    "Stay Focused & Safe",
                                    "Always-On 18+ Protection",
                                    false,
                                    0L
                            );
                            return;
                        }

                        if (WebBlockerEngine.shouldInspectForUserBlockedSites(packageName)) {
                            java.util.Set<String> userSites = prefs.getCustomBlockedDomains();
                            String matchedSite = WebBlockerEngine.getMatchedUserBlockedSite(detectedUrl, userSites);
                            if (matchedSite != null) {
                                prefs.incrementBlockedAppLaunchesCount();
                                performGlobalAction(GLOBAL_ACTION_BACK);
                                launchTakeoverScreen(
                                        matchedSite,
                                        "Website Blocked",
                                        "This website and its subdomains/short links are blocked by your Focus site list.",
                                        "Stay Focused",
                                        "Blocked Website List",
                                        false,
                                        0L
                                );
                                return;
                            }
                        }
                    }
                } finally {
                    safeRecycle(root);
                }
            }
        }

        // 7. Content Blocker OR Unblocked Shorts/Reels Watcher Counter
        boolean isYouTube = "com.google.android.youtube".equals(packageName);
        boolean isInstagram = "com.instagram.android".equals(packageName);
        boolean isWhatsApp = "com.whatsapp".equals(packageName) || "com.whatsapp.w4b".equals(packageName);

        boolean shouldBlockThisPkg = prefs.isBlockerEnabled()
                && ((isYouTube && prefs.isBlockYouTubeShortsEnabled())
                || (isInstagram && prefs.isBlockInstagramReelsEnabled())
                || (isWhatsApp && prefs.isBlockWhatsAppStatusEnabled()));

        boolean shouldCountThisPkg = (isYouTube || isInstagram) && !shouldBlockThisPkg;

        if (!shouldBlockThisPkg && !shouldCountThisPkg) {
            return;
        }

        if (shouldBlockThisPkg && now - lastActionTime < ACTION_DEBOUNCE_MS) {
            return;
        }

        // Always keep WhatsApp / WA Business chatting and calling completely unblocked
        if (isWhatsApp && RuleMatcherEngine.isProtectedChatOrCallScreen(packageName, event.getClassName())) {
            return;
        }

        // Fast class-name check (catches WhatsApp StatusPlaybackActivity, Instagram ClipsViewer, etc. instantly)
        RuleMatcherEngine.MatchResult classHit = RuleMatcherEngine.checkEventClassName(packageName, event.getClassName());
        if (classHit.isBlocked && shouldBlockThisPkg) {
            AccessibilityNodeInfo rootForNav = getRootInActiveWindow();
            try {
                handleShortContentBlocked(packageName, classHit.matchedPattern, now, rootForNav, true);
            } finally {
                safeRecycle(rootForNav);
            }
            return;
        }

        Map<String, RuleModel> rulesMap = prefs.getRulesMap();
        String ruleKey = isWhatsApp ? "com.whatsapp" : packageName;
        RuleModel rule = rulesMap.get(ruleKey);
        if (rule == null) {
            return;
        }

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;

        boolean debugMode = prefs.isBlockerDebugMode();
        RuleMatcherEngine.InspectorCallback inspector = debugMode ? log -> {
            Log.d(TAG, "[" + packageName + "] " + log);
            prefs.addInspectorLog(packageName + " | " + log);
        } : null;

        try {
            RuleMatcherEngine.MatchResult result = RuleMatcherEngine.evaluateAccessibilityNode(root, packageName, rule, inspector);
            boolean matchedShortOrReel = result.isBlocked || classHit.isBlocked;

            if (shouldBlockThisPkg) {
                if (matchedShortOrReel) {
                    handleShortContentBlocked(packageName,
                            result.isBlocked ? result.matchedPattern : classHit.matchedPattern,
                            now,
                            root,
                            classHit.isBlocked);
                }
            } else if (shouldCountThisPkg) {
                String fingerprint = matchedShortOrReel ? RuleMatcherEngine.extractClipFingerprint(root) : "";
                boolean shouldInc = shortsReelCounter.shouldIncrement(
                        packageName, matchedShortOrReel, fingerprint, isScrollEvent, now);
                if (shouldInc) {
                    String target = isYouTube
                            ? DashboardStore.TARGET_YT_SHORTS_WATCHED
                            : DashboardStore.TARGET_IG_REELS_WATCHED;
                    DashboardStore.getInstance(this).incrementWatchedCount(target);
                    if (overlayTimeController != null) {
                        overlayTimeController.onWatchedCountUpdated();
                    }
                    Log.d(TAG, "Counted watched clip in " + packageName + " fp=" + fingerprint);
                }
            }
        } finally {
            safeRecycle(root);
        }
    }

    private void handleShortContentBlocked(String packageName,
                                           String matchedPattern,
                                           long now,
                                           AccessibilityNodeInfo root,
                                           boolean isFullscreenActivity) {
        Log.w(TAG, "Content blocked in " + packageName + " by rule: " + matchedPattern);

        String counterTarget = null;
        String featureName = "Distraction";
        String destination = "Home";
        if ("com.google.android.youtube".equals(packageName)) {
            counterTarget = DashboardStore.TARGET_YT_SHORTS;
            featureName = "YouTube Shorts";
            destination = "YouTube Home";
        } else if ("com.instagram.android".equals(packageName)) {
            counterTarget = DashboardStore.TARGET_IG_REELS;
            featureName = "Instagram Reels";
            destination = "Instagram Home";
        } else if ("com.whatsapp".equals(packageName) || "com.whatsapp.w4b".equals(packageName)) {
            counterTarget = DashboardStore.TARGET_WA_STATUS;
            featureName = "WhatsApp Status";
            destination = "Chats";
        }

        lastActionTime = now;
        if (counterTarget != null) {
            DashboardStore.getInstance(this).incrementBlockedCount(counterTarget);
        }
        prefs.incrementBlockedAppLaunchesCount();

        // Navigate back to the app's own home page (Chats / Home feed) instead of closing the app!
        boolean navigatedInApp = false;
        if (!isFullscreenActivity && root != null) {
            navigatedInApp = RuleMatcherEngine.tryClickAppHomeTab(root, packageName);
        }
        if (!navigatedInApp) {
            performGlobalAction(GLOBAL_ACTION_BACK);
        }

        final String msg = featureName + " closed • back to " + destination;
        mainHandler.post(() -> Toast.makeText(getApplicationContext(), msg, Toast.LENGTH_SHORT).show());
    }

    private boolean isActiveBlockingTarget(String packageName) {
        if (!prefs.isBlockerEnabled()) return false;
        if ("com.google.android.youtube".equals(packageName) && prefs.isBlockYouTubeShortsEnabled()) return true;
        if ("com.instagram.android".equals(packageName) && prefs.isBlockInstagramReelsEnabled()) return true;
        if (("com.whatsapp".equals(packageName) || "com.whatsapp.w4b".equals(packageName))
                && prefs.isBlockWhatsAppStatusEnabled()) return true;
        return false;
    }

    private boolean isContentInspectionTarget(String packageName) {
        // Always inspect YouTube & Instagram so we can either block OR count Shorts/Reels
        if ("com.google.android.youtube".equals(packageName)) return true;
        if ("com.instagram.android".equals(packageName)) return true;
        if (("com.whatsapp".equals(packageName) || "com.whatsapp.w4b".equals(packageName))
                && prefs.isBlockerEnabled() && prefs.isBlockWhatsAppStatusEnabled()) return true;
        if (WebBlockerEngine.shouldInspectForAdultContent(packageName)) return true;
        return false;
    }

    private void launchTakeoverScreen(String appLabel, String title, String detail, String usageToday, String unlockTime, boolean isMindfulAlert) {
        launchTakeoverScreen(appLabel, title, detail, usageToday, unlockTime, isMindfulAlert, 0L, null);
    }

    private void launchTakeoverScreen(String appLabel, String title, String detail, String usageToday, String unlockTime, boolean isMindfulAlert, long unlockAtWallMs) {
        launchTakeoverScreen(appLabel, title, detail, usageToday, unlockTime, isMindfulAlert, unlockAtWallMs, null);
    }

    private void launchTakeoverScreen(String appLabel, String title, String detail, String usageToday, String unlockTime, boolean isMindfulAlert, long unlockAtWallMs, String targetPackage) {
        long now = SystemClock.elapsedRealtime();
        if (now - lastActionTime < ACTION_DEBOUNCE_MS) {
            return;
        }
        lastActionTime = now;

        Intent intercept = new Intent(this, BlockedInterceptActivity.class);
        intercept.putExtra(BlockedInterceptActivity.EXTRA_APP_LABEL, appLabel);
        intercept.putExtra(BlockedInterceptActivity.EXTRA_TITLE, title);
        intercept.putExtra(BlockedInterceptActivity.EXTRA_DETAIL, detail);
        intercept.putExtra(BlockedInterceptActivity.EXTRA_USAGE_TODAY, usageToday);
        intercept.putExtra(BlockedInterceptActivity.EXTRA_UNLOCK_TIME, unlockTime);
        intercept.putExtra(BlockedInterceptActivity.EXTRA_IS_MINDFUL_ALERT, isMindfulAlert);
        intercept.putExtra(BlockedInterceptActivity.EXTRA_UNLOCK_AT_WALL_MS, unlockAtWallMs);
        if (targetPackage != null && !targetPackage.isEmpty()) {
            intercept.putExtra(BlockedInterceptActivity.EXTRA_TARGET_PACKAGE, targetPackage);
        }
        intercept.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP
                        | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        );
        safeStartActivity(intercept);

        mainHandler.post(() -> Toast.makeText(getApplicationContext(), "Blocked by Focus Mode", Toast.LENGTH_SHORT).show());
    }

    private boolean isAllowedDuringBedtime(String packageName) {
        if (packageName == null) return true;
        if (packageName.equals(getPackageName())) return true;
        if ("com.android.systemui".equals(packageName)) return true;
        if ("android".equals(packageName)) return true;
        if (packageName.contains("dialer") || packageName.contains("telecom") || packageName.contains("incallui")) return true;
        if (packageName.contains("mms") || packageName.contains("messaging")) return true;
        if (packageName.contains("deskclock") || packageName.contains("alarmclock")) return true;
        if (packageName.contains("settings")) return true;
        return false;
    }

    private String getAppDisplayName(String packageName) {
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString();
        } catch (Exception e) {
            return packageName;
        }
    }

    public void onSessionUpdated(String packageName) {
        if (prefs == null) return;
        currentForegroundPkg = packageName != null ? packageName : "";
        checkAndScheduleSessionTimer(currentForegroundPkg);
        if (overlayTimeController != null) {
            overlayTimeController.onForegroundPackageChanged(currentForegroundPkg);
        }
    }

    public void refreshOverlayState() {
        if (overlayTimeController != null) {
            overlayTimeController.refreshVisibility();
        }
    }

    private void checkAndScheduleSessionTimer(String packageName) {
        cancelSessionExpiryTimer();
        if (prefs == null || packageName == null || packageName.isEmpty()) return;
        if (packageName.equals(getPackageName())) return;
        if (AppSessionEngine.isExemptFromAccessibilityPrompt(this, packageName)) return;

        long wallNow = System.currentTimeMillis();
        AppSessionEngine.AppSession session = prefs.getActiveAppSession();
        if (AppSessionEngine.isSessionExpired(session, packageName, wallNow)) {
            enforceSessionExpired(packageName, session);
        } else if (AppSessionEngine.isSessionActive(session, packageName, wallNow)) {
            AppSessionEngine.resumeActiveSessionIfMatches(prefs, packageName, wallNow);
            scheduleSessionExpiryTimer(packageName, prefs.getActiveAppSession());
        }
    }

    private void scheduleSessionExpiryTimer(String packageName, AppSessionEngine.AppSession session) {
        cancelSessionExpiryTimer();
        if (session == null || session.isUnlimited() || !isScreenOn) return;
        long remainingMs = AppSessionEngine.getRemainingMs(session, System.currentTimeMillis());
        if (remainingMs <= 0L) {
            enforceSessionExpired(packageName, session);
            return;
        }
        sessionExpiryRunnable = () -> {
            if (!isScreenOn || !packageName.equals(currentForegroundPkg)) {
                return;
            }
            AppSessionEngine.AppSession latest = prefs.getActiveAppSession();
            if (AppSessionEngine.isSessionExpired(latest, packageName, System.currentTimeMillis())) {
                enforceSessionExpired(packageName, latest);
            }
        };
        mainHandler.postDelayed(sessionExpiryRunnable, remainingMs);
    }

    private void cancelSessionExpiryTimer() {
        if (sessionExpiryRunnable != null) {
            mainHandler.removeCallbacks(sessionExpiryRunnable);
            sessionExpiryRunnable = null;
        }
    }

    private void enforceSessionExpired(String packageName, AppSessionEngine.AppSession session) {
        cancelSessionExpiryTimer();
        if (overlayTimeController != null) {
            overlayTimeController.hide();
        }
        String label = (session != null && session.appLabel != null && !session.appLabel.isEmpty())
                ? session.appLabel : getAppDisplayName(packageName);
        int plannedMinutes = session != null ? session.allocatedMinutes : 0;

        int action = prefs.getTimeExpiredAction();
        if (action == FocusPreferences.TIME_EXPIRED_ACTION_AUTO_CLOSE) {
            AppSessionEngine.clearSession(prefs);
            performGlobalAction(GLOBAL_ACTION_HOME);
            mainHandler.post(() -> Toast.makeText(getApplicationContext(),
                    "Time's up for " + label + " • Closed by Focus", Toast.LENGTH_LONG).show());
        } else {
            long appUsage = UsageTrackerEngine.getTodayAppUsageSeconds(this, packageName);
            Intent intercept = new Intent(this, BlockedInterceptActivity.class);
            intercept.putExtra(BlockedInterceptActivity.EXTRA_APP_LABEL, label);
            intercept.putExtra(BlockedInterceptActivity.EXTRA_TITLE, "Time's Up");
            intercept.putExtra(BlockedInterceptActivity.EXTRA_DETAIL,
                    plannedMinutes > 0
                            ? "You planned to spend " + plannedMinutes + " min on " + label + ".\nClose now or extend mindfully."
                            : "Your session time for " + label + " has ended.");
            intercept.putExtra(BlockedInterceptActivity.EXTRA_USAGE_TODAY,
                    "Time spent on this app today: " + UsageTrackerEngine.formatDuration(appUsage));
            intercept.putExtra(BlockedInterceptActivity.EXTRA_UNLOCK_TIME, "Session Expired");
            intercept.putExtra(BlockedInterceptActivity.EXTRA_IS_TIME_EXPIRED, true);
            intercept.putExtra(BlockedInterceptActivity.EXTRA_TARGET_PACKAGE, packageName);
            intercept.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_CLEAR_TOP
                            | Intent.FLAG_ACTIVITY_SINGLE_TOP
                            | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            );
            safeStartActivity(intercept);
        }
    }

    private void launchMindfulDelayScreen(String packageName, int delaySeconds, boolean askTime) {
        Intent mindful = new Intent(this, MindfulDelayActivity.class);
        mindful.putExtra(MindfulDelayActivity.EXTRA_PACKAGE, packageName);
        mindful.putExtra(MindfulDelayActivity.EXTRA_LABEL, getAppDisplayName(packageName));
        mindful.putExtra(MindfulDelayActivity.EXTRA_SECONDS, delaySeconds);
        mindful.putExtra(MindfulDelayActivity.EXTRA_ASK_TIME, askTime);
        mindful.putExtra(MindfulDelayActivity.EXTRA_RETURN_HOME_ON_CANCEL, true);
        mindful.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP
                        | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        );
        safeStartActivity(mindful);
    }

    public boolean expandNotificationShade() {
        return performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS);
    }

    public boolean lockScreenDevice() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
        }
        return false;
    }

    @Override
    public void onInterrupt() {
    }
}
