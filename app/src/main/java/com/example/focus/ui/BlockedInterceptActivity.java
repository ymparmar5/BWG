package com.example.focus.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import com.example.focus.MainActivity;
import com.example.focus.R;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.AppSessionEngine;
import com.example.focus.engine.BehaviorInsightsEngine;
import com.example.focus.engine.FocusQuoteProvider;
import com.example.focus.engine.UsageTrackerEngine;
import com.example.focus.model.FocusQuote;
import com.example.focus.service.FocusAccessibilityService;
import com.example.focus.util.AppHelper;
import com.example.focus.util.ThemeHelper;

public class BlockedInterceptActivity extends AppCompatActivity {

    public static final String EXTRA_APP_LABEL = "extra_blocked_app_label";
    public static final String EXTRA_TITLE = "extra_blocked_title";
    public static final String EXTRA_DETAIL = "extra_blocked_detail";
    public static final String EXTRA_USAGE_TODAY = "extra_blocked_usage_today";
    public static final String EXTRA_UNLOCK_TIME = "extra_blocked_unlock_time";
    public static final String EXTRA_IS_MINDFUL_ALERT = "extra_is_mindful_alert";
    public static final String EXTRA_IS_TIME_EXPIRED = "extra_is_time_expired";
    public static final String EXTRA_TARGET_PACKAGE = "extra_blocked_target_package";
    public static final String EXTRA_UNLOCK_AT_WALL_MS = "extra_unlock_at_wall_ms";

    private FocusPreferences prefs;
    private boolean isDarkMode;
    private String targetPackage;
    private String appLabel;
    private boolean isTimeExpired;
    private long unlockAtWallMs = 0L;
    private final Handler countdownHandler = new Handler(Looper.getMainLooper());
    private Runnable countdownRunnable;

