package com.example.focus.ui;

import android.content.Intent;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.ContextCompat;

import com.example.focus.R;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.BreathingEngine;
import com.example.focus.engine.FrequencyLibrary;
import com.example.focus.engine.MindMethodsLibrary;
import com.example.focus.model.BreathingProtocol;
import com.example.focus.model.FrequencyPreset;
import com.example.focus.model.MindMethodItem;
import com.example.focus.util.ThemeHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Mind & Science hub under Focus Control:
 * - Meditation: visual monochrome guides (Trataka, Kundalini, Vipassana, Yoga Nidra/NSDR, Body Scan, Metta, So-Ham)
 * - Breathing: interactive guided-voice & wave-motion breathwork (Physiological Sigh, Box, 4-7-8, Coherent, etc.)
 * - Methods: all scientific focus & habit methods with direct links to use each one optionally.
 */
public class MindMethodsActivity extends AppCompatActivity {

    public static final String EXTRA_INITIAL_TAB = "extra_mind_initial_tab";
    public static final int TAB_MEDITATION = 0;
    public static final int TAB_BREATHING = 1;
    public static final int TAB_SOUNDS = 2;
    public static final int TAB_METHODS = 3;

    private static final String STATE_TAB = "mind_active_tab";
    private static final String STATE_GOAL = "mind_active_goal";
    private static final String[] GOALS = {
            BreathingProtocol.GOAL_ALL,
            BreathingProtocol.GOAL_ANXIETY,
            BreathingProtocol.GOAL_STRESS,
            BreathingProtocol.GOAL_FOCUS,
            BreathingProtocol.GOAL_SLEEP,
            BreathingProtocol.GOAL_ENERGY
    };

    private FocusPreferences prefs;
    private boolean isDarkMode;
    private int activeTab = TAB_MEDITATION;
    private String activeGoal = BreathingProtocol.GOAL_ALL;

    private int colorPrimary;
    private int colorSecondary;
    private int colorDivider;

    private LinearLayout containerGoals;
    private LinearLayout containerList;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        isDarkMode = prefs.isDarkMode();
        ThemeHelper.applyTheme(this, isDarkMode);
        super.onCreate(savedInstanceState);

        if (savedInstanceState != null) {
            activeTab = savedInstanceState.getInt(STATE_TAB, TAB_MEDITATION);
            activeGoal = savedInstanceState.getString(STATE_GOAL, BreathingProtocol.GOAL_ALL);
        } else if (getIntent() != null) {
            activeTab = getIntent().getIntExtra(EXTRA_INITIAL_TAB, TAB_MEDITATION);
        }

        PageLayoutHelper.bind(this, R.layout.activity_mind_methods, "Mind & Science", null, null);

        colorPrimary = resolveColor(android.R.attr.textColorPrimary, R.color.theme_text_dark);
        colorSecondary = resolveColor(android.R.attr.textColorSecondary, R.color.theme_subtext_dark);
        colorDivider = resolveColor(R.attr.focusDividerColor, R.color.theme_divider_dark);

        containerGoals = findViewById(R.id.container_mind_goal_chips);
        containerList = findViewById(R.id.container_mind_list);

