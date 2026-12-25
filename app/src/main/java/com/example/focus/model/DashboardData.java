package com.example.focus.model;

import java.util.List;

public class DashboardData {

    public static class AppUsageDetail {
        private final String packageName;
        private final String appLabel;
        private final long usageMs;
        private final int openCount;
        private final long lastOpenedMs;
        private final long averageSessionMs;
        private final int percentage;

        public AppUsageDetail(String packageName,
                              String appLabel,
                              long usageMs,
                              int openCount,
                              long lastOpenedMs,
                              int percentage) {
            this.packageName = packageName;
            this.appLabel = appLabel;
            this.usageMs = Math.max(0L, usageMs);
            this.openCount = Math.max(0, openCount);
            this.lastOpenedMs = Math.max(0L, lastOpenedMs);
            this.averageSessionMs = this.openCount > 0 ? this.usageMs / this.openCount : 0L;
            this.percentage = percentage;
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
    }

    public static class DailyUsage {
        private final String dayKey;
        private final long dayStartMs;
        private final long totalUsageMs;

        public DailyUsage(String dayKey, long dayStartMs, long totalUsageMs) {
            this.dayKey = dayKey;
            this.dayStartMs = dayStartMs;
            this.totalUsageMs = Math.max(0L, totalUsageMs);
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
    private final int unlocksToday;
    private final int unlocksThisWeek;
    private final int unlocksThisMonth;
    private final long screenTimeTodayMs;
    private final long screenTimeThisWeekMs;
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
    private final List<DailyUsage> lastSevenDays;
    private final List<TaskDailySummary> todayTaskHistory;

    public DashboardData(boolean hasUsageAccess,
                         int unlocksToday,
                         int unlocksThisWeek,
                         int unlocksThisMonth,
                         long screenTimeTodayMs,
                         long screenTimeThisWeekMs,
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
                         List<DailyUsage> lastSevenDays,
                         List<TaskDailySummary> todayTaskHistory) {
        this.hasUsageAccess = hasUsageAccess;
        this.unlocksToday = unlocksToday;
        this.unlocksThisWeek = unlocksThisWeek;
        this.unlocksThisMonth = unlocksThisMonth;
        this.screenTimeTodayMs = screenTimeTodayMs;
        this.screenTimeThisWeekMs = screenTimeThisWeekMs;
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
        this.lastSevenDays = lastSevenDays;
        this.todayTaskHistory = todayTaskHistory;
    }

    public boolean hasUsageAccess() {
        return hasUsageAccess;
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

    public long getScreenTimeTodayMs() {
        return screenTimeTodayMs;
    }

    public long getScreenTimeThisWeekMs() {
        return screenTimeThisWeekMs;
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

    public List<DailyUsage> getLastSevenDays() {
        return lastSevenDays;
    }

    public List<TaskDailySummary> getTodayTaskHistory() {
        return todayTaskHistory;
    }
}
