package com.example.focus.ui;

import android.Manifest;
import android.app.role.RoleManager;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.focus.MainActivity;
import com.example.focus.R;
import com.example.focus.automation.AutomationManager;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.UsageTrackerEngine;
import com.example.focus.service.FocusAccessibilityService;
import com.example.focus.util.NotificationHelper;
import com.example.focus.util.PermissionGateHelper;
import com.example.focus.util.ThemeHelper;

/**
 * Mandatory startup permission gate.
 * Users cannot dismiss this screen or enter Focus until all required permissions
 * (Default Home Launcher & Accessibility Service) are granted.
 * Optional permissions are listed below for convenience without blocking setup.
 */
public class PermissionGateActivity extends AppCompatActivity {

    private FocusPreferences prefs;
    private int colorBg;
    private int colorPrimary;
    private int colorSecondary;
    private int colorDivider;

    private TextView tvPill;
    private LinearLayout containerRows;
    private Button btnContinue;

    private final ActivityResultLauncher<String> notifPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> renderState());

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        ThemeHelper.applyTheme(this, prefs.isDarkMode());
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_permission_gate);

        colorBg = resolveColor(android.R.attr.colorBackground, R.color.theme_bg_dark);
        colorPrimary = resolveColor(android.R.attr.textColorPrimary, R.color.theme_text_dark);
        colorSecondary = resolveColor(android.R.attr.textColorSecondary, R.color.theme_subtext_dark);
        colorDivider = resolveColor(R.attr.focusDividerColor, R.color.theme_divider_dark);

        tvPill = findViewById(R.id.tv_gate_pill);
        containerRows = findViewById(R.id.container_gate_rows);
        btnContinue = findViewById(R.id.btn_gate_continue);

        // Keep wide/tablet screens centered consistently with PageLayoutHelper
        int screenWidthDp = getResources().getConfiguration().screenWidthDp;
        if (screenWidthDp >= 640) {
            float density = getResources().getDisplayMetrics().density;
            int maxWidthPx = Math.round(600f * density);
            int padH = Math.max(0, (Math.round(screenWidthDp * density) - maxWidthPx) / 2);
            View header = findViewById(R.id.gate_header);
            View content = findViewById(R.id.container_gate_content);
            int baseH = dimenPx(R.dimen.page_padding_h);
            header.setPadding(padH + baseH, header.getPaddingTop(), padH + baseH, header.getPaddingBottom());
            content.setPadding(padH + baseH, content.getPaddingTop(), padH + baseH, content.getPaddingBottom());
        }

        findViewById(R.id.btn_gate_app_info).setOnClickListener(v -> openAppDetailsSettings());

        btnContinue.setOnClickListener(v -> {
            if (!PermissionGateHelper.areAllRequiredGranted(this)) {
                Toast.makeText(this, "Grant all required permissions to continue", Toast.LENGTH_SHORT).show();
                renderState();
                return;
            }
            enterMainApp();
        });

        // Block Back while required permissions are missing so user cannot bypass the gate
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (PermissionGateHelper.areAllRequiredGranted(PermissionGateActivity.this)) {
                    enterMainApp();
                } else {
                    Toast.makeText(PermissionGateActivity.this,
                            "Grant required permissions to continue", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderState();
    }

    private void enterMainApp() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void renderState() {
        boolean pLauncher = PermissionGateHelper.isDefaultLauncher(this);
        boolean pAcc = PermissionGateHelper.isAccessibilityEnabled(this);
        boolean pUsage = UsageTrackerEngine.hasUsageAccessPermission(this);
        boolean pOverlay = PermissionGateHelper.hasOverlayPermission(this);
        boolean pNotifListener = NotificationHelper.hasNotificationListenerPermission(this);
        boolean pDnd = AutomationManager.hasDndPermission(this);
        boolean pBattery = PermissionGateHelper.isIgnoringBatteryOptimizations(this);
        boolean pPostNotif = NotificationHelper.hasPostNotificationsPermission(this);

        int reqDone = PermissionGateHelper.countGrantedRequired(pLauncher, pAcc);
        boolean readyToProceed = PermissionGateHelper.canProceed(pLauncher, pAcc);

        tvPill.setText("REQ " + reqDone + "/" + PermissionGateHelper.TOTAL_REQUIRED);
        btnContinue.setEnabled(readyToProceed);
        btnContinue.setAlpha(readyToProceed ? 1f : 0.45f);
        btnContinue.setText(PermissionGateHelper.getContinueButtonLabel(pLauncher, pAcc));

        containerRows.removeAllViews();

        addSectionLabel("REQUIRED (" + reqDone + "/" + PermissionGateHelper.TOTAL_REQUIRED + ")");
        addPermissionRow(
                "Default Home Launcher",
                pLauncher ? "Allowed · Focus is your home screen"
                        : "Required · Default apps → Home app → Focus",
                pLauncher,
                this::requestDefaultLauncher,
                true
        );
        addPermissionRow(
                "Accessibility Service",
                pAcc ? "Allowed · Blocking & pause active"
                        : "Required · Accessibility → Installed apps → Focus → Turn ON",
                pAcc,
                this::openAccessibilitySettings,
                false
        );

        addSectionLabel("OPTIONAL (RECOMMENDED)");
        addPermissionRow(
                "Usage Access",
                pUsage ? "Allowed · Screen time & limits active"
                        : "Optional · Usage access → Focus → Allow",
                pUsage,
                this::openUsageAccessSettings,
                true
        );
        addPermissionRow(
                "Display Over Other Apps",
                pOverlay ? "Allowed · Floating timer ready"
                        : "Optional · Appear on top → Focus → Allow",
                pOverlay,
                this::requestOverlayPermission,
                true
        );
        addPermissionRow(
                "Notification Access",
                pNotifListener ? "Allowed · Filter & batching ready"
                        : "Optional · Notification access → Focus → Allow",
                pNotifListener,
                () -> NotificationHelper.openNotificationListenerSettings(this),
                true
        );
        addPermissionRow(
                "Do Not Disturb Access",
                pDnd ? "Allowed · Silent hours ready"
                        : "Optional · Do Not Disturb access → Focus → Allow",
                pDnd,
                this::openDndSettings,
                true
        );
        addPermissionRow(
                "Unrestricted Battery",
                pBattery ? "Allowed · Runs smoothly in background"
                        : "Optional · Battery → Unrestricted",
                pBattery,
                this::requestBatteryUnrestricted,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        );
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            addPermissionRow(
                    "Notifications",
                    pPostNotif ? "Allowed · Habit & meeting reminders active"
                            : "Optional · Allow reminder notifications",
                    pPostNotif,
                    () -> notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS),
                    false
            );
        }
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
        containerRows.addView(tv);
    }

    private void addPermissionRow(String title,
                                  String detail,
                                  boolean granted,
                                  Runnable onClick,
                                  boolean addDivider) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_flat_row_press);
        int padV = dimenPx(R.dimen.space_md);
        row.setPadding(0, padV, 0, padV);
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> onClick.run());

        TextView tick = new TextView(this);
        tick.setGravity(Gravity.CENTER);
        tick.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tick.setText(granted ? "✓" : "");
        LinearLayout.LayoutParams tickLp = new LinearLayout.LayoutParams(dp(22), dp(22));
        tick.setLayoutParams(tickLp);
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(5));
        if (granted) {
            gd.setColor(colorPrimary);
            tick.setTextColor(colorBg);
        } else {
            gd.setColor(0x00000000);
            gd.setStroke(dp(1), colorSecondary);
        }
        tick.setBackground(gd);
        row.addView(tick);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        cLp.setMarginStart(dimenPx(R.dimen.space_md));
        col.setLayoutParams(cLp);

        TextView tTv = new TextView(this);
        tTv.setText(title);
        tTv.setTextColor(colorPrimary);
        tTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
        col.addView(tTv);

        TextView dTv = new TextView(this);
        dTv.setText(detail);
        dTv.setTextColor(granted ? colorPrimary : colorSecondary);
        dTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_caption));
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dLp.topMargin = dp(2);
        dTv.setLayoutParams(dLp);
        col.addView(dTv);
        row.addView(col);

        TextView action = new TextView(this);
        action.setText(granted ? "OK" : "Allow");
        action.setTextColor(granted ? colorSecondary : colorPrimary);
        action.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
        action.setPadding(dp(10), dp(4), 0, dp(4));
        row.addView(action);

        containerRows.addView(row);

        if (addDivider) {
            View div = new View(this);
            div.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dimenPx(R.dimen.divider_thickness)));
            div.setBackgroundColor(colorDivider);
            containerRows.addView(div);
        }
    }

    private void requestDefaultLauncher() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                RoleManager roleManager = getSystemService(RoleManager.class);
                if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    startActivity(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME));
                    return;
                }
            }
            Intent intent = new Intent(Settings.ACTION_HOME_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Open Settings → Default apps → Home app → Focus", Toast.LENGTH_LONG).show();
        }
    }

    private void openAccessibilitySettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            String component = getPackageName() + "/" + FocusAccessibilityService.class.getName();
            Bundle bundle = new Bundle();
            bundle.putString(":settings:fragment_args_key", component);
            intent.putExtra(":settings:fragment_args_key", component);
            intent.putExtra(":settings:show_fragment_args", bundle);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            Toast.makeText(this, "Accessibility → Installed apps → Focus → Turn ON", Toast.LENGTH_LONG).show();
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Open Settings → Accessibility → Focus", Toast.LENGTH_LONG).show();
        }
    }

    private void openUsageAccessSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                Intent exact = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS,
                        Uri.parse("package:" + getPackageName()));
                exact.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                Toast.makeText(this, "Turn ON Permit usage access for Focus", Toast.LENGTH_LONG).show();
                startActivity(exact);
                return;
            } catch (Exception ignored) {}
        }
        try {
            Intent fallback = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(fallback);
        } catch (Exception e) {
            Toast.makeText(this, "Open Settings → Usage access → Focus", Toast.LENGTH_LONG).show();
        }
    }

    private void requestOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
            } catch (Exception e) {
                Toast.makeText(this, "Open Settings → Display over other apps → Focus", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void openDndSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Open Settings → Do Not Disturb access → Focus", Toast.LENGTH_LONG).show();
        }
    }

    private void requestBatteryUnrestricted() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                intent.setData(Uri.parse("package:" + getPackageName()));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
            } catch (Exception e) {
                try {
                    Intent fallback = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
                    fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(fallback);
                } catch (Exception ignored) {}
            }
        }
    }

    private void openAppDetailsSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName()));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception ignored) {}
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
