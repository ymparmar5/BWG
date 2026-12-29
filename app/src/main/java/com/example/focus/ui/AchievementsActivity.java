package com.example.focus.ui;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.focus.R;
import com.example.focus.data.DashboardStore;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.PointsEngine;
import com.example.focus.engine.SubscriptionEngine;
import com.example.focus.engine.UsageTrackerEngine;
import com.example.focus.model.AchievementBadge;
import com.example.focus.model.GratitudeWinItem;
import com.example.focus.model.JournalNoteItem;
import com.example.focus.model.TodoItem;
import com.example.focus.util.ThemeHelper;

import java.util.List;

public class AchievementsActivity extends AppCompatActivity {

    private static final int TAB_GRATITUDE = 0;
    private static final int TAB_BADGES = 1;
    private static final int TAB_EARN = 2;

    private static final String[] WIN_CATEGORIES = {
            GratitudeWinItem.CAT_ACADEMIC,
            GratitudeWinItem.CAT_HABIT,
            GratitudeWinItem.CAT_HEALTH,
            GratitudeWinItem.CAT_GRATITUDE,
            GratitudeWinItem.CAT_PERSONAL
    };

    private FocusPreferences prefs;
    private boolean isDarkMode;
    private int colorBg;
    private int colorCard;
    private int colorPrimary;
    private int colorMuted;
    private int colorDivider;

    private int activeTab = TAB_GRATITUDE;

