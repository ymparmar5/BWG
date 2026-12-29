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
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.focus.R;
import com.example.focus.data.DashboardStore;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.BehaviorInsightsEngine;
import com.example.focus.engine.BrainRotModel;
import com.example.focus.engine.DashboardDataProvider;
import com.example.focus.model.AppItem;
import com.example.focus.model.DashboardData;
import com.example.focus.model.DashboardData.AppUsageDetail;
import com.example.focus.model.DashboardData.DailyUsage;
import com.example.focus.model.DashboardData.TaskDailySummary;
import com.example.focus.ui.view.MonochromeBarChartView;
import com.example.focus.ui.view.MonochromePieChartView;
import com.example.focus.util.AppHelper;
import com.example.focus.util.ThemeHelper;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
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
    private int activeRangeDays = 1; // 1, 7, 15, or 30
    private DashboardData currentData;

    // Range tabs
    private TextView tab1d, tab7d, tab15d, tab30d;

    private View bannerUsageAccess;
    private TextView tvLoading;
    private TextView tvRangeTotal;
    private TextView tvRangeAvg;
    private TextView tvRangeProductive;
    private TextView tvRangeProductiveSub;

    private TextView tvPieTitle;
    private MonochromePieChartView pieChart;
    private TextView tvLegendProductive;
    private TextView tvLegendOther;
    private TextView tvLegendDistracting;
    private TextView tvTaskFocusNote;

    private TextView tvTrendTitle;
    private MonochromeBarChartView barChartTrend;
    private TextView tvTrendDetail;

    private TextView tvUnlocksToday;
    private TextView tvUnlocksWeek;
    private TextView tvUnlocksMonth;

    private TextView tvSocialHeader;
    private TextView tvYoutubeSummary;
    private TextView tvInstagramSummary;
    private TextView tvWhatsappStatusBlocked;
    private TextView tvRecoverySummary;
    private TextView tvTriggerPeakSummary;
    private TextView tvTriggerBreakdown;

    private TextView tvTaskHistoryHeader;
    private LinearLayout containerTaskHistory;
    private TextView tvAppsHeader;
    private LinearLayout containerAppsList;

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
        colorDivider = isDarkMode ? 0xFF2E2E2E : 0xFFDCDCDC;
        colorBarIdle = isDarkMode ? 0xFF2B2B2B : 0xFFD8D8D8;

        executor = Executors.newSingleThreadExecutor();
        initViews();
        styleRangeTabs();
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

    private GradientDrawable makeFilledBox() {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(colorPrimary);
        gd.setCornerRadius(dp(6));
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

        ImageView headerIcon = findViewById(R.id.icon_dash_header);
        headerIcon.setColorFilter(colorPrimary);

        findViewById(R.id.btn_dash_refresh).setOnClickListener(v -> loadData());

        tab1d = findViewById(R.id.tab_range_1d);
        tab7d = findViewById(R.id.tab_range_7d);
        tab15d = findViewById(R.id.tab_range_15d);
        tab30d = findViewById(R.id.tab_range_30d);

        tab1d.setOnClickListener(v -> selectRange(1));
        tab7d.setOnClickListener(v -> selectRange(7));
        tab15d.setOnClickListener(v -> selectRange(15));
        tab30d.setOnClickListener(v -> selectRange(30));

        bannerUsageAccess = findViewById(R.id.banner_usage_access);
        bannerUsageAccess.setBackground(makeBorderedBox());
        bannerUsageAccess.setOnClickListener(v ->
                startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));

        findViewById(R.id.card_total_used).setBackground(makeBorderedBox());
        findViewById(R.id.card_productive_used).setBackground(makeBorderedBox());
        findViewById(R.id.card_pie_chart).setBackground(makeBorderedBox());
        findViewById(R.id.card_trend_chart).setBackground(makeBorderedBox());
        findViewById(R.id.card_unlocks).setBackground(makeBorderedBox());
        findViewById(R.id.card_social).setBackground(makeBorderedBox());
        findViewById(R.id.card_triggers_recovery).setBackground(makeBorderedBox());
        tvRecoverySummary = findViewById(R.id.tv_recovery_summary);
        tvTriggerPeakSummary = findViewById(R.id.tv_trigger_peak_summary);
        tvTriggerBreakdown = findViewById(R.id.tv_trigger_breakdown);
        findViewById(R.id.btn_clear_triggers).setOnClickListener(v -> {
            prefs.clearUrgeTriggerLogs();
            renderTriggersAndRecovery();
            Toast.makeText(this, "Trigger log cleared", Toast.LENGTH_SHORT).show();
        });

        View btnEditProductive = findViewById(R.id.btn_edit_productive_apps);
        btnEditProductive.setBackground(makeBorderedBox());
        btnEditProductive.setOnClickListener(v -> showEditProductiveAppsDialog());

        // Monochrome legend swatches matching MonochromePieChartView
        findViewById(R.id.swatch_productive).setBackgroundColor(isDarkMode ? Color.WHITE : 0xFF111111);
        findViewById(R.id.swatch_other).setBackgroundColor(isDarkMode ? 0xFF8A8A8A : 0xFF888888);
        findViewById(R.id.swatch_distracting).setBackgroundColor(isDarkMode ? 0xFF3A3A3A : 0xFFCFCFCF);

        tvLoading = findViewById(R.id.tv_dash_loading);
        tvRangeTotal = findViewById(R.id.tv_range_total);
        tvRangeAvg = findViewById(R.id.tv_range_avg);
        tvRangeProductive = findViewById(R.id.tv_range_productive);
        tvRangeProductiveSub = findViewById(R.id.tv_range_productive_sub);

        tvPieTitle = findViewById(R.id.tv_pie_title);
        pieChart = findViewById(R.id.pie_chart_usage);
        pieChart.setDarkMode(isDarkMode);
        tvLegendProductive = findViewById(R.id.tv_legend_productive);
        tvLegendOther = findViewById(R.id.tv_legend_other);
        tvLegendDistracting = findViewById(R.id.tv_legend_distracting);
        tvTaskFocusNote = findViewById(R.id.tv_task_focus_note);

        tvTrendTitle = findViewById(R.id.tv_trend_title);
        barChartTrend = findViewById(R.id.bar_chart_trend);
        barChartTrend.setDarkMode(isDarkMode);
        tvTrendDetail = findViewById(R.id.tv_trend_detail);

        tvUnlocksToday = findViewById(R.id.tv_unlocks_today);
        tvUnlocksWeek = findViewById(R.id.tv_unlocks_week);
        tvUnlocksMonth = findViewById(R.id.tv_unlocks_month);

        tvSocialHeader = findViewById(R.id.tv_social_header);
        tvYoutubeSummary = findViewById(R.id.tv_youtube_summary);
        tvInstagramSummary = findViewById(R.id.tv_instagram_summary);
        tvWhatsappStatusBlocked = findViewById(R.id.tv_whatsapp_status_blocked);

        tvTaskHistoryHeader = findViewById(R.id.tv_task_history_header);
        containerTaskHistory = findViewById(R.id.container_task_history);
        tvAppsHeader = findViewById(R.id.tv_apps_header);
        containerAppsList = findViewById(R.id.container_apps_list);
    }

    private void selectRange(int days) {
        if (activeRangeDays == days) return;
        activeRangeDays = days;
        styleRangeTabs();
        loadData();
    }

    private void styleRangeTabs() {
        styleTab(tab1d, activeRangeDays == 1);
        styleTab(tab7d, activeRangeDays == 7);
        styleTab(tab15d, activeRangeDays == 15);
        styleTab(tab30d, activeRangeDays == 30);
    }

    private void styleTab(TextView tv, boolean selected) {
        if (selected) {
            tv.setBackground(makeFilledBox());
            tv.setTextColor(colorBg);
        } else {
            tv.setBackground(makeBorderedBox());
            tv.setTextColor(colorMuted);
        }
    }

    private String getRangeLabel(int days) {
        if (days == 1) return "1D";
        if (days == 7) return "7D";
        if (days == 15) return "15D";
        return "1M";
    }

    private void loadData() {
        final int requested = activeRangeDays;
        tvLoading.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            DashboardData data = DashboardDataProvider.loadDashboardDataForRange(DashboardActivity.this, requested);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || requested != activeRangeDays) return;
                tvLoading.setVisibility(View.GONE);
                currentData = data;
                renderDashboard(data);
            });
        });
    }

    private void renderDashboard(DashboardData data) {
        bannerUsageAccess.setVisibility(data.hasUsageAccess() ? View.GONE : View.VISIBLE);

        String label = getRangeLabel(data.getRangeDays());
        long totalMs = data.getTotalMobileMs();
        long prodMs = data.getProductiveMs();
        long otherMs = data.getOtherMs();
        long distMs = data.getDistractingMs();

        int prodPct = totalMs > 0L ? (int) ((prodMs * 100L) / totalMs) : 0;
        int otherPct = totalMs > 0L ? (int) ((otherMs * 100L) / totalMs) : 0;
        int distPct = (totalMs > 0L && distMs > 0L) ? Math.max(0, 100 - prodPct - otherPct) : 0;

        // Summary Cards: Unproductive (excludes explicitly whitelisted apps) + Total always shown
        long unprodMs = DashboardDataProvider.computeUnproductiveMs(totalMs, prodMs);
        tvRangeTotal.setText(formatDurationMs(unprodMs));
        if (data.getRangeDays() == 1) {
            tvRangeAvg.setText("Total: " + formatDurationMs(totalMs));
        } else {
            long avgUnprodMs = unprodMs / data.getRangeDays();
            tvRangeAvg.setText("Avg " + formatDurationMs(avgUnprodMs) + "/d · Total " + formatDurationMs(totalMs));
        }

        tvRangeProductive.setText(formatDurationMs(prodMs));
        tvRangeProductiveSub.setText(prodPct + "% of total (" + prefs.getProductiveApps().size() + " apps)");

        // Pie / Donut Chart
        tvPieTitle.setText("USAGE BREAKDOWN (" + label + ")");
        pieChart.setData(prodMs, otherMs, distMs, formatDurationMs(totalMs), prodPct);
        tvLegendProductive.setText(formatDurationMs(prodMs) + " (" + prodPct + "%)");
        tvLegendOther.setText(formatDurationMs(otherMs) + " (" + otherPct + "%)");
        tvLegendDistracting.setText(formatDurationMs(distMs) + " (" + distPct + "%)");
        tvTaskFocusNote.setText("Focus tasks logged (" + label + "): " + formatDurationMs(data.getTaskFocusMs()));

        // Trend Bar Chart (24h for 1D, stacked daily bars for 7D / 15D / 1M)
        renderTrendChart(data, label);

        // Unlocks
        tvUnlocksToday.setText(String.valueOf(data.getUnlocksToday()));
        tvUnlocksWeek.setText(String.valueOf(data.getUnlocksThisWeek()));
        tvUnlocksMonth.setText(String.valueOf(data.getUnlocksThisMonth()));

        // YouTube & Instagram
        tvSocialHeader.setText("YOUTUBE & INSTAGRAM (" + label + ")");
        AppUsageDetail yt = data.getYoutubeDetail();
        tvYoutubeSummary.setText(String.format(Locale.US,
                "%s  ·  %d opens  ·  Shorts blocked: %d (%d total)",
                formatDurationMs(yt.getUsageMs()),
                yt.getOpenCount(),
                data.getYoutubeShortsBlockedToday(),
                data.getYoutubeShortsBlockedTotal()));

        AppUsageDetail ig = data.getInstagramDetail();
        tvInstagramSummary.setText(String.format(Locale.US,
                "%s  ·  %d opens  ·  Reels blocked: %d (%d total)",
                formatDurationMs(ig.getUsageMs()),
                ig.getOpenCount(),
                data.getInstagramReelsBlockedToday(),
                data.getInstagramReelsBlockedTotal()));

        tvWhatsappStatusBlocked.setText(String.format(Locale.US,
                "WhatsApp Status blocked: %d (%d total)",
                data.getWhatsappStatusBlockedToday(),
                data.getWhatsappStatusBlockedTotal()));

        renderTriggersAndRecovery();

        // Task History
        tvTaskHistoryHeader.setText("TASK HISTORY (" + label + ")");
        renderTaskHistory(data.getTodayTaskHistory());

        // App list
        tvAppsHeader.setText("APPS (" + label + " · TAP FOR DETAILS)");
        renderAppsList(data.getAppDetails());
    }

    private void renderTriggersAndRecovery() {
        DashboardStore store = DashboardStore.getInstance(this);
        int clipsToday = store.getTotalShortsAndReelsWatchedToday();
        int recoveryMin = (int) (store.getTotalTaskDurationToday() / 60_000L);
        BrainRotModel.RecoveryState rec = BrainRotModel.evaluateWithRecovery(clipsToday, recoveryMin);
        if (tvRecoverySummary != null) {
            tvRecoverySummary.setText("Recovery focus today: " + recoveryMin + "m"
                    + "  ·  " + rec.recoveryCredits + " credit" + (rec.recoveryCredits == 1 ? "" : "s")
                    + "  ·  Clips: " + clipsToday + " (" + rec.base.stageName + ")");
        }

        BehaviorInsightsEngine.TriggerSummary ts = BehaviorInsightsEngine.summarizeTriggers(
                prefs.getUrgeTriggerLogsJson(), activeRangeDays, System.currentTimeMillis());
        if (tvTriggerPeakSummary != null && tvTriggerBreakdown != null) {
            if (ts.totalCount == 0) {
                tvTriggerPeakSummary.setText("No urge check-ins logged yet (tap a reason on Mindful Pause).");
                tvTriggerBreakdown.setText("");
            } else {
                tvTriggerPeakSummary.setText("Top trigger: " + ts.topTrigger + " (" + ts.topTriggerCount + "x)"
                        + "  ·  Peak hour: " + ts.getPeakHourLabel());
                StringBuilder sb = new StringBuilder();
                for (java.util.Map.Entry<String, Integer> e : ts.countsByTrigger.entrySet()) {
                    if (e.getValue() > 0) {
                        if (sb.length() > 0) sb.append(" · ");
                        sb.append(e.getKey()).append(": ").append(e.getValue());
                    }
                }
                tvTriggerBreakdown.setText(sb.toString());
            }
        }
    }

    private void renderTrendChart(final DashboardData data, String rangeLabel) {
        String prodColorWord = isDarkMode ? "WHITE" : "BLACK";
        if (data.getRangeDays() == 1) {
            tvTrendTitle.setText("HOURLY USAGE (1D · " + prodColorWord + " = PRODUCTIVE)");
            final long[] totals = data.getHourlyUsageTodayMs();
            final long[] prods = data.getHourlyProductiveTodayMs();
            String[] labels = new String[24];
            for (int h = 0; h < 24; h++) {
                labels[h] = String.format(Locale.US, "%02d", h);
            }
            int initialIdx = findPeakIndex(totals);
            barChartTrend.setData(totals, prods, labels, initialIdx);
            barChartTrend.setOnBarSelectedListener(idx -> tvTrendDetail.setText(String.format(Locale.US,
                    "%02d:00 – %02d:59  ·  Total %s  ·  Productive %s",
                    idx, idx, formatDurationMs(totals[idx]), formatDurationMs(prods[idx]))));
            if (initialIdx >= 0) {
                tvTrendDetail.setText(String.format(Locale.US,
                        "%02d:00 – %02d:59  ·  Total %s  ·  Productive %s",
                        initialIdx, initialIdx, formatDurationMs(totals[initialIdx]), formatDurationMs(prods[initialIdx])));
            }
        } else {
            tvTrendTitle.setText("DAILY USAGE (" + rangeLabel + " · " + prodColorWord + " = PRODUCTIVE)");
            final List<DailyUsage> days = data.getPeriodDays();
            int n = days.size();
            long[] totals = new long[n];
            long[] prods = new long[n];
            String[] labels = new String[n];
            SimpleDateFormat dayShort = new SimpleDateFormat(n <= 7 ? "EEE" : "d/M", Locale.US);
            final SimpleDateFormat dayFull = new SimpleDateFormat("EEE, dd MMM", Locale.US);

            for (int i = 0; i < n; i++) {
                DailyUsage d = days.get(i);
                totals[i] = d.getTotalUsageMs();
                prods[i] = d.getProductiveUsageMs();
                labels[i] = (i == n - 1) ? "Today" : dayShort.format(new Date(d.getDayStartMs()));
            }
            int selected = n > 0 ? n - 1 : -1;
            barChartTrend.setData(totals, prods, labels, selected);
            barChartTrend.setOnBarSelectedListener(idx -> {
                if (idx >= 0 && idx < days.size()) {
                    DailyUsage d = days.get(idx);
                    tvTrendDetail.setText(dayFull.format(new Date(d.getDayStartMs()))
                            + "  ·  Total " + formatDurationMs(d.getTotalUsageMs())
                            + "  ·  Productive " + formatDurationMs(d.getProductiveUsageMs()));
                }
            });
            if (selected >= 0) {
                DailyUsage d = days.get(selected);
                tvTrendDetail.setText(dayFull.format(new Date(d.getDayStartMs()))
                        + "  ·  Total " + formatDurationMs(d.getTotalUsageMs())
                        + "  ·  Productive " + formatDurationMs(d.getProductiveUsageMs()));
            }
        }
    }

    private int findPeakIndex(long[] arr) {
        if (arr == null || arr.length == 0) return -1;
        int best = 0;
        for (int i = 1; i < arr.length; i++) {
            if (arr[i] > arr[best]) best = i;
        }
        return best;
    }

    private void renderTaskHistory(List<TaskDailySummary> items) {
        containerTaskHistory.removeAllViews();
        if (items == null || items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No task sessions logged in this period.");
            empty.setTextColor(colorMuted);
            empty.setTextSize(12);
            empty.setPadding(dp(2), dp(4), dp(2), dp(4));
            containerTaskHistory.addView(empty);
            return;
        }

        for (TaskDailySummary item : items) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(makeBorderedBox());
            row.setPadding(dp(12), dp(10), dp(12), dp(10));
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
            empty.setText("No app usage data for this period.");
            empty.setTextColor(colorMuted);
            empty.setTextSize(12);
            empty.setPadding(dp(2), dp(4), dp(2), dp(4));
            containerAppsList.addView(empty);
            return;
        }

        long maxUsageMs = Math.max(1L, apps.get(0).getUsageMs());

        for (AppUsageDetail app : apps) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(makeBorderedBox());
            card.setPadding(dp(12), dp(10), dp(12), dp(10));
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
            nameTv.setTextSize(14);
            nameTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            topRow.addView(nameTv);

            TextView catTv = new TextView(this);
            catTv.setText(getCategoryLabel(app.getCategory()));
            catTv.setTextSize(10);
            catTv.setTextColor(app.getCategory() == DashboardData.CAT_PRODUCTIVE ? colorPrimary : colorMuted);
            catTv.setPadding(dp(6), dp(2), dp(8), dp(2));
            topRow.addView(catTv);

            TextView durTv = new TextView(this);
            durTv.setText(formatDurationMs(app.getUsageMs()));
            durTv.setTextColor(colorPrimary);
            durTv.setTextSize(13);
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
            fill.setBackgroundColor(app.getCategory() == DashboardData.CAT_PRODUCTIVE ? colorPrimary : colorMuted);
            fill.setLayoutParams(new LinearLayout.LayoutParams(0, dp(2), fraction));
            View rest = new View(this);
            rest.setLayoutParams(new LinearLayout.LayoutParams(0, dp(2), Math.max(0f, 1f - fraction)));
            barWrapper.addView(fill);
            barWrapper.addView(rest);
            card.addView(barWrapper);

            TextView metaTv = new TextView(this);
            metaTv.setText(String.format(Locale.US,
                    "%d opens  ·  Avg %s  ·  Last %s  ·  %d%%",
                    app.getOpenCount(),
                    formatDurationMs(app.getAverageSessionMs()),
                    formatLastOpened(app.getLastOpenedMs()),
                    app.getPercentage()));
            metaTv.setTextColor(colorMuted);
            metaTv.setTextSize(11);
            LinearLayout.LayoutParams metaLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            metaLp.topMargin = dp(5);
            metaTv.setLayoutParams(metaLp);
            card.addView(metaTv);

            containerAppsList.addView(card);
        }
    }

    private void showAppDetailDialog(AppUsageDetail app) {
        final boolean isProd = app.getCategory() == DashboardData.CAT_PRODUCTIVE;
        String message = "Package: " + app.getPackageName() + "\n"
                + "Category: " + getCategoryLabel(app.getCategory()) + "\n\n"
                + "Time spent: " + formatDurationMs(app.getUsageMs()) + "\n"
                + "Share of period: " + app.getPercentage() + "%\n"
                + "Opens tracked: " + app.getOpenCount() + "\n"
                + "Average session: " + formatDurationMs(app.getAverageSessionMs()) + "\n"
                + "Last opened: " + formatLastOpened(app.getLastOpenedMs());

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle(app.getAppLabel())
                .setMessage(message)
                .setPositiveButton("Close", null)
                .setNeutralButton(isProd ? "Remove from Whitelist" : "Add to Whitelist", (d, w) -> {
                    prefs.markAppProductive(app.getPackageName(), !isProd);
                    Toast.makeText(this,
                            app.getAppLabel() + (!isProd ? " added to Whitelist" : " removed from Whitelist"),
                            Toast.LENGTH_SHORT).show();
                    loadData();
                })
                .show();
    }

    private void showEditProductiveAppsDialog() {
        List<AppItem> apps = AppHelper.getInstalledApps(this, prefs);
        Set<String> customProd = prefs.getProductiveApps();
        Set<String> unmarked = prefs.getUnmarkedProductiveApps();
        Set<String> blocked = prefs.getBlockedApps();

        String[] labels = new String[apps.size()];
        boolean[] checked = new boolean[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            AppItem app = apps.get(i);
            labels[i] = app.getDisplayLabel();
            checked[i] = customProd.contains(app.getPackageName());
        }

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Study & Reading Whitelist")
                .setMessage("Only apps you check here are excluded from unproductive time. Total hours are always shown.")
                .setMultiChoiceItems(labels, checked, (dialog, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton("Save", (dialog, which) -> {
                    for (int i = 0; i < apps.size(); i++) {
                        prefs.markAppProductive(apps.get(i).getPackageName(), checked[i]);
                    }
                    Toast.makeText(this, "Whitelist updated", Toast.LENGTH_SHORT).show();
                    loadData();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static String getCategoryLabel(int cat) {
        if (cat == DashboardData.CAT_PRODUCTIVE) return "Productive";
        if (cat == DashboardData.CAT_DISTRACTING) return "Distracting";
        return "Other";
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

    private static String formatLastOpened(long timestampMs) {
        if (timestampMs <= 0L) return "—";
        SimpleDateFormat fmt = new SimpleDateFormat("dd MMM, HH:mm", Locale.US);
        return fmt.format(new Date(timestampMs));
    }
}
