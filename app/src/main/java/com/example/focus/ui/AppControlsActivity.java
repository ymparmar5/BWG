package com.example.focus.ui;

import android.app.TimePickerDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.focus.R;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.DashboardDataProvider;
import com.example.focus.engine.ScheduleBlock;
import com.example.focus.model.AppItem;
import com.example.focus.util.AppHelper;
import com.example.focus.util.ThemeHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Unified single-door per-app manager.
 * Tapping any app opens one clean control sheet combining Allow/Pause/Block,
 * hourly/weekly limits, block hours, notification silence, and Hide from Home —
 * reading and writing the exact existing FocusPreferences keys with zero logic changes.
 */
public class AppControlsActivity extends AppCompatActivity {

    public static final String EXTRA_PACKAGE = "extra_app_package";
    public static final String EXTRA_INITIAL_FILTER = "extra_initial_filter";

    public static final int FILTER_ALL = 0;
    public static final int FILTER_BLOCKED = 1;
    public static final int FILTER_PAUSED = 2;
    public static final int FILTER_STUDY = 3;
    public static final int FILTER_HIDDEN = 4;

    private FocusPreferences prefs;
    private List<AppItem> installedApps = new ArrayList<>();
    private String searchQuery = "";
    private int activeFilter = FILTER_ALL;
    private boolean openedInitialExtra = false;

    private int colorPrimary;
    private int colorSecondary;
    private int colorDivider;

    private LinearLayout containerList;
    private TextView tvEmpty;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        ThemeHelper.applyTheme(this, prefs.isDarkMode());
        super.onCreate(savedInstanceState);

        PageLayoutHelper.bind(this, R.layout.activity_app_controls, "Manage Apps", null, null);

        colorPrimary = resolveColor(android.R.attr.textColorPrimary, R.color.theme_text_dark);
        colorSecondary = resolveColor(android.R.attr.textColorSecondary, R.color.theme_subtext_dark);
        colorDivider = resolveColor(R.attr.focusDividerColor, R.color.theme_divider_dark);

        containerList = findViewById(R.id.container_app_ctrl_list);
        tvEmpty = findViewById(R.id.tv_app_ctrl_empty);

        EditText searchInput = findViewById(R.id.input_app_ctrl_search);
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s != null ? s.toString().trim().toLowerCase(Locale.US) : "";
                renderList();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        findViewById(R.id.filter_apps_all).setOnClickListener(v -> setFilter(FILTER_ALL));
        findViewById(R.id.filter_apps_blocked).setOnClickListener(v -> setFilter(FILTER_BLOCKED));
        findViewById(R.id.filter_apps_paused).setOnClickListener(v -> setFilter(FILTER_PAUSED));
        findViewById(R.id.filter_apps_study).setOnClickListener(v -> setFilter(FILTER_STUDY));
        findViewById(R.id.filter_apps_hidden).setOnClickListener(v -> setFilter(FILTER_HIDDEN));

        if (getIntent() != null) {
            activeFilter = getIntent().getIntExtra(EXTRA_INITIAL_FILTER, FILTER_ALL);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        installedApps = AppHelper.getInstalledApps(this, prefs);
        Collections.sort(installedApps);
        renderList();

        if (!openedInitialExtra && getIntent() != null) {
            String targetPkg = getIntent().getStringExtra(EXTRA_PACKAGE);
            if (!TextUtils.isEmpty(targetPkg)) {
                openedInitialExtra = true;
                for (AppItem app : installedApps) {
                    if (targetPkg.equals(app.getPackageName())) {
                        showAppSheet(app);
                        break;
                    }
                }
            }
        }
    }

    private void setFilter(int filter) {
        activeFilter = filter;
        renderList();
    }

