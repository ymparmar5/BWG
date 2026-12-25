package com.example.focus.ui;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

import com.example.focus.R;
import com.example.focus.SettingsActivity;
import com.example.focus.data.FocusPreferences;
import com.example.focus.util.ThemeHelper;

public class MenuActivity extends AppCompatActivity {

    private FocusPreferences prefs;
    private boolean isDarkMode;
    private int colorBg;
    private int colorPrimary;
    private int colorMuted;
    private int colorDivider;

    private LinearLayout containerPlanner;
    private LinearLayout containerBlocking;
    private LinearLayout containerSystem;

    private SwitchCompat switchYt;
    private SwitchCompat switchIg;
    private SwitchCompat switchWa;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        isDarkMode = prefs.isDarkMode();
        ThemeHelper.applyTheme(this, isDarkMode);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_menu);

        colorBg = isDarkMode ? Color.BLACK : Color.WHITE;
        colorPrimary = isDarkMode ? Color.WHITE : 0xFF111111;
        colorMuted = isDarkMode ? 0xFF999999 : 0xFF666666;
        colorDivider = isDarkMode ? 0xFF2E2E2E : 0xFFDCDCDC;

        ImageView btnBack = findViewById(R.id.btn_menu_back);
        btnBack.setColorFilter(colorPrimary);
        btnBack.setOnClickListener(v -> finish());

        containerPlanner = findViewById(R.id.container_menu_planner);
        containerBlocking = findViewById(R.id.container_menu_blocking);
        containerSystem = findViewById(R.id.container_menu_system);
        findViewById(R.id.card_quick_shorts).setBackground(makeBorderedBox());

        switchYt = findViewById(R.id.switch_menu_yt);
        switchIg = findViewById(R.id.switch_menu_ig);
        switchWa = findViewById(R.id.switch_menu_wa);

        switchYt.setOnCheckedChangeListener((b, checked) -> prefs.setBlockYouTubeShortsEnabled(checked));
        switchIg.setOnCheckedChangeListener((b, checked) -> prefs.setBlockInstagramReelsEnabled(checked));
        switchWa.setOnCheckedChangeListener((b, checked) -> prefs.setBlockWhatsAppStatusEnabled(checked));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isDarkMode != prefs.isDarkMode()) {
            recreate();
            return;
        }
        syncQuickSwitches();
        populateMenuItems();
    }

    private void syncQuickSwitches() {
        switchYt.setChecked(prefs.isBlockYouTubeShortsEnabled());
        switchIg.setChecked(prefs.isBlockInstagramReelsEnabled());
        switchWa.setChecked(prefs.isBlockWhatsAppStatusEnabled());
    }

    private void populateMenuItems() {
        containerPlanner.removeAllViews();
        containerBlocking.removeAllViews();
        containerSystem.removeAllViews();

        // Planner
        containerPlanner.addView(createMenuRow(
                R.drawable.ic_bw_tasks,
                "Tasks & Pomodoro",
                "Focus timer, estimates vs actual, Kaizen steps",
                prefs.getTodoList().size() + " tasks",
                () -> openTasksTab(0)
        ));
        containerPlanner.addView(createMenuRow(
                R.drawable.ic_bw_matrix,
                "Eisenhower Matrix",
                "Drag & drop tasks across Q1 – Q4",
                "Open",
                () -> openTasksTab(1)
        ));
        containerPlanner.addView(createMenuRow(
                R.drawable.ic_bw_timetable,
                "Daily Timetable",
                "Timed task schedule with tick marks",
                "Open",
                () -> openTasksTab(2)
        ));
        containerPlanner.addView(createMenuRow(
                R.drawable.ic_bw_journal,
                "Journal & Notes",
                "Daily reflections, moods & quick pinned notes",
                prefs.getJournalNotes().size() + " saved",
                () -> startActivity(new Intent(this, JournalNotesActivity.class))
        ));

        // Blocking & Automation
        containerBlocking.addView(createMenuRow(
                R.drawable.ic_bw_block,
                "App Blocker & Schedules",
                "Block apps by schedule, limit, or quick timer",
                prefs.getBlockedApps().size() + " blocked",
                () -> startActivity(new Intent(this, BlockProfileActivity.class))
        ));
        containerBlocking.addView(createMenuRow(
                R.drawable.ic_bw_notif,
                "Notification Blocker",
                "Mute noisy apps, allow calls/SMS, dismissed log",
                prefs.isNotificationFilterEnabled() ? "ON" : "OFF",
                () -> startActivity(new Intent(this, NotificationBlockActivity.class))
        ));
        containerBlocking.addView(createMenuRow(
                R.drawable.ic_bw_whatsapp,
                "WhatsApp Replier",
                "MCQ auto-reply for selected or all numbers",
                prefs.getWhatsAppReplyConfig().isEnabled() ? "ON" : "OFF",
                () -> startActivity(new Intent(this, WhatsAppAutoReplyActivity.class))
        ));

        // Insights & System
        containerSystem.addView(createMenuRow(
                R.drawable.ic_bw_dashboard,
                "Usage Dashboard",
                "Unlocks, screen time, charts & app details",
                "View",
                () -> startActivity(new Intent(this, DashboardActivity.class))
        ));
        containerSystem.addView(createMenuRow(
                R.drawable.ic_bw_menu,
                "Customize Home Screen",
                "Alignment, clock, mantra, brain meter & gestures",
                "Style",
                () -> startActivity(new Intent(this, HomeCustomizationActivity.class))
        ));
        containerSystem.addView(createMenuRow(
                R.drawable.ic_bw_settings,
                "Settings & Permissions",
                "Default launcher, Accessibility, theme & DND",
                "Setup",
                () -> startActivity(new Intent(this, SettingsActivity.class))
        ));
    }

    private void openTasksTab(int tabIndex) {
        Intent intent = new Intent(this, FocusTasksActivity.class);
        intent.putExtra("initial_tab", tabIndex);
        startActivity(intent);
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

    private View createMenuRow(int iconRes, String title, String subtitle, String status, Runnable onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(makeBorderedBox());
        row.setPadding(dp(12), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        row.setLayoutParams(lp);
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> onClick.run());

        // Crisp monochrome icon box
        LinearLayout iconBox = new LinearLayout(this);
        iconBox.setGravity(Gravity.CENTER);
        iconBox.setBackground(makeBorderedBox());
        iconBox.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(colorPrimary);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(20), dp(20)));
        iconBox.addView(icon);
        row.addView(iconBox);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tLp.setMarginStart(dp(12));
        tLp.setMarginEnd(dp(8));
        textCol.setLayoutParams(tLp);

        TextView titleTv = new TextView(this);
        titleTv.setText(title);
        titleTv.setTextColor(colorPrimary);
        titleTv.setTextSize(15);
        titleTv.getPaint().setFakeBoldText(true);
        textCol.addView(titleTv);

        TextView subTv = new TextView(this);
        subTv.setText(subtitle);
        subTv.setTextColor(colorMuted);
        subTv.setTextSize(12);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(2);
        subTv.setLayoutParams(sLp);
        textCol.addView(subTv);
        row.addView(textCol);

        TextView statusTv = new TextView(this);
        statusTv.setText(status);
        statusTv.setTextColor("ON".equals(status) ? colorPrimary : colorMuted);
        statusTv.setTextSize(11);
        statusTv.setPadding(dp(8), dp(4), dp(8), dp(4));
        if ("ON".equals(status)) {
            GradientDrawable activePill = new GradientDrawable();
            activePill.setColor(colorPrimary);
            activePill.setCornerRadius(dp(12));
            statusTv.setBackground(activePill);
            statusTv.setTextColor(colorBg);
        }
        row.addView(statusTv);

        return row;
    }
}
