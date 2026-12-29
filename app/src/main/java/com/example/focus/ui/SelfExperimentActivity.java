package com.example.focus.ui;

import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.focus.R;
import com.example.focus.data.DashboardStore;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.SelfExperimentEngine;
import com.example.focus.engine.SelfExperimentEngine.ActiveExperiment;
import com.example.focus.engine.SelfExperimentEngine.Evaluation;
import com.example.focus.engine.SelfExperimentEngine.ExperimentTemplate;
import com.example.focus.engine.UsageTrackerEngine;
import com.example.focus.util.ThemeHelper;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 7-Day Self-Experiment Mode: test one habit for 7 days and compare Before vs. During numbers.
 * Flat layout built on layout_base_page.xml + focus_theme.xml.
 */
public class SelfExperimentActivity extends AppCompatActivity {

    private FocusPreferences prefs;
    private boolean isDarkMode;
    private int colorPrimary;
    private int colorSecondary;
    private int colorDivider;
    private LinearLayout container;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        isDarkMode = prefs.isDarkMode();
        ThemeHelper.applyTheme(this, isDarkMode);
        super.onCreate(savedInstanceState);

        PageLayoutHelper.bind(this, R.layout.activity_self_experiment, "7-Day Experiments", null, null);
        colorPrimary = resolveColor(android.R.attr.textColorPrimary, R.color.theme_text_dark);
        colorSecondary = resolveColor(android.R.attr.textColorSecondary, R.color.theme_subtext_dark);
        colorDivider = resolveColor(R.attr.focusDividerColor, R.color.theme_divider_dark);
        container = findViewById(R.id.container_experiments);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isDarkMode != prefs.isDarkMode()) {
            recreate();
            return;
        }
        render();
    }

    private void render() {
        container.removeAllViews();
        ActiveExperiment active = SelfExperimentEngine.ActiveExperiment.fromJson(prefs.getActiveExperimentJson());

        if (active != null) {
            addSectionLabel("ACTIVE EXPERIMENT");

            long now = System.currentTimeMillis();
            long elapsedDays = Math.max(1L, ((now - active.startMs) / 86_400_000L) + 1L);
            DashboardStore store = DashboardStore.getInstance(this);
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            String startKey = fmt.format(new Date(active.startMs));
            String todayKey = fmt.format(new Date(now));
            int totalClipsDuring = store.getWatchedCountRange(startKey, todayKey);
            float avgClips = totalClipsDuring / (float) elapsedDays;

            long todayScreenSec = UsageTrackerEngine.hasUsageAccessPermission(this)
                    ? UsageTrackerEngine.getTodayUnproductiveDeviceUsageSeconds(this)
                    : 0L;
            float todayUnlocks = UsageTrackerEngine.getTodayUnlockCount(this);

            Evaluation ev = SelfExperimentEngine.evaluate(
                    active, now, todayScreenSec, todayUnlocks, avgClips);

            TextView title = new TextView(this);
            title.setText(active.title + "  ·  Day " + ev.dayNumber + " / " + SelfExperimentEngine.EXPERIMENT_DAYS
                    + (ev.complete ? " (Done)" : ""));
            title.setTextColor(colorPrimary);
            title.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
            title.getPaint().setFakeBoldText(true);
            container.addView(title);

            TextView stats = new TextView(this);
            stats.setText(ev.comparisonLine + "\n" + ev.deltaSummary);
            stats.setTextColor(colorSecondary);
            stats.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            sLp.topMargin = dimenPx(R.dimen.space_xs);
            stats.setLayoutParams(sLp);
            container.addView(stats);

            Button btnEnd = new Button(this, null, 0, R.style.Widget_Focus_Button_Secondary);
            btnEnd.setText(ev.complete ? "Finish Experiment" : "End Early");
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            bLp.topMargin = dimenPx(R.dimen.space_md);
            btnEnd.setLayoutParams(bLp);
            btnEnd.setOnClickListener(v -> new AlertDialog.Builder(this, R.style.Theme_Focus_Dialog)
                    .setTitle(ev.complete ? "Finish Experiment" : "End Experiment")
                    .setMessage(ev.comparisonLine + "\n\n" + ev.deltaSummary)
                    .setPositiveButton("Close Experiment", (d, w) -> {
                        prefs.clearActiveExperiment();
                        render();
                    })
                    .setNegativeButton("Keep Running", null)
                    .show());
            container.addView(btnEnd);

            addDivider();
        }

        addSectionLabel(active != null ? "OTHER EXPERIMENTS" : "PICK ONE FOR 7 DAYS");
        for (ExperimentTemplate tpl : SelfExperimentEngine.getTemplates()) {
            boolean isCurrent = active != null && active.id.equals(tpl.id);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setBackgroundResource(R.drawable.bg_flat_row_press);
            int padV = dimenPx(R.dimen.space_md);
            row.setPadding(0, padV, 0, padV);
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(v -> startExperiment(tpl));

            TextView t = new TextView(this);
            t.setText(tpl.title + (isCurrent ? "  ·  Active" : ""));
            t.setTextColor(colorPrimary);
            t.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
            row.addView(t);

            TextView sub = new TextView(this);
            sub.setText(tpl.rule + "  (Tracks: " + tpl.metricLabel + ")");
            sub.setTextColor(colorSecondary);
            sub.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            subLp.topMargin = dimenPx(R.dimen.space_2xs);
            sub.setLayoutParams(subLp);
            row.addView(sub);

            container.addView(row);
            addDivider();
        }
    }

    private void startExperiment(ExperimentTemplate tpl) {
        long now = System.currentTimeMillis();
        long baseScreenSec = UsageTrackerEngine.hasUsageAccessPermission(this)
                ? UsageTrackerEngine.getTodayUnproductiveDeviceUsageSeconds(this)
                : 0L;
        float baseUnlocks = UsageTrackerEngine.getTodayUnlockCount(this);
        float baseClips = DashboardStore.getInstance(this).getTotalShortsAndReelsWatchedToday();

        ActiveExperiment exp = new ActiveExperiment(
                tpl.id, tpl.title, now, baseScreenSec, baseUnlocks, baseClips);
        prefs.setActiveExperimentJson(exp.toJson().toString());
        Toast.makeText(this, "Started 7-day experiment: " + tpl.title, Toast.LENGTH_SHORT).show();
        render();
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
        container.addView(tv);
    }

    private void addDivider() {
        View div = new View(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dimenPx(R.dimen.divider_thickness));
        lp.topMargin = dimenPx(R.dimen.space_xs);
        div.setLayoutParams(lp);
        div.setBackgroundColor(colorDivider);
        container.addView(div);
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
