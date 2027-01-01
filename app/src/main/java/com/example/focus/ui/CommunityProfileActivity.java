package com.example.focus.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;

import com.example.focus.R;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.HabitTrackerEngine;
import com.example.focus.engine.PointsEngine;
import com.example.focus.engine.ProfileDirectoryEngine;
import com.example.focus.engine.SubscriptionEngine;
import com.example.focus.model.CommunityProfile;
import com.example.focus.model.CommunityProfile.SharedGoal;
import com.example.focus.model.GratitudeWinItem;
import com.example.focus.model.HabitItem;
import com.example.focus.util.ThemeHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Community Profile, Public Goals, Highest Scorers & Exact-Email Lookup screen.
 * Mirrors the backend contract (/api/me/goals, /api/users/lookup, /api/leaderboard):
 * - Raw email addresses are used ONLY for exact-match lookup and are never shown on public profiles
 * - Users control which goals are shared, email lookup visibility, leaderboard visibility, and chat requests.
 */
public class CommunityProfileActivity extends AppCompatActivity {

    public static final int TAB_ME = 0;
    public static final int TAB_TOP = 1;
    public static final int TAB_FIND = 2;

    private FocusPreferences prefs;
    private int activeTab = TAB_ME;
    private CommunityProfile lookupResult = null;
    private String lastLookupMessage = "";

    private int colorPrimary;
    private int colorSecondary;
    private int colorDivider;
    private int colorSurface;

    private LinearLayout container;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        ThemeHelper.applyTheme(this, prefs.isDarkMode());
        super.onCreate(savedInstanceState);

        PageLayoutHelper.bind(this, R.layout.activity_community_profile, "Profiles & Top Scorers", null, null);

        colorPrimary = resolveColor(android.R.attr.textColorPrimary, R.color.theme_text_dark);
        colorSecondary = resolveColor(android.R.attr.textColorSecondary, R.color.theme_subtext_dark);
        colorDivider = resolveColor(R.attr.focusDividerColor, R.color.theme_divider_dark);
        colorSurface = resolveColor(R.attr.focusSurfaceColor, R.color.theme_surface_dark);

        container = findViewById(R.id.container_profile_body);