        findViewById(R.id.tab_mind_meditation).setOnClickListener(v -> switchTab(TAB_MEDITATION));
        findViewById(R.id.tab_mind_breathing).setOnClickListener(v -> switchTab(TAB_BREATHING));
        findViewById(R.id.tab_mind_sounds).setOnClickListener(v -> switchTab(TAB_SOUNDS));
        findViewById(R.id.tab_mind_methods).setOnClickListener(v -> switchTab(TAB_METHODS));
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_TAB, activeTab);
        outState.putString(STATE_GOAL, activeGoal);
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
        render();
    }

    private void render() {
        findViewById(R.id.tab_mind_meditation).setSelected(activeTab == TAB_MEDITATION);
        findViewById(R.id.tab_mind_breathing).setSelected(activeTab == TAB_BREATHING);
        findViewById(R.id.tab_mind_sounds).setSelected(activeTab == TAB_SOUNDS);
        findViewById(R.id.tab_mind_methods).setSelected(activeTab == TAB_METHODS);

        renderGoalChips();
        containerList.removeAllViews();

        if (activeTab == TAB_MEDITATION) {
            renderMeditationTab();
        } else if (activeTab == TAB_BREATHING) {
            renderBreathingTab();
        } else if (activeTab == TAB_SOUNDS) {
            renderSoundsTab();
        } else {
            renderMethodsTab();
        }
    }

    private void renderGoalChips() {
        containerGoals.removeAllViews();
        for (int i = 0; i < GOALS.length; i++) {
            final String goal = GOALS[i];
            TextView chip = new TextView(this);
            chip.setText(goal);
            chip.setBackgroundResource(R.drawable.bg_chip_glass);
            chip.setTextColor(AppCompatResources.getColorStateList(this, R.color.focus_chip_text));
            chip.setGravity(Gravity.CENTER);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
            chip.setPadding(dp(12), dp(7), dp(12), dp(7));
            chip.setSelected(goal.equals(activeGoal));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i < GOALS.length - 1) lp.setMarginEnd(dp(8));
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                activeGoal = goal;
                render();
            });
            containerGoals.addView(chip);
        }
    }

    private void renderMeditationTab() {
        List<MindMethodItem> guides = new ArrayList<>();
        for (MindMethodItem m : MindMethodsLibrary.getMeditationGuides()) {
            if (m.matchesGoal(activeGoal)) guides.add(m);
        }
        if (guides.isEmpty()) {
            addEmptyNote("No meditations match " + activeGoal + ". Tap All to view all guides.");
            return;
        }
        for (int i = 0; i < guides.size(); i++) {
            MindMethodItem item = guides.get(i);
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundResource(R.drawable.bg_flat_row_press);
            card.setPadding(0, dp(4), 0, dimenPx(R.dimen.space_lg));
            card.setOnClickListener(v -> {
                Intent intent = new Intent(this, MeditationDetailActivity.class);
                intent.putExtra(MeditationDetailActivity.EXTRA_METHOD_ID, item.id);
                startActivity(intent);
            });

            ImageView img = new ImageView(this);
            img.setImageResource(MeditationDetailActivity.resolveShowcaseDrawable(item.imageKey));
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            img.setContentDescription(item.title + " illustration");
            LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(156));
            img.setLayoutParams(iLp);
            card.addView(img);

            TextView meta = new TextView(this);
            meta.setText((item.getGoalsText() + " · " + item.defaultMinutes + " MIN").toUpperCase(Locale.US));
            meta.setTextAppearance(this, R.style.TextAppearance_Focus_SectionLabel);
            LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            mLp.topMargin = dimenPx(R.dimen.space_sm);
            meta.setLayoutParams(mLp);
            card.addView(meta);

            TextView title = new TextView(this);
            title.setText(item.title);
            title.setTextColor(colorPrimary);
            title.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_title_lg));
            card.addView(title);

            TextView sub = new TextView(this);
            sub.setText(item.subtitle + " — " + item.bestFor);
            sub.setTextColor(colorSecondary);
            sub.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            subLp.topMargin = dp(2);
            sub.setLayoutParams(subLp);
            card.addView(sub);

            containerList.addView(card);
            if (i < guides.size() - 1) addDivider();
        }
    }

    private void renderBreathingTab() {
        ImageView banner = new ImageView(this);
        banner.setImageResource(R.drawable.med_focus_breath);
        banner.setScaleType(ImageView.ScaleType.CENTER_CROP);
        banner.setContentDescription("Guided breathing wave visual");
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(148));
        bLp.bottomMargin = dimenPx(R.dimen.space_sm);
        banner.setLayoutParams(bLp);
        banner.setOnClickListener(v -> startActivity(new Intent(this, BreathingExerciseActivity.class)));
        containerList.addView(banner);

        List<BreathingProtocol> list = BreathingEngine.filterByGoal(activeGoal);
        if (list.isEmpty()) {
            addEmptyNote("No breathing patterns match " + activeGoal + ".");
            return;
        }
        for (int i = 0; i < list.size(); i++) {
            BreathingProtocol p = list.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setBackgroundResource(R.drawable.bg_flat_row_press);
            int padV = dimenPx(R.dimen.space_md);
            row.setPadding(0, padV, 0, padV);
            row.setOnClickListener(v -> {
                Intent intent = new Intent(this, BreathingExerciseActivity.class);
                intent.putExtra(BreathingExerciseActivity.EXTRA_PROTOCOL_ID, p.id);
                startActivity(intent);
            });

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            TextView title = new TextView(this);
            title.setText(p.name);
            title.setTextColor(colorPrimary);
            title.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
            title.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(title);

            TextView pat = new TextView(this);
            pat.setText(p.patternText);
            pat.setTextColor(colorSecondary);
            pat.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_caption));
            top.addView(pat);
            row.addView(top);

            TextView sub = new TextView(this);
            sub.setText(p.summary);
            sub.setTextColor(colorSecondary);
            sub.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            sLp.topMargin = dp(4);
            sub.setLayoutParams(sLp);
            row.addView(sub);

            TextView tags = new TextView(this);
            tags.setText((p.getGoalsText() + " · Voice & wave guide").toUpperCase(Locale.US));
            tags.setTextAppearance(this, R.style.TextAppearance_Focus_SectionLabel);
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            tLp.topMargin = dp(6);
            tags.setLayoutParams(tLp);
            row.addView(tags);

            containerList.addView(row);
            if (i < list.size() - 1) addDivider();
        }
    }

    private void renderSoundsTab() {
        List<FrequencyPreset> items = new ArrayList<>();
        String mappedGoal = activeGoal;
        if (BreathingProtocol.GOAL_FOCUS.equalsIgnoreCase(activeGoal)) {
            mappedGoal = FrequencyPreset.GOAL_FOCUS;
        }
        for (FrequencyPreset p : FrequencyLibrary.getAllPresets()) {
            if (FrequencyPreset.GOAL_ALL.equalsIgnoreCase(mappedGoal) || p.matchesGoal(mappedGoal)) {
                items.add(p);
            }
        }
        if (items.isEmpty()) {
            addEmptyNote("No frequencies match " + activeGoal + ". Tap All to browse all sounds.");
            return;
        }
        for (int i = 0; i < items.size(); i++) {
            FrequencyPreset p = items.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setBackgroundResource(R.drawable.bg_flat_row_press);
            int padV = dimenPx(R.dimen.space_md);
            row.setPadding(0, padV, 0, padV);
            row.setOnClickListener(v -> {
                Intent intent = new Intent(this, SoundsActivity.class);
                intent.putExtra(SoundsActivity.EXTRA_PRESET_ID, p.id);
                startActivity(intent);
            });

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            TextView title = new TextView(this);
            title.setText(p.name);
            title.setTextColor(colorPrimary);
            title.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
            title.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(title);

            TextView hz = new TextView(this);
            hz.setText(p.badgeHz);
            hz.setTextColor(colorSecondary);
            hz.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_caption));
            top.addView(hz);
            row.addView(top);

            TextView sub = new TextView(this);
            sub.setText(p.summary);
            sub.setTextColor(colorSecondary);
            sub.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
            LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            sLp.topMargin = dp(4);
            sub.setLayoutParams(sLp);
            row.addView(sub);

            TextView meta = new TextView(this);
            meta.setText((p.getGoalsText() + (p.requiresHeadphones ? " · Headphones" : " · Speaker OK")).toUpperCase(Locale.US));
            meta.setTextAppearance(this, R.style.TextAppearance_Focus_SectionLabel);
            LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            mLp.topMargin = dp(6);
            meta.setLayoutParams(mLp);
            row.addView(meta);

            containerList.addView(row);
            if (i < items.size() - 1) addDivider();
        }
    }

    private void renderMethodsTab() {
        List<MindMethodItem> items = new ArrayList<>();
        for (MindMethodItem m : MindMethodsLibrary.getScientificMethods()) {
            if (m.matchesGoal(activeGoal)) items.add(m);
        }
        if (items.isEmpty()) {
            addEmptyNote("No scientific methods match " + activeGoal + ".");
            return;
        }
        for (int i = 0; i < items.size(); i++) {
            MindMethodItem m = items.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            int padV = dimenPx(R.dimen.space_md);
            row.setPadding(0, padV, 0, padV);

            TextView meta = new TextView(this);
            meta.setText(m.getGoalsText().toUpperCase(Locale.US));
            meta.setTextAppearance(this, R.style.TextAppearance_Focus_SectionLabel);
            row.addView(meta);

            TextView title = new TextView(this);
            title.setText(m.title);
            title.setTextColor(colorPrimary);
            title.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            tLp.topMargin = dp(2);
            title.setLayoutParams(tLp);
            row.addView(title);

            TextView desc = new TextView(this);
            desc.setText(m.scienceSummary);
            desc.setTextColor(colorSecondary);
            desc.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            dLp.topMargin = dp(4);
            desc.setLayoutParams(dLp);
            row.addView(desc);

            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            aLp.topMargin = dp(10);
            actions.setLayoutParams(aLp);

            TextView openBtn = new TextView(this);
            openBtn.setText(m.actionLabel);
            openBtn.setBackgroundResource(R.drawable.bg_chip_glass);
            openBtn.setTextColor(AppCompatResources.getColorStateList(this, R.color.focus_chip_text));
            openBtn.setPadding(dp(12), dp(7), dp(12), dp(7));
            openBtn.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
            openBtn.setOnClickListener(v -> launchTarget(m.actionTarget));
            actions.addView(openBtn);

            row.addView(actions);
            containerList.addView(row);
            if (i < items.size() - 1) addDivider();
        }
    }

    private void launchTarget(String target) {
        if (MindMethodItem.TARGET_BREATHING.equals(target)) {
            Intent intent = new Intent(this, BreathingExerciseActivity.class);
            intent.putExtra(BreathingExerciseActivity.EXTRA_PROTOCOL_ID, BreathingEngine.ID_PHYS_SIGH);
            startActivity(intent);
        } else if (MindMethodItem.TARGET_POMODORO.equals(target)) {
            Intent intent = new Intent(this, FocusTasksActivity.class);
            intent.putExtra("initial_tab", 0);
            startActivity(intent);
        } else if (MindMethodItem.TARGET_MATRIX.equals(target)) {
            Intent intent = new Intent(this, FocusTasksActivity.class);
            intent.putExtra("initial_tab", 1);
            startActivity(intent);
        } else if (MindMethodItem.TARGET_TIMETABLE.equals(target)) {
            Intent intent = new Intent(this, FocusTasksActivity.class);
            intent.putExtra("initial_tab", 2);
            startActivity(intent);
        } else if (MindMethodItem.TARGET_HABITS.equals(target)) {
            startActivity(new Intent(this, HabitTrackerActivity.class));
        } else if (MindMethodItem.TARGET_NOTIF_BATCH.equals(target)) {
            startActivity(new Intent(this, NotificationBlockActivity.class));
        } else if (MindMethodItem.TARGET_APP_CONTROLS.equals(target)) {
            startActivity(new Intent(this, AppControlsActivity.class));
        } else if (MindMethodItem.TARGET_EXPERIMENTS.equals(target)) {
            startActivity(new Intent(this, SelfExperimentActivity.class));
        } else if (MindMethodItem.TARGET_JOURNAL.equals(target)) {
            startActivity(new Intent(this, JournalNotesActivity.class));
        }
    }

    private void addEmptyNote(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(colorSecondary);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
        tv.setPadding(0, dimenPx(R.dimen.space_xl), 0, 0);
        containerList.addView(tv);
    }

    private void addDivider() {
        View div = new View(this);
        div.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dimenPx(R.dimen.divider_thickness)));
        div.setBackgroundColor(colorDivider);
        containerList.addView(div);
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
