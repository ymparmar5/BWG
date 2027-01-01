package com.example.focus.ui;

import android.Manifest;
import android.app.TimePickerDialog;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;

import com.example.focus.R;
import com.example.focus.automation.HabitReminderManager;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.HabitTrackerEngine;
import com.example.focus.engine.HabitTrackerEngine.DaySummary;
import com.example.focus.engine.HabitTrackerEngine.HabitReport;
import com.example.focus.engine.HabitTrackerEngine.HabitStat;
import com.example.focus.engine.HabitTrackerEngine.NoteEntry;
import com.example.focus.engine.PointsEngine;
import com.example.focus.model.HabitItem;
import com.example.focus.ui.view.MonochromeBarChartView;
import com.example.focus.util.NotificationHelper;
import com.example.focus.util.ThemeHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Habit & Recurring Goal tracker with scheduling (daily / weekdays / custom days / every N days),
 * check-to-finish, reminder times, per-day & persistent notes, and 7d/30d flat monochrome reports.
 * Built on layout_base_page.xml + focus_theme.xml with zero hardcoded colors or nested borders.
 */
public class HabitTrackerActivity extends AppCompatActivity {

    public static final String EXTRA_INITIAL_TAB = "extra_habit_initial_tab";
    public static final int TAB_TODAY = 0;
    public static final int TAB_ALL = 1;
    public static final int TAB_REPORT = 2;

    private static final String STATE_TAB = "habit_active_tab";
    private static final String STATE_WINDOW = "habit_report_window";
    private static final String[] DAY_LETTERS = {"S", "M", "T", "W", "T", "F", "S"};
    private static final int[] REPEAT_MODES = {
            HabitItem.REPEAT_DAILY,
            HabitItem.REPEAT_WEEKDAYS,
            HabitItem.REPEAT_CUSTOM_DAYS,
            HabitItem.REPEAT_EVERY_N_DAYS
    };
    private static final String[] REPEAT_LABELS = {"Daily", "Weekdays", "Pick days", "Every N"};

    private FocusPreferences prefs;
    private boolean isDarkMode;
    private int activeTab = TAB_TODAY;
    private int reportWindowDays = 7;
    private int selectedChartIndex = -1;

    private int colorPrimary;
    private int colorSecondary;
    private int colorDivider;
    private int colorSurface;

    private View bannerNotifPerm;
    private View dividerNotifPerm;
    private LinearLayout container;