        findViewById(R.id.tab_prof_me).setOnClickListener(v -> {
            activeTab = TAB_ME;
            render();
        });
        findViewById(R.id.tab_prof_top).setOnClickListener(v -> {
            activeTab = TAB_TOP;
            render();
        });
        findViewById(R.id.tab_prof_find).setOnClickListener(v -> {
            activeTab = TAB_FIND;
            render();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private CommunityProfile buildMyProfile() {
        long now = System.currentTimeMillis();
        SubscriptionEngine.SubscriptionState sub = prefs.getSubscriptionState();
        String handle = (sub != null && !sub.username.isEmpty()) ? sub.getDisplayHandle() : "@you";
        int points = prefs.getTotalPoints();
        int streak = prefs.getKaizenStreak();
        PointsEngine.LevelInfo lvl = PointsEngine.getLevelInfo(points);

        CommunityProfile me = new CommunityProfile(
                handle,
                prefs.getCommunityEmail(),
                prefs.isAllowEmailLookup(),
                prefs.isShowOnLeaderboard(),
                prefs.isAllowChatRequests(),
                points,
                streak,
                lvl.level,
                lvl.title
        );

        if (points >= 100) me.badges.add("First 100 points");
        if (streak >= 7) me.badges.add("7-day streak");
        if (points >= 1000) me.badges.add("Focused learner");

        String todayKey = HabitTrackerEngine.dayKey(now);
        Set<String> hiddenGoals = prefs.getHiddenPublicGoalIds();
        for (HabitItem item : prefs.getHabits()) {
            if (!item.isGoal()) continue;
            if (hiddenGoals.contains(item.getId())) continue;
            int goalStreak = HabitTrackerEngine.computeCurrentStreak(item, todayKey);
            me.goals.add(new SharedGoal(
                    item.getId(),
                    item.getTitle(),
                    item.getScheduleLabel(),
                    item.getGoalTargetDays(),
                    item.getTotalCompletions(),
                    goalStreak
            ));
        }

        for (GratitudeWinItem win : prefs.getGratitudeWins()) {
            if (win.isPublic()) {
                me.gratitudeWins.add(win.getMessage());
            }
        }
        return me;
    }

    private void render() {
        findViewById(R.id.tab_prof_me).setSelected(activeTab == TAB_ME);
        findViewById(R.id.tab_prof_top).setSelected(activeTab == TAB_TOP);
        findViewById(R.id.tab_prof_find).setSelected(activeTab == TAB_FIND);

        container.removeAllViews();
        CommunityProfile me = buildMyProfile();

        if (activeTab == TAB_ME) {
            renderMyProfile(me);
        } else if (activeTab == TAB_TOP) {
            renderTopScorers(me);
        } else {
            renderFindByEmail(me);
        }
    }

    private void renderMyProfile(CommunityProfile me) {
        addSectionLabel("YOUR PUBLIC PROFILE");

        TextView handleTv = new TextView(this);
        handleTv.setText(me.username);
        handleTv.setTextColor(colorPrimary);
        handleTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_title_lg));
        container.addView(handleTv);

        TextView stats = new TextView(this);
        stats.setText("Level " + me.level + " · " + me.levelTitle
                + " · " + me.points + " pts · Streak " + me.streak + "d");
        stats.setTextColor(colorSecondary);
        stats.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(4);
        stats.setLayoutParams(sLp);
        container.addView(stats);

        addSectionLabel("EMAIL ID (FOR EXACT LOOKUP)");
        EditText emailInput = new EditText(this);
        emailInput.setHint("you@example.com");
        emailInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        emailInput.setSingleLine(true);
        emailInput.setText(prefs.getCommunityEmail());
        container.addView(emailInput);

        Button saveEmailBtn = new Button(this, null, 0, R.style.Widget_Focus_Button_Secondary);
        saveEmailBtn.setText("Save Email ID");
        LinearLayout.LayoutParams ebLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ebLp.topMargin = dp(8);
        saveEmailBtn.setLayoutParams(ebLp);
        saveEmailBtn.setOnClickListener(v -> {
            String raw = emailInput.getText() != null ? emailInput.getText().toString().trim() : "";
            if (!raw.isEmpty() && !ProfileDirectoryEngine.isValidEmail(raw)) {
                Toast.makeText(this, "Enter a valid email address", Toast.LENGTH_SHORT).show();
                return;
            }
            prefs.setCommunityEmail(raw);
            Toast.makeText(this, raw.isEmpty() ? "Email cleared" : "Email saved for exact lookup", Toast.LENGTH_SHORT).show();
            render();
        });
        container.addView(saveEmailBtn);

        addSectionLabel("VISIBILITY & PERMISSIONS");
        addSwitchRow("Allow others to find me by email", prefs.isAllowEmailLookup(), (b, c) -> {
            prefs.setAllowEmailLookup(c);
            container.post(() -> { if (!isFinishing() && !isDestroyed()) render(); });
        });
        addDivider();
        addSwitchRow("Show me on Top Scorers", prefs.isShowOnLeaderboard(), (b, c) -> {
            prefs.setShowOnLeaderboard(c);
            container.post(() -> { if (!isFinishing() && !isDestroyed()) render(); });
        });
        addDivider();
        addSwitchRow("Allow chat requests (permission only)", prefs.isAllowChatRequests(), (b, c) -> {
            prefs.setAllowChatRequests(c);
            container.post(() -> { if (!isFinishing() && !isDestroyed()) render(); });
        });

        addSectionLabel("YOUR GOALS (TAP SWITCH TO SHARE)");
        List<HabitItem> allGoals = new ArrayList<>();
        for (HabitItem h : prefs.getHabits()) {
            if (h.isGoal()) allGoals.add(h);
        }
        Set<String> hidden = prefs.getHiddenPublicGoalIds();
        if (allGoals.isEmpty()) {
            addMutedNote("No goals created yet. Add a Goal inside Habits & Goals to display it on your profile.");
            TextView openHabits = makeChip("Open Habits & Goals", () ->
                    startActivity(new Intent(this, HabitTrackerActivity.class)));
            container.addView(openHabits);
        } else {
            String todayKey = HabitTrackerEngine.dayKey(System.currentTimeMillis());
            for (int i = 0; i < allGoals.size(); i++) {
                HabitItem g = allGoals.get(i);
                boolean isPub = !hidden.contains(g.getId());
                int gStreak = HabitTrackerEngine.computeCurrentStreak(g, todayKey);
                SharedGoal sg = new SharedGoal(g.getId(), g.getTitle(), g.getScheduleLabel(),
                        g.getGoalTargetDays(), g.getTotalCompletions(), gStreak);

                SwitchCompat sw = new SwitchCompat(this);
                sw.setText(sg.title + "\n" + sg.getProgressText());
                sw.setTextColor(colorPrimary);
                sw.setMinHeight(dimenPx(R.dimen.row_min_height));
                sw.setPadding(0, dp(8), 0, dp(8));
                sw.setChecked(isPub);
                sw.setOnCheckedChangeListener((b, checked) -> prefs.setGoalPublic(g.getId(), checked));
                container.addView(sw);
                if (i < allGoals.size() - 1) addDivider();
            }
        }

        addSectionLabel("PUBLIC GRATITUDE WINS");
        if (me.gratitudeWins.isEmpty()) {
            addMutedNote("No public gratitude wins yet. Add one in Points & Wins.");
        } else {
            for (int i = 0; i < me.gratitudeWins.size(); i++) {
                TextView w = new TextView(this);
                w.setText(me.gratitudeWins.get(i));
                w.setTextColor(colorPrimary);
                w.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
                w.setPadding(0, dp(8), 0, dp(8));
                container.addView(w);
                if (i < me.gratitudeWins.size() - 1) addDivider();
            }
        }
    }

