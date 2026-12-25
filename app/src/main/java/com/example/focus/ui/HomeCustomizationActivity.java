package com.example.focus.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

import com.example.focus.R;
import com.example.focus.data.FocusPreferences;
import com.example.focus.model.AppItem;
import com.example.focus.service.FocusAccessibilityService;
import com.example.focus.util.AppHelper;
import com.example.focus.util.GestureConfig;
import com.example.focus.util.ThemeHelper;

import java.util.List;

public class HomeCustomizationActivity extends AppCompatActivity {

    private static final int[] DARK_TONES = {0xFF000000, 0xFF101010, 0xFF0E1318};
    private static final String[] DARK_LABELS = {"AMOLED", "CHARCOAL", "SLATE"};
    private static final int[] LIGHT_TONES = {0xFFFFFFFF, 0xFFF6F4EF, 0xFFEEF1F4};
    private static final String[] LIGHT_LABELS = {"WHITE", "PAPER", "MIST"};

    private FocusPreferences prefs;
    private boolean isDarkMode;
    private int colorBg;
    private int colorPrimary;
    private int colorMuted;
    private int colorDivider;

    private TextView btnGreeting;
    private TextView btnSwipeLeft;
    private TextView btnSwipeRight;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        isDarkMode = prefs.isDarkMode();
        ThemeHelper.applyTheme(this, isDarkMode);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home_customization);

        colorBg = isDarkMode ? Color.BLACK : Color.WHITE;
        colorPrimary = isDarkMode ? Color.WHITE : 0xFF111111;
        colorMuted = isDarkMode ? 0xFF999999 : 0xFF666666;
        colorDivider = isDarkMode ? 0xFF2E2E2E : 0xFFDCDCDC;

        ImageView btnBack = findViewById(R.id.btn_hc_back);
        btnBack.setColorFilter(colorPrimary);
        btnBack.setOnClickListener(v -> finish());

        findViewById(R.id.btn_hc_reset).setOnClickListener(v -> {
            prefs.resetHomeCustomizationToDefault();
            bindState();
            notifyOverlay();
            Toast.makeText(this, "Home customization reset to defaults", Toast.LENGTH_SHORT).show();
        });

        findViewById(R.id.card_hc_layout).setBackground(makeBorderedBox());
        findViewById(R.id.card_hc_clock).setBackground(makeBorderedBox());
        findViewById(R.id.card_hc_style).setBackground(makeBorderedBox());

        // Alignment chips
        findViewById(R.id.chip_align_left).setOnClickListener(v -> { prefs.setHomeAlignment(FocusPreferences.ALIGN_LEFT); renderChips(); });
        findViewById(R.id.chip_align_center).setOnClickListener(v -> { prefs.setHomeAlignment(FocusPreferences.ALIGN_CENTER); renderChips(); });
        findViewById(R.id.chip_align_right).setOnClickListener(v -> { prefs.setHomeAlignment(FocusPreferences.ALIGN_RIGHT); renderChips(); });

        // Favorite text size
        findViewById(R.id.chip_fav_sz_s).setOnClickListener(v -> { prefs.setHomeFavTextSizeSp(18); renderChips(); });
        findViewById(R.id.chip_fav_sz_m).setOnClickListener(v -> { prefs.setHomeFavTextSizeSp(22); renderChips(); });
        findViewById(R.id.chip_fav_sz_l).setOnClickListener(v -> { prefs.setHomeFavTextSizeSp(26); renderChips(); });

        // Spacing
        findViewById(R.id.chip_sp_s).setOnClickListener(v -> { prefs.setHomeFavSpacingDp(6); renderChips(); });
        findViewById(R.id.chip_sp_m).setOnClickListener(v -> { prefs.setHomeFavSpacingDp(10); renderChips(); });
        findViewById(R.id.chip_sp_l).setOnClickListener(v -> { prefs.setHomeFavSpacingDp(16); renderChips(); });

        // Max favorites
        findViewById(R.id.chip_max_3).setOnClickListener(v -> { prefs.setHomeMaxFavorites(3); renderChips(); });
        findViewById(R.id.chip_max_5).setOnClickListener(v -> { prefs.setHomeMaxFavorites(5); renderChips(); });
        findViewById(R.id.chip_max_7).setOnClickListener(v -> { prefs.setHomeMaxFavorites(7); renderChips(); });
        findViewById(R.id.chip_max_10).setOnClickListener(v -> { prefs.setHomeMaxFavorites(10); renderChips(); });

        // Clock size
        findViewById(R.id.chip_clk_s).setOnClickListener(v -> { prefs.setHomeClockSizeSp(44); renderChips(); });
        findViewById(R.id.chip_clk_m).setOnClickListener(v -> { prefs.setHomeClockSizeSp(58); renderChips(); });
        findViewById(R.id.chip_clk_l).setOnClickListener(v -> { prefs.setHomeClockSizeSp(72); renderChips(); });

        // Clock format
        findViewById(R.id.chip_fmt_sys).setOnClickListener(v -> { prefs.setHomeClockFormat(FocusPreferences.CLOCK_FMT_SYSTEM); renderChips(); });
        findViewById(R.id.chip_fmt_12).setOnClickListener(v -> { prefs.setHomeClockFormat(FocusPreferences.CLOCK_FMT_12H); renderChips(); });
        findViewById(R.id.chip_fmt_24).setOnClickListener(v -> { prefs.setHomeClockFormat(FocusPreferences.CLOCK_FMT_24H); renderChips(); });

        // Background tone
        TextView bgLabel = findViewById(R.id.tv_hc_bg_label);
        bgLabel.setText(isDarkMode ? "Dark Background Tone" : "Light Background Tone");
        int[] tones = isDarkMode ? DARK_TONES : LIGHT_TONES;
        String[] toneLabels = isDarkMode ? DARK_LABELS : LIGHT_LABELS;
        int[] bgIds = {R.id.chip_bg_0, R.id.chip_bg_1, R.id.chip_bg_2};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView tv = findViewById(bgIds[i]);
            tv.setText(toneLabels[i]);
            tv.setOnClickListener(v -> {
                if (isDarkMode) prefs.setHomeBgToneDark(tones[idx]);
                else prefs.setHomeBgToneLight(tones[idx]);
                renderChips();
            });
        }

        // Visibility switches
        ((SwitchCompat) findViewById(R.id.sw_hc_clock_meta)).setOnCheckedChangeListener((b, c) -> prefs.setHomeShowClockMeta(c));
        ((SwitchCompat) findViewById(R.id.sw_hc_date)).setOnCheckedChangeListener((b, c) -> prefs.setHomeShowDate(c));
        ((SwitchCompat) findViewById(R.id.sw_hc_screentime)).setOnCheckedChangeListener((b, c) -> prefs.setHomeShowScreenTime(c));
        ((SwitchCompat) findViewById(R.id.sw_hc_brain)).setOnCheckedChangeListener((b, c) -> {
            prefs.setHomeShowBrain(c);
            notifyOverlay();
        });
        ((SwitchCompat) findViewById(R.id.sw_hc_shortcuts)).setOnCheckedChangeListener((b, c) -> prefs.setHomeShowShortcuts(c));

        btnGreeting = findViewById(R.id.btn_hc_greeting);
        btnGreeting.setOnClickListener(v -> showGreetingDialog());

        btnSwipeLeft = findViewById(R.id.btn_hc_swipe_left);
        btnSwipeLeft.setOnClickListener(v -> startActivity(new Intent(this, GestureSettingsActivity.class)));

        btnSwipeRight = findViewById(R.id.btn_hc_swipe_right);
        btnSwipeRight.setOnClickListener(v -> startActivity(new Intent(this, GestureSettingsActivity.class)));

        bindState();
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderTextRows();
    }

    private void bindState() {
        ((SwitchCompat) findViewById(R.id.sw_hc_clock_meta)).setChecked(prefs.isHomeShowClockMeta());
        ((SwitchCompat) findViewById(R.id.sw_hc_date)).setChecked(prefs.isHomeShowDate());
        ((SwitchCompat) findViewById(R.id.sw_hc_screentime)).setChecked(prefs.isHomeShowScreenTime());
        ((SwitchCompat) findViewById(R.id.sw_hc_brain)).setChecked(prefs.isHomeShowBrain());
        ((SwitchCompat) findViewById(R.id.sw_hc_shortcuts)).setChecked(prefs.isHomeShowShortcuts());
        renderChips();
        renderTextRows();
    }

    private void renderChips() {
        int align = prefs.getHomeAlignment();
        styleChip(R.id.chip_align_left, align == FocusPreferences.ALIGN_LEFT);
        styleChip(R.id.chip_align_center, align == FocusPreferences.ALIGN_CENTER);
        styleChip(R.id.chip_align_right, align == FocusPreferences.ALIGN_RIGHT);

        int favSz = prefs.getHomeFavTextSizeSp();
        styleChip(R.id.chip_fav_sz_s, favSz == 18);
        styleChip(R.id.chip_fav_sz_m, favSz == 22);
        styleChip(R.id.chip_fav_sz_l, favSz == 26);

        int sp = prefs.getHomeFavSpacingDp();
        styleChip(R.id.chip_sp_s, sp == 6);
        styleChip(R.id.chip_sp_m, sp == 10);
        styleChip(R.id.chip_sp_l, sp == 16);

        int max = prefs.getHomeMaxFavorites();
        styleChip(R.id.chip_max_3, max == 3);
        styleChip(R.id.chip_max_5, max == 5);
        styleChip(R.id.chip_max_7, max == 7);
        styleChip(R.id.chip_max_10, max == 10);

        int clkSz = prefs.getHomeClockSizeSp();
        styleChip(R.id.chip_clk_s, clkSz == 44);
        styleChip(R.id.chip_clk_m, clkSz == 58);
        styleChip(R.id.chip_clk_l, clkSz == 72);

        int fmt = prefs.getHomeClockFormat();
        styleChip(R.id.chip_fmt_sys, fmt == FocusPreferences.CLOCK_FMT_SYSTEM);
        styleChip(R.id.chip_fmt_12, fmt == FocusPreferences.CLOCK_FMT_12H);
        styleChip(R.id.chip_fmt_24, fmt == FocusPreferences.CLOCK_FMT_24H);

        int curTone = isDarkMode ? prefs.getHomeBgToneDark() : prefs.getHomeBgToneLight();
        int[] tones = isDarkMode ? DARK_TONES : LIGHT_TONES;
        styleChip(R.id.chip_bg_0, curTone == tones[0]);
        styleChip(R.id.chip_bg_1, curTone == tones[1]);
        styleChip(R.id.chip_bg_2, curTone == tones[2]);
    }

    private void renderTextRows() {
        String greeting = prefs.getHomeGreeting();
        btnGreeting.setText(TextUtils.isEmpty(greeting)
                ? "Home Mantra: None (Tap to set)"
                : "Home Mantra: \"" + greeting + "\"");

        btnSwipeLeft.setText("Configure All Gestures (Up, Down, Left, Right) ›");
        btnSwipeRight.setText("Current: ↑ "
                + GestureConfig.getActionLabel(prefs.getGestureAction(GestureConfig.DIR_UP))
                + " · ↓ "
                + GestureConfig.getActionLabel(prefs.getGestureAction(GestureConfig.DIR_DOWN)));
    }

    private String resolveLabel(String pkg) {
        try {
            return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            return pkg;
        }
    }

    private void showGreetingDialog() {
        EditText input = new EditText(this);
        input.setHint("e.g. Do less, better.");
        input.setText(prefs.getHomeGreeting());
        input.setSelectAllOnFocus(true);
        input.setTextColor(colorPrimary);
        input.setHintTextColor(colorMuted);

        LinearLayout container = new LinearLayout(this);
        container.setPadding(dp(20), dp(12), dp(20), dp(4));
        container.addView(input);

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Home Screen Mantra")
                .setView(container)
                .setPositiveButton("Save", (d, w) -> {
                    prefs.setHomeGreeting(input.getText().toString());
                    renderTextRows();
                })
                .setNeutralButton("Clear", (d, w) -> {
                    prefs.setHomeGreeting("");
                    renderTextRows();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showSwipeAppPicker(boolean isLeft) {
        List<AppItem> apps = AppHelper.getInstalledApps(this, prefs);
        String[] labels = new String[apps.size() + 1];
        labels[0] = isLeft ? "Open App Drawer (Default)" : "Phone Dialer (Default)";
        for (int i = 0; i < apps.size(); i++) {
            labels[i + 1] = apps.get(i).getDisplayLabel();
        }

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle(isLeft ? "Swipe Left Action" : "Swipe Right Action")
                .setItems(labels, (d, which) -> {
                    String pkg = which == 0 ? null : apps.get(which - 1).getPackageName();
                    if (isLeft) prefs.setSwipeLeftPackage(pkg);
                    else prefs.setSwipeRightPackage(pkg);
                    renderTextRows();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void notifyOverlay() {
        FocusAccessibilityService service = FocusAccessibilityService.getInstance();
        if (service != null) {
            service.refreshOverlayState();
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

    private void styleChip(int id, boolean selected) {
        TextView tv = findViewById(id);
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(6));
        if (selected) {
            gd.setColor(colorPrimary);
            tv.setTextColor(colorBg);
        } else {
            gd.setColor(isDarkMode ? 0xFF141414 : 0xFFF3F3F3);
            gd.setStroke(dp(1), colorDivider);
            tv.setTextColor(colorMuted);
        }
        tv.setBackground(gd);
    }

    private int getDialogTheme() {
        return isDarkMode
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
    }
}