    private final ActivityResultLauncher<String> requestNotifPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> render());

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        isDarkMode = prefs.isDarkMode();
        ThemeHelper.applyTheme(this, isDarkMode);
        super.onCreate(savedInstanceState);

        HabitReminderManager.ensureChannel(this);

        if (savedInstanceState != null) {
            activeTab = savedInstanceState.getInt(STATE_TAB, TAB_TODAY);
            reportWindowDays = savedInstanceState.getInt(STATE_WINDOW, 7);
        } else if (getIntent() != null) {
            activeTab = getIntent().getIntExtra(EXTRA_INITIAL_TAB, TAB_TODAY);
        }

        PageLayoutHelper.bind(
                this,
                R.layout.activity_habit_tracker,
                "Habits & Goals",
                "+ Add",
                v -> showHabitEditor(null)
        );

        colorPrimary = resolveColor(android.R.attr.textColorPrimary, R.color.theme_text_dark);
        colorSecondary = resolveColor(android.R.attr.textColorSecondary, R.color.theme_subtext_dark);
        colorDivider = resolveColor(R.attr.focusDividerColor, R.color.theme_divider_dark);
        colorSurface = resolveColor(R.attr.focusSurfaceColor, R.color.theme_surface_dark);

        bannerNotifPerm = findViewById(R.id.banner_habit_notif_perm);
        dividerNotifPerm = findViewById(R.id.divider_habit_notif_perm);
        container = findViewById(R.id.container_habits_content);

        findViewById(R.id.btn_habit_grant_notif).setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                requestNotifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        });

        findViewById(R.id.tab_habit_today).setOnClickListener(v -> switchTab(TAB_TODAY));
        findViewById(R.id.tab_habit_all).setOnClickListener(v -> switchTab(TAB_ALL));
        findViewById(R.id.tab_habit_report).setOnClickListener(v -> switchTab(TAB_REPORT));
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_TAB, activeTab);
        outState.putInt(STATE_WINDOW, reportWindowDays);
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

    private void switchTab(int tab) {
        activeTab = tab;
        selectedChartIndex = -1;
        render();
    }

    private void render() {
        findViewById(R.id.tab_habit_today).setSelected(activeTab == TAB_TODAY);
        findViewById(R.id.tab_habit_all).setSelected(activeTab == TAB_ALL);
        findViewById(R.id.tab_habit_report).setSelected(activeTab == TAB_REPORT);

        List<HabitItem> habits = prefs.getHabits();
        boolean anyReminder = false;
        for (HabitItem h : habits) {
            if (h.isReminderEnabled()) {
                anyReminder = true;
                break;
            }
        }
        boolean showPermBanner = anyReminder && !NotificationHelper.hasPostNotificationsPermission(this);
        bannerNotifPerm.setVisibility(showPermBanner ? View.VISIBLE : View.GONE);
        dividerNotifPerm.setVisibility(showPermBanner ? View.VISIBLE : View.GONE);

        container.removeAllViews();
        String todayKey = HabitTrackerEngine.dayKey(System.currentTimeMillis());

        if (habits.isEmpty()) {
            renderEmptyState();
            return;
        }

        if (activeTab == TAB_TODAY) {
            renderTodayTab(habits, todayKey);
        } else if (activeTab == TAB_ALL) {
            renderAllTab(habits, todayKey);
        } else {
            renderReportTab(habits, todayKey);
        }
    }

    private void renderEmptyState() {
        TextView msg = new TextView(this);
        msg.setText("No habits or goals yet.\nAdd a daily habit or a recurring goal to track check-ins, notes, and streaks.");
        msg.setTextColor(colorSecondary);
        msg.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dimenPx(R.dimen.space_xl);
        lp.bottomMargin = dimenPx(R.dimen.space_lg);
        msg.setLayoutParams(lp);
        container.addView(msg);

        Button btn = new Button(this, null, 0, R.style.Widget_Focus_Button_Primary);
        btn.setText("Add Habit or Goal");
        btn.setOnClickListener(v -> showHabitEditor(null));
        container.addView(btn);
    }

    private void renderTodayTab(List<HabitItem> habits, String todayKey) {
        HabitReport report7 = HabitTrackerEngine.computeReport(habits, todayKey, 7);

        addMetricsRow(
                report7.completedToday + "/" + report7.scheduledToday, "TODAY",
                report7.bestActiveStreak + "d", "STREAK",
                report7.overallPercent + "%", "7D RATE"
        );
        addDivider(0);

        List<HabitItem> dueToday = new ArrayList<>();
        List<HabitItem> otherDays = new ArrayList<>();
        for (HabitItem item : habits) {
            if (HabitTrackerEngine.isScheduledOn(item, todayKey)) {
                dueToday.add(item);
            } else {
                otherDays.add(item);
            }
        }

        addSectionLabel("TODAY");
        if (dueToday.isEmpty()) {
            TextView rest = new TextView(this);
            rest.setText("Nothing scheduled for today. Rest or work ahead below.");
            rest.setTextColor(colorSecondary);
            rest.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
            rest.setPadding(0, dimenPx(R.dimen.space_xs), 0, dimenPx(R.dimen.space_sm));
            container.addView(rest);
        } else {
            for (int i = 0; i < dueToday.size(); i++) {
                addTodayHabitRow(dueToday.get(i), todayKey);
                if (i < dueToday.size() - 1) addDivider(0);
            }
        }

        if (!otherDays.isEmpty()) {
            addSectionLabel("OTHER DAYS");
            for (int i = 0; i < otherDays.size(); i++) {
                addTodayHabitRow(otherDays.get(i), todayKey);
                if (i < otherDays.size() - 1) addDivider(0);
            }
        }
    }

    private void addTodayHabitRow(HabitItem item, String todayKey) {
        boolean done = item.isCompletedOn(todayKey);
        int streak = HabitTrackerEngine.computeCurrentStreak(item, todayKey);
        String todayNote = item.getDailyNote(todayKey);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_flat_row_press);
        int padV = dimenPx(R.dimen.space_sm);
        row.setPadding(0, padV, 0, padV);
        row.setOnClickListener(v -> showHabitEditor(item));

        CheckBox cb = new CheckBox(this);
        cb.setChecked(done);
        cb.setOnCheckedChangeListener((b, checked) -> {
            boolean newlyDone = prefs.setHabitCompleted(item.getId(), todayKey, checked);
            if (newlyDone) {
                int pts = PointsEngine.awardHabitCompleted(prefs);
                if (pts > 0) {
                    Toast.makeText(this, "Done · +" + pts + " pts", Toast.LENGTH_SHORT).show();
                }
            }
            // Defer view rebuild until after CheckBox dispatch unwinds
            container.post(() -> {
                if (!isFinishing() && !isDestroyed()) render();
            });
        });
        row.addView(cb);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        cLp.setMarginStart(dimenPx(R.dimen.space_xs));
        col.setLayoutParams(cLp);

        TextView titleTv = new TextView(this);
        String badge = item.isGoal()
                ? (item.getGoalTargetDays() > 0
                ? " · Goal " + item.getTotalCompletions() + "/" + item.getGoalTargetDays() + "d"
                : " · Goal")
                : "";
        titleTv.setText(item.getTitle() + badge);
        titleTv.setTextColor(done ? colorSecondary : colorPrimary);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
        if (done) {
            titleTv.setPaintFlags(titleTv.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        }
        col.addView(titleTv);

        StringBuilder meta = new StringBuilder(item.getScheduleLabel());
        if (item.isReminderEnabled()) {
            meta.append(" · ").append(item.getFormattedReminderTime());
        }
        if (streak > 0) {
            meta.append(" · ").append(streak).append("d streak");
        }
        TextView metaTv = new TextView(this);
        metaTv.setText(meta.toString());
        metaTv.setTextColor(colorSecondary);
        metaTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_caption));
        col.addView(metaTv);

        String notePreview = !todayNote.isEmpty() ? todayNote : item.getNotes();
        if (!notePreview.isEmpty()) {
            TextView noteTv = new TextView(this);
            noteTv.setText(notePreview);
            noteTv.setTextColor(colorSecondary);
            noteTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_caption));
            noteTv.setMaxLines(2);
            noteTv.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            nLp.topMargin = dp(2);
            noteTv.setLayoutParams(nLp);
            col.addView(noteTv);
        }

        row.addView(col);

        TextView noteBtn = new TextView(this);
        noteBtn.setText(todayNote.isEmpty() ? "Note" : "Edit");
        noteBtn.setBackgroundResource(R.drawable.bg_flat_segment);
        noteBtn.setTextColor(todayNote.isEmpty() ? colorSecondary : colorPrimary);
        noteBtn.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_caption));
        noteBtn.setGravity(Gravity.CENTER);
        noteBtn.setMinHeight(dp(36));
        noteBtn.setPadding(dp(10), dp(6), dp(10), dp(6));
        LinearLayout.LayoutParams nbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        nbLp.setMarginStart(dimenPx(R.dimen.space_xs));
        noteBtn.setLayoutParams(nbLp);
        noteBtn.setOnClickListener(v -> showDailyNoteDialog(item, todayKey));
        row.addView(noteBtn);

        container.addView(row);
    }

    private void renderAllTab(List<HabitItem> habits, String todayKey) {
        List<HabitItem> onlyHabits = new ArrayList<>();
        List<HabitItem> onlyGoals = new ArrayList<>();
        for (HabitItem item : habits) {
            if (item.isGoal()) onlyGoals.add(item);
            else onlyHabits.add(item);
        }

        if (!onlyHabits.isEmpty()) {
            addSectionLabel("HABITS");
            for (int i = 0; i < onlyHabits.size(); i++) {
                addAllItemRow(onlyHabits.get(i), todayKey);
                if (i < onlyHabits.size() - 1) addDivider(0);
            }
        }

        if (!onlyGoals.isEmpty()) {
            addSectionLabel("GOALS");
            for (int i = 0; i < onlyGoals.size(); i++) {
                addAllItemRow(onlyGoals.get(i), todayKey);
                if (i < onlyGoals.size() - 1) addDivider(0);
            }
        }
    }

    private void addAllItemRow(HabitItem item, String todayKey) {
        int streak = HabitTrackerEngine.computeCurrentStreak(item, todayKey);
        int best = Math.max(streak, HabitTrackerEngine.computeBestStreak(item, todayKey));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setBackgroundResource(R.drawable.bg_flat_row_press);
        int padV = dimenPx(R.dimen.space_md);
        row.setPadding(0, padV, 0, padV);
        row.setOnClickListener(v -> showHabitEditor(item));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView titleTv = new TextView(this);
        titleTv.setText(item.getTitle());
        titleTv.setTextColor(colorPrimary);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
        textCol.addView(titleTv);

        String meta = item.getScheduleLabel()
                + " · " + item.getFormattedReminderTime()
                + " · Streak " + streak + "d (Best " + best + "d)";
        TextView metaTv = new TextView(this);
        metaTv.setText(meta);
        metaTv.setTextColor(colorSecondary);
        metaTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_caption));
        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mLp.topMargin = dp(2);
        metaTv.setLayoutParams(mLp);
        textCol.addView(metaTv);

        top.addView(textCol);

        TextView btnDel = new TextView(this);
        btnDel.setText("×");
        btnDel.setTextColor(colorSecondary);
        btnDel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        btnDel.setPadding(dp(12), dp(2), dp(4), dp(2));
        btnDel.setOnClickListener(v -> confirmDelete(item));
        top.addView(btnDel);

        row.addView(top);

        if (item.isGoal() && item.getGoalTargetDays() > 0) {
            int done = item.getTotalCompletions();
            int target = item.getGoalTargetDays();
            int pct = Math.min(100, Math.round((done * 100f) / target));
            addProgressBar(row, pct, done + " / " + target + " days (" + pct + "%)");
        }

        if (!item.getNotes().isEmpty()) {
            TextView notesTv = new TextView(this);
            notesTv.setText(item.getNotes());
            notesTv.setTextColor(colorSecondary);
            notesTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_caption));
            notesTv.setMaxLines(2);
            notesTv.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            nLp.topMargin = dp(6);
            notesTv.setLayoutParams(nLp);
            row.addView(notesTv);
        }

        container.addView(row);
    }

    private void renderReportTab(List<HabitItem> habits, String todayKey) {
        HabitReport report = HabitTrackerEngine.computeReport(habits, todayKey, reportWindowDays);

        // 7D / 30D toggle segment
        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        seg.setBackgroundResource(R.drawable.bg_flat_segment);
        int segPad = dimenPx(R.dimen.space_2xs);
        seg.setPadding(segPad, segPad, segPad, segPad);
        LinearLayout.LayoutParams segLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        segLp.topMargin = dimenPx(R.dimen.space_xs);
        segLp.bottomMargin = dimenPx(R.dimen.space_md);
        seg.setLayoutParams(segLp);

        seg.addView(makeSegmentButton("7 Days", reportWindowDays == 7, () -> {
            reportWindowDays = 7;
            selectedChartIndex = -1;
            render();
        }));
        seg.addView(makeSegmentButton("30 Days", reportWindowDays == 30, () -> {
            reportWindowDays = 30;
            selectedChartIndex = -1;
            render();
        }));
        container.addView(seg);

        addMetricsRow(
                report.overallPercent + "%", "RATE",
                report.doneInWindow + "/" + report.dueInWindow, "DONE",
                report.bestActiveStreak + "d", "STREAK",
                String.valueOf(report.totalCheckInsAllTime), "TOTAL"
        );

        addSectionLabel("CONSISTENCY");
        MonochromeBarChartView chart = new MonochromeBarChartView(this);
        chart.setDarkMode(isDarkMode);
        LinearLayout.LayoutParams chLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(160));
        chLp.topMargin = dimenPx(R.dimen.space_xs);
        chart.setLayoutParams(chLp);

        int n = report.dailySummaries.size();
        long[] scheduledArr = new long[n];
        long[] completedArr = new long[n];
        String[] labels = new String[n];
        for (int i = 0; i < n; i++) {
            DaySummary ds = report.dailySummaries.get(i);
            scheduledArr[i] = ds.scheduled;
            completedArr[i] = ds.completed;
            labels[i] = ds.label;
        }

        int initialIdx = (selectedChartIndex >= 0 && selectedChartIndex < n) ? selectedChartIndex : n - 1;
        selectedChartIndex = initialIdx;
        chart.setData(scheduledArr, completedArr, labels, initialIdx);

        TextView chartDetail = new TextView(this);
        chartDetail.setTextColor(colorSecondary);
        chartDetail.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_caption));
        LinearLayout.LayoutParams cdLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cdLp.topMargin = dimenPx(R.dimen.space_xs);
        chartDetail.setLayoutParams(cdLp);
        DaySummary sel = report.dailySummaries.get(initialIdx);
        chartDetail.setText(formatDayDetail(sel));

        chart.setOnBarSelectedListener(idx -> {
            selectedChartIndex = idx;
            chartDetail.setText(formatDayDetail(report.dailySummaries.get(idx)));
        });

        container.addView(chart);
        container.addView(chartDetail);

        addSectionLabel("BREAKDOWN");
        for (int i = 0; i < report.habitStats.size(); i++) {
            addReportStatRow(report.habitStats.get(i));
            if (i < report.habitStats.size() - 1) addDivider(0);
        }

        addSectionLabel("NOTES LOG");
        if (report.recentNotes.isEmpty()) {
            TextView emptyNotes = new TextView(this);
            emptyNotes.setText("No daily notes yet. Tap Note on any habit in Today to record progress.");
            emptyNotes.setTextColor(colorSecondary);
            emptyNotes.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
            container.addView(emptyNotes);
        } else {
            int maxNotes = Math.min(20, report.recentNotes.size());
            for (int i = 0; i < maxNotes; i++) {
                NoteEntry entry = report.recentNotes.get(i);
                LinearLayout noteRow = new LinearLayout(this);
                noteRow.setOrientation(LinearLayout.VERTICAL);
                noteRow.setBackgroundResource(R.drawable.bg_flat_row_press);
                int padV = dimenPx(R.dimen.space_sm);
                noteRow.setPadding(0, padV, 0, padV);
                noteRow.setOnClickListener(v -> {
                    HabitItem found = prefs.findHabit(entry.habitId);
                    if (found != null) showDailyNoteDialog(found, entry.dateKey);
                });

                TextView head = new TextView(this);
                head.setText(entry.dateKey + " · " + entry.habitTitle);
                head.setTextColor(colorSecondary);
                head.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_caption));
                noteRow.addView(head);

                TextView body = new TextView(this);
                body.setText(entry.note);
                body.setTextColor(colorPrimary);
                body.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
                LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                bLp.topMargin = dp(2);
                body.setLayoutParams(bLp);
                noteRow.addView(body);

                container.addView(noteRow);
                if (i < maxNotes - 1) addDivider(0);
            }
        }
    }

    private String formatDayDetail(DaySummary ds) {
        if (ds.scheduled <= 0) return ds.dateKey + " · No habits scheduled";
        return ds.dateKey + " · " + ds.completed + "/" + ds.scheduled + " completed (" + ds.getPercent() + "%)";
    }

    private void addReportStatRow(HabitStat st) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        int padV = dimenPx(R.dimen.space_md);
        row.setPadding(0, padV, 0, padV);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText(st.item.getTitle() + (st.item.isGoal() ? " · Goal" : ""));
        title.setTextColor(colorPrimary);
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
        title.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(title);

        TextView rate = new TextView(this);
        rate.setText(st.ratePercent + "%");
        rate.setTextColor(colorPrimary);
        rate.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
        top.addView(rate);
        row.addView(top);

        TextView sub = new TextView(this);
        sub.setText(st.doneInWindow + "/" + st.dueInWindow + " due · Streak " + st.currentStreak
                + "d · Best " + st.bestStreak + "d · Total " + st.totalCompletions);
        sub.setTextColor(colorSecondary);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_caption));
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(2);
        sub.setLayoutParams(sLp);
        row.addView(sub);

        // Last 7 days monochrome dot strip
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        stLp.topMargin = dp(8);
        strip.setLayoutParams(stLp);

        for (int i = 0; i < 7; i++) {
            boolean done = st.last7Done.get(i);
            boolean sched = st.last7Scheduled.get(i);
            View dot = new View(this);
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(14), dp(14));
            if (i < 6) dLp.setMarginEnd(dp(6));
            dot.setLayoutParams(dLp);
            GradientDrawable gd = new GradientDrawable();
            gd.setCornerRadius(dp(3));
            if (done) {
                gd.setColor(colorPrimary);
            } else if (sched) {
                gd.setColor(0x00000000);
                gd.setStroke(dp(1), colorSecondary);
            } else {
                gd.setColor(colorSurface);
            }
            dot.setBackground(gd);
            strip.addView(dot);
        }

        TextView stripLabel = new TextView(this);
        stripLabel.setText("Last 7d");
        stripLabel.setTextColor(colorSecondary);
        stripLabel.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_label_sm));
        LinearLayout.LayoutParams slLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slLp.setMarginStart(dp(6));
        stripLabel.setLayoutParams(slLp);
        strip.addView(stripLabel);
        row.addView(strip);

        if (st.item.isGoal() && st.item.getGoalTargetDays() > 0) {
            addProgressBar(row, st.goalProgressPercent,
                    "Goal: " + st.totalCompletions + "/" + st.item.getGoalTargetDays()
                            + " days (" + st.goalProgressPercent + "%)");
        }

        container.addView(row);
    }

    private void addProgressBar(LinearLayout parent, int percent, String caption) {
        int clamped = Math.max(0, Math.min(100, percent));
        LinearLayout track = new LinearLayout(this);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setBackgroundColor(colorSurface);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(4));
        tLp.topMargin = dp(8);
        track.setLayoutParams(tLp);

        if (clamped > 0) {
            View fill = new View(this);
            fill.setBackgroundColor(colorPrimary);
            fill.setLayoutParams(new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.MATCH_PARENT, clamped));
            track.addView(fill);
        }
        if (clamped < 100) {
            View rest = new View(this);
            rest.setLayoutParams(new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.MATCH_PARENT, 100 - clamped));
            track.addView(rest);
        }
        parent.addView(track);

        TextView cap = new TextView(this);
        cap.setText(caption);
        cap.setTextColor(colorSecondary);
        cap.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_caption));
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cLp.topMargin = dp(4);
        cap.setLayoutParams(cLp);
        parent.addView(cap);
    }

    private void addMetricsRow(String... valueLabelPairs) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int padV = dimenPx(R.dimen.space_md);
        row.setPadding(0, padV, 0, padV);

        for (int i = 0; i + 1 < valueLabelPairs.length; i += 2) {
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setLayoutParams(new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView val = new TextView(this);
            val.setText(valueLabelPairs[i]);
            val.setTextColor(colorPrimary);
            val.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_title_lg));
            cell.addView(val);

            TextView lbl = new TextView(this);
            lbl.setText(valueLabelPairs[i + 1]);
            lbl.setTextAppearance(this, R.style.TextAppearance_Focus_SectionLabel);
            cell.addView(lbl);

            row.addView(cell);
        }
        container.addView(row);
    }

    private TextView makeSegmentButton(String text, boolean selected, Runnable onClick) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setBackgroundResource(R.drawable.bg_flat_segment_item);
        tv.setTextColor(AppCompatResources.getColorStateList(this, R.color.focus_chip_text));
        tv.setGravity(Gravity.CENTER);
        tv.setMinHeight(dimenPx(R.dimen.chip_min_height));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
        tv.setSelected(selected);
        tv.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        tv.setOnClickListener(v -> onClick.run());
        return tv;
    }

    private void showDailyNoteDialog(HabitItem item, String dateKey) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dimenPx(R.dimen.space_lg);
        box.setPadding(pad, dp(10), pad, 0);

        EditText input = new EditText(this);
        input.setHint("Write progress, reflection, or blocker for " + dateKey);
        input.setMinLines(3);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setText(item.getDailyNote(dateKey));
        box.addView(input);

        new AlertDialog.Builder(this, R.style.Theme_Focus_Dialog)
                .setTitle("Note · " + item.getTitle())
                .setView(box)
                .setPositiveButton("Save", (d, w) -> {
                    String note = input.getText() != null ? input.getText().toString().trim() : "";
                    prefs.setHabitDailyNote(item.getId(), dateKey, note);
                    render();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmDelete(HabitItem item) {
        new AlertDialog.Builder(this, R.style.Theme_Focus_Dialog)
                .setTitle("Delete " + item.getKindLabel())
                .setMessage("Remove \"" + item.getTitle() + "\" and its history?")
                .setPositiveButton("Delete", (d, w) -> {
                    HabitReminderManager.cancelReminder(this, item.getId());
                    prefs.deleteHabit(item.getId());
                    render();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showHabitEditor(@Nullable HabitItem existing) {
        final int[] chosenKind = {existing != null ? existing.getKind() : HabitItem.KIND_HABIT};
        final int[] chosenRepeat = {existing != null ? existing.getRepeatMode() : HabitItem.REPEAT_DAILY};
        final int[] chosenDaysMask = {existing != null ? existing.getDaysMask() : HabitItem.WEEKDAYS_MASK};
        final int[] chosenHour = {existing != null ? existing.getReminderHour() : 8};
        final int[] chosenMinute = {existing != null ? existing.getReminderMinute() : 0};

        ScrollView scroll = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int pad = dimenPx(R.dimen.space_lg);
        form.setPadding(pad, dp(12), pad, dp(8));
        scroll.addView(form);

        // Kind selector: Habit vs Goal
        LinearLayout kindSeg = new LinearLayout(this);
        kindSeg.setOrientation(LinearLayout.HORIZONTAL);
        kindSeg.setBackgroundResource(R.drawable.bg_flat_segment);
        int sp = dimenPx(R.dimen.space_2xs);
        kindSeg.setPadding(sp, sp, sp, sp);
        form.addView(kindSeg);

        TextView btnKindHabit = makeSegmentButton("Habit", chosenKind[0] == HabitItem.KIND_HABIT, () -> {});
        TextView btnKindGoal = makeSegmentButton("Goal", chosenKind[0] == HabitItem.KIND_GOAL, () -> {});
        kindSeg.addView(btnKindHabit);
        kindSeg.addView(btnKindGoal);

        EditText titleInput = new EditText(this);
        titleInput.setHint("Name (e.g. Read 20 pages, Work on thesis)");
        titleInput.setSingleLine(true);
        if (existing != null) titleInput.setText(existing.getTitle());
        LinearLayout.LayoutParams tiLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tiLp.topMargin = dp(12);
        titleInput.setLayoutParams(tiLp);
        form.addView(titleInput);

        // Goal target days (visible when Goal selected)
        EditText goalTargetInput = new EditText(this);
        goalTargetInput.setHint("Goal target days (e.g. 30, or 0 for ongoing)");
        goalTargetInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        if (existing != null && existing.getGoalTargetDays() > 0) {
            goalTargetInput.setText(String.valueOf(existing.getGoalTargetDays()));
        }
        LinearLayout.LayoutParams gtLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        gtLp.topMargin = dp(10);
        goalTargetInput.setLayoutParams(gtLp);
        form.addView(goalTargetInput);

        Runnable syncKindUi = () -> {
            btnKindHabit.setSelected(chosenKind[0] == HabitItem.KIND_HABIT);
            btnKindGoal.setSelected(chosenKind[0] == HabitItem.KIND_GOAL);
            goalTargetInput.setVisibility(chosenKind[0] == HabitItem.KIND_GOAL ? View.VISIBLE : View.GONE);
        };
        btnKindHabit.setOnClickListener(v -> {
            chosenKind[0] = HabitItem.KIND_HABIT;
            syncKindUi.run();
        });
        btnKindGoal.setOnClickListener(v -> {
            chosenKind[0] = HabitItem.KIND_GOAL;
            syncKindUi.run();
        });
        syncKindUi.run();

        // Repeat schedule section
        TextView repLabel = new TextView(this);
        repLabel.setText("REPEAT");
        repLabel.setTextAppearance(this, R.style.TextAppearance_Focus_SectionLabel);
        LinearLayout.LayoutParams rlLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlLp.topMargin = dp(16);
        rlLp.bottomMargin = dp(6);
        repLabel.setLayoutParams(rlLp);
        form.addView(repLabel);

        LinearLayout repRow1 = new LinearLayout(this);
        repRow1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout repRow2 = new LinearLayout(this);
        repRow2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r2Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        r2Lp.topMargin = dp(6);
        repRow2.setLayoutParams(r2Lp);
        form.addView(repRow1);
        form.addView(repRow2);

        List<TextView> repChips = new ArrayList<>();

        // Custom day chips (S M T W T F S)
        LinearLayout customDaysRow = new LinearLayout(this);
        customDaysRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams cdLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cdLp.topMargin = dp(8);
        customDaysRow.setLayoutParams(cdLp);
        List<TextView> dayChips = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            final int bit = 1 << i;
            TextView dc = new TextView(this);
            dc.setText(DAY_LETTERS[i]);
            dc.setBackgroundResource(R.drawable.bg_chip_glass);
            dc.setTextColor(AppCompatResources.getColorStateList(this, R.color.focus_chip_text));
            dc.setGravity(Gravity.CENTER);
            dc.setPadding(dp(2), dp(8), dp(2), dp(8));
            dc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            dc.setSelected((chosenDaysMask[0] & bit) != 0);
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i < 6) dLp.setMarginEnd(dp(4));
            dc.setLayoutParams(dLp);
            dc.setOnClickListener(v -> {
                int next = chosenDaysMask[0] ^ bit;
                if (next == 0) {
                    Toast.makeText(this, "Pick at least one day", Toast.LENGTH_SHORT).show();
                    return;
                }
                chosenDaysMask[0] = next;
                dc.setSelected((chosenDaysMask[0] & bit) != 0);
            });
            dayChips.add(dc);
            customDaysRow.addView(dc);
        }
        form.addView(customDaysRow);

        // Every N days input
        EditText intervalInput = new EditText(this);
        intervalInput.setHint("Repeat every how many days? (2–90)");
        intervalInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        intervalInput.setText(String.valueOf(existing != null ? existing.getRepeatIntervalDays() : 2));
        LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ivLp.topMargin = dp(8);
        intervalInput.setLayoutParams(ivLp);
        form.addView(intervalInput);

        Runnable syncRepeatUi = () -> {
            for (int i = 0; i < repChips.size(); i++) {
                repChips.get(i).setSelected(REPEAT_MODES[i] == chosenRepeat[0]);
            }
            customDaysRow.setVisibility(chosenRepeat[0] == HabitItem.REPEAT_CUSTOM_DAYS ? View.VISIBLE : View.GONE);
            intervalInput.setVisibility(chosenRepeat[0] == HabitItem.REPEAT_EVERY_N_DAYS ? View.VISIBLE : View.GONE);
        };

        for (int i = 0; i < REPEAT_MODES.length; i++) {
            final int mode = REPEAT_MODES[i];
            TextView chip = new TextView(this);
            chip.setText(REPEAT_LABELS[i]);
            chip.setBackgroundResource(R.drawable.bg_chip_glass);
            chip.setTextColor(AppCompatResources.getColorStateList(this, R.color.focus_chip_text));
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(8), dp(8), dp(8), dp(8));
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i % 2 == 0) lp.setMarginEnd(dp(6));
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                chosenRepeat[0] = mode;
                syncRepeatUi.run();
            });
            repChips.add(chip);
            if (i < 2) repRow1.addView(chip);
            else repRow2.addView(chip);
        }
        syncRepeatUi.run();

        // Reminder switch + time picker
        SwitchCompat remSwitch = new SwitchCompat(this);
        remSwitch.setText("Reminder notification");
        remSwitch.setTextColor(colorPrimary);
        remSwitch.setChecked(existing != null && existing.isReminderEnabled());
        LinearLayout.LayoutParams rsLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rsLp.topMargin = dp(16);
        remSwitch.setLayoutParams(rsLp);
        form.addView(remSwitch);

        TextView timeBtn = new TextView(this);
        timeBtn.setBackgroundResource(R.drawable.bg_input_glass);
        timeBtn.setTextColor(colorPrimary);
        timeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        timeBtn.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams tbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tbLp.topMargin = dp(8);
        timeBtn.setLayoutParams(tbLp);
        timeBtn.setText(String.format(Locale.US, "Reminder time: %02d:%02d", chosenHour[0], chosenMinute[0]));
        timeBtn.setVisibility(remSwitch.isChecked() ? View.VISIBLE : View.GONE);
        remSwitch.setOnCheckedChangeListener((b, checked) ->
                timeBtn.setVisibility(checked ? View.VISIBLE : View.GONE));
        timeBtn.setOnClickListener(v -> new TimePickerDialog(
                this,
                (tp, hour, minute) -> {
                    chosenHour[0] = hour;
                    chosenMinute[0] = minute;
                    timeBtn.setText(String.format(Locale.US, "Reminder time: %02d:%02d", hour, minute));
                },
                chosenHour[0],
                chosenMinute[0],
                true
        ).show());
        form.addView(timeBtn);

        // Persistent notes / cue
        EditText notesInput = new EditText(this);
        notesInput.setHint("Notes / cue (optional)");
        notesInput.setMinLines(2);
        notesInput.setGravity(Gravity.TOP | Gravity.START);
        if (existing != null) notesInput.setText(existing.getNotes());
        LinearLayout.LayoutParams niLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        niLp.topMargin = dp(12);
        notesInput.setLayoutParams(niLp);
        form.addView(notesInput);

        AlertDialog dialog = new AlertDialog.Builder(this, R.style.Theme_Focus_Dialog)
                .setTitle(existing == null ? "New Habit or Goal" : "Edit " + existing.getKindLabel())
                .setView(scroll)
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", null)
                .create();

        dialog.setOnShowListener(di -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String title = titleInput.getText() != null ? titleInput.getText().toString().trim() : "";
            if (title.isEmpty()) {
                Toast.makeText(this, "Enter a name", Toast.LENGTH_SHORT).show();
                return;
            }

            int interval = 2;
            String rawInterval = intervalInput.getText() != null ? intervalInput.getText().toString().trim() : "";
            if (!rawInterval.isEmpty()) {
                try {
                    interval = Math.max(2, Math.min(90, Integer.parseInt(rawInterval)));
                } catch (NumberFormatException ignored) {
                }
            }

            int goalTarget = 0;
            if (chosenKind[0] == HabitItem.KIND_GOAL) {
                String rawGoal = goalTargetInput.getText() != null ? goalTargetInput.getText().toString().trim() : "";
                if (!rawGoal.isEmpty()) {
                    try {
                        goalTarget = Math.max(0, Math.min(3650, Integer.parseInt(rawGoal)));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }

            boolean remOn = remSwitch.isChecked();
            String notes = notesInput.getText() != null ? notesInput.getText().toString().trim() : "";
            String todayKey = HabitTrackerEngine.dayKey(System.currentTimeMillis());

            HabitItem saved;
            if (existing != null) {
                existing.setKind(chosenKind[0]);
                existing.setTitle(title);
                existing.setRepeatMode(chosenRepeat[0]);
                existing.setDaysMask(chosenDaysMask[0]);
                existing.setRepeatIntervalDays(interval);
                if (existing.getStartDateKey().isEmpty()) {
                    existing.setStartDateKey(todayKey);
                }
                existing.setGoalTargetDays(goalTarget);
                existing.setReminderEnabled(remOn);
                existing.setReminderTime(chosenHour[0], chosenMinute[0]);
                existing.setNotes(notes);
                saved = existing;
            } else {
                saved = new HabitItem(
                        title, chosenKind[0], chosenRepeat[0], chosenDaysMask[0], interval,
                        todayKey, goalTarget, remOn, chosenHour[0], chosenMinute[0], notes
                );
            }

            prefs.upsertHabit(saved);
            HabitReminderManager.scheduleReminder(this, saved);

            if (remOn && !NotificationHelper.hasPostNotificationsPermission(this)
                    && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                requestNotifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }

            dialog.dismiss();
            render();
            Toast.makeText(this, saved.getKindLabel() + " saved", Toast.LENGTH_SHORT).show();
        }));
        dialog.show();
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

    private void addDivider(int topMarginPx) {
        View div = new View(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dimenPx(R.dimen.divider_thickness));
        lp.topMargin = topMarginPx;
        div.setLayoutParams(lp);
        div.setBackgroundColor(colorDivider);
        container.addView(div);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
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