    private void renderTopScorers(CommunityProfile me) {
        List<CommunityProfile> ranked = ProfileDirectoryEngine.rankLeaderboard(Collections.singletonList(me));
        CommunityProfile highest = ProfileDirectoryEngine.getHighestScorer(ranked);

        addSectionLabel("HIGHEST SCORER");
        if (highest == null) {
            addMutedNote("Turn ON \"Show me on Top Scorers\" in My Profile to appear on the leaderboard.");
            return;
        }

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setBackgroundColor(colorSurface);
        int pad = dimenPx(R.dimen.space_md);
        hero.setPadding(pad, pad, pad, pad);

        TextView rankLabel = new TextView(this);
        rankLabel.setText("#1 HIGHEST SCORER · LEVEL " + highest.level);
        rankLabel.setTextAppearance(this, R.style.TextAppearance_Focus_SectionLabel);
        hero.addView(rankLabel);

        TextView name = new TextView(this);
        name.setText(highest.username);
        name.setTextColor(colorPrimary);
        name.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_title_lg));
        hero.addView(name);

        TextView score = new TextView(this);
        score.setText(highest.points + " pts · Streak " + highest.streak + "d · "
                + highest.goals.size() + " shared goal(s)");
        score.setTextColor(colorSecondary);
        score.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
        hero.addView(score);
        container.addView(hero);

        addSectionLabel("LEADERBOARD");
        for (int i = 0; i < ranked.size(); i++) {
            CommunityProfile p = ranked.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundResource(R.drawable.bg_flat_row_press);
            int padV = dimenPx(R.dimen.space_md);
            row.setPadding(0, padV, 0, padV);
            row.setOnClickListener(v -> {
                lookupResult = p;
                lastLookupMessage = "";
                activeTab = TAB_FIND;
                render();
            });

            TextView rk = new TextView(this);
            rk.setText("#" + p.rank);
            rk.setTextColor(colorPrimary);
            rk.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
            rk.setLayoutParams(new LinearLayout.LayoutParams(dp(40), LinearLayout.LayoutParams.WRAP_CONTENT));
            row.addView(rk);

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView u = new TextView(this);
            u.setText(p.username);
            u.setTextColor(colorPrimary);
            u.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
            col.addView(u);

            TextView sub = new TextView(this);
            sub.setText(String.format(Locale.US, "Lvl %d · %d goal(s) · Streak %dd",
                    p.level, p.goals.size(), p.streak));
            sub.setTextColor(colorSecondary);
            sub.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_caption));
            col.addView(sub);
            row.addView(col);

            TextView pts = new TextView(this);
            pts.setText(p.points + " pts");
            pts.setTextColor(colorPrimary);
            pts.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
            row.addView(pts);

            container.addView(row);
            if (i < ranked.size() - 1) addDivider();
        }
    }

    private void renderFindByEmail(CommunityProfile me) {
        addSectionLabel("FIND USER BY EXACT EMAIL ID");

        EditText query = new EditText(this);
        query.setHint("Enter exact email address");
        query.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        query.setSingleLine(true);
        container.addView(query);

        Button searchBtn = new Button(this, null, 0, R.style.Widget_Focus_Button_Primary);
        searchBtn.setText("View Profile");
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bLp.topMargin = dp(10);
        searchBtn.setLayoutParams(bLp);
        searchBtn.setOnClickListener(v -> {
            String raw = query.getText() != null ? query.getText().toString().trim() : "";
            if (!ProfileDirectoryEngine.isValidEmail(raw)) {
                lookupResult = null;
                lastLookupMessage = "Enter a valid email address (e.g. friend@example.com).";
                render();
                return;
            }
            CommunityProfile found = ProfileDirectoryEngine.findByExactEmail(
                    Collections.singletonList(me), raw, me.email);
            lookupResult = found;
            lastLookupMessage = (found == null)
                    ? "No visible local profile matches that email. Connect the Focus backend API to look up other registered users."
                    : "";
            render();
        });
        container.addView(searchBtn);

        if (!lastLookupMessage.isEmpty()) {
            addMutedNote(lastLookupMessage);
        }

        if (lookupResult != null) {
            renderProfileCard(lookupResult);
        }
    }

    private void renderProfileCard(CommunityProfile p) {
        addSectionLabel("PROFILE VIEW");

        TextView handle = new TextView(this);
        handle.setText(p.username);
        handle.setTextColor(colorPrimary);
        handle.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_title_lg));
        container.addView(handle);

        TextView stats = new TextView(this);
        stats.setText("Rank #" + p.rank + " · Level " + p.level + " (" + p.levelTitle + ") · "
                + p.points + " pts · Streak " + p.streak + "d");
        stats.setTextColor(colorSecondary);
        stats.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(4);
        stats.setLayoutParams(sLp);
        container.addView(stats);

        addSectionLabel("GOALS (" + p.goals.size() + ")");
        if (p.goals.isEmpty()) {
            addMutedNote("No public goals shared yet.");
        } else {
            for (int i = 0; i < p.goals.size(); i++) {
                SharedGoal g = p.goals.get(i);
                TextView gt = new TextView(this);
                gt.setText(g.title);
                gt.setTextColor(colorPrimary);
                gt.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
                gt.setPadding(0, dp(8), 0, dp(2));
                container.addView(gt);

                TextView gs = new TextView(this);
                gs.setText(g.getProgressText());
                gs.setTextColor(colorSecondary);
                gs.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_caption));
                gs.setPadding(0, 0, 0, dp(8));
                container.addView(gs);
                if (i < p.goals.size() - 1) addDivider();
            }
        }

        addSectionLabel("BADGES & WINS");
        if (p.badges.isEmpty() && p.gratitudeWins.isEmpty()) {
            addMutedNote("No badges or public wins yet.");
        } else {
            for (String b : p.badges) {
                TextView bt = new TextView(this);
                bt.setText("Badge · " + b);
                bt.setTextColor(colorPrimary);
                bt.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
                bt.setPadding(0, dp(4), 0, dp(4));
                container.addView(bt);
            }
            for (String w : p.gratitudeWins) {
                TextView wt = new TextView(this);
                wt.setText(w);
                wt.setTextColor(colorSecondary);
                wt.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
                wt.setPadding(0, dp(4), 0, dp(4));
                container.addView(wt);
            }
        }

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        aLp.topMargin = dp(12);
        actions.setLayoutParams(aLp);
        actions.addView(makeChip(
                p.allowDms ? "Request Chat" : "Chat Requests Off",
                () -> {
                    if (!p.allowDms) {
                        Toast.makeText(this, "This user is not accepting chat requests.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    startActivity(new Intent(this, ChatActivity.class));
                }
        ));
        container.addView(actions);
    }

    private void addSwitchRow(String label, boolean checked, SwitchCompat.OnCheckedChangeListener listener) {
        SwitchCompat sw = new SwitchCompat(this);
        sw.setText(label);
        sw.setTextColor(colorPrimary);
        sw.setMinHeight(dimenPx(R.dimen.row_min_height));
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener(listener);
        container.addView(sw);
    }

    private TextView makeChip(String text, Runnable onClick) {
        TextView chip = new TextView(this);
        chip.setText(text);
        chip.setBackgroundResource(R.drawable.bg_chip_glass);
        chip.setTextColor(AppCompatResources.getColorStateList(this, R.color.focus_chip_text));
        chip.setPadding(dp(12), dp(7), dp(12), dp(7));
        chip.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        chip.setLayoutParams(lp);
        chip.setOnClickListener(v -> onClick.run());
        return chip;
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

    private void addMutedNote(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(colorSecondary);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
        tv.setPadding(0, dp(6), 0, dp(6));
        container.addView(tv);
    }

    private void addDivider() {
        View div = new View(this);
        div.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dimenPx(R.dimen.divider_thickness)));
        div.setBackgroundColor(colorDivider);
        container.addView(div);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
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