    private void renderList() {
        findViewById(R.id.filter_apps_all).setSelected(activeFilter == FILTER_ALL);
        findViewById(R.id.filter_apps_blocked).setSelected(activeFilter == FILTER_BLOCKED);
        findViewById(R.id.filter_apps_paused).setSelected(activeFilter == FILTER_PAUSED);
        findViewById(R.id.filter_apps_study).setSelected(activeFilter == FILTER_STUDY);
        findViewById(R.id.filter_apps_hidden).setSelected(activeFilter == FILTER_HIDDEN);

        Set<String> blockedSet = prefs.getBlockedApps();
        Set<String> hiddenSet = prefs.getHiddenApps();
        Set<String> mutedSet = prefs.getBlockedNotificationPackages();

        List<AppItem> filtered = new ArrayList<>();
        for (AppItem app : installedApps) {
            String pkg = app.getPackageName();
            boolean isBlocked = blockedSet.contains(pkg);
            boolean isPaused = prefs.hasCustomMindfulDelay(pkg) && prefs.getMindfulDelaySeconds(pkg) > 0;
            boolean isStudy = DashboardDataProvider.isWhitelistedProductive(prefs, pkg, app.getDisplayLabel());
            boolean isHidden = hiddenSet.contains(pkg);

            if (activeFilter == FILTER_BLOCKED && !isBlocked) continue;
            if (activeFilter == FILTER_PAUSED && !isPaused) continue;
            if (activeFilter == FILTER_STUDY && !isStudy) continue;
            if (activeFilter == FILTER_HIDDEN && !isHidden) continue;

            if (!searchQuery.isEmpty()
                    && !app.getDisplayLabel().toLowerCase(Locale.US).contains(searchQuery)
                    && !pkg.toLowerCase(Locale.US).contains(searchQuery)) {
                continue;
            }
            filtered.add(app);
        }

        containerList.removeAllViews();
        if (filtered.isEmpty()) {
            tvEmpty.setText(activeFilter == FILTER_STUDY
                    ? "No whitelisted apps yet.\nSwitch to All and tap an app to add it."
                    : "No matching apps");
            tvEmpty.setVisibility(View.VISIBLE);
        } else {
            tvEmpty.setVisibility(View.GONE);
        }

        int padV = dimenPx(R.dimen.row_padding_v);
        for (int i = 0; i < filtered.size(); i++) {
            final AppItem app = filtered.get(i);
            String pkg = app.getPackageName();

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundResource(R.drawable.bg_flat_row_press);
            row.setMinimumHeight(dimenPx(R.dimen.row_min_height));
            row.setPadding(0, padV, 0, padV);
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(v -> showAppSheet(app));

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            textCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView titleTv = new TextView(this);
            titleTv.setText(app.getDisplayLabel());
            titleTv.setTextColor(colorPrimary);
            titleTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
            textCol.addView(titleTv);

            String summary = buildStatusSummary(pkg, app.getDisplayLabel(), blockedSet, hiddenSet, mutedSet);
            if (!summary.isEmpty()) {
                TextView statusTv = new TextView(this);
                statusTv.setText(summary);
                statusTv.setTextColor(colorSecondary);
                statusTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_caption));
                textCol.addView(statusTv);
            }

            row.addView(textCol);