    private TextView tvLevelTitle;
    private TextView tvPointsTotal;
    private TextView tvPointsBreakdown;
    private TextView tvLevelNext;
    private ProgressBar progressLevel;
    private TextView tabGratitude;
    private TextView tabBadges;
    private TextView tabEarn;
    private LinearLayout containerContent;
    private TextView tvEmpty;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        isDarkMode = prefs.isDarkMode();
        ThemeHelper.applyTheme(this, isDarkMode);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_achievements);

        colorBg = isDarkMode ? Color.BLACK : Color.WHITE;
        colorCard = isDarkMode ? 0xFF0E0E0E : 0xFFF6F6F6;
        colorPrimary = isDarkMode ? Color.WHITE : 0xFF111111;
        colorMuted = isDarkMode ? 0xFF999999 : 0xFF666666;
        colorDivider = isDarkMode ? 0xFF2E2E2E : 0xFFDCDCDC;

        ImageView btnBack = findViewById(R.id.btn_ach_back);
        btnBack.setColorFilter(colorPrimary);
        btnBack.setOnClickListener(v -> finish());

        TextView btnAddWin = findViewById(R.id.btn_add_gratitude_win);
        btnAddWin.setBackground(makeFilledBox());
        btnAddWin.setTextColor(colorBg);
        btnAddWin.setOnClickListener(v -> showAddGratitudeWinDialog());

        findViewById(R.id.card_points_hero).setBackground(makeBorderedBox(colorCard));
        tvLevelTitle = findViewById(R.id.tv_level_title);
        tvPointsTotal = findViewById(R.id.tv_points_total);
        tvPointsBreakdown = findViewById(R.id.tv_points_breakdown);
        tvLevelNext = findViewById(R.id.tv_level_next);
        progressLevel = findViewById(R.id.progress_level);
        progressLevel.setProgressTintList(ColorStateList.valueOf(colorPrimary));
        progressLevel.setProgressBackgroundTintList(ColorStateList.valueOf(colorDivider));

        tabGratitude = findViewById(R.id.tab_gratitude);
        tabBadges = findViewById(R.id.tab_badges);
        tabEarn = findViewById(R.id.tab_earn_points);
        tabGratitude.setOnClickListener(v -> { activeTab = TAB_GRATITUDE; renderAll(); });
        tabBadges.setOnClickListener(v -> { activeTab = TAB_BADGES; renderAll(); });
        tabEarn.setOnClickListener(v -> { activeTab = TAB_EARN; renderAll(); });

        containerContent = findViewById(R.id.container_ach_content);
        tvEmpty = findViewById(R.id.tv_ach_empty);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isDarkMode != prefs.isDarkMode()) {
            recreate();
            return;
        }
        // Check end-of-day / live bonuses safely once per day
        int clips = DashboardStore.getInstance(this).getTotalShortsAndReelsWatchedToday();
        boolean hasUsage = UsageTrackerEngine.hasUsageAccessPermission(this);
        long screenSec = hasUsage ? UsageTrackerEngine.getTodayUnproductiveDeviceUsageSeconds(this) : 0L;
        int bonus = PointsEngine.evaluateDailyBonuses(prefs, clips, screenSec, hasUsage);
        if (bonus > 0) {
            Toast.makeText(this, "+" + bonus + " pts daily bonus earned!", Toast.LENGTH_SHORT).show();
        }
        renderAll();
    }

    private void renderAll() {
        long now = System.currentTimeMillis();
        String today = PointsEngine.getDayKey(now);
        String week = PointsEngine.getWeekKey(now);

        int total = prefs.getTotalPoints();
        int todayPts = prefs.getTodayPoints(today);
        int weekPts = prefs.getWeeklyPoints(week);
        PointsEngine.LevelInfo lvl = PointsEngine.getLevelInfo(total);

        SubscriptionEngine.SubscriptionState sub = prefs.getSubscriptionState();
        String handleSuffix = sub.isActive(now) && !sub.username.isEmpty()
                ? "  ·  " + sub.getDisplayHandle()
                : "";
        tvLevelTitle.setText("LVL " + lvl.level + "  ·  " + lvl.title.toUpperCase() + handleSuffix);
        tvPointsTotal.setText(total + " pts");
        String graceNote = prefs.isGraceDayUsedThisWeek() ? "grace used this wk" : "1 grace day ready";
        tvPointsBreakdown.setText("Today: " + todayPts + "  ·  Week: " + weekPts
                + "  ·  Streak: " + prefs.getKaizenStreak() + "d (" + graceNote + ")");
        progressLevel.setProgress(Math.round(lvl.progressToNext * 100f));
        if (lvl.nextCeiling > lvl.currentFloor) {
            tvLevelNext.setText((lvl.nextCeiling - total) + " to Lvl " + (lvl.level + 1));
        } else {
            tvLevelNext.setText("Max Level");
        }

        styleTab(tabGratitude, activeTab == TAB_GRATITUDE);
        styleTab(tabBadges, activeTab == TAB_BADGES);
        styleTab(tabEarn, activeTab == TAB_EARN);

        containerContent.removeAllViews();
        tvEmpty.setVisibility(View.GONE);

        if (activeTab == TAB_GRATITUDE) {
            renderGratitudeTab();
        } else if (activeTab == TAB_BADGES) {
            renderBadgesTab();
        } else {
            renderEarnTab(today);
        }
    }

    private void renderGratitudeTab() {
        List<GratitudeWinItem> wins = prefs.getGratitudeWins();
        if (wins.isEmpty()) {
            tvEmpty.setVisibility(View.VISIBLE);
            return;
        }

        for (GratitudeWinItem item : wins) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(makeBorderedBox(colorBg));
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(10);
            card.setLayoutParams(lp);
            card.setOnLongClickListener(v -> {
                showWinOptionsDialog(item);
                return true;
            });

            LinearLayout metaRow = new LinearLayout(this);
            metaRow.setOrientation(LinearLayout.HORIZONTAL);
            metaRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView catTv = new TextView(this);
            catTv.setText(item.getCategory() + "  ·  " + item.getFormattedDate());
            catTv.setTextColor(colorMuted);
            catTv.setTextSize(10);
            catTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            metaRow.addView(catTv);

            TextView visTv = new TextView(this);
            visTv.setText(item.isPublic() ? "PUBLIC PROFILE" : "PRIVATE");
            visTv.setTextColor(item.isPublic() ? colorPrimary : colorMuted);
            visTv.setTextSize(9);
            visTv.setBackground(makeBorderedBox(colorCard));
            visTv.setPadding(dp(7), dp(2), dp(7), dp(2));
            metaRow.addView(visTv);
            card.addView(metaRow);

            TextView msgTv = new TextView(this);
            msgTv.setText(item.getMessage());
            msgTv.setTextColor(colorPrimary);
            msgTv.setTextSize(15);
            msgTv.getPaint().setFakeBoldText(true);
            LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            mLp.topMargin = dp(6);
            msgTv.setLayoutParams(mLp);
            card.addView(msgTv);

            containerContent.addView(card);
        }
    }

    private void renderBadgesTab() {
        int completedTasks = 0;
        for (TodoItem t : prefs.getTodoList()) {
            if (t.isCompleted()) completedTasks++;
        }
        int journalCount = 0;
        for (JournalNoteItem j : prefs.getJournalNotes()) {
            if (j.isJournal()) journalCount++;
        }
        List<AchievementBadge> badges = PointsEngine.buildBadges(
                prefs.getTotalPoints(),
                prefs.getTotalUrgesCanceled(),
                journalCount,
                prefs.getGratitudeWins().size(),
                prefs.getPomodoroCycles(),
                prefs.getKaizenStreak(),
                completedTasks
        );

        for (AchievementBadge b : badges) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(makeBorderedBox(b.unlocked ? colorCard : colorBg));
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(10);
            card.setLayoutParams(lp);

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            TextView titleTv = new TextView(this);
            titleTv.setText(b.title);
            titleTv.setTextColor(colorPrimary);
            titleTv.setTextSize(15);
            titleTv.getPaint().setFakeBoldText(true);
            titleTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(titleTv);

            TextView statusTv = new TextView(this);
            statusTv.setText(b.unlocked ? "UNLOCKED" : (b.current + " / " + b.target));
            statusTv.setTextSize(10);
            statusTv.setPadding(dp(8), dp(3), dp(8), dp(3));
            if (b.unlocked) {
                statusTv.setBackground(makeFilledBox());
                statusTv.setTextColor(colorBg);
            } else {
                statusTv.setBackground(makeBorderedBox(colorCard));
                statusTv.setTextColor(colorMuted);
            }
            top.addView(statusTv);
            card.addView(top);

            TextView descTv = new TextView(this);
            descTv.setText(b.description);
            descTv.setTextColor(colorMuted);
            descTv.setTextSize(12);
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            dLp.topMargin = dp(3);
            descTv.setLayoutParams(dLp);
            card.addView(descTv);

            if (!b.unlocked) {
                ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
                pb.setMax(b.target);
                pb.setProgress(b.current);
                pb.setProgressTintList(ColorStateList.valueOf(colorPrimary));
                pb.setProgressBackgroundTintList(ColorStateList.valueOf(colorDivider));
                LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dp(5));
                pLp.topMargin = dp(8);
                pb.setLayoutParams(pLp);
                card.addView(pb);
            }

            containerContent.addView(card);
        }
    }

    private void renderEarnTab(String today) {
        addEarnRow("Complete a Focus Task", "+" + PointsEngine.PTS_TASK + " pts",
                prefs.getDailyActionCount(today, PointsEngine.ACTION_TASK) + " / " + PointsEngine.CAP_TASK + " today");
        addEarnRow("Finish a Pomodoro Session", "+" + PointsEngine.PTS_POMODORO + " pts",
                prefs.getDailyActionCount(today, PointsEngine.ACTION_POMODORO) + " / " + PointsEngine.CAP_POMODORO + " today");
        addEarnRow("Cancel an Urge on Mindful Delay", "+" + PointsEngine.PTS_URGE_CANCEL + " pts",
                prefs.getDailyActionCount(today, PointsEngine.ACTION_URGE_CANCEL) + " / " + PointsEngine.CAP_URGE_CANCEL + " today");
        addEarnRow("Write a Daily Journal Entry", "+" + PointsEngine.PTS_JOURNAL + " pts",
                prefs.getDailyActionCount(today, PointsEngine.ACTION_JOURNAL) + " / " + PointsEngine.CAP_JOURNAL + " today");
        addEarnRow("Share a Gratitude / Life Win", "+" + PointsEngine.PTS_GRATITUDE + " pts",
                prefs.getDailyActionCount(today, PointsEngine.ACTION_GRATITUDE) + " / " + PointsEngine.CAP_GRATITUDE + " today");
        addEarnRow("Sharp Mind Bonus (low Shorts/Reels)", "+" + PointsEngine.PTS_SHARP_MIND + " pts",
                prefs.getDailyActionCount(today, PointsEngine.ACTION_SHARP_MIND) + " / 1 today");
        addEarnRow("Low Screen Time (≤ 2h today)", "+" + PointsEngine.PTS_LOW_SCREEN + " pts",
                prefs.getDailyActionCount(today, PointsEngine.ACTION_LOW_SCREEN) + " / 1 today");

        TextView note = new TextView(this);
        note.setText("Community Phase 2 (coming later): opt-in weekly leaderboard, view-only profiles, and zero-DM public gratitude wins.");
        note.setTextColor(colorMuted);
        note.setTextSize(11);
        note.setPadding(dp(4), dp(8), dp(4), dp(4));
        containerContent.addView(note);
    }

    private void addEarnRow(String label, String pts, String progress) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(makeBorderedBox(colorBg));
        row.setPadding(dp(14), dp(11), dp(14), dp(11));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        row.setLayoutParams(lp);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(colorPrimary);
        t.setTextSize(13);
        t.getPaint().setFakeBoldText(true);
        left.addView(t);

        TextView p = new TextView(this);
        p.setText(progress);
        p.setTextColor(colorMuted);
        p.setTextSize(11);
        left.addView(p);
        row.addView(left);

        TextView ptsTv = new TextView(this);
        ptsTv.setText(pts);
        ptsTv.setTextColor(colorPrimary);
        ptsTv.setTextSize(13);
        ptsTv.getPaint().setFakeBoldText(true);
        row.addView(ptsTv);

        containerContent.addView(row);
    }

    private void showAddGratitudeWinDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(14), dp(20), dp(8));

        EditText input = new EditText(this);
        input.setHint("e.g. I passed with 90%!");
        input.setTextColor(colorPrimary);
        input.setHintTextColor(colorMuted);
        form.addView(input);

        final int[] selectedCat = {0};
        TextView[] catViews = new TextView[WIN_CATEGORIES.length];
        LinearLayout catRow1 = new LinearLayout(this);
        catRow1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r1Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        r1Lp.topMargin = dp(10);
        catRow1.setLayoutParams(r1Lp);

        LinearLayout catRow2 = new LinearLayout(this);
        catRow2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r2Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        r2Lp.topMargin = dp(6);
        catRow2.setLayoutParams(r2Lp);

        Runnable refreshCats = () -> {
            for (int i = 0; i < WIN_CATEGORIES.length; i++) {
                boolean sel = i == selectedCat[0];
                catViews[i].setBackground(sel ? makeFilledBox() : makeBorderedBox(colorCard));
                catViews[i].setTextColor(sel ? colorBg : colorPrimary);
            }
        };

        for (int i = 0; i < WIN_CATEGORIES.length; i++) {
            final int idx = i;
            TextView tv = new TextView(this);
            tv.setText(WIN_CATEGORIES[i]);
            tv.setTextSize(10);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(dp(6), dp(7), dp(6), dp(7));
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i != 2 && i != 4) cLp.setMarginEnd(dp(6));
            tv.setLayoutParams(cLp);
            tv.setOnClickListener(v -> {
                selectedCat[0] = idx;
                refreshCats.run();
            });
            catViews[i] = tv;
            if (i < 3) catRow1.addView(tv);
            else catRow2.addView(tv);
        }
        refreshCats.run();
        form.addView(catRow1);
        form.addView(catRow2);

        CheckBox cbPublic = new CheckBox(this);
        cbPublic.setText("Show on public profile (no DMs/chat)");
        cbPublic.setChecked(true);
        cbPublic.setTextColor(colorPrimary);
        LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cbLp.topMargin = dp(10);
        cbPublic.setLayoutParams(cbLp);
        form.addView(cbPublic);

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Add Gratitude / Life Win")
                .setView(form)
                .setPositiveButton("Save Win", (d, w) -> {
                    String msg = input.getText().toString().trim();
                    if (TextUtils.isEmpty(msg)) {
                        Toast.makeText(this, "Write your win first", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    GratitudeWinItem item = new GratitudeWinItem(msg, WIN_CATEGORIES[selectedCat[0]], cbPublic.isChecked());
                    prefs.upsertGratitudeWin(item);
                    int pts = PointsEngine.awardGratitudeWin(prefs);
                    activeTab = TAB_GRATITUDE;
                    renderAll();
                    Toast.makeText(this, pts > 0 ? "Win added (+" + pts + " pts)" : "Win added", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showWinOptionsDialog(GratitudeWinItem item) {
        String toggleVis = item.isPublic() ? "Make Private" : "Make Public (Profile)";
        String[] options = {toggleVis, "Delete"};
        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle(item.getCategory())
                .setItems(options, (d, which) -> {
                    if (which == 0) {
                        item.setPublic(!item.isPublic());
                        prefs.upsertGratitudeWin(item);
                        renderAll();
                    } else if (which == 1) {
                        prefs.deleteGratitudeWin(item.getId());
                        renderAll();
                    }
                })
                .show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable makeBorderedBox(int bgColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(bgColor);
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

    private void styleTab(TextView tv, boolean selected) {
        if (selected) {
            tv.setBackground(makeFilledBox());
            tv.setTextColor(colorBg);
        } else {
            tv.setBackground(makeBorderedBox(colorBg));
            tv.setTextColor(colorMuted);
        }
    }

    private int getDialogTheme() {
        return isDarkMode
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
    }
}
