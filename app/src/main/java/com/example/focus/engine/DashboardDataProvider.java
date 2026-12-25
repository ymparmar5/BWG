package com.example.focus.engine;

import android.app.usage.UsageEvents;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.pm.PackageManager;

import com.example.focus.data.DashboardStore;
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
import java.util.Map;

public class DashboardDataProvider {

    public static final String PKG_YOUTUBE = "com.google.android.youtube";
    public static final String PKG_INSTAGRAM = "com.instagram.android";

    // Event type constants (numeric literals keep minSdk 24 safe without API 28/29 lint errors)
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
        public final long[] dailyUsageMs = new long[7]; // index 0 = 6 days ago, index 6 = today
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

    public static long[] getLastSevenDayStarts(long startOfToday) {
        long[] starts = new long[7];
        Calendar cal = Calendar.getInstance();
        for (int i = 0; i < 7; i++) {
            cal.setTimeInMillis(startOfToday);
            cal.add(Calendar.DAY_OF_YEAR, i - 6);
            starts[i] = cal.getTimeInMillis();
        }
        return starts;
    }

    /**
     * Pure single-pass calculation from raw UsageEvents (unit-testable without Android mocks).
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
        long[] dayStarts = getLastSevenDayStarts(startOfToday);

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

        // 7-day buckets (handles midnight crossings accurately)
        for (int i = 0; i < 7; i++) {
            long dayStart = dayStarts[i];
            long dayEnd = dayStart + DAY_MS;
            long overlapStart = Math.max(rawStart, dayStart);
            long overlapEnd = Math.min(end, dayEnd);
            if (overlapEnd > overlapStart) {
                out.dailyUsageMs[i] += (overlapEnd - overlapStart);
            }
        }

        // Calendar week total
        if (end > startOfWeek) {
            long weekOverlap = end - Math.max(rawStart, startOfWeek);
            if (weekOverlap > 0) {
                out.screenTimeThisWeekMs += weekOverlap;
            }
        }

        // Today total, per-app total, and 24-hour distribution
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
        DashboardStore store = DashboardStore.getInstance(context);
        int ytBlockedToday = store.getBlockedCountToday(DashboardStore.TARGET_YT_SHORTS);
        int ytBlockedTotal = store.getTotalBlockedCount(DashboardStore.TARGET_YT_SHORTS);
        int igBlockedToday = store.getBlockedCountToday(DashboardStore.TARGET_IG_REELS);
        int igBlockedTotal = store.getTotalBlockedCount(DashboardStore.TARGET_IG_REELS);
        int waBlockedToday = store.getBlockedCountToday(DashboardStore.TARGET_WA_STATUS);
        int waBlockedTotal = store.getTotalBlockedCount(DashboardStore.TARGET_WA_STATUS);
        List<TaskDailySummary> taskHistory = store.getTaskHistoryToday();

        long now = System.currentTimeMillis();
        long startOfToday = getStartOfToday(now);
        long[] dayStarts = getLastSevenDayStarts(startOfToday);

        if (!UsageTrackerEngine.hasUsageAccessPermission(context)) {
            List<DailyUsage> emptyDays = new ArrayList<>();
            for (int i = 0; i < 7; i++) {
                emptyDays.add(new DailyUsage(DashboardStore.formatDayKey(dayStarts[i]), dayStarts[i], 0L));
            }
            return new DashboardData(
                    false, 0, 0, 0, 0L, 0L,
                    new ArrayList<AppUsageDetail>(),
                    new AppUsageDetail(PKG_YOUTUBE, "YouTube", 0L, 0, 0L, 0),
                    new AppUsageDetail(PKG_INSTAGRAM, "Instagram", 0L, 0, 0L, 0),
                    ytBlockedToday, ytBlockedTotal,
                    igBlockedToday, igBlockedTotal,
                    waBlockedToday, waBlockedTotal,
                    new long[24],
                    emptyDays,
                    taskHistory
            );
        }

        UsageStatsManager usm = (UsageStatsManager) context.getSystemService(Context.USAGE_STATS_SERVICE);
        if (usm == null) {
            List<DailyUsage> emptyDays = new ArrayList<>();
            for (int i = 0; i < 7; i++) {
                emptyDays.add(new DailyUsage(DashboardStore.formatDayKey(dayStarts[i]), dayStarts[i], 0L));
            }
            return new DashboardData(
                    false, 0, 0, 0, 0L, 0L,
                    new ArrayList<AppUsageDetail>(),
                    new AppUsageDetail(PKG_YOUTUBE, "YouTube", 0L, 0, 0L, 0),
                    new AppUsageDetail(PKG_INSTAGRAM, "Instagram", 0L, 0, 0L, 0),
                    ytBlockedToday, ytBlockedTotal,
                    igBlockedToday, igBlockedTotal,
                    waBlockedToday, waBlockedTotal,
                    new long[24],
                    emptyDays,
                    taskHistory
            );
        }

        String ownPkg = context.getPackageName();
        long startOfWeek = getStartOfWeek(now);
        long startOfMonth = getStartOfMonth(now);
        long queryStart = Math.min(startOfMonth, Math.min(startOfWeek, dayStarts[0]));

        // Single queryEvents pass over the needed window
        List<RawEvent> rawEvents = new ArrayList<>();
        UsageEvents usageEvents = usm.queryEvents(queryStart, now);
        if (usageEvents != null) {
            UsageEvents.Event reusable = new UsageEvents.Event();
            while (usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(reusable);
                int type = reusable.getEventType();
                if (type == EVENT_ACTIVITY_RESUMED
                        || type == EVENT_ACTIVITY_PAUSED
                        || type == EVENT_SCREEN_INTERACTIVE
                        || type == EVENT_SCREEN_NON_INTERACTIVE
                        || type == EVENT_KEYGUARD_HIDDEN
                        || type == EVENT_DEVICE_SHUTDOWN) {
                    rawEvents.add(new RawEvent(reusable.getPackageName(), type, reusable.getTimeStamp()));
                }
            }
        }

        ComputedStats computed = computeFromEvents(rawEvents, ownPkg, now);

        // Fallback via queryUsageStats for days outside OEM raw event retention window
        List<UsageStats> dailyBuckets = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, dayStarts[0], now);
        if (dailyBuckets != null && !dailyBuckets.isEmpty()) {
            long[] fallbackDays = new long[7];
            for (UsageStats stat : dailyBuckets) {
                if (stat == null || ownPkg.equals(stat.getPackageName())) continue;
                long ms = stat.getTotalTimeInForeground();
                if (ms <= 0L) continue;
                long mid = (stat.getFirstTimeStamp() + stat.getLastTimeStamp()) / 2L;
                for (int i = 0; i < 7; i++) {
                    if (mid >= dayStarts[i] && mid < dayStarts[i] + DAY_MS) {
                        fallbackDays[i] += ms;
                        break;
                    }
                }
            }
            for (int i = 0; i < 7; i++) {
                if (computed.dailyUsageMs[i] == 0L && fallbackDays[i] > 0L) {
                    computed.dailyUsageMs[i] = fallbackDays[i];
                    if (dayStarts[i] >= startOfWeek) {
                        computed.screenTimeThisWeekMs += fallbackDays[i];
                    }
                }
            }
        }

        // Fallback for today's per-app breakdown if raw events were unavailable
        if (computed.appTimeTodayMs.isEmpty()) {
            Map<String, UsageStats> todayAgg = usm.queryAndAggregateUsageStats(startOfToday, now);
            if (todayAgg != null) {
                long aggTotal = 0L;
                for (Map.Entry<String, UsageStats> entry : todayAgg.entrySet()) {
                    String pkg = entry.getKey();
                    UsageStats stat = entry.getValue();
                    if (ownPkg.equals(pkg) || stat == null) continue;
                    long ms = stat.getTotalTimeInForeground();
                    if (ms <= 0L) continue;
                    computed.appTimeTodayMs.put(pkg, ms);
                    computed.appLastOpenedTodayMs.put(pkg, stat.getLastTimeUsed());
                    aggTotal += ms;
                }
                if (computed.screenTimeTodayMs == 0L && aggTotal > 0L) {
                    computed.screenTimeTodayMs = aggTotal;
                    computed.dailyUsageMs[6] = aggTotal;
                    computed.screenTimeThisWeekMs = Math.max(computed.screenTimeThisWeekMs, aggTotal);
                }
            }
        }

        PackageManager pm = context.getPackageManager();
        Map<String, String> labelCache = new HashMap<>();
        List<AppUsageDetail> details = new ArrayList<>();
        AppUsageDetail ytDetail = null;
        AppUsageDetail igDetail = null;

        for (Map.Entry<String, Long> entry : computed.appTimeTodayMs.entrySet()) {
            String pkg = entry.getKey();
            long usageMs = entry.getValue();
            int opens = computed.appOpensToday.containsKey(pkg) ? computed.appOpensToday.get(pkg) : 0;
            long lastOpened = computed.appLastOpenedTodayMs.containsKey(pkg) ? computed.appLastOpenedTodayMs.get(pkg) : 0L;
            if (usageMs <= 0L && opens <= 0) continue;

            String label = resolveLabel(pm, labelCache, pkg);
            int pct = computed.screenTimeTodayMs > 0L
                    ? (int) ((usageMs * 100L) / computed.screenTimeTodayMs)
                    : 0;
            AppUsageDetail detail = new AppUsageDetail(pkg, label, usageMs, opens, lastOpened, pct);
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
            ytDetail = new AppUsageDetail(PKG_YOUTUBE, resolveLabel(pm, labelCache, PKG_YOUTUBE), 0L, 0, 0L, 0);
        }
        if (igDetail == null) {
            igDetail = new AppUsageDetail(PKG_INSTAGRAM, resolveLabel(pm, labelCache, PKG_INSTAGRAM), 0L, 0, 0L, 0);
        }

        List<DailyUsage> sevenDays = new ArrayList<>(7);
        for (int i = 0; i < 7; i++) {
            sevenDays.add(new DailyUsage(
                    DashboardStore.formatDayKey(dayStarts[i]),
                    dayStarts[i],
                    computed.dailyUsageMs[i]
            ));
        }

        return new DashboardData(
                true,
                computed.unlocksToday,
                computed.unlocksThisWeek,
                computed.unlocksThisMonth,
                computed.screenTimeTodayMs,
                computed.screenTimeThisWeekMs,
                details,
                ytDetail,
                igDetail,
                ytBlockedToday, ytBlockedTotal,
                igBlockedToday, igBlockedTotal,
                waBlockedToday, waBlockedTotal,
                computed.hourlyUsageTodayMs,
                sevenDays,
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
