package com.example.focus.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.focus.MainActivity;
import com.example.focus.R;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.AppSessionEngine;
import com.example.focus.engine.BehaviorInsightsEngine;
import com.example.focus.engine.PointsEngine;
import com.example.focus.service.FocusAccessibilityService;
import com.example.focus.ui.view.CircularCountdownView;
import com.example.focus.ui.view.GlassShimmerCardLayout;
import com.example.focus.util.AppHelper;
import com.example.focus.util.ThemeHelper;
import com.example.focus.util.WallpaperHelper;

public class MindfulDelayActivity extends AppCompatActivity {

    public static final String EXTRA_PACKAGE = "extra_target_package";
    public static final String EXTRA_LABEL = "extra_target_label";
    public static final String EXTRA_SECONDS = "extra_delay_seconds";
    public static final String EXTRA_ASK_TIME = "extra_ask_time";
    public static final String EXTRA_RETURN_HOME_ON_CANCEL = "extra_return_home_on_cancel";

    private FocusPreferences prefs;
    private boolean isDarkMode;
    private String targetPackage;
    private String targetLabel;
    private boolean askTime;
    private boolean returnHomeOnCancel;
    private int selectedMinutes = 5;
    private boolean countdownDone = false;

    private CountDownTimer countDownTimer;
    private GlassShimmerCardLayout shimmerCard;
    private CircularCountdownView progressRing;
    private TextView promptSubtitle;
    private Button btnProceed;
    private TextView chip2m, chip5m, chip10m, chip15m, chip30m, chip60m, chipCustom;
    private TextView chipTrigBored, chipTrigStressed, chipTrigAvoiding, chipTrigHabit, chipTrigNeed;
    private boolean triggerLogged = false;
    private int lastBreathStage = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = new FocusPreferences(this);
        isDarkMode = prefs.isDarkMode();
        ThemeHelper.applyTheme(this, isDarkMode);