    private TextView tvUnlockCountdown;
    private TextView tvIfThenLabel;
    private TextView tvIfThenText;
    private TextView tvQuoteCategory;
    private TextView tvQuoteText;
    private TextView tvQuoteAuthor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = new FocusPreferences(this);
        isDarkMode = prefs.isDarkMode();
        ThemeHelper.applyTheme(this, isDarkMode);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                            | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            );
        }

        setContentView(R.layout.activity_blocked_intercept);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (isTimeExpired) {
                    AppSessionEngine.clearSession(prefs);
                }
                returnHome();
            }
        });
        bindIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        bindIntent(intent);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable makeBorderedBox(int bgColor, int strokeColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(bgColor);
        gd.setCornerRadius(dp(8));
        gd.setStroke(dp(1), strokeColor);
        return gd;
    }

    private void bindIntent(Intent intent) {
        if (intent == null) return;

        appLabel = intent.getStringExtra(EXTRA_APP_LABEL);
        String title = intent.getStringExtra(EXTRA_TITLE);
        String detail = intent.getStringExtra(EXTRA_DETAIL);
        String usageToday = intent.getStringExtra(EXTRA_USAGE_TODAY);
        String unlockTime = intent.getStringExtra(EXTRA_UNLOCK_TIME);
        boolean isMindfulAlert = intent.getBooleanExtra(EXTRA_IS_MINDFUL_ALERT, false);
        isTimeExpired = intent.getBooleanExtra(EXTRA_IS_TIME_EXPIRED, false);
        targetPackage = intent.getStringExtra(EXTRA_TARGET_PACKAGE);
        unlockAtWallMs = intent.getLongExtra(EXTRA_UNLOCK_AT_WALL_MS, 0L);

        TextView labelView = findViewById(R.id.blocked_app_label);
        TextView titleView = findViewById(R.id.blocked_title);
        TextView detailView = findViewById(R.id.blocked_detail);
        TextView usageView = findViewById(R.id.blocked_usage_today);
        tvUnlockCountdown = findViewById(R.id.blocked_unlock_countdown);
        TextView unlockView = findViewById(R.id.blocked_unlock_time);
        View ifThenCard = findViewById(R.id.card_if_then_plan);
        tvIfThenLabel = findViewById(R.id.tv_if_then_label);
        tvIfThenText = findViewById(R.id.tv_if_then_text);
        View quoteCard = findViewById(R.id.card_blocked_quote);
        tvQuoteCategory = findViewById(R.id.tv_quote_category);
        tvQuoteText = findViewById(R.id.tv_quote_text);
        tvQuoteAuthor = findViewById(R.id.tv_quote_author);
        View extendContainer = findViewById(R.id.extend_container);
        Button btnRedirectTask = findViewById(R.id.btn_redirect_task);
        Button btnEmergencyExit = findViewById(R.id.btn_emergency_exit);
        Button btnSecondary = findViewById(R.id.btn_secondary_action);
        Button btnHome = findViewById(R.id.btn_return_home);

        if (!TextUtils.isEmpty(appLabel)) labelView.setText(appLabel);
        if (!TextUtils.isEmpty(title)) titleView.setText(title);
        if (!TextUtils.isEmpty(detail)) detailView.setText(detail);

        if (!TextUtils.isEmpty(usageToday)) {
            usageView.setVisibility(View.VISIBLE);
            usageView.setText(usageToday);
        } else {
            usageView.setVisibility(View.GONE);
        }

        if (!TextUtils.isEmpty(unlockTime)) {
            unlockView.setVisibility(View.VISIBLE);
            unlockView.setText(unlockTime);
        } else {
            unlockView.setVisibility(View.GONE);
        }

        stopUnlockCountdown();
        if (!isTimeExpired && !isMindfulAlert && tvUnlockCountdown != null) {
            int pillBg = isDarkMode ? 0xFF181818 : 0xFFEFEFEF;
            int pillStroke = isDarkMode ? 0xFF3A3A3A : 0xFFCCCCCC;
            tvUnlockCountdown.setBackground(makeBorderedBox(pillBg, pillStroke));
            tvUnlockCountdown.setTextColor(isDarkMode ? Color.WHITE : 0xFF111111);
            if (unlockAtWallMs > 0L) {
                tvUnlockCountdown.setVisibility(View.VISIBLE);
                startUnlockCountdown();
            } else {
                tvUnlockCountdown.setVisibility(View.VISIBLE);
                tvUnlockCountdown.setText("Manual block · no auto-unlock timer");
            }
        } else if (tvUnlockCountdown != null) {
            tvUnlockCountdown.setVisibility(View.GONE);
        }

        // Monochrome If-Then Card (shown first) + Optional Quote Card
        int quoteBg = isDarkMode ? 0xFF0E0E0E : 0xFFF7F7F7;
        int borderCol = isDarkMode ? 0xFF2E2E2E : 0xFFD9D9D9;
        int textPrimary = isDarkMode ? Color.WHITE : 0xFF111111;
        int textSecondary = isDarkMode ? 0xFFAAAAAA : 0xFF555555;

        if (ifThenCard != null && tvIfThenLabel != null && tvIfThenText != null) {
            ifThenCard.setBackground(makeBorderedBox(quoteBg, textPrimary));
            tvIfThenLabel.setTextColor(textSecondary);
            tvIfThenText.setTextColor(textPrimary);
            renderIfThenCard();
            ifThenCard.setOnClickListener(v -> showEditIfThenDialog());
        }

        quoteCard.setBackground(makeBorderedBox(quoteBg, borderCol));
        tvQuoteCategory.setTextColor(textSecondary);
        tvQuoteText.setTextColor(textPrimary);
        tvQuoteAuthor.setTextColor(textSecondary);

        renderQuote(FocusQuoteProvider.getNextQuote(prefs));
        quoteCard.setOnClickListener(v -> renderQuote(FocusQuoteProvider.getNextSequentialQuote(prefs)));

        // Button colors based on dark/light mode
        int primaryBg = isDarkMode ? Color.WHITE : Color.BLACK;
        int primaryText = isDarkMode ? Color.BLACK : Color.WHITE;
        int secondaryBg = isDarkMode ? 0xFF222222 : 0xFFEAEAEA;
        int secondaryText = isDarkMode ? Color.WHITE : Color.BLACK;

        btnHome.setBackgroundTintList(ColorStateList.valueOf(primaryBg));
        btnHome.setTextColor(primaryText);

        btnSecondary.setBackgroundTintList(ColorStateList.valueOf(secondaryBg));
        btnSecondary.setTextColor(secondaryText);

        if (btnRedirectTask != null) {
            btnRedirectTask.setBackgroundTintList(ColorStateList.valueOf(secondaryBg));
            btnRedirectTask.setTextColor(secondaryText);
            btnRedirectTask.setOnClickListener(v -> {
                if (isTimeExpired) {
                    AppSessionEngine.clearSession(prefs);
                }
                Intent tasks = new Intent(this, FocusTasksActivity.class);
                tasks.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(tasks);
                finish();
            });
        }

        // Never offer Emergency Exit on always-on 18+ safety blocks
        boolean isAdultBlock = "Always-On 18+ Protection".equals(unlockTime)
                || "Safe Browsing Protection".equals(appLabel);
        if (btnEmergencyExit != null) {
            if (isAdultBlock) {
                btnEmergencyExit.setVisibility(View.GONE);
            } else {
                btnEmergencyExit.setVisibility(View.VISIBLE);
                btnEmergencyExit.setBackgroundTintList(ColorStateList.valueOf(secondaryBg));
                btnEmergencyExit.setTextColor(isDarkMode ? 0xFFE6C2C7 : 0xFF552222);
                btnEmergencyExit.setOnClickListener(v -> showEmergencyExitDialog());
            }
        }

        if (isTimeExpired && !TextUtils.isEmpty(targetPackage)) {
            extendContainer.setVisibility(View.VISIBLE);
            int[] btnIds = {R.id.btn_extend_2m, R.id.btn_extend_5m, R.id.btn_extend_10m, R.id.btn_extend_custom};
            for (int id : btnIds) {
                TextView tv = findViewById(id);
                tv.setBackground(makeBorderedBox(secondaryBg, borderCol));
                tv.setTextColor(textPrimary);
            }
            findViewById(R.id.btn_extend_2m).setOnClickListener(v -> extendAndReopen(2));
            findViewById(R.id.btn_extend_5m).setOnClickListener(v -> extendAndReopen(5));
            findViewById(R.id.btn_extend_10m).setOnClickListener(v -> extendAndReopen(10));
            findViewById(R.id.btn_extend_custom).setOnClickListener(v -> showCustomExtendDialog());

            btnHome.setText("Close App (Return Home)");
            btnSecondary.setVisibility(View.VISIBLE);
            btnSecondary.setText("Lock Screen");
            btnSecondary.setOnClickListener(v -> {
                AppSessionEngine.clearSession(prefs);
                FocusAccessibilityService service = FocusAccessibilityService.getInstance();
                if (service != null) {
                    service.lockScreenDevice();
                }
                returnHome();
            });
            btnHome.setOnClickListener(v -> {
                AppSessionEngine.clearSession(prefs);
                returnHome();
            });
        } else if (isMindfulAlert) {
            extendContainer.setVisibility(View.GONE);
            btnHome.setText("Take a Break (Return Home)");
            btnSecondary.setVisibility(View.VISIBLE);
            btnSecondary.setText("Lock Screen");
            btnSecondary.setOnClickListener(v -> {
                FocusAccessibilityService service = FocusAccessibilityService.getInstance();
                if (service != null) {
                    service.lockScreenDevice();
                }
                finish();
            });
            btnHome.setOnClickListener(v -> returnHome());
        } else {
            extendContainer.setVisibility(View.GONE);
            btnHome.setText("Return Home");
            btnSecondary.setVisibility(View.VISIBLE);
            btnSecondary.setText("Lock Screen");
            btnSecondary.setOnClickListener(v -> {
                FocusAccessibilityService service = FocusAccessibilityService.getInstance();
                if (service != null) {
                    service.lockScreenDevice();
                }
                returnHome();
            });
            btnHome.setOnClickListener(v -> returnHome());
        }
    }

    private void renderQuote(FocusQuote quote) {
        if (quote == null) return;
        tvQuoteCategory.setText(quote.getCategory() + "  ·  TAP FOR NEXT");
        tvQuoteText.setText("\u201C" + quote.getText() + "\u201D");
        tvQuoteAuthor.setText(quote.getAttribution());
    }

    private void renderIfThenCard() {
        if (tvIfThenLabel == null || tvIfThenText == null) return;
        String appPlan = prefs.getIfThenPlanForPackage(targetPackage);
        String resolved = prefs.resolveIfThenPlan(targetPackage);
        if (!resolved.isEmpty()) {
            tvIfThenLabel.setText(!appPlan.isEmpty()
                    ? "IF–THEN PLAN (" + (appLabel != null ? appLabel.toUpperCase() : "APP") + ")  ·  TAP TO EDIT"
                    : "YOUR IF–THEN PLAN  ·  TAP TO EDIT");
            tvIfThenText.setText(resolved);
        } else {
            tvIfThenLabel.setText("SET AN IF–THEN PLAN  ·  TAP TO ADD");
            tvIfThenText.setText(BehaviorInsightsEngine.DEFAULT_IF_THEN_HINT);
        }
    }

    private void showEditIfThenDialog() {
        int dialogTheme = isDarkMode
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
        EditText input = new EditText(this);
        input.setHint("If I open this app -> I will...");
        String current = !TextUtils.isEmpty(targetPackage)
                ? prefs.getIfThenPlanForPackage(targetPackage)
                : prefs.getGlobalIfThenPlan();
        if (current.isEmpty()) current = prefs.getGlobalIfThenPlan();
        input.setText(current);
        input.setTextColor(isDarkMode ? Color.WHITE : 0xFF111111);
        input.setHintTextColor(0xFF888888);

        LinearLayout container = new LinearLayout(this);
        container.setPadding(dp(20), dp(12), dp(20), dp(4));
        container.addView(input);

        new AlertDialog.Builder(this, dialogTheme)
                .setTitle("If–Then Replacement Plan")
                .setMessage("Save one concrete action to do instead of scrolling.")
                .setView(container)
                .setPositiveButton("Save", (d, w) -> {
                    String val = input.getText() != null ? input.getText().toString().trim() : "";
                    if (!TextUtils.isEmpty(targetPackage)) {
                        prefs.setIfThenPlanForPackage(targetPackage, val);
                    } else {
                        prefs.setGlobalIfThenPlan(val);
                    }
                    renderIfThenCard();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showEmergencyExitDialog() {
        int dialogTheme = isDarkMode
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
        String[] options = {"Pause for 5 minutes", "Pause for 10 minutes", "Pause for 15 minutes"};
        int[] minutes = {5, 10, 15};

        new AlertDialog.Builder(this, dialogTheme)
                .setTitle("Emergency Exit")
                .setItems(options, (d, which) -> {
                    int mins = minutes[which];
                    String[] reasons = {"Work", "Call", "OTP", "Slipped", "Skip tag"};
                    new AlertDialog.Builder(this, dialogTheme)
                            .setTitle("Quick reason (optional)")
                            .setItems(reasons, (d2, rIdx) -> {
                                if (rIdx < 4) {
                                    prefs.recordEmergencyExitReason(mins, reasons[rIdx], System.currentTimeMillis());
                                }
                                finishEmergencyExit(mins);
                            })
                            .setOnCancelListener(c -> finishEmergencyExit(mins))
                            .show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void finishEmergencyExit(int mins) {
        prefs.startEmergencyExit(mins);
        AppSessionEngine.clearSession(prefs);
        FocusAccessibilityService svc = FocusAccessibilityService.getInstance();
        if (svc != null) {
            svc.refreshOverlayState();
        }
        Toast.makeText(this, "Focus paused for " + mins + "m (auto-resumes; 18+ stays ON)", Toast.LENGTH_LONG).show();
        if (!TextUtils.isEmpty(targetPackage)) {
            AppHelper.launchPackage(this, targetPackage);
            finish();
        } else {
            returnHome();
        }
    }

    private void extendAndReopen(int addMinutes) {
        long now = System.currentTimeMillis();
        AppSessionEngine.extendActiveSession(prefs, targetPackage, appLabel, addMinutes, now);
        FocusAccessibilityService service = FocusAccessibilityService.getInstance();
        if (service != null) {
            service.onSessionUpdated(targetPackage);
        }
        Toast.makeText(this, "Extended by " + addMinutes + " min", Toast.LENGTH_SHORT).show();
        AppHelper.launchPackage(this, targetPackage);
        finish();
    }

    private void showCustomExtendDialog() {
        int dialogTheme = isDarkMode
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;

        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setHint("Minutes (e.g. 15)");
        input.setTextColor(isDarkMode ? Color.WHITE : 0xFF111111);
        input.setHintTextColor(0xFF888888);

        LinearLayout container = new LinearLayout(this);
        container.setPadding(dp(20), dp(12), dp(20), dp(4));
        container.addView(input);

        new AlertDialog.Builder(this, dialogTheme)
                .setTitle("Extend Time")
                .setMessage("How many extra minutes for " + (appLabel != null ? appLabel : targetPackage) + "?")
                .setView(container)
                .setPositiveButton("Extend", (d, w) -> {
                    String raw = input.getText().toString().trim();
                    try {
                        int mins = Integer.parseInt(raw);
                        if (mins <= 0 || mins > 240) {
                            Toast.makeText(this, "Enter 1 to 240 minutes", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        extendAndReopen(mins);
                    } catch (Exception e) {
                        Toast.makeText(this, "Enter a valid number", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void returnHome() {
        Intent homeIntent = new Intent(this, MainActivity.class);
        homeIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(homeIntent);
        finish();
    }

    private void startUnlockCountdown() {
        stopUnlockCountdown();
        countdownRunnable = new Runnable() {
            @Override
            public void run() {
                if (tvUnlockCountdown == null) return;
                long remaining = unlockAtWallMs - System.currentTimeMillis();
                if (remaining <= 0L) {
                    tvUnlockCountdown.setText("Unlocked now — you may open the app");
                    return;
                }
                tvUnlockCountdown.setText("Unlocks in " + UsageTrackerEngine.formatCountdown(remaining));
                countdownHandler.postDelayed(this, 1000L);
            }
        };
        countdownRunnable.run();
    }

    private void stopUnlockCountdown() {
        if (countdownRunnable != null) {
            countdownHandler.removeCallbacks(countdownRunnable);
            countdownRunnable = null;
        }
    }

    @Override
    protected void onDestroy() {
        stopUnlockCountdown();
        super.onDestroy();
    }
}