            TextView chevron = new TextView(this);
            chevron.setText("›");
            chevron.setTextColor(colorSecondary);
            chevron.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_title_lg));
            row.addView(chevron);

            containerList.addView(row);

            if (i < filtered.size() - 1) {
                View div = new View(this);
                div.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dimenPx(R.dimen.divider_thickness)));
                div.setBackgroundColor(colorDivider);
                containerList.addView(div);
            }
        }
    }

    private String buildStatusSummary(String pkg, String label, Set<String> blocked, Set<String> hidden, Set<String> muted) {
        List<String> tags = new ArrayList<>();
        if (DashboardDataProvider.isWhitelistedProductive(prefs, pkg, label)) tags.add("Study/Whitelist");
        if (blocked.contains(pkg)) tags.add("Blocked");
        if (prefs.hasCustomMindfulDelay(pkg)) {
            int sec = prefs.getMindfulDelaySeconds(pkg);
            if (sec > 0) tags.add("Pause " + sec + "s");
        }
        int hourly = prefs.getHourlyLimitMinutes(pkg);
        if (hourly > 0) tags.add(hourly + "m/hr");
        int weekly = prefs.getWeeklyLimitMinutes(pkg);
        if (weekly > 0) tags.add(weekly + "m/wk");
        ScheduleBlock sched = prefs.getScheduleBlock(pkg);
        if (sched != null) tags.add(sched.getFormattedWindow());
        if (muted.contains(pkg)) tags.add("Silent");
        if (hidden.contains(pkg)) tags.add("Hidden");
        return TextUtils.join(" · ", tags);
    }

    private void showAppSheet(final AppItem app) {
        final String pkg = app.getPackageName();
        final int[] accessChoice = {
                prefs.isAppBlocked(pkg) ? 2 : ((prefs.hasCustomMindfulDelay(pkg) && prefs.getMindfulDelaySeconds(pkg) > 0) ? 1 : 0)
        };
        final int[] pauseSec = {
                prefs.hasCustomMindfulDelay(pkg) && prefs.getMindfulDelaySeconds(pkg) > 0
                        ? prefs.getMindfulDelaySeconds(pkg)
                        : Math.max(5, prefs.getDefaultMindfulDelaySeconds())
        };
        final ScheduleBlock[] chosenSchedule = {prefs.getScheduleBlock(pkg)};
        final boolean[] scheduleCleared = {false};

        ScrollView scroll = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int pad = dimenPx(R.dimen.space_lg);
        form.setPadding(pad, dimenPx(R.dimen.space_sm), pad, dimenPx(R.dimen.space_xs));
        scroll.addView(form);

        // Access mode segmented row
        TextView accessLabel = makeSectionLabel("ACCESS");
        form.addView(accessLabel);

        LinearLayout accessRow = new LinearLayout(this);
        accessRow.setOrientation(LinearLayout.HORIZONTAL);
        accessRow.setBackgroundResource(R.drawable.bg_flat_segment);
        int segPad = dimenPx(R.dimen.space_2xs);
        accessRow.setPadding(segPad, segPad, segPad, segPad);
        TextView segAllow = makeSegmentItem("Allow");
        TextView segPause = makeSegmentItem("Pause " + pauseSec[0] + "s");
        TextView segBlock = makeSegmentItem("Block");
        accessRow.addView(segAllow);
        accessRow.addView(segPause);
        accessRow.addView(segBlock);
        form.addView(accessRow);

        Runnable syncAccess = () -> {
            segAllow.setSelected(accessChoice[0] == 0);
            segPause.setSelected(accessChoice[0] == 1);
            segPause.setText("Pause " + pauseSec[0] + "s");
            segBlock.setSelected(accessChoice[0] == 2);
        };
        segAllow.setOnClickListener(v -> { accessChoice[0] = 0; syncAccess.run(); });
        segPause.setOnClickListener(v -> {
            if (accessChoice[0] == 1) {
                // Cycle 5 -> 10 -> 15 -> 5
                pauseSec[0] = pauseSec[0] == 5 ? 10 : (pauseSec[0] == 10 ? 15 : 5);
            }
            accessChoice[0] = 1;
            syncAccess.run();
        });
        segBlock.setOnClickListener(v -> { accessChoice[0] = 2; syncAccess.run(); });
        syncAccess.run();

        // Limits
        TextView limitsLabel = makeSectionLabel("LIMITS (MINUTES, 0 = NONE)");
        form.addView(limitsLabel);

        EditText hourlyInput = new EditText(this);
        hourlyInput.setHint("Hourly limit (min)");
        hourlyInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        int curHourly = prefs.getHourlyLimitMinutes(pkg);
        if (curHourly > 0) hourlyInput.setText(String.valueOf(curHourly));
        form.addView(hourlyInput);

        EditText weeklyInput = new EditText(this);
        weeklyInput.setHint("Weekly limit (min)");
        weeklyInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        int curWeekly = prefs.getWeeklyLimitMinutes(pkg);
        if (curWeekly > 0) weeklyInput.setText(String.valueOf(curWeekly));
        LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        wLp.topMargin = dimenPx(R.dimen.space_xs);
        weeklyInput.setLayoutParams(wLp);
        form.addView(weeklyInput);

        // Block hours
        TextView schedBtn = new TextView(this);
        schedBtn.setBackgroundResource(R.drawable.bg_flat_row_press);
        schedBtn.setTextColor(colorPrimary);
        schedBtn.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
        schedBtn.setPadding(0, dimenPx(R.dimen.space_sm), 0, dimenPx(R.dimen.space_sm));
        Runnable syncSched = () -> schedBtn.setText(
                chosenSchedule[0] != null
                        ? "Block hours: " + chosenSchedule[0].getFormattedWindow() + " (tap to change)"
                        : "Block hours: None (tap to set)"
        );
        syncSched.run();
        schedBtn.setOnClickListener(v -> {
            int dialogTheme = prefs.isDarkMode()
                    ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                    : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
            new TimePickerDialog(this, dialogTheme, (tp1, sh, sm) ->
                    new TimePickerDialog(this, dialogTheme, (tp2, eh, em) -> {
                        chosenSchedule[0] = new ScheduleBlock(pkg, sh, sm, eh, em);
                        scheduleCleared[0] = false;
                        syncSched.run();
                    }, 17, 0, true).show(), 9, 0, true).show();
        });
        schedBtn.setOnLongClickListener(v -> {
            chosenSchedule[0] = null;
            scheduleCleared[0] = true;
            syncSched.run();
            return true;
        });
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sbLp.topMargin = dimenPx(R.dimen.space_sm);
        schedBtn.setLayoutParams(sbLp);
        form.addView(schedBtn);

        // Other toggles
        TextView otherLabel = makeSectionLabel("OTHER");
        form.addView(otherLabel);

        CheckBox cbMute = new CheckBox(this);
        cbMute.setText("Silence notifications");
        cbMute.setChecked(prefs.getBlockedNotificationPackages().contains(pkg));
        form.addView(cbMute);

        CheckBox cbHide = new CheckBox(this);
        cbHide.setText("Hide from Home & drawer");
        cbHide.setChecked(prefs.isHidden(pkg));
        form.addView(cbHide);

        CheckBox cbWhitelist = new CheckBox(this);
        cbWhitelist.setText("Whitelist (study / reading — exclude from unproductive time)");
        cbWhitelist.setChecked(DashboardDataProvider.isWhitelistedProductive(prefs, pkg, app.getDisplayLabel()));
        form.addView(cbWhitelist);

        // Optional personal If-Then replacement plan
        form.addView(makeSectionLabel("IF–THEN PLAN (OPTIONAL)"));
        EditText ifThenInput = new EditText(this);
        ifThenInput.setHint("If I open this app -> I will...");
        String existingIfThen = prefs.getIfThenPlanForPackage(pkg);
        if (!existingIfThen.isEmpty()) ifThenInput.setText(existingIfThen);
        form.addView(ifThenInput);

        new AlertDialog.Builder(this, R.style.Theme_Focus_Dialog)
                .setTitle(app.getDisplayLabel())
                .setView(scroll)
                .setPositiveButton("Save", (d, w) -> {
                    // Access mode
                    if (accessChoice[0] == 2) {
                        prefs.addBlockedApp(pkg);
                        prefs.resetMindfulDelayToDefault(pkg);
                    } else if (accessChoice[0] == 1) {
                        prefs.removeBlockedApp(pkg);
                        prefs.setMindfulDelaySeconds(pkg, pauseSec[0]);
                    } else {
                        prefs.removeBlockedApp(pkg);
                        prefs.setMindfulDelaySeconds(pkg, 0);
                    }

                    // Limits
                    int hVal = parsePositiveInt(hourlyInput.getText() != null ? hourlyInput.getText().toString() : "");
                    if (hVal > 0) prefs.setHourlyLimitMinutes(pkg, hVal);
                    else prefs.removeHourlyLimit(pkg);

                    int wVal = parsePositiveInt(weeklyInput.getText() != null ? weeklyInput.getText().toString() : "");
                    if (wVal > 0) prefs.setWeeklyLimitMinutes(pkg, wVal);
                    else prefs.removeWeeklyLimit(pkg);

                    // Schedule
                    if (chosenSchedule[0] != null) prefs.setScheduleBlock(pkg, chosenSchedule[0]);
                    else if (scheduleCleared[0]) prefs.removeScheduleBlock(pkg);

                    // Notifications & hidden
                    if (cbMute.isChecked()) prefs.blockNotification(pkg);
                    else prefs.unblockNotification(pkg);

                    if (cbHide.isChecked()) prefs.hideApp(pkg);
                    else prefs.unhideApp(pkg);

                    prefs.markAppProductive(pkg, cbWhitelist.isChecked());

                    String ruleVal = ifThenInput.getText() != null ? ifThenInput.getText().toString().trim() : "";
                    prefs.setIfThenPlanForPackage(pkg, ruleVal);

                    renderList();
                    Toast.makeText(this, "Saved " + app.getDisplayLabel(), Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private TextView makeSectionLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextAppearance(this, R.style.TextAppearance_Focus_SectionLabel);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dimenPx(R.dimen.space_md);
        lp.bottomMargin = dimenPx(R.dimen.space_xs);
        tv.setLayoutParams(lp);
        return tv;
    }

    private TextView makeSegmentItem(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setGravity(Gravity.CENTER);
        tv.setBackgroundResource(R.drawable.bg_flat_segment_item);
        tv.setTextColor(ContextCompat.getColorStateList(this, R.color.focus_chip_text));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
        tv.setMinHeight(dimenPx(R.dimen.chip_min_height));
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return tv;
    }

    private int parsePositiveInt(String raw) {
        try {
            int val = Integer.parseInt(raw.trim());
            return Math.max(0, val);
        } catch (Exception e) {
            return 0;
        }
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
