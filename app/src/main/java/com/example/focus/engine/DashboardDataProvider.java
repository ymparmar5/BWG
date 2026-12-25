package com.example.focus.engine;

import android.app.usage.UsageEvents;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.pm.PackageManager;

import com.example.focus.data.DashboardStore;
import com.example.focus.data.FocusPreferences;
import com.example.focus.model.DashboardData;
import com.example.focus.model.DashboardData.AppUsageDetail;
import com.example.focus.model.DashboardData.DailyUsage;
import com.example.focus.model.DashboardData.TaskDailySummary;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class DashboardDataProvider {

    public static final String PKG_YOUTUBE = "com.google.android.youtube";
    public static final String PKG_INSTAGRAM = "com.instagram.android";

    public static final int EVENT_ACTIVITY_RESUMED = 1;       // MOVE_TO_FOREGROUND
    public static final int EVENT_ACTIVITY_PAUSED = 2;        // MOVE_TO_BACKGROUND
    public static final int EVENT_SCREEN_INTERACTIVE = 15;
    public static final int EVENT_SCREEN_NON_INTERACTIVE = 16;
    public static final int EVENT_KEYGUARD_HIDDEN = 18;       // API 28+
    public static final int EVENT_DEVICE_SHUTDOWN = 26;       // API 28+

    private static final long HOUR_MS = 60L * 60L * 1000L;
    private static final long DAY_MS = 24L * HOUR_MS;
    private static final long MAX_SESSION_MS = 6L * HOUR_MS;
    private static final long OPEN_DEBOUNCE_MS = 5_000L;

    private static final String[] PRODUCTIVE_KEYWORDS = {
            "docs", "sheets", "slides", "office", "word", "excel", "powerpoint",
            "notion", "obsidian", "note", "keep", "calendar", "calc", "kindle",
            "classroom", "coursera", "udemy", "duolingo", "anki", "pdf", "acrobat",
            "evernote", "todo", "task", "ticktick", "forest", "pomodoro", "mail",
            "gmail", "outlook", "zoom", "teams", "slack", "github", "termux",
            "book", "reader", "study", "learn", "khanacademy", "dictionary", "drive"
    };

    private static final String[] DISTRACTING_KEYWORDS = {
            "youtube", "instagram", "facebook", "snapchat", "tiktok", "musically",
            "twitter", "x.android", "reddit", "netflix", "primevideo", "hotstar",
            "twitch", "pinterest", "discord", "pubg", "freefire", "clash", "candy",
            "game", "whatsapp", "telegram", "reels", "shorts"
    };

    public static class RawEvent {
        public final String packageName;
        public final int eventType;
        public final long timestamp;

        public RawEvent(String packageName, int eventType, long timestamp) {
            this.packageName = packageName;
            this.eventType = eventType;
            this.timestamp = timestamp;
        }
    }

    public static class ComputedStats {
        public int unlocksToday;
        public int unlocksThisWeek;
        public int unlocksThisMonth;
        public long screenTimeTodayMs;
        public long screenTimeThisWeekMs;
        public final long[] hourlyUsageTodayMs = new long[24];
        public final long[] dailyUsageMs = new long[7];
        public final Map<String, Long> appTimeTodayMs = new HashMap<>();
        public final Map<String, Integer> appOpensToday = new HashMap<>();
        public final Map<String, Long> appLastOpenedTodayMs = new HashMap<>();
    }

    public static long getStartOfToday(long nowMs) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(nowMs);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    public static long getStartOfWeek(long nowMs) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(nowMs);
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        if (cal.getTimeInMillis() > nowMs) {
            cal.add(Calendar.WEEK_OF_YEAR, -1);
        }
        return cal.getTimeInMillis();
    }

    public static long getStartOfMonth(long nowMs) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(nowMs);
        cal.set(Calendar.DAY_OF_MONTH, 1);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    public static long[] getLastNDaysStarts(long startOfToday, int days) {
        long[] starts = new long[days];
        Calendar cal = Calendar.getInstance();
        for (int i = 0; i < days; i++) {
            cal.setTimeInMillis(startOfToday);
            cal.add(Calendar.DAY_OF_YEAR, i - (days - 1));
            starts[i] = cal.getTimeInMillis();
        }
        return starts;
    }

    public static int classifyApp(String pkg,
                                  String label,
                                  Set<String> customProductive,
                                  Set<String> unmarkedProductive,
                                  Set<String> blockedApps) {
        if (pkg == null) return DashboardData.CAT_OTHER;

        // 1. User's explicit Productive choice always wins
        if (customProductive != null && customProductive.contains(pkg)) {
            return DashboardData.CAT_PRODUCTIVE;
        }

        // 2. Blocked apps are always Distracting
        if (blockedApps != null && blockedApps.contains(pkg)) {
            return DashboardData.CAT_DISTRACTING;
        }

        String combined = (pkg + " " + (label != null ? label : "")).toLowerCase(Locale.US);

        // 3. Default distracting social/video/game apps
        for (String kw : DISTRACTING_KEYWORDS) {
            if (combined.contains(kw)) {
                return DashboardData.CAT_DISTRACTING;
            }
        }

        // 4. Default productive apps (unless user explicitly unmarked)
        if (unmarkedProductive == null || !unmarkedProductive.contains(pkg)) {
            for (String kw : PRODUCTIVE_KEYWORDS) {
                if (combined.contains(kw)) {
                    return DashboardData.CAT_PRODUCTIVE;
                }
            }
        }

        return DashboardData.CAT_OTHER;
    }

    /**
     * Pure single-pass calculation from raw UsageEvents (unit-testable).
     */
    public static ComputedStats computeFromEvents(List<RawEvent> events,
                                                  String ownPackageName,
                                                  long nowMs) {
        ComputedStats out = new ComputedStats();
        if (events == null || events.isEmpty()) {
            return out;
        }

        long startOfToday = getStartOfToday(nowMs);
        long startOfWeek = getStartOfWeek(nowMs);
        long startOfMonth = getStartOfMonth(nowMs);
        long[] dayStarts = getLastNDaysStarts(startOfToday, 7);

        int kgToday = 0, kgWeek = 0, kgMonth = 0;
        int siToday = 0, siWeek = 0, siMonth = 0;

        String activePkg = null;
        long activeStartMs = -1L;
        String lastForegroundPkg = null;
        long lastPauseMs = -1L;

        for (RawEvent ev : events) {
            long ts = ev.timestamp;
            if (ts > nowMs) continue;
            int type = ev.eventType;

            if (type == EVENT_KEYGUARD_HIDDEN) {
                if (ts >= startOfMonth) kgMonth++;
                if (ts >= startOfWeek) kgWeek++;
                if (ts >= startOfToday) kgToday++;
                continue;
            }
            if (type == EVENT_SCREEN_INTERACTIVE) {
                if (ts >= startOfMonth) siMonth++;
                if (ts >= startOfWeek) siWeek++;
                if (ts >= startOfToday) siToday++;
                continue;
            }
            if (type == EVENT_SCREEN_NON_INTERACTIVE || type == EVENT_DEVICE_SHUTDOWN) {
                if (activePkg != null) {
                    recordSpan(out, activePkg, activeStartMs, ts, ownPackageName, startOfToday, startOfWeek, dayStarts);
                    activePkg = null;
                    activeStartMs = -1L;
                }
                lastForegroundPkg = null;
                continue;
            }

            String pkg = ev.packageName;
            if (pkg == null || pkg.isEmpty()) continue;

            if (type == EVENT_ACTIVITY_RESUMED) {
                if (activePkg != null && !activePkg.equals(pkg)) {
                    recordSpan(out, activePkg, activeStartMs, ts, ownPackageName, startOfToday, startOfWeek, dayStarts);
                }

                boolean isNewOpen = !pkg.equals(lastForegroundPkg)
                        || lastPauseMs < 0L
                        || (ts - lastPauseMs) > OPEN_DEBOUNCE_MS;

                activePkg = pkg;
                activeStartMs = ts;
                lastForegroundPkg = pkg;

                if (ts >= startOfToday && !pkg.equals(ownPackageName)) {
                    Long prevLast = out.appLastOpenedTodayMs.get(pkg);
                    if (prevLast == null || ts > prevLast) {
                        out.appLastOpenedTodayMs.put(pkg, ts);
                    }
                    if (isNewOpen) {
                        Integer prevOpens = out.appOpensToday.get(pkg);
                        out.appOpensToday.put(pkg, (prevOpens == null ? 0 : prevOpens) + 1);
                    }
                }
            } else if (type == EVENT_ACTIVITY_PAUSED) {
                if (pkg.equals(activePkg)) {
                    recordSpan(out, activePkg, activeStartMs, ts, ownPackageName, startOfToday, startOfWeek, dayStarts);
                    activePkg = null;
                    activeStartMs = -1L;
                    lastPauseMs = ts;
                }
            }
        }

        if (activePkg != null && activeStartMs >= 0L) {
            recordSpan(out, activePkg, activeStartMs, nowMs, ownPackageName, startOfToday, startOfWeek, dayStarts);
        }

        out.unlocksToday = kgToday > 0 ? kgToday : siToday;
        out.unlocksThisWeek = kgWeek > 0 ? kgWeek : siWeek;
        out.unlocksThisMonth = kgMonth > 0 ? kgMonth : siMonth;
        return out;
    }

    private static void recordSpan(ComputedStats out,
                                   String pkg,
                                   long rawStart,
                                   long rawEnd,
                                   String ownPackageName,
                                   long startOfToday,
                                   long startOfWeek,
                                   long[] dayStarts) {
        if (pkg == null || pkg.equals(ownPackageName) || rawEnd <= rawStart) return;
        long end = Math.min(rawEnd, rawStart + MAX_SESSION_MS);

        for (int i = 0; i < 7; i++) {
            long dayStart = dayStarts[i];
            long dayEnd = (i < 6) ? dayStarts[i + 1] : (dayStart + DAY_MS);
            long overlapStart = Math.max(rawStart, dayStart);
            long overlapEnd = Math.min(end, dayEnd);
            if (overlapEnd > overlapStart) {
                out.dailyUsageMs[i] += (overlapEnd - overlapStart);
            }
        }

        if (end > startOfWeek) {
            long weekOverlap = end - Math.max(rawStart, startOfWeek);
            if (weekOverlap > 0) out.screenTimeThisWeekMs += weekOverlap;
        }

        if (end > startOfToday) {
            long todayStart = Math.max(rawStart, startOfToday);
            long todayOverlap = end - todayStart;
            if (todayOverlap > 0) {
                out.screenTimeTodayMs += todayOverlap;
                Long prevApp = out.appTimeTodayMs.get(pkg);
                out.appTimeTodayMs.put(pkg, (prevApp == null ? 0L : prevApp) + todayOverlap);

                Calendar cal = Calendar.getInstance();
                cal.setTimeInMillis(startOfToday);
                for (int h = 0; h < 24; h++) {
                    long hourStart = cal.getTimeInMillis();
                    cal.add(Calendar.HOUR_OF_DAY, 1);
                    long hourEnd = cal.getTimeInMillis();
                    long hStart = Math.max(todayStart, hourStart);
                    long hEnd = Math.min(end, hourEnd);
                    if (hEnd > hStart) {
                        out.hourlyUsageTodayMs[h] += (hEnd - hStart);
                    }
                }
            }
        }
    }

    public static DashboardData loadDashboardData(Context context) {
        return loadDashboardDataForRange(context, 1);
    }

    public static DashboardData loadDashboardDataForRange(Context context, int requestedDays) {
        final int rangeDays = (requestedDays == 7 || requestedDays == 15 || requestedDays == 30) ? requestedDays : 1;

        FocusPreferences prefs = new FocusPreferences(context);
        Set<String> customProductive = prefs.getProductiveApps();
        Set<String> unmarkedProductive = prefs.getUnmarkedProductiveApps();
        Set<String> blockedApps = prefs.getBlockedApps();

        DashboardStore store = DashboardStore.getInstance(context);
        long now = System.currentTimeMillis();
        long startOfToday = getStartOfToday(now);
        long[] rangeStarts = getLastNDaysStarts(startOfToday, rangeDays);
        long rangeStartMs = rangeStarts[0];

        String rangeStartKey = DashboardStore.formatDayKey(rangeStartMs);
        String todayKey = DashboardStore.formatDayKey(startOfToday);

        int ytBlockedRange = store.getBlockedCountRange(DashboardStore.TARGET_YT_SHORTS, rangeStartKey, todayKey);
        int ytBlockedTotal = store.getTotalBlockedCount(DashboardStore.TARGET_YT_SHORTS);
        int igBlockedRange = store.getBlockedCountRange(DashboardStore.TARGET_IG_REELS, rangeStartKey, todayKey);
        int igBlockedTotal = store.getTotalBlockedCount(DashboardStore.TARGET_IG_REELS);
        int waBlockedRange = store.getBlockedCountRange(DashboardStore.TARGET_WA_STATUS, rangeStartKey, todayKey);
        int waBlockedTotal = store.getTotalBlockedCount(DashboardStore.TARGET_WA_STATUS);

        List<TaskDailySummary> taskHistory = store.getTaskHistoryRange(rangeStartKey, todayKey);
        Map<String, Long> taskByDay = store.getTaskDailyTotalsMap(rangeStartKey, todayKey);
        long taskFocusMs = 0L;
        for (TaskDailySummary t : taskHistory) {
            taskFocusMs += t.getTotalDurationMs();
        }

        if (!UsageTrackerEngine.hasUsageAccessPermission(context)) {
            return buildEmptyData(rangeDays, rangeStarts, taskHistory, taskFocusMs,
                    ytBlockedRange, ytBlockedTotal, igBlockedRange, igBlockedTotal, waBlockedRange, waBlockedTotal);
        }

        UsageStatsManager usm = (UsageStatsManager) context.getSystemService(Context.USAGE_STATS_SERVICE);
        if (usm == null) {
            return buildEmptyData(rangeDays, rangeStarts, taskHistory, taskFocusMs,
                    ytBlockedRange, ytBlockedTotal, igBlockedRange, igBlockedTotal, waBlockedRange, waBlockedTotal);
        }

        String ownPkg = context.getPackageName();
        PackageManager pm = context.getPackageManager();
        Map<String, String> labelCache = new HashMap<>();

        long startOfWeek = getStartOfWeek(now);
        long startOfMonth = getStartOfMonth(now);
        long[] sevenStarts = getLastNDaysStarts(startOfToday, 7);
        long eventQueryStart = Math.min(startOfMonth, Math.min(startOfWeek, sevenStarts[0]));

        // Track per-app opens/last-opened/unlocks + exact hourly productive split for today
        int kgToday = 0, kgWeek = 0, kgMonth = 0, kgRange = 0;
        int siToday = 0, siWeek = 0, siMonth = 0, siRange = 0;

        long[] hourlyTotalMs = new long[24];
        long[] hourlyProductiveMs = new long[24];
        long[] periodTotalMs = new long[rangeDays];
        long[] periodProductiveMs = new long[rangeDays];

        Map<String, Long> rangeAppMs = new HashMap<>();
        Map<String, Integer> rangeAppOpens = new HashMap<>();
        Map<String, Long> rangeAppLastMs = new HashMap<>();
        Map<String, Long> eventDayTotals = new HashMap<>();

        long screenTimeTodayMs = 0L;
        long screenTimeWeekMs = 0L;

        UsageEvents usageEvents = usm.queryEvents(Math.min(eventQueryStart, rangeStartMs), now);
        if (usageEvents != null) {
            UsageEvents.Event ev = new UsageEvents.Event();
            String activePkg = null;
            long activeStartMs = -1L;
            String lastFgPkg = null;
            long lastPauseMs = -1L;

            while (usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(ev);
                long ts = ev.getTimeStamp();
                if (ts > now) continue;
                int type = ev.getEventType();

                if (type == EVENT_KEYGUARD_HIDDEN) {
                    if (ts >= startOfMonth) kgMonth++;
                    if (ts >= startOfWeek) kgWeek++;
                    if (ts >= startOfToday) kgToday++;
                    if (ts >= rangeStartMs) kgRange++;
                    continue;
                }
                if (type == EVENT_SCREEN_INTERACTIVE) {
                    if (ts >= startOfMonth) siMonth++;
                    if (ts >= startOfWeek) siWeek++;
                    if (ts >= startOfToday) siToday++;
                    if (ts >= rangeStartMs) siRange++;
                    continue;
                }
                if (type == EVENT_SCREEN_NON_INTERACTIVE || type == EVENT_DEVICE_SHUTDOWN) {
                    if (activePkg != null) {
                        applyEventSpan(activePkg, activeStartMs, ts, ownPkg, startOfToday, startOfWeek,
                                rangeStarts, rangeDays, pm, labelCache, customProductive, unmarkedProductive, blockedApps,
                                hourlyTotalMs, hourlyProductiveMs, periodTotalMs, periodProductiveMs,
                                rangeAppMs, eventDayTotals);
                        screenTimeTodayMs = sumArray(hourlyTotalMs);
                        if (ts > startOfWeek && !ownPkg.equals(activePkg)) {
                            long wDelta = Math.min(ts, activeStartMs + MAX_SESSION_MS) - Math.max(activeStartMs, startOfWeek);
                            if (wDelta > 0L) screenTimeWeekMs += wDelta;
                        }
                        activePkg = null;
                        activeStartMs = -1L;
                    }
                    lastFgPkg = null;
                    continue;
                }

                String pkg = ev.getPackageName();
                if (pkg == null || pkg.isEmpty()) continue;

                if (type == EVENT_ACTIVITY_RESUMED) {
                    if (activePkg != null && !activePkg.equals(pkg)) {
                        applyEventSpan(activePkg, activeStartMs, ts, ownPkg, startOfToday, startOfWeek,
                                rangeStarts, rangeDays, pm, labelCache, customProductive, unmarkedProductive, blockedApps,
                                hourlyTotalMs, hourlyProductiveMs, periodTotalMs, periodProductiveMs,
                                rangeAppMs, eventDayTotals);
                        if (ts > startOfWeek && !ownPkg.equals(activePkg)) {
                            long wDelta = Math.min(ts, activeStartMs + MAX_SESSION_MS) - Math.max(activeStartMs, startOfWeek);
                            if (wDelta > 0L) screenTimeWeekMs += wDelta;
                        }
                    }

                    boolean isNewOpen = !pkg.equals(lastFgPkg) || lastPauseMs < 0L || (ts - lastPauseMs) > OPEN_DEBOUNCE_MS;
                    activePkg = pkg;
                    activeStartMs = ts;
                    lastFgPkg = pkg;

                    if (ts >= rangeStartMs && !pkg.equals(ownPkg)) {
                        Long prevLast = rangeAppLastMs.get(pkg);
                        if (prevLast == null || ts > prevLast) {
                            rangeAppLastMs.put(pkg, ts);
                        }
                        if (isNewOpen) {
                            Integer prevOpens = rangeAppOpens.get(pkg);
                            rangeAppOpens.put(pkg, (prevOpens == null ? 0 : prevOpens) + 1);
                        }
                    }
                } else if (type == EVENT_ACTIVITY_PAUSED) {
                    if (pkg.equals(activePkg)) {
                        applyEventSpan(activePkg, activeStartMs, ts, ownPkg, startOfToday, startOfWeek,
                                rangeStarts, rangeDays, pm, labelCache, customProductive, unmarkedProductive, blockedApps,
                                hourlyTotalMs, hourlyProductiveMs, periodTotalMs, periodProductiveMs,
                                rangeAppMs, eventDayTotals);
                        if (ts > startOfWeek && !ownPkg.equals(activePkg)) {
                            long wDelta = Math.min(ts, activeStartMs + MAX_SESSION_MS) - Math.max(activeStartMs, startOfWeek);
                            if (wDelta > 0L) screenTimeWeekMs += wDelta;
                        }
                        activePkg = null;
                        activeStartMs = -1L;
                        lastPauseMs = ts;
                    }
                }
            }

            if (activePkg != null && activeStartMs >= 0L) {
                applyEventSpan(activePkg, activeStartMs, now, ownPkg, startOfToday, startOfWeek,
                        rangeStarts, rangeDays, pm, labelCache, customProductive, unmarkedProductive, blockedApps,
                        hourlyTotalMs, hourlyProductiveMs, periodTotalMs, periodProductiveMs,
                        rangeAppMs, eventDayTotals);
                if (now > startOfWeek && !ownPkg.equals(activePkg)) {
                    long wDelta = Math.min(now, activeStartMs + MAX_SESSION_MS) - Math.max(activeStartMs, startOfWeek);
                    if (wDelta > 0L) screenTimeWeekMs += wDelta;
                }
            }
            screenTimeTodayMs = sumArray(hourlyTotalMs);
        }

        // Fill older days (for 15D / 1M or OEM gaps) using INTERVAL_DAILY buckets without double counting
        if (rangeDays > 1 || rangeAppMs.isEmpty()) {
            List<UsageStats> dailyBuckets = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, rangeStartMs, now);
            if (dailyBuckets != null && !dailyBuckets.isEmpty()) {
                for (UsageStats stat : dailyBuckets) {
                    if (stat == null || ownPkg.equals(stat.getPackageName())) continue;
                    long ms = stat.getTotalTimeInForeground();
                    if (ms <= 0L) continue;
                    long mid = (stat.getFirstTimeStamp() + stat.getLastTimeStamp()) / 2L;
                    int dayIdx = findDayIndex(rangeStarts, mid);
                    if (dayIdx < 0) continue;

                    String dayKey = DashboardStore.formatDayKey(rangeStarts[dayIdx]);
                    // Only fill days that had NO raw events (prevents double-counting)
                    if (eventDayTotals.containsKey(dayKey)) continue;

                    String pkg = stat.getPackageName();
                    String label = resolveLabel(pm, labelCache, pkg);
                    int cat = classifyApp(pkg, label, customProductive, unmarkedProductive, blockedApps);
                    periodTotalMs[dayIdx] += ms;
                    if (cat == DashboardData.CAT_PRODUCTIVE) {
                        periodProductiveMs[dayIdx] += ms;
                    }
                    Long prevApp = rangeAppMs.get(pkg);
                    rangeAppMs.put(pkg, (prevApp == null ? 0L : prevApp) + ms);

                    long lastUsed = stat.getLastTimeUsed();
                    Long prevLast = rangeAppLastMs.get(pkg);
                    if (prevLast == null || lastUsed > prevLast) {
                        rangeAppLastMs.put(pkg, lastUsed);
                    }
                }
            }
        }

        // Fallback if today had zero raw events (some OEM quirks)
        if (rangeDays == 1 && rangeAppMs.isEmpty()) {
            Map<String, UsageStats> todayAgg = usm.queryAndAggregateUsageStats(startOfToday, now);
            if (todayAgg != null) {
                long aggTotal = 0L;
                long aggProd = 0L;
                for (Map.Entry<String, UsageStats> entry : todayAgg.entrySet()) {
                    String pkg = entry.getKey();
                    UsageStats stat = entry.getValue();
                    if (ownPkg.equals(pkg) || stat == null) continue;
                    long ms = stat.getTotalTimeInForeground();
                    if (ms <= 0L) continue;
                    String label = resolveLabel(pm, labelCache, pkg);
                    int cat = classifyApp(pkg, label, customProductive, unmarkedProductive, blockedApps);
                    rangeAppMs.put(pkg, ms);
                    rangeAppLastMs.put(pkg, stat.getLastTimeUsed());
                    aggTotal += ms;
                    if (cat == DashboardData.CAT_PRODUCTIVE) aggProd += ms;
                }
                if (aggTotal > 0L) {
                    screenTimeTodayMs = aggTotal;
                    periodTotalMs[0] = aggTotal;
                    periodProductiveMs[0] = aggProd;
                }
            }
        }

        // Build per-app details & category totals for the selected range
        long totalMobileMs = 0L;
        long productiveAppsMs = 0L;
        long distractingAppsMs = 0L;
        long otherAppsMs = 0L;

        List<AppUsageDetail> details = new ArrayList<>();
        AppUsageDetail ytDetail = null;
        AppUsageDetail igDetail = null;

        for (Map.Entry<String, Long> entry : rangeAppMs.entrySet()) {
            String pkg = entry.getKey();
            long ms = entry.getValue();
            if (ms <= 0L) continue;
            totalMobileMs += ms;
            String label = resolveLabel(pm, labelCache, pkg);
            int cat = classifyApp(pkg, label, customProductive, unmarkedProductive, blockedApps);
            if (cat == DashboardData.CAT_PRODUCTIVE) productiveAppsMs += ms;
            else if (cat == DashboardData.CAT_DISTRACTING) distractingAppsMs += ms;
            else otherAppsMs += ms;
        }

        for (Map.Entry<String, Long> entry : rangeAppMs.entrySet()) {
            String pkg = entry.getKey();
            long ms = entry.getValue();
            int opens = rangeAppOpens.containsKey(pkg) ? rangeAppOpens.get(pkg) : 0;
            long lastOpened = rangeAppLastMs.containsKey(pkg) ? rangeAppLastMs.get(pkg) : 0L;
            if (ms <= 0L && opens <= 0) continue;

            String label = resolveLabel(pm, labelCache, pkg);
            int cat = classifyApp(pkg, label, customProductive, unmarkedProductive, blockedApps);
            int pct = totalMobileMs > 0L ? (int) ((ms * 100L) / totalMobileMs) : 0;
            AppUsageDetail detail = new AppUsageDetail(pkg, label, ms, opens, lastOpened, pct, cat);
            details.add(detail);

            if (PKG_YOUTUBE.equals(pkg)) ytDetail = detail;
            else if (PKG_INSTAGRAM.equals(pkg)) igDetail = detail;
        }

        Collections.sort(details, new Comparator<AppUsageDetail>() {
            @Override
            public int compare(AppUsageDetail a, AppUsageDetail b) {
                return Long.compare(b.getUsageMs(), a.getUsageMs());
            }
        });

        if (ytDetail == null) {
            ytDetail = new AppUsageDetail(PKG_YOUTUBE, resolveLabel(pm, labelCache, PKG_YOUTUBE),
                    0L, 0, 0L, 0, DashboardData.CAT_DISTRACTING);
        }
        if (igDetail == null) {
            igDetail = new AppUsageDetail(PKG_INSTAGRAM, resolveLabel(pm, labelCache, PKG_INSTAGRAM),
                    0L, 0, 0L, 0, DashboardData.CAT_DISTRACTING);
        }

        // Build period bar entries (adding logged task time onto each day's productive portion, capped to total)
        List<DailyUsage> periodDays = new ArrayList<>(rangeDays);
        for (int i = 0; i < rangeDays; i++) {
            String dayKey = DashboardStore.formatDayKey(rangeStarts[i]);
            long taskDayMs = taskByDay.containsKey(dayKey) ? taskByDay.get(dayKey) : 0L;
            long dayTotal = Math.max(periodTotalMs[i], taskDayMs);
            long dayProd = Math.min(dayTotal, periodProductiveMs[i] + taskDayMs);
            periodDays.add(new DailyUsage(dayKey, rangeStarts[i], dayTotal, dayProd));
        }

        List<DailyUsage> sevenDays = periodDays.size() >= 7
                ? new ArrayList<>(periodDays.subList(periodDays.size() - 7, periodDays.size()))
                : new ArrayList<>(periodDays);

        // Include logged task focus time in productive bucket cleanly
        long effectiveTotal = Math.max(totalMobileMs, productiveAppsMs + distractingAppsMs + otherAppsMs);
        long totalProductive = Math.min(effectiveTotal, productiveAppsMs + taskFocusMs);
        long overflow = Math.max(0L, (productiveAppsMs + taskFocusMs) - productiveAppsMs);
        long adjustedOther = Math.max(0L, otherAppsMs - overflow);
        long adjustedDistracting = Math.max(0L, effectiveTotal - totalProductive - adjustedOther);

        int unlocksToday = kgToday > 0 ? kgToday : siToday;
        int unlocksWeek = kgWeek > 0 ? kgWeek : siWeek;
        int unlocksMonth = kgMonth > 0 ? kgMonth : siMonth;
        int unlocksInRange = kgRange > 0 ? kgRange : siRange;

        return new DashboardData(
                true,
                rangeDays,
                unlocksToday,
                unlocksWeek,
                unlocksMonth,
                unlocksInRange,
                screenTimeTodayMs,
                Math.max(screenTimeWeekMs, screenTimeTodayMs),
                effectiveTotal,
                totalProductive,
                adjustedDistracting,
                adjustedOther,
                taskFocusMs,
                details,
                ytDetail,
                igDetail,
                ytBlockedRange, ytBlockedTotal,
                igBlockedRange, igBlockedTotal,
                waBlockedRange, waBlockedTotal,
                hourlyTotalMs,
                hourlyProductiveMs,
                sevenDays,
                periodDays,
                taskHistory
        );
    }

    private static void applyEventSpan(String pkg,
                                       long rawStart,
                                       long rawEnd,
                                       String ownPkg,
                                       long startOfToday,
                                       long startOfWeek,
                                       long[] rangeStarts,
                                       int rangeDays,
                                       PackageManager pm,
                                       Map<String, String> labelCache,
                                       Set<String> customProductive,
                                       Set<String> unmarkedProductive,
                                       Set<String> blockedApps,
                                       long[] hourlyTotalMs,
                                       long[] hourlyProductiveMs,
                                       long[] periodTotalMs,
                                       long[] periodProductiveMs,
                                       Map<String, Long> rangeAppMs,
                                       Map<String, Long> eventDayTotals) {
        if (pkg == null || pkg.equals(ownPkg) || rawEnd <= rawStart) return;
        long end = Math.min(rawEnd, rawStart + MAX_SESSION_MS);
        String label = resolveLabel(pm, labelCache, pkg);
        int cat = classifyApp(pkg, label, customProductive, unmarkedProductive, blockedApps);
        boolean isProd = (cat == DashboardData.CAT_PRODUCTIVE);

        long totalInRange = 0L;
        for (int i = 0; i < rangeDays; i++) {
            long dStart = rangeStarts[i];
            long dEnd = (i < rangeDays - 1) ? rangeStarts[i + 1] : (dStart + DAY_MS);
            long oStart = Math.max(rawStart, dStart);
            long oEnd = Math.min(end, dEnd);
            if (oEnd > oStart) {
                long delta = oEnd - oStart;
                periodTotalMs[i] += delta;
                if (isProd) periodProductiveMs[i] += delta;
                totalInRange += delta;

                String dk = DashboardStore.formatDayKey(dStart);
                Long prevDay = eventDayTotals.get(dk);
                eventDayTotals.put(dk, (prevDay == null ? 0L : prevDay) + delta);
            }
        }

        if (totalInRange > 0L) {
            Long prevApp = rangeAppMs.get(pkg);
            rangeAppMs.put(pkg, (prevApp == null ? 0L : prevApp) + totalInRange);
        }

        if (end > startOfToday) {
            long tStart = Math.max(rawStart, startOfToday);
            Calendar cal = Calendar.getInstance();
            cal.setTimeInMillis(startOfToday);
            for (int h = 0; h < 24; h++) {
                long hStart = cal.getTimeInMillis();
                cal.add(Calendar.HOUR_OF_DAY, 1);
                long hEnd = cal.getTimeInMillis();
                long oStart = Math.max(tStart, hStart);
                long oEnd = Math.min(end, hEnd);
                if (oEnd > oStart) {
                    long delta = oEnd - oStart;
                    hourlyTotalMs[h] += delta;
                    if (isProd) hourlyProductiveMs[h] += delta;
                }
            }
        }
    }

    private static int findDayIndex(long[] dayStarts, long timestampMs) {
        for (int i = 0; i < dayStarts.length; i++) {
            long dStart = dayStarts[i];
            long dEnd = (i < dayStarts.length - 1) ? dayStarts[i + 1] : (dStart + DAY_MS);
            if (timestampMs >= dStart && timestampMs < dEnd) {
                return i;
            }
        }
        return -1;
    }

    private static long sumArray(long[] arr) {
        long s = 0L;
        for (long v : arr) s += v;
        return s;
    }

    private static DashboardData buildEmptyData(int rangeDays,
                                                long[] rangeStarts,
                                                List<TaskDailySummary> taskHistory,
                                                long taskFocusMs,
                                                int ytBlockedRange, int ytBlockedTotal,
                                                int igBlockedRange, int igBlockedTotal,
                                                int waBlockedRange, int waBlockedTotal) {
        List<DailyUsage> emptyDays = new ArrayList<>();
        for (int i = 0; i < rangeDays; i++) {
            emptyDays.add(new DailyUsage(DashboardStore.formatDayKey(rangeStarts[i]), rangeStarts[i], 0L, 0L));
        }
        return new DashboardData(
                false, rangeDays, 0, 0, 0, 0, 0L, 0L, 0L, 0L, 0L, 0L, taskFocusMs,
                new ArrayList<AppUsageDetail>(),
                new AppUsageDetail(PKG_YOUTUBE, "YouTube", 0L, 0, 0L, 0, DashboardData.CAT_DISTRACTING),
                new AppUsageDetail(PKG_INSTAGRAM, "Instagram", 0L, 0, 0L, 0, DashboardData.CAT_DISTRACTING),
                ytBlockedRange, ytBlockedTotal,
                igBlockedRange, igBlockedTotal,
                waBlockedRange, waBlockedTotal,
                new long[24],
                new long[24],
                emptyDays,
                emptyDays,
                taskHistory
        );
    }

    private static String resolveLabel(PackageManager pm, Map<String, String> cache, String pkg) {
        String cached = cache.get(pkg);
        if (cached != null) return cached;
        String label = pkg;
        try {
            label = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception ignored) {
            if (PKG_YOUTUBE.equals(pkg)) label = "YouTube";
            else if (PKG_INSTAGRAM.equals(pkg)) label = "Instagram";
        }
        cache.put(pkg, label);
        return label;
    }
}
