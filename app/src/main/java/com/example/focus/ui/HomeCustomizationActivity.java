package com.example.focus.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;

import com.example.focus.R;
import com.example.focus.data.FocusPreferences;
import com.example.focus.service.FocusAccessibilityService;
import com.example.focus.util.AppExecutors;
import com.example.focus.util.ThemeHelper;
import com.example.focus.util.WallpaperHelper;

/**
 * Wallpaper, glass appearance, layout, clock, and mantra settings in clean glass compartments.
 */
public class HomeCustomizationActivity extends AppCompatActivity {

    private FocusPreferences prefs;

    private final ActivityResultLauncher<Intent> pickWallpaperLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                Intent data = result.getData();
                if (result.getResultCode() == RESULT_OK && data != null && data.getData() != null) {
                    Uri uri = data.getData();
                    AppExecutors.io(() -> {
                        boolean ok = WallpaperHelper.saveCustomWallpaperFromUri(this, uri);
                        runOnUiThread(() -> {
                            if (ok) {
                                WallpaperHelper.applyToActivity(this, prefs, true);
                                renderChips();
                                Toast.makeText(this, "Wallpaper updated", Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(this, "Could not load image", Toast.LENGTH_SHORT).show();
                            }
                        });
                    });
                }
            });

    private boolean isDarkMode;
    private int colorPrimary;

    private TextView btnGreeting;
    private TextView btnClearWallpaper;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        isDarkMode = prefs.isDarkMode();
        ThemeHelper.applyTheme(this, isDarkMode);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home_customization);

        colorPrimary = resolveColor(android.R.attr.textColorPrimary, R.color.theme_text_dark);

        ImageView btnBack = findViewById(R.id.btn_hc_back);
        btnBack.setColorFilter(colorPrimary);
        btnBack.setOnClickListener(v -> finish());

        findViewById(R.id.btn_hc_reset).setOnClickListener(v -> {
            prefs.resetHomeCustomizationToDefault();
            WallpaperHelper.applyToActivity(this, prefs, true);
            bindState();
            notifyOverlay();
        });

        SwitchCompat swDark = findViewById(R.id.sw_hc_dark_mode);
        swDark.setChecked(isDarkMode);
        swDark.setOnCheckedChangeListener((b, checked) -> {
            if (checked != isDarkMode) {
                prefs.setDarkMode(checked);
                recreate();
            }
        });

        // Wallpaper mode chips
        findViewById(R.id.chip_wp_none).setOnClickListener(v -> setWallpaperMode(FocusPreferences.WALLPAPER_NONE));
        findViewById(R.id.chip_wp_mist).setOnClickListener(v -> setWallpaperMode(FocusPreferences.WALLPAPER_MIST));
        findViewById(R.id.chip_wp_dunes).setOnClickListener(v -> setWallpaperMode(FocusPreferences.WALLPAPER_DUNES));
        findViewById(R.id.chip_wp_eclipse).setOnClickListener(v -> setWallpaperMode(FocusPreferences.WALLPAPER_ECLIPSE));
        findViewById(R.id.chip_wp_custom).setOnClickListener(v -> {
            if (WallpaperHelper.hasCustomWallpaper(this)) {
                setWallpaperMode(FocusPreferences.WALLPAPER_CUSTOM);
            } else {
                launchWallpaperPicker();
            }
        });

        // Dim scrim chips
        findViewById(R.id.chip_dim_soft).setOnClickListener(v -> setDim(FocusPreferences.WALLPAPER_DIM_SOFT));
        findViewById(R.id.chip_dim_bal).setOnClickListener(v -> setDim(FocusPreferences.WALLPAPER_DIM_BALANCED));
        findViewById(R.id.chip_dim_deep).setOnClickListener(v -> setDim(FocusPreferences.WALLPAPER_DIM_DEEP));

        findViewById(R.id.btn_pick_wallpaper).setOnClickListener(v -> launchWallpaperPicker());
        btnClearWallpaper = findViewById(R.id.btn_clear_wallpaper);
        btnClearWallpaper.setOnClickListener(v -> {
            WallpaperHelper.clearCustomWallpaper(this);
            WallpaperHelper.applyToActivity(this, prefs, true);
            renderChips();
            Toast.makeText(this, "Custom wallpaper removed", Toast.LENGTH_SHORT).show();
        });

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

        // Clock size & format
        findViewById(R.id.chip_clk_s).setOnClickListener(v -> { prefs.setHomeClockSizeSp(44); renderChips(); });
        findViewById(R.id.chip_clk_m).setOnClickListener(v -> { prefs.setHomeClockSizeSp(58); renderChips(); });
        findViewById(R.id.chip_clk_l).setOnClickListener(v -> { prefs.setHomeClockSizeSp(72); renderChips(); });

        findViewById(R.id.chip_fmt_sys).setOnClickListener(v -> { prefs.setHomeClockFormat(FocusPreferences.CLOCK_FMT_SYSTEM); renderChips(); });
        findViewById(R.id.chip_fmt_12).setOnClickListener(v -> { prefs.setHomeClockFormat(FocusPreferences.CLOCK_FMT_12H); renderChips(); });
        findViewById(R.id.chip_fmt_24).setOnClickListener(v -> { prefs.setHomeClockFormat(FocusPreferences.CLOCK_FMT_24H); renderChips(); });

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

        findViewById(R.id.btn_hc_gestures).setOnClickListener(v ->
                startActivity(new Intent(this, GestureSettingsActivity.class)));

        bindState();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isDarkMode != prefs.isDarkMode()) {
            recreate();
            return;
        }
        WallpaperHelper.applyToActivity(this, prefs, true);
        renderTextRows();
    }

    private void setWallpaperMode(int mode) {
        prefs.setWallpaperMode(mode);
        prefs.bumpWallpaperVersion();
        WallpaperHelper.applyToActivity(this, prefs, true);
        renderChips();
    }

    private void setDim(int dim) {
        prefs.setWallpaperDim(dim);
        WallpaperHelper.applyToActivity(this, prefs, true);
        renderChips();
    }

    private void launchWallpaperPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        try {
            pickWallpaperLauncher.launch(intent);
        } catch (Exception e) {
            Toast.makeText(this, "No image picker found", Toast.LENGTH_SHORT).show();
        }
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
        int wpMode = prefs.getWallpaperMode();
        findViewById(R.id.chip_wp_none).setSelected(wpMode == FocusPreferences.WALLPAPER_NONE);
        findViewById(R.id.chip_wp_mist).setSelected(wpMode == FocusPreferences.WALLPAPER_MIST);
        findViewById(R.id.chip_wp_dunes).setSelected(wpMode == FocusPreferences.WALLPAPER_DUNES);
        findViewById(R.id.chip_wp_eclipse).setSelected(wpMode == FocusPreferences.WALLPAPER_ECLIPSE);
        findViewById(R.id.chip_wp_custom).setSelected(wpMode == FocusPreferences.WALLPAPER_CUSTOM);

        int dim = prefs.getWallpaperDim();
        findViewById(R.id.chip_dim_soft).setSelected(dim == FocusPreferences.WALLPAPER_DIM_SOFT);
        findViewById(R.id.chip_dim_bal).setSelected(dim == FocusPreferences.WALLPAPER_DIM_BALANCED);
        findViewById(R.id.chip_dim_deep).setSelected(dim == FocusPreferences.WALLPAPER_DIM_DEEP);

        btnClearWallpaper.setVisibility(WallpaperHelper.hasCustomWallpaper(this) ? View.VISIBLE : View.GONE);

        int align = prefs.getHomeAlignment();
        findViewById(R.id.chip_align_left).setSelected(align == FocusPreferences.ALIGN_LEFT);
        findViewById(R.id.chip_align_center).setSelected(align == FocusPreferences.ALIGN_CENTER);
        findViewById(R.id.chip_align_right).setSelected(align == FocusPreferences.ALIGN_RIGHT);

        int favSz = prefs.getHomeFavTextSizeSp();
        findViewById(R.id.chip_fav_sz_s).setSelected(favSz == 18);
        findViewById(R.id.chip_fav_sz_m).setSelected(favSz == 22);
        findViewById(R.id.chip_fav_sz_l).setSelected(favSz == 26);

        int sp = prefs.getHomeFavSpacingDp();
        findViewById(R.id.chip_sp_s).setSelected(sp == 6);
        findViewById(R.id.chip_sp_m).setSelected(sp == 10);
        findViewById(R.id.chip_sp_l).setSelected(sp == 16);

        int max = prefs.getHomeMaxFavorites();
        findViewById(R.id.chip_max_3).setSelected(max == 3);
        findViewById(R.id.chip_max_5).setSelected(max == 5);
        findViewById(R.id.chip_max_7).setSelected(max == 7);
        findViewById(R.id.chip_max_10).setSelected(max == 10);

        int clkSz = prefs.getHomeClockSizeSp();
        findViewById(R.id.chip_clk_s).setSelected(clkSz == 44);
        findViewById(R.id.chip_clk_m).setSelected(clkSz == 58);
        findViewById(R.id.chip_clk_l).setSelected(clkSz == 72);

        int fmt = prefs.getHomeClockFormat();
        findViewById(R.id.chip_fmt_sys).setSelected(fmt == FocusPreferences.CLOCK_FMT_SYSTEM);
        findViewById(R.id.chip_fmt_12).setSelected(fmt == FocusPreferences.CLOCK_FMT_12H);
        findViewById(R.id.chip_fmt_24).setSelected(fmt == FocusPreferences.CLOCK_FMT_24H);
    }

    private void renderTextRows() {
        String greeting = prefs.getHomeGreeting();
        btnGreeting.setText(TextUtils.isEmpty(greeting)
                ? "Home Mantra ›"
                : "Mantra: " + greeting);
    }

    private void showGreetingDialog() {
        EditText input = new EditText(this);
        input.setHint("e.g. Do less, better.");
        input.setText(prefs.getHomeGreeting());
        input.setSelectAllOnFocus(true);

        LinearLayout container = new LinearLayout(this);
        int pad = getResources().getDimensionPixelSize(R.dimen.space_lg);
        container.setPadding(pad, dp(12), pad, dp(4));
        container.addView(input);

        new AlertDialog.Builder(this, R.style.Theme_Focus_Dialog)
                .setTitle("Home Mantra")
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

    private void notifyOverlay() {
        FocusAccessibilityService service = FocusAccessibilityService.getInstance();
        if (service != null) {
            service.refreshOverlayState();
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private int resolveColor(int attrRes, int fallbackRes) {
        TypedValue tv = new TypedValue();
        if (getTheme().resolveAttribute(attrRes, tv, true)) {
            return tv.resourceId != 0 ? ContextCompat.getColor(this, tv.resourceId) : tv.data;
        }
        return ContextCompat.getColor(this, fallbackRes);
    }
}
