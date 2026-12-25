package com.example.focus.model;

import java.util.List;

public class DashboardData {

    public static final int CAT_OTHER = 0;
    public static final int CAT_PRODUCTIVE = 1;
    public static final int CAT_DISTRACTING = 2;

    public static class AppUsageDetail {
        private final String packageName;
        private final String appLabel;
        private final long usageMs;
        private final int openCount;
        private final long lastOpenedMs;
        private final long averageSessionMs;
        private final int percentage;
        private final int category;

        public AppUsageDetail(String packageName,
                              String appLabel,
                              long usageMs,
                              int openCount,
                              long lastOpenedMs,
                              int percentage) {
            this(packageName, appLabel, usageMs, openCount, lastOpenedMs, percentage, CAT_OTHER);
        }

        public AppUsageDetail(String packageName,
                              String appLabel,
                              long usageMs,
                              int openCount,
                              long lastOpenedMs,
                              int percentage,
                              int category) {
            this.packageName = packageName;
            this.appLabel = appLabel;
            this.usageMs = Math.max(0L, usageMs);
            this.openCount = Math.max(0, openCount);
            this.lastOpenedMs = Math.max(0L, lastOpenedMs);
            this.averageSessionMs = this.openCount > 0 ? this.usageMs / this.openCount : 0L;
            this.percentage = percentage;
            this.category = category;
        }

        public String getPackageName() {
            return packageName;
        }

        public String getAppLabel() {
            return appLabel;
        }

        public long getUsageMs() {
            return usageMs;
        }

        public int getOpenCount() {
            return openCount;
        }

        public long getLastOpenedMs() {
            return lastOpenedMs;
        }

        public long getAverageSessionMs() {
            return averageSessionMs;
        }

        public int getPercentage() {
            return percentage;
        }

        public int getCategory() {
            return category;
        }
    }

    public static class DailyUsage {
        private final String dayKey;
        private final long dayStartMs;
        private final long totalUsageMs;
        private final long productiveUsageMs;

        public DailyUsage(String dayKey, long dayStartMs, long totalUsageMs) {
            this(dayKey, dayStartMs, totalUsageMs, 0L);
        }

        public DailyUsage(String dayKey, long dayStartMs, long totalUsageMs, long productiveUsageMs) {
            this.dayKey = dayKey;
            this.dayStartMs = dayStartMs;
            this.totalUsageMs = Math.max(0L, totalUsageMs);
            this.productiveUsageMs = Math.max(0L, Math.min(this.totalUsageMs, productiveUsageMs));
        }

        public String getDayKey() {
            return dayKey;
        }

        public long getDayStartMs() {
            return dayStartMs;
        }

        public long getTotalUsageMs() {
            return totalUsageMs;
        }

        public long getProductiveUsageMs() {
            return productiveUsageMs;
        }
    }

    public static class TaskDailySummary {
        private final String taskId;
        private final String taskName;
        private final long totalDurationMs;

        public TaskDailySummary(String taskId, String taskName, long totalDurationMs) {
            this.taskId = taskId;
            this.taskName = taskName;
            this.totalDurationMs = Math.max(0L, totalDurationMs);
        }

        public String getTaskId() {
            return taskId;
        }

        public String getTaskName() {
            return taskName;
        }

        public long getTotalDurationMs() {
            return totalDurationMs;
        }
    }

    private final boolean hasUsageAccess;
    private final int rangeDays; // 1, 7, 15, or 30
    private final int unlocksToday;
    private final int unlocksThisWeek;
    private final int unlocksThisMonth;
    private final int unlocksInRange;
    private final long screenTimeTodayMs;
    private final long screenTimeThisWeekMs;
    private final long totalMobileMs;
    private final long productiveMs;
    private final long distractingMs;
    private final long otherMs;
    private final long taskFocusMs;
    private final List<AppUsageDetail> appDetails;
    private final AppUsageDetail youtubeDetail;
    private final AppUsageDetail instagramDetail;
    private final int youtubeShortsBlockedToday;
    private final int youtubeShortsBlockedTotal;
    private final int instagramReelsBlockedToday;
    private final int instagramReelsBlockedTotal;
    private final int whatsappStatusBlockedToday;
    private final int whatsappStatusBlockedTotal;
    private final long[] hourlyUsageTodayMs;
    private final long[] hourlyProductiveTodayMs;
    private final List<DailyUsage> lastSevenDays;
    private final List<DailyUsage> periodDays;
    private final List<TaskDailySummary> todayTaskHistory;

