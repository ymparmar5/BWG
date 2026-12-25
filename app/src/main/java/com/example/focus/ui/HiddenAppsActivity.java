package com.example.focus.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.focus.R;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.AppSessionEngine;
import com.example.focus.model.AppItem;
import com.example.focus.util.AppHelper;
import com.example.focus.util.ThemeHelper;
import com.example.focus.util.WallpaperHelper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Clean Hidden Apps vault: browse, search, open, unhide, or hide apps using tick boxes.
 */
public class HiddenAppsActivity extends AppCompatActivity {

    private FocusPreferences prefs;
    private boolean isDarkMode;
    private int colorBg;
    private int colorCard;
    private int colorPrimary;
    private int colorMuted;
    private int colorDivider;

    private String searchQuery = "";
    private List<AppItem> installedApps = new ArrayList<>();
    private LinearLayout containerList;
    private TextView tvSummary;
    private TextView tvEmpty;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        isDarkMode = prefs.isDarkMode();
        ThemeHelper.applyTheme(this, isDarkMode);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_hidden_apps);

        colorBg = isDarkMode ? Color.BLACK : Color.WHITE;
        colorCard = isDarkMode ? 0xFF0E0E0E : 0xFFF6F6F6;
        colorPrimary = isDarkMode ? Color.WHITE : 0xFF111111;
        colorMuted = isDarkMode ? 0xFF999999 : 0xFF666666;
        colorDivider = isDarkMode ? 0xFF2E2E2E : 0xFFDCDCDC;

        ImageView btnBack = findViewById(R.id.btn_hidden_back);
        btnBack.setColorFilter(colorPrimary);
        btnBack.setOnClickListener(v -> finish());

        ImageView headerIcon = findViewById(R.id.icon_hidden_header);
        headerIcon.setColorFilter(colorPrimary);

        TextView btnHideMore = findViewById(R.id.btn_hide_more_apps);
        btnHideMore.setBackground(makeFilledBox());
        btnHideMore.setTextColor(colorBg);
        btnHideMore.setOnClickListener(v -> showPickAppsToHideDialog());

        EditText searchInput = findViewById(R.id.input_hidden_search);
        searchInput.setBackground(makeBorderedBox(colorCard));
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s != null ? s.toString().trim().toLowerCase(Locale.US) : "";
                renderList();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        containerList = findViewById(R.id.container_hidden_list);
        tvSummary = findViewById(R.id.tv_hidden_summary);
        tvEmpty = findViewById(R.id.tv_hidden_empty);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isDarkMode != prefs.isDarkMode()) {
            recreate();
            return;
        }
        WallpaperHelper.applyToActivity(this, prefs, true);
        installedApps = AppHelper.getInstalledApps(this, prefs);
        renderList();
    }

    private void renderList() {
        containerList.removeAllViews();
        Set<String> hiddenSet = prefs.getHiddenApps();
        List<AppItem> hiddenApps = new ArrayList<>();
        for (AppItem app : installedApps) {
            if (!hiddenSet.contains(app.getPackageName())) continue;
            if (!searchQuery.isEmpty()) {
                String lbl = app.getDisplayLabel().toLowerCase(Locale.US);
                String pkg = app.getPackageName().toLowerCase(Locale.US);
                if (!lbl.contains(searchQuery) && !pkg.contains(searchQuery)) continue;
            }
            hiddenApps.add(app);
        }

        tvSummary.setText(hiddenSet.size() + " hidden app(s). Tap to open directly or tap UNHIDE to restore.");
        tvEmpty.setVisibility(hiddenApps.isEmpty() ? View.VISIBLE : View.GONE);
        if (hiddenApps.isEmpty()) {
            tvEmpty.setText(hiddenSet.isEmpty()
                    ? "No hidden apps yet.\nTap + HIDE above or long-press any app in the drawer to hide it."
                    : "No hidden apps match \"" + searchQuery + "\".");
            return;
        }

        for (AppItem app : hiddenApps) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(makeBorderedBox(colorBg));
            row.setPadding(dp(14), dp(12), dp(12), dp(12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            row.setLayoutParams(lp);
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(v -> launchHiddenApp(app));

            LinearLayout iconBox = new LinearLayout(this);
            iconBox.setGravity(Gravity.CENTER);
            iconBox.setBackground(makeBorderedBox(colorCard));
            iconBox.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
            ImageView icon = new ImageView(this);
            icon.setImageResource(R.drawable.ic_bw_eye_off);
            icon.setColorFilter(colorPrimary);
            icon.setLayoutParams(new LinearLayout.LayoutParams(dp(18), dp(18)));
            iconBox.addView(icon);
            row.addView(iconBox);

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            tLp.setMarginStart(dp(12));
            tLp.setMarginEnd(dp(8));
            textCol.setLayoutParams(tLp);

            TextView nameTv = new TextView(this);
            nameTv.setText(app.getDisplayLabel());
            nameTv.setTextColor(colorPrimary);
            nameTv.setTextSize(15);
            nameTv.getPaint().setFakeBoldText(true);
            textCol.addView(nameTv);

            TextView hintTv = new TextView(this);
            hintTv.setText("Tap to open");
            hintTv.setTextColor(colorMuted);
            hintTv.setTextSize(11);
            textCol.addView(hintTv);
            row.addView(textCol);

            TextView btnUnhide = new TextView(this);
            btnUnhide.setText("UNHIDE");
            btnUnhide.setTextSize(10);
            btnUnhide.setTextColor(colorPrimary);
            btnUnhide.setBackground(makeBorderedBox(colorCard));
            btnUnhide.setPadding(dp(10), dp(6), dp(10), dp(6));
            btnUnhide.setOnClickListener(v -> {
                prefs.unhideApp(app.getPackageName());
                renderList();
                Toast.makeText(this, app.getDisplayLabel() + " restored to drawer", Toast.LENGTH_SHORT).show();
            });
            row.addView(btnUnhide);

            containerList.addView(row);
        }
    }

    private void launchHiddenApp(AppItem app) {
        if (prefs.isEmergencyExitActive()
                || AppSessionEngine.isExemptFromDefaultMindfulDelay(app.getPackageName(), getPackageName())) {
            AppHelper.launchApp(this, app);
            return;
        }
        int delay = prefs.getMindfulDelaySeconds(app.getPackageName());
        boolean askTime = prefs.isAppTimePromptEnabled();
        if (delay > 0 || askTime) {
            Intent mindful = new Intent(this, MindfulDelayActivity.class);
            mindful.putExtra(MindfulDelayActivity.EXTRA_PACKAGE, app.getPackageName());
            mindful.putExtra(MindfulDelayActivity.EXTRA_LABEL, app.getDisplayLabel());
            mindful.putExtra(MindfulDelayActivity.EXTRA_SECONDS, delay);
            mindful.putExtra(MindfulDelayActivity.EXTRA_ASK_TIME, askTime);
            mindful.putExtra(MindfulDelayActivity.EXTRA_RETURN_HOME_ON_CANCEL, false);
            startActivity(mindful);
        } else {
            AppHelper.launchApp(this, app);
        }
    }

    private void showPickAppsToHideDialog() {
        Set<String> nextHidden = new HashSet<>(prefs.getHiddenApps());

        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setPadding(dp(16), dp(10), dp(16), dp(4));

        EditText filter = new EditText(this);
        filter.setHint("Filter apps...");
        filter.setTextColor(colorPrimary);
        filter.setHintTextColor(colorMuted);
        filter.setBackground(makeBorderedBox(colorCard));
        filter.setPadding(dp(12), dp(8), dp(12), dp(8));
        filter.setSingleLine(true);
        wrapper.addView(filter);

        ScrollView scroll = new ScrollView(this);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(340));
        sLp.topMargin = dp(8);
        scroll.setLayoutParams(sLp);

        LinearLayout listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listBox);
        wrapper.addView(scroll);

        Runnable populate = () -> {
            String q = filter.getText() != null ? filter.getText().toString().trim().toLowerCase(Locale.US) : "";
            listBox.removeAllViews();
            for (AppItem app : installedApps) {
                if (!q.isEmpty() && !app.getDisplayLabel().toLowerCase(Locale.US).contains(q)) continue;
                CheckBox cb = new CheckBox(this);
                cb.setText(app.getDisplayLabel());
                cb.setTextColor(colorPrimary);
                cb.setChecked(nextHidden.contains(app.getPackageName()));
                cb.setPadding(dp(4), dp(8), dp(4), dp(8));
                cb.setOnCheckedChangeListener((b, checked) -> {
                    if (checked) nextHidden.add(app.getPackageName());
                    else nextHidden.remove(app.getPackageName());
                });
                listBox.addView(cb);
            }
        };
        populate.run();

        filter.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { populate.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Select Apps to Hide")
                .setView(wrapper)
                .setPositiveButton("Save", (d, w) -> {
                    prefs.setHiddenApps(nextHidden);
                    renderList();
                    Toast.makeText(this, nextHidden.size() + " hidden app(s) saved", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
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

    private int getDialogTheme() {
        return isDarkMode
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
    }
}
