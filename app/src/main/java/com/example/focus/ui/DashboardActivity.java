package com.example.focus.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.focus.R;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.DashboardDataProvider;
import com.example.focus.model.DashboardData;
import com.example.focus.model.DashboardData.AppUsageDetail;
import com.example.focus.model.DashboardData.DailyUsage;
import com.example.focus.model.DashboardData.TaskDailySummary;
import com.example.focus.util.ThemeHelper;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DashboardActivity extends AppCompatActivity {

    private FocusPreferences prefs;
    private boolean isDarkMode;
    private int colorPrimary;
    private int colorMuted;
    private int colorDivider;
    private int colorBg;
    private int colorBarIdle;

    private ExecutorService executor;

    private View bannerUsageAccess;
    private TextView tvLoading;
    private TextView tvUnlocksToday;
    private TextView tvUnlocksWeek;
    private TextView tvUnlocksMonth;
    private TextView tvScreenTimeToday;
    private TextView tvScreenTimeWeek;
    private TextView tvYoutubeSummary;
    private TextView tvInstagramSummary;
    private TextView tvWhatsappStatusBlocked;
    private LinearLayout containerHourlyBars;
    private TextView tvHourlyDetail;
    private LinearLayout containerSevenDayBars;
    private TextView tvSevenDayDetail;
    private LinearLayout containerTaskHistory;
    private LinearLayout containerAppsList;

    private int selectedHourIndex = -1;
    private int selectedDayIndex = 6;
    private DashboardData currentData;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        isDarkMode = prefs.isDarkMode();
        ThemeHelper.applyTheme(this, isDarkMode);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        colorBg = isDarkMode ? Color.BLACK : Color.WHITE;
        colorPrimary = isDarkMode ? Color.WHITE : 0xFF111111;
        colorMuted = isDarkMode ? 0xFF999999 : 0xFF666666;
        colorDivider = isDarkMode ? 0xFF262626 : 0xFFE0E0E0;
        colorBarIdle = isDarkMode ? 0xFF2B2B2B : 0xFFD8D8D8;

        executor = Executors.newSingleThreadExecutor();
        initViews();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadData();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable makeBorderedBox() {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(colorBg);
        gd.setCornerRadius(dp(6));
        gd.setStroke(dp(1), colorDivider);
        return gd;
    }

    private int getDialogTheme() {
        return isDarkMode
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
    }

    private void initViews() {
        ImageView btnBack = findViewById(R.id.btn_dash_back);
        btnBack.setColorFilter(colorPrimary);
        btnBack.setOnClickListener(v -> finish());
        findViewById(R.id.btn_dash_refresh).setOnClickListener(v -> loadData());

        bannerUsageAccess = findViewById(R.id.banner_usage_access);
        bannerUsageAccess.setBackground(makeBorderedBox());
        bannerUsageAccess.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));

        findViewById(R.id.card_unlocks).setBackground(makeBorderedBox());
        findViewById(R.id.card_screen_time).setBackground(makeBorderedBox());
        findViewById(R.id.card_social).setBackground(makeBorderedBox());
        findViewById(R.id.card_hourly).setBackground(makeBorderedBox());
        findViewById(R.id.card_seven_day).setBackground(makeBorderedBox());

        tvLoading = findViewById(R.id.tv_dash_loading);
        tvUnlocksToday = findViewById(R.id.tv_unlocks_today);
        tvUnlocksWeek = findViewById(R.id.tv_unlocks_week);
        tvUnlocksMonth = findViewById(R.id.tv_unlocks_month);
        tvScreenTimeToday = findViewById(R.id.tv_screen_time_today);
        tvScreenTimeWeek = findViewById(R.id.tv_screen_time_week);
        tvYoutubeSummary = findViewById(R.id.tv_youtube_summary);
        tvInstagramSummary = findViewById(R.id.tv_instagram_summary);
        tvWhatsappStatusBlocked = findViewById(R.id.tv_whatsapp_status_blocked);
        containerHourlyBars = findViewById(R.id.container_hourly_bars);
        tvHourlyDetail = findViewById(R.id.tv_hourly_detail);
        containerSevenDayBars = findViewById(R.id.container_seven_day_bars);
        tvSevenDayDetail = findViewById(R.id.tv_seven_day_detail);
        containerTaskHistory = findViewById(R.id.container_task_history);
        containerAppsList = findViewById(R.id.container_apps_list);
    }

    private void loadData() {
        tvLoading.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            DashboardData data = DashboardDataProvider.loadDashboardData(DashboardActivity.this);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                tvLoading.setVisibility(View.GONE);
                currentData = data;
                renderDashboard(data);
            });
        });
    }

    private void renderDashboard(DashboardData data) {
        bannerUsageAccess.setVisibility(data.hasUsageAccess() ? View.GONE : View.VISIBLE);

        tvUnlocksToday.setText(String.valueOf(data.getUnlocksToday()));
        tvUnlocksWeek.setText(String.valueOf(data.getUnlocksThisWeek()));
        tvUnlocksMonth.setText(String.valueOf(data.getUnlocksThisMonth()));

        tvScreenTimeToday.setText(formatDurationMs(data.getScreenTimeTodayMs()));
        tvScreenTimeWeek.setText(formatDurationMs(data.getScreenTimeThisWeekMs()));

        AppUsageDetail yt = data.getYoutubeDetail();
        tvYoutubeSummary.setText(String.format(Locale.US,
                "%s  ·  %d opens  ·  Shorts blocked: %d today (%d total)",
                formatDurationMs(yt.getUsageMs()),
                yt.getOpenCount(),
                data.getYoutubeShortsBlockedToday(),
                data.getYoutubeShortsBlockedTotal()));

        AppUsageDetail ig = data.getInstagramDetail();
        tvInstagramSummary.setText(String.format(Locale.US,
                "%s  ·  %d opens  ·  Reels blocked: %d today (%d total)",
                formatDurationMs(ig.getUsageMs()),
                ig.getOpenCount(),
                data.getInstagramReelsBlockedToday(),
                data.getInstagramReelsBlockedTotal()));

        tvWhatsappStatusBlocked.setText(String.format(Locale.US,
                "WhatsApp Status blocked: %d today (%d total)",
                data.getWhatsappStatusBlockedToday(),
                data.getWhatsappStatusBlockedTotal()));

        renderHourlyBars(data.getHourlyUsageTodayMs());
        renderSevenDayBars(data.getLastSevenDays());
        renderTaskHistory(data.getTodayTaskHistory());
        renderAppsList(data.getAppDetails());
    }

    private void renderHourlyBars(long[] hourlyMs) {
        containerHourlyBars.removeAllViews();
        long maxMs = 1L;
        for (long v : hourlyMs) {
            if (v > maxMs) maxMs = v;
        }
        int maxBarHeightPx = dp(86);

        for (int h = 0; h < 24; h++) {
            final int hour = h;
            final long usageMs = hourlyMs[h];

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
            col.setClickable(true);
            col.setFocusable(true);
            col.setOnClickListener(v -> {
                selectedHourIndex = hour;
                tvHourlyDetail.setText(String.format(Locale.US,
                        "%02d:00 – %02d:59  ·  %s", hour, hour, formatDurationMs(usageMs)));
                if (currentData != null) {
                    renderHourlyBars(currentData.getHourlyUsageTodayMs());
                }
            });

            View bar = new View(this);
            int barHeight = usageMs > 0L
                    ? Math.max(dp(4), (int) ((usageMs * maxBarHeightPx) / maxMs))
                    : dp(2);
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, barHeight);
            barLp.setMargins(dp(1), 0, dp(1), 0);
            bar.setLayoutParams(barLp);
            if (hour == selectedHourIndex) {
                bar.setBackgroundColor(colorPrimary);
            } else {
                bar.setBackgroundColor(usageMs > 0L ? colorMuted : colorBarIdle);
            }
            col.addView(bar);
            containerHourlyBars.addView(col);
        }

        if (selectedHourIndex >= 0 && selectedHourIndex < 24) {
            tvHourlyDetail.setText(String.format(Locale.US,
                    "%02d:00 – %02d:59  ·  %s",
                    selectedHourIndex,
                    selectedHourIndex,
                    formatDurationMs(hourlyMs[selectedHourIndex])));
        }
    }

    private void renderSevenDayBars(List<DailyUsage> days) {
        containerSevenDayBars.removeAllViews();
        if (days == null || days.isEmpty()) return;

        long maxMs = 1L;
        for (DailyUsage d : days) {
            if (d.getTotalUsageMs() > maxMs) maxMs = d.getTotalUsageMs();
        }
        int maxBarHeightPx = dp(76);
        SimpleDateFormat shortDayFmt = new SimpleDateFormat("EEE", Locale.US);
        SimpleDateFormat fullDayFmt = new SimpleDateFormat("EEE, dd MMM", Locale.US);

        for (int i = 0; i < days.size(); i++) {
            final int idx = i;
            final DailyUsage day = days.get(i);

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
            col.setClickable(true);
            col.setFocusable(true);
            col.setOnClickListener(v -> {
                selectedDayIndex = idx;
                tvSevenDayDetail.setText(fullDayFmt.format(new Date(day.getDayStartMs()))
                        + "  ·  " + formatDurationMs(day.getTotalUsageMs()));
                if (currentData != null) {
                    renderSevenDayBars(currentData.getLastSevenDays());
                }
            });

            TextView valTv = new TextView(this);
            valTv.setText(formatShortDurationMs(day.getTotalUsageMs()));
            valTv.setTextColor(idx == selectedDayIndex ? colorPrimary : colorMuted);
            valTv.setTextSize(10);
            valTv.setGravity(Gravity.CENTER);
            col.addView(valTv);

            View bar = new View(this);
            int barHeight = day.getTotalUsageMs() > 0L
                    ? Math.max(dp(4), (int) ((day.getTotalUsageMs() * maxBarHeightPx) / maxMs))
                    : dp(2);
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(dp(20), barHeight);
            barLp.topMargin = dp(4);
            bar.setLayoutParams(barLp);
            if (idx == selectedDayIndex) {
                bar.setBackgroundColor(colorPrimary);
            } else {
                bar.setBackgroundColor(day.getTotalUsageMs() > 0L ? colorMuted : colorBarIdle);
            }
            col.addView(bar);

            TextView labelTv = new TextView(this);
            labelTv.setText(idx == days.size() - 1 ? "Today" : shortDayFmt.format(new Date(day.getDayStartMs())));
            labelTv.setTextColor(idx == selectedDayIndex ? colorPrimary : colorMuted);
            labelTv.setTextSize(10);
            labelTv.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            labelLp.topMargin = dp(4);
            labelTv.setLayoutParams(labelLp);
            col.addView(labelTv);

            containerSevenDayBars.addView(col);
        }

        int clampedIdx = Math.max(0, Math.min(selectedDayIndex, days.size() - 1));
        DailyUsage selected = days.get(clampedIdx);
        tvSevenDayDetail.setText(fullDayFmt.format(new Date(selected.getDayStartMs()))
                + "  ·  " + formatDurationMs(selected.getTotalUsageMs()));
    }

    private void renderTaskHistory(List<TaskDailySummary> items) {
        containerTaskHistory.removeAllViews();
        if (items == null || items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No task sessions recorded today.");
            empty.setTextColor(colorMuted);
            empty.setTextSize(13);
            empty.setPadding(dp(2), dp(4), dp(2), dp(4));
            containerTaskHistory.addView(empty);
            return;
        }

        for (TaskDailySummary item : items) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(makeBorderedBox());
            row.setPadding(dp(14), dp(10), dp(14), dp(10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            row.setLayoutParams(lp);

            TextView nameTv = new TextView(this);
            nameTv.setText(item.getTaskName());
            nameTv.setTextColor(colorPrimary);
            nameTv.setTextSize(14);
            nameTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(nameTv);

            TextView timeTv = new TextView(this);
            timeTv.setText(formatDurationMs(item.getTotalDurationMs()));
            timeTv.setTextColor(colorMuted);
            timeTv.setTextSize(13);
            row.addView(timeTv);

            containerTaskHistory.addView(row);
        }
    }

    private void renderAppsList(List<AppUsageDetail> apps) {
        containerAppsList.removeAllViews();
        if (apps == null || apps.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No app usage data for today yet.");
            empty.setTextColor(colorMuted);
            empty.setTextSize(13);
            empty.setPadding(dp(2), dp(4), dp(2), dp(4));
            containerAppsList.addView(empty);
            return;
        }

        long maxUsageMs = Math.max(1L, apps.get(0).getUsageMs());

        for (AppUsageDetail app : apps) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(makeBorderedBox());
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            card.setLayoutParams(lp);
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(v -> showAppDetailDialog(app));

            LinearLayout topRow = new LinearLayout(this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView nameTv = new TextView(this);
            nameTv.setText(app.getAppLabel());
            nameTv.setTextColor(colorPrimary);
            nameTv.setTextSize(15);
            nameTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            topRow.addView(nameTv);

            TextView durTv = new TextView(this);
            durTv.setText(formatDurationMs(app.getUsageMs()));
            durTv.setTextColor(colorPrimary);
            durTv.setTextSize(14);
            topRow.addView(durTv);
            card.addView(topRow);

            // Minimal monochrome proportional bar
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(2));
            barLp.topMargin = dp(6);
            float fraction = Math.max(0.02f, (float) app.getUsageMs() / (float) maxUsageMs);
            LinearLayout barWrapper = new LinearLayout(this);
            barWrapper.setOrientation(LinearLayout.HORIZONTAL);
            barWrapper.setLayoutParams(barLp);
            barWrapper.setBackgroundColor(colorBarIdle);
            View fill = new View(this);
            fill.setBackgroundColor(colorPrimary);
            fill.setLayoutParams(new LinearLayout.LayoutParams(0, dp(2), fraction));
            View rest = new View(this);
            rest.setLayoutParams(new LinearLayout.LayoutParams(0, dp(2), Math.max(0f, 1f - fraction)));
            barWrapper.addView(fill);
            barWrapper.addView(rest);
            card.addView(barWrapper);

            TextView metaTv = new TextView(this);
            metaTv.setText(String.format(Locale.US,
                    "%d opens  ·  Avg %s  ·  Last %s",
                    app.getOpenCount(),
                    formatDurationMs(app.getAverageSessionMs()),
                    formatLastOpened(app.getLastOpenedMs())));
            metaTv.setTextColor(colorMuted);
            metaTv.setTextSize(11);
            LinearLayout.LayoutParams metaLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            metaLp.topMargin = dp(6);
            metaTv.setLayoutParams(metaLp);
            card.addView(metaTv);

            containerAppsList.addView(card);
        }
    }

    private void showAppDetailDialog(AppUsageDetail app) {
        String message = "Package: " + app.getPackageName() + "\n\n"
                + "Time spent today: " + formatDurationMs(app.getUsageMs()) + "\n"
                + "Share of today: " + app.getPercentage() + "%\n"
                + "Opens today: " + app.getOpenCount() + "\n"
                + "Average session: " + formatDurationMs(app.getAverageSessionMs()) + "\n"
                + "Last opened: " + formatLastOpened(app.getLastOpenedMs());

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle(app.getAppLabel())
                .setMessage(message)
                .setPositiveButton("Close", null)
                .show();
    }

    private static String formatDurationMs(long ms) {
        if (ms <= 0L) return "0m";
        long totalSec = ms / 1000L;
        if (totalSec < 60L) return "< 1m";
        long totalMin = totalSec / 60L;
        long hours = totalMin / 60L;
        long mins = totalMin % 60L;
        if (hours > 0L) {
            return hours + "h " + mins + "m";
        }
        return totalMin + "m";
    }

    private static String formatShortDurationMs(long ms) {
        if (ms <= 0L) return "0";
        long totalMin = ms / 60_000L;
        if (totalMin < 1L) return "<1m";
        if (totalMin >= 60L) {
            long h = totalMin / 60L;
            return h + "h";
        }
        return totalMin + "m";
    }

    private static String formatLastOpened(long timestampMs) {
        if (timestampMs <= 0L) return "—";
        SimpleDateFormat fmt = new SimpleDateFormat("HH:mm", Locale.US);
        return fmt.format(new Date(timestampMs));
    }
}