    public DashboardData(boolean hasUsageAccess,
                         int rangeDays,
                         int unlocksToday,
                         int unlocksThisWeek,
                         int unlocksThisMonth,
                         int unlocksInRange,
                         long screenTimeTodayMs,
                         long screenTimeThisWeekMs,
                         long totalMobileMs,
                         long productiveMs,
                         long distractingMs,
                         long otherMs,
                         long taskFocusMs,
                         List<AppUsageDetail> appDetails,
                         AppUsageDetail youtubeDetail,
                         AppUsageDetail instagramDetail,
                         int youtubeShortsBlockedToday,
                         int youtubeShortsBlockedTotal,
                         int instagramReelsBlockedToday,
                         int instagramReelsBlockedTotal,
                         int whatsappStatusBlockedToday,
                         int whatsappStatusBlockedTotal,
                         long[] hourlyUsageTodayMs,
                         long[] hourlyProductiveTodayMs,
                         List<DailyUsage> lastSevenDays,
                         List<DailyUsage> periodDays,
                         List<TaskDailySummary> todayTaskHistory) {
        this.hasUsageAccess = hasUsageAccess;
        this.rangeDays = rangeDays;
        this.unlocksToday = unlocksToday;
        this.unlocksThisWeek = unlocksThisWeek;
        this.unlocksThisMonth = unlocksThisMonth;
        this.unlocksInRange = unlocksInRange;
        this.screenTimeTodayMs = screenTimeTodayMs;
        this.screenTimeThisWeekMs = screenTimeThisWeekMs;
        this.totalMobileMs = Math.max(0L, totalMobileMs);
        this.productiveMs = Math.max(0L, productiveMs);
        this.distractingMs = Math.max(0L, distractingMs);
        this.otherMs = Math.max(0L, otherMs);
        this.taskFocusMs = Math.max(0L, taskFocusMs);
        this.appDetails = appDetails;
        this.youtubeDetail = youtubeDetail;
        this.instagramDetail = instagramDetail;
        this.youtubeShortsBlockedToday = youtubeShortsBlockedToday;
        this.youtubeShortsBlockedTotal = youtubeShortsBlockedTotal;
        this.instagramReelsBlockedToday = instagramReelsBlockedToday;
        this.instagramReelsBlockedTotal = instagramReelsBlockedTotal;
        this.whatsappStatusBlockedToday = whatsappStatusBlockedToday;
        this.whatsappStatusBlockedTotal = whatsappStatusBlockedTotal;
        this.hourlyUsageTodayMs = hourlyUsageTodayMs;
        this.hourlyProductiveTodayMs = hourlyProductiveTodayMs;
        this.lastSevenDays = lastSevenDays;
        this.periodDays = periodDays;
        this.todayTaskHistory = todayTaskHistory;
    }

    public boolean hasUsageAccess() {
        return hasUsageAccess;
    }

    public int getRangeDays() {
        return rangeDays;
    }

    public int getUnlocksToday() {
        return unlocksToday;
    }

    public int getUnlocksThisWeek() {
        return unlocksThisWeek;
    }

    public int getUnlocksThisMonth() {
        return unlocksThisMonth;
    }

    public int getUnlocksInRange() {
        return unlocksInRange;
    }

    public long getScreenTimeTodayMs() {
        return screenTimeTodayMs;
    }

    public long getScreenTimeThisWeekMs() {
        return screenTimeThisWeekMs;
    }

    public long getTotalMobileMs() {
        return totalMobileMs;
    }

    public long getProductiveMs() {
        return productiveMs;
    }

    public long getDistractingMs() {
        return distractingMs;
    }

    public long getOtherMs() {
        return otherMs;
    }

    public long getTaskFocusMs() {
        return taskFocusMs;
    }

    public List<AppUsageDetail> getAppDetails() {
        return appDetails;
    }

    public AppUsageDetail getYoutubeDetail() {
        return youtubeDetail;
    }

    public AppUsageDetail getInstagramDetail() {
        return instagramDetail;
    }

    public int getYoutubeShortsBlockedToday() {
        return youtubeShortsBlockedToday;
    }

    public int getYoutubeShortsBlockedTotal() {
        return youtubeShortsBlockedTotal;
    }

    public int getInstagramReelsBlockedToday() {
        return instagramReelsBlockedToday;
    }

    public int getInstagramReelsBlockedTotal() {
        return instagramReelsBlockedTotal;
    }

    public int getWhatsappStatusBlockedToday() {
        return whatsappStatusBlockedToday;
    }

    public int getWhatsappStatusBlockedTotal() {
        return whatsappStatusBlockedTotal;
    }

    public long[] getHourlyUsageTodayMs() {
        return hourlyUsageTodayMs;
    }

    public long[] getHourlyProductiveTodayMs() {
        return hourlyProductiveTodayMs;
    }

    public List<DailyUsage> getLastSevenDays() {
        return lastSevenDays;
    }

    public List<DailyUsage> getPeriodDays() {
        return periodDays;
    }

    public List<TaskDailySummary> getTodayTaskHistory() {
        return todayTaskHistory;
    }
}