        setContentView(R.layout.activity_mindful_delay);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                cancelAndExit();
            }
        });

        targetPackage = getIntent().getStringExtra(EXTRA_PACKAGE);
        targetLabel = getIntent().getStringExtra(EXTRA_LABEL);
        int delaySeconds = getIntent().getIntExtra(EXTRA_SECONDS, 5);
        askTime = getIntent().getBooleanExtra(EXTRA_ASK_TIME, prefs.isAppTimePromptEnabled());
        returnHomeOnCancel = getIntent().getBooleanExtra(EXTRA_RETURN_HOME_ON_CANCEL, false);

        shimmerCard = findViewById(R.id.card_mindful_pause);
        TextView labelView = findViewById(R.id.mindful_target_app);
        progressRing = findViewById(R.id.mindful_progress_ring);
        promptSubtitle = findViewById(R.id.mindful_prompt_subtitle);
        View timePromptSection = findViewById(R.id.time_prompt_section);
        TextView timeoutHint = findViewById(R.id.tv_timeout_behavior_hint);
        Button btnCancel = findViewById(R.id.btn_cancel_focus);
        btnProceed = findViewById(R.id.btn_proceed);

        labelView.setText(targetLabel != null ? targetLabel : targetPackage);
        progressRing.setDarkMode(isDarkMode);

        btnCancel.setOnClickListener(v -> cancelAndExit());

        // Optional 1-tap Trigger Check-In
        chipTrigBored = findViewById(R.id.chip_trig_bored);
        chipTrigStressed = findViewById(R.id.chip_trig_stressed);
        chipTrigAvoiding = findViewById(R.id.chip_trig_avoiding);
        chipTrigHabit = findViewById(R.id.chip_trig_habit);
        chipTrigNeed = findViewById(R.id.chip_trig_need);
        if (chipTrigBored != null) {
            chipTrigBored.setOnClickListener(v -> onTriggerPicked(chipTrigBored, BehaviorInsightsEngine.TRIGGER_BORED));
            chipTrigStressed.setOnClickListener(v -> onTriggerPicked(chipTrigStressed, BehaviorInsightsEngine.TRIGGER_STRESSED));
            chipTrigAvoiding.setOnClickListener(v -> onTriggerPicked(chipTrigAvoiding, BehaviorInsightsEngine.TRIGGER_AVOIDING));
            chipTrigHabit.setOnClickListener(v -> onTriggerPicked(chipTrigHabit, BehaviorInsightsEngine.TRIGGER_HABIT));
            chipTrigNeed.setOnClickListener(v -> onTriggerPicked(chipTrigNeed, BehaviorInsightsEngine.TRIGGER_NEED_IT));
        }

        // Time Selection Chips
        if (askTime) {
            timePromptSection.setVisibility(View.VISIBLE);
            chip2m = findViewById(R.id.chip_time_2m);
            chip5m = findViewById(R.id.chip_time_5m);
            chip10m = findViewById(R.id.chip_time_10m);
            chip15m = findViewById(R.id.chip_time_15m);
            chip30m = findViewById(R.id.chip_time_30m);
            chip60m = findViewById(R.id.chip_time_60m);
            chipCustom = findViewById(R.id.chip_time_custom);

            chip2m.setOnClickListener(v -> selectMinutes(2));
            chip5m.setOnClickListener(v -> selectMinutes(5));
            chip10m.setOnClickListener(v -> selectMinutes(10));
            chip15m.setOnClickListener(v -> selectMinutes(15));
            chip30m.setOnClickListener(v -> selectMinutes(30));
            chip60m.setOnClickListener(v -> selectMinutes(60));
            chipCustom.setOnClickListener(v -> showCustomMinutesDialog());

            String actionDesc = prefs.getTimeExpiredAction() == FocusPreferences.TIME_EXPIRED_ACTION_AUTO_CLOSE
                    ? "When time ends: Automatically close app"
                    : "When time ends: Ask to extend time";
            timeoutHint.setText(actionDesc);
            renderChips();
        } else {
            timePromptSection.setVisibility(View.GONE);
            selectedMinutes = 0;
        }

        // Countdown Ring
        if (delaySeconds <= 0) {
            progressRing.setProgress(0f);
            progressRing.setCenterText("✓");
            progressRing.setSubText("READY");
            enableProceedButton();
        } else {
            disableProceedButton(delaySeconds);
            final long totalMs = delaySeconds * 1000L;
            progressRing.setProgress(1f);
            progressRing.setCenterText(String.valueOf(delaySeconds));
            progressRing.setSubText("INHALE");
            lastBreathStage = 0;
            pulseHaptic(28L, 120);

            countDownTimer = new CountDownTimer(totalMs, 30L) {
                @Override
                public void onTick(long millisUntilFinished) {
                    float fraction = (float) millisUntilFinished / (float) totalMs;
                    float elapsedFrac = 1f - fraction;
                    int secs = Math.max(1, (int) Math.ceil(millisUntilFinished / 1000.0));
                    progressRing.setProgress(fraction);
                    progressRing.setCenterText(String.valueOf(secs));

                    int stage;
                    if (elapsedFrac < 0.42f) {
                        stage = 0;
                    } else if (elapsedFrac < 0.58f) {
                        stage = 1;
                    } else {
                        stage = 2;
                    }
                    if (stage != lastBreathStage) {
                        lastBreathStage = stage;
                        if (stage == 1) {
                            progressRing.setSubText("HOLD");
                            if (promptSubtitle != null) promptSubtitle.setText("Hold gently… ask yourself if you need this.");
                            pulseHaptic(18L, 90);
                        } else if (stage == 2) {
                            progressRing.setSubText("EXHALE");
                            if (promptSubtitle != null) promptSubtitle.setText("Exhale slowly… choose intentionally.");
                            pulseHaptic(24L, 110);
                        }
                    }
                }

                @Override
                public void onFinish() {
                    progressRing.setProgress(0f);
                    progressRing.setCenterText("0");
                    progressRing.setSubText("READY");
                    if (promptSubtitle != null) promptSubtitle.setText("Ready — proceed mindfully or return to focus.");
                    pulseHaptic(40L, 150);
                    enableProceedButton();
                }
            }.start();
        }

        btnProceed.setOnClickListener(v -> {
            if (!countdownDone) return;
            long now = System.currentTimeMillis();
            int sessionMinutes = askTime ? selectedMinutes : 0;
            AppSessionEngine.startSession(prefs, targetPackage, targetLabel, sessionMinutes, now);

            FocusAccessibilityService service = FocusAccessibilityService.getInstance();
            if (service != null) {
                service.onSessionUpdated(targetPackage);
            }

            AppHelper.launchPackage(MindfulDelayActivity.this, targetPackage);
            finish();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        WallpaperHelper.applyToActivity(this, prefs, true);
        if (shimmerCard != null) {
            shimmerCard.startShimmer();
        }
    }

    @Override
    protected void onPause() {
        if (shimmerCard != null) {
            shimmerCard.stopShimmer();
        }
        super.onPause();
    }

    private void onTriggerPicked(TextView selectedView, String trigger) {
        if (chipTrigBored != null) chipTrigBored.setSelected(selectedView == chipTrigBored);
        if (chipTrigStressed != null) chipTrigStressed.setSelected(selectedView == chipTrigStressed);
        if (chipTrigAvoiding != null) chipTrigAvoiding.setSelected(selectedView == chipTrigAvoiding);
        if (chipTrigHabit != null) chipTrigHabit.setSelected(selectedView == chipTrigHabit);
        if (chipTrigNeed != null) chipTrigNeed.setSelected(selectedView == chipTrigNeed);
        if (!triggerLogged) {
            triggerLogged = true;
            prefs.recordUrgeTrigger(targetPackage, trigger, System.currentTimeMillis());
        }
    }

    private void selectMinutes(int minutes) {
        selectedMinutes = Math.max(1, minutes);
        renderChips();
        if (countdownDone) {
            updateProceedLabel();
        }
    }

    private void renderChips() {
        if (!askTime) return;
        styleChip(chip2m, selectedMinutes == 2);
        styleChip(chip5m, selectedMinutes == 5);
        styleChip(chip10m, selectedMinutes == 10);
        styleChip(chip15m, selectedMinutes == 15);
        styleChip(chip30m, selectedMinutes == 30);
        styleChip(chip60m, selectedMinutes == 60);

        boolean isPreset = selectedMinutes == 2 || selectedMinutes == 5 || selectedMinutes == 10
                || selectedMinutes == 15 || selectedMinutes == 30 || selectedMinutes == 60;
        chipCustom.setText(isPreset ? "Custom Minutes" : "Custom: " + selectedMinutes + "m");
        styleChip(chipCustom, !isPreset);
    }

    private void styleChip(TextView chip, boolean selected) {
        if (chip == null) return;
        chip.setSelected(selected);
    }

    private void showCustomMinutesDialog() {
        int padH = getResources().getDimensionPixelSize(R.dimen.space_lg);
        int padTop = getResources().getDimensionPixelSize(R.dimen.space_sm);
        int padBottom = getResources().getDimensionPixelSize(R.dimen.space_xs);

        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setHint("Minutes (1 – 240)");
        input.setText(String.valueOf(selectedMinutes));
        input.setSelectAllOnFocus(true);

        LinearLayout container = new LinearLayout(this);
        container.setPadding(padH, padTop, padH, padBottom);
        container.addView(input);

        new AlertDialog.Builder(this, R.style.Theme_Focus_Dialog)
                .setTitle("Custom App Time")
                .setMessage("How many minutes do you want to spend?")
                .setView(container)
                .setPositiveButton("Set", (d, w) -> {
                    String raw = input.getText().toString().trim();
                    try {
                        int mins = Integer.parseInt(raw);
                        if (mins <= 0 || mins > 240) {
                            Toast.makeText(this, "Enter 1 to 240 minutes", Toast.LENGTH_SHORT).show();
                            return;
                        }
                        selectMinutes(mins);
                    } catch (Exception e) {
                        Toast.makeText(this, "Enter a valid number", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void disableProceedButton(int delaySeconds) {
        countdownDone = false;
        btnProceed.setEnabled(false);
        btnProceed.setText("Pause (" + delaySeconds + "s)...");
    }

    private void enableProceedButton() {
        countdownDone = true;
        btnProceed.setEnabled(true);
        updateProceedLabel();
    }

    private void updateProceedLabel() {
        if (askTime && selectedMinutes > 0) {
            btnProceed.setText("Open App (" + selectedMinutes + "m)");
        } else {
            btnProceed.setText("Open App");
        }
    }

    private void pulseHaptic(long durationMs, int amplitude) {
        if (prefs == null || !prefs.isHapticBreathingEnabled()) return;
        try {
            Vibrator vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator == null || !vibrator.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude));
            } else {
                vibrator.vibrate(durationMs);
            }
        } catch (Exception ignored) {}
    }

    private void cancelAndExit() {
        int earned = PointsEngine.awardUrgeCanceled(prefs);
        if (earned > 0) {
            Toast.makeText(this, "+" + earned + " pts · Stayed focused", Toast.LENGTH_SHORT).show();
        }
        if (returnHomeOnCancel) {
            Intent home = new Intent(this, MainActivity.class);
            home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(home);
        }
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (shimmerCard != null) {
            shimmerCard.stopShimmer();
        }
        if (countDownTimer != null) {
            countDownTimer.cancel();
        }
    }
}
