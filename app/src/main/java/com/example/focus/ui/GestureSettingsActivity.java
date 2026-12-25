package com.example.focus.ui;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.focus.R;
import com.example.focus.data.FocusPreferences;
import com.example.focus.model.AppItem;
import com.example.focus.util.AppHelper;
import com.example.focus.util.GestureConfig;
import com.example.focus.util.ThemeHelper;

import java.util.List;

/**
 * Configures all 4 Home screen swipe gestures:
 * Swipe Up, Swipe Down, Left-to-Right, and Right-to-Left.
 */
public class GestureSettingsActivity extends AppCompatActivity {

    private static final String[] DIRECTIONS = {
            GestureConfig.DIR_UP,
            GestureConfig.DIR_DOWN,
            GestureConfig.DIR_RIGHT,
            GestureConfig.DIR_LEFT
    };

    private static final String[] DIRECTION_HINTS = {
            "↑",
            "↓",
            "→",
            "←"
    };

    private FocusPreferences prefs;
    private LinearLayout containerRows;
    private int primaryColor;
    private int secondaryColor;
    private int dividerColor;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        ThemeHelper.applyTheme(this, prefs.isDarkMode());
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_gesture_settings);

        primaryColor = resolveColor(android.R.attr.textColorPrimary, R.color.theme_text_dark);
        secondaryColor = resolveColor(android.R.attr.textColorSecondary, R.color.theme_subtext_dark);
        dividerColor = resolveColor(R.attr.focusDividerColor, R.color.theme_divider_dark);

        ImageView btnBack = findViewById(R.id.btn_gesture_back);
        btnBack.setColorFilter(primaryColor);
        btnBack.setOnClickListener(v -> finish());

        findViewById(R.id.btn_gesture_reset).setOnClickListener(v -> {
            prefs.resetGesturesToDefault();
            renderRows();
            Toast.makeText(this, "Gestures reset to defaults", Toast.LENGTH_SHORT).show();
        });

        containerRows = findViewById(R.id.container_gesture_rows);
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderRows();
    }

    private void renderRows() {
        containerRows.removeAllViews();
        int padV = getResources().getDimensionPixelSize(R.dimen.space_md);
        int padH = getResources().getDimensionPixelSize(R.dimen.space_xs);

        for (int i = 0; i < DIRECTIONS.length; i++) {
            final String dir = DIRECTIONS[i];
            String action = prefs.getGestureAction(dir);
            String pkg = prefs.getGesturePackage(dir);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(padH, padV, padH, padV);
            row.setClickable(true);
            row.setFocusable(true);
            TypedValue outVal = new TypedValue();
            getTheme().resolveAttribute(android.R.attr.selectableItemBackground, outVal, true);
            row.setBackgroundResource(outVal.resourceId);
            row.setOnClickListener(v -> showActionPicker(dir));

            TextView arrowBadge = new TextView(this);
            arrowBadge.setText(DIRECTION_HINTS[i]);
            arrowBadge.setTextColor(primaryColor);
            arrowBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            arrowBadge.setGravity(Gravity.CENTER);
            arrowBadge.setBackgroundResource(R.drawable.bg_time_pill_glass);
            int badgeSize = dp(42);
            arrowBadge.setLayoutParams(new LinearLayout.LayoutParams(badgeSize, badgeSize));
            row.addView(arrowBadge);

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            tLp.setMarginStart(getResources().getDimensionPixelSize(R.dimen.space_md));
            tLp.setMarginEnd(getResources().getDimensionPixelSize(R.dimen.space_xs));
            textCol.setLayoutParams(tLp);

            TextView titleTv = new TextView(this);
            titleTv.setText(GestureConfig.getDirectionTitle(dir));
            titleTv.setTextColor(primaryColor);
            titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            titleTv.getPaint().setFakeBoldText(true);
            textCol.addView(titleTv);

            TextView valueTv = new TextView(this);
            valueTv.setText(describeBinding(action, pkg));
            valueTv.setTextColor(secondaryColor);
            valueTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            textCol.addView(valueTv);
            row.addView(textCol);

            TextView chevron = new TextView(this);
            chevron.setText("›");
            chevron.setTextColor(secondaryColor);
            chevron.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
            row.addView(chevron);

            containerRows.addView(row);

            if (i < DIRECTIONS.length - 1) {
                View divider = new View(this);
                LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        getResources().getDimensionPixelSize(R.dimen.divider_thickness)
                );
                divider.setLayoutParams(dLp);
                divider.setBackgroundColor(dividerColor);
                containerRows.addView(divider);
            }
        }
    }

    private String describeBinding(String action, String pkg) {
        if (GestureConfig.ACTION_LAUNCH_APP.equals(action) && !TextUtils.isEmpty(pkg)) {
            return "App: " + resolveAppLabel(pkg);
        }
        return GestureConfig.getActionLabel(action);
    }

    private String resolveAppLabel(String pkg) {
        try {
            return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            return pkg;
        }
    }

    private void showActionPicker(String direction) {
        String current = prefs.getGestureAction(direction);
        String[] labels = GestureConfig.getAllActionLabels();
        int checked = 0;
        for (int i = 0; i < GestureConfig.ALL_ACTIONS.length; i++) {
            if (GestureConfig.ALL_ACTIONS[i].equals(current)) {
                checked = i;
                break;
            }
        }

        new AlertDialog.Builder(this, R.style.Theme_Focus_Dialog)
                .setTitle(GestureConfig.getDirectionTitle(direction))
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    String chosen = GestureConfig.ALL_ACTIONS[which];
                    dialog.dismiss();
                    if (GestureConfig.ACTION_LAUNCH_APP.equals(chosen)) {
                        showAppPicker(direction);
                    } else {
                        prefs.setGestureBinding(direction, chosen, null);
                        renderRows();
                        Toast.makeText(this, GestureConfig.getDirectionTitle(direction) + " updated", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showAppPicker(String direction) {
        List<AppItem> apps = AppHelper.getInstalledApps(this, prefs);
        if (apps.isEmpty()) {
            Toast.makeText(this, "No launchable apps found", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            labels[i] = apps.get(i).getDisplayLabel();
        }
        new AlertDialog.Builder(this, R.style.Theme_Focus_Dialog)
                .setTitle("Select App for " + GestureConfig.getDirectionTitle(direction))
                .setItems(labels, (d, which) -> {
                    AppItem app = apps.get(which);
                    prefs.setGestureBinding(direction, GestureConfig.ACTION_LAUNCH_APP, app.getPackageName());
                    renderRows();
                    Toast.makeText(this, GestureConfig.getDirectionTitle(direction) + " → " + app.getDisplayLabel(), Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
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
