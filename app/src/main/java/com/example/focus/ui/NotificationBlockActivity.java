package com.example.focus.ui;

import android.Manifest;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

import com.example.focus.R;
import com.example.focus.automation.NotificationBatchManager;
import com.example.focus.data.FocusPreferences;
import com.example.focus.model.AppItem;
import com.example.focus.model.NotificationDigestItem;
import com.example.focus.util.AppHelper;
import com.example.focus.util.NotificationHelper;
import com.example.focus.util.ThemeHelper;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class NotificationBlockActivity extends AppCompatActivity {

    private FocusPreferences prefs;
    private boolean isDarkMode;
    private int colorBg;
    private int colorPrimary;
    private int colorMuted;
    private int colorDivider;

    private View bannerAccess;
    private View bannerPostNotif;
    private SwitchCompat switchEnabled;
    private TextView btnBlocklist;
    private TextView btnAllowlist;
    private TextView btnDeliverySilent;
    private TextView btnDeliveryDismiss;
    private TextView tvDeliveryDesc;
    private SwitchCompat switchBatch;
    private TextView tvBatchStatus;
    private TextView tvModeDesc;
    private TextView tvSelectedCount;
    private LinearLayout containerDigest;
    private TextView tvEmptyDigest;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        isDarkMode = prefs.isDarkMode();
        ThemeHelper.applyTheme(this, isDarkMode);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notification_block);

        colorBg = isDarkMode ? Color.BLACK : Color.WHITE;
        colorPrimary = isDarkMode ? Color.WHITE : 0xFF111111;
        colorMuted = isDarkMode ? 0xFF999999 : 0xFF666666;
        colorDivider = isDarkMode ? 0xFF2E2E2E : 0xFFDCDCDC;

        ImageView btnBack = findViewById(R.id.btn_notif_back);
        btnBack.setColorFilter(colorPrimary);
        btnBack.setOnClickListener(v -> finish());

        ImageView headerIcon = findViewById(R.id.icon_notif_header);
        headerIcon.setColorFilter(colorPrimary);

        bannerAccess = findViewById(R.id.banner_notif_access);
        bannerAccess.setBackground(makeBorderedBox());
        bannerAccess.setOnClickListener(v -> NotificationHelper.openNotificationListenerSettings(this));

        bannerPostNotif = findViewById(R.id.banner_post_notif_perm);
        bannerPostNotif.setBackground(makeBorderedBox());
        bannerPostNotif.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 4201);
            }
        });

        findViewById(R.id.card_notif_controls).setBackground(makeBorderedBox());

        switchEnabled = findViewById(R.id.switch_notif_enabled);
        switchEnabled.setChecked(prefs.isNotificationFilterEnabled());
        switchEnabled.setOnCheckedChangeListener((b, checked) -> {
            prefs.setNotificationFilterEnabled(checked);
            NotificationBatchManager.scheduleNextBatch(this);
            renderBatchStatus();
        });

        btnBlocklist = findViewById(R.id.btn_mode_blocklist);
        btnAllowlist = findViewById(R.id.btn_mode_allowlist);
        btnDeliverySilent = findViewById(R.id.btn_delivery_silent);
        btnDeliveryDismiss = findViewById(R.id.btn_delivery_dismiss);
        tvDeliveryDesc = findViewById(R.id.tv_notif_delivery_desc);
        switchBatch = findViewById(R.id.switch_notif_batch);
        tvBatchStatus = findViewById(R.id.tv_notif_batch_status);
        TextView btnEditBatch = findViewById(R.id.btn_edit_batch_times);
        TextView btnDeliverNow = findViewById(R.id.btn_deliver_batch_now);
        btnEditBatch.setBackground(makeBorderedBox());
        btnDeliverNow.setBackground(makeBorderedBox());
        switchBatch.setChecked(prefs.isNotifBatchEnabled());
        switchBatch.setOnCheckedChangeListener((b, checked) -> {
            if (checked && !prefs.isNotificationFilterEnabled()) {
                prefs.setNotificationFilterEnabled(true);
                switchEnabled.setChecked(true);
                Toast.makeText(this, "Enabled Notification Blocker for Batch Delivery", Toast.LENGTH_SHORT).show();
            }
            prefs.setNotifBatchEnabled(checked);
            NotificationHelper.ensureBatchChannel(this);
            NotificationBatchManager.scheduleNextBatch(this);
            renderBatchStatus();
        });
        btnEditBatch.setOnClickListener(v -> showEditBatchTimesDialog());
        btnDeliverNow.setOnClickListener(v -> {
            int sent = NotificationBatchManager.deliverNow(this);
            renderBatchStatus();
            Toast.makeText(this, sent > 0 ? "Delivered " + sent + " queued alerts" : "Queue is empty", Toast.LENGTH_SHORT).show();
        });
        tvModeDesc = findViewById(R.id.tv_notif_mode_desc);
        tvSelectedCount = findViewById(R.id.tv_notif_selected_count);

        btnBlocklist.setOnClickListener(v -> {
            prefs.setNotificationFilterMode(FocusPreferences.NOTIF_MODE_BLOCKLIST);
            renderMode();
        });
        btnAllowlist.setOnClickListener(v -> {
            prefs.setNotificationFilterMode(FocusPreferences.NOTIF_MODE_STRICT_ALLOWLIST);
            renderMode();
        });
        btnDeliverySilent.setOnClickListener(v -> {
            prefs.setNotificationDeliveryMode(FocusPreferences.NOTIF_DELIVERY_SILENT_SHADE);
            NotificationHelper.ensureSilentChannel(this);
            renderDeliveryMode();
            updatePostNotifBanner();
        });
        btnDeliveryDismiss.setOnClickListener(v -> {
            prefs.setNotificationDeliveryMode(FocusPreferences.NOTIF_DELIVERY_DISMISS_ONLY);
            renderDeliveryMode();
            updatePostNotifBanner();
        });

        TextView btnSelectApps = findViewById(R.id.btn_select_notif_apps);
        btnSelectApps.setBackground(makeBorderedBox());
        btnSelectApps.setOnClickListener(v -> showSelectAppsDialog());

        findViewById(R.id.btn_clear_digest).setOnClickListener(v -> {
            prefs.clearDigest();
            renderDigest();
            Toast.makeText(this, "Dismissed log cleared", Toast.LENGTH_SHORT).show();
        });

        containerDigest = findViewById(R.id.container_digest_log);
        tvEmptyDigest = findViewById(R.id.tv_empty_digest);
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean hasAccess = NotificationHelper.hasNotificationListenerPermission(this);
        bannerAccess.setVisibility(hasAccess ? View.GONE : View.VISIBLE);
        switchEnabled.setChecked(prefs.isNotificationFilterEnabled());
        renderMode();
        renderDeliveryMode();
        renderBatchStatus();
        updatePostNotifBanner();
        renderDigest();
    }

    private void updatePostNotifBanner() {
        boolean needPerm = prefs.getNotificationDeliveryMode() == FocusPreferences.NOTIF_DELIVERY_SILENT_SHADE
                && !NotificationHelper.hasPostNotificationsPermission(this);
        bannerPostNotif.setVisibility(needPerm ? View.VISIBLE : View.GONE);
    }

    private void renderBatchStatus() {
        if (tvBatchStatus == null) return;
        int queued = prefs.getBatchedNotificationCount();
        String status;
        if (!prefs.isNotifBatchEnabled()) {
            status = "Off";
        } else if (!prefs.isNotificationFilterEnabled()) {
            status = "Inactive (turn on Notification Blocker)";
        } else {
            status = "On";
        }
        tvBatchStatus.setText(status + " · Windows: " + prefs.getNotifBatchTimes()
                + (queued > 0 ? " · " + queued + " waiting" : ""));
    }

    private void showEditBatchTimesDialog() {
        EditText input = new EditText(this);
        input.setHint("12:30,17:30,20:30");
        input.setText(prefs.getNotifBatchTimes());
        input.setTextColor(colorPrimary);
        input.setHintTextColor(colorMuted);

        LinearLayout container = new LinearLayout(this);
        container.setPadding(dp(20), dp(12), dp(20), dp(4));
        container.addView(input);

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Batch Delivery Times (24h)")
                .setMessage("Comma-separated times (up to 6 windows).")
                .setView(container)
                .setPositiveButton("Save", (d, w) -> {
                    String raw = input.getText() != null ? input.getText().toString() : "";
                    prefs.setNotifBatchTimes(raw);
                    NotificationBatchManager.scheduleNextBatch(this);
                    renderBatchStatus();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void renderDeliveryMode() {
        boolean silentInShade = prefs.getNotificationDeliveryMode() == FocusPreferences.NOTIF_DELIVERY_SILENT_SHADE;
        if (silentInShade) {
            btnDeliverySilent.setBackground(makeFilledButton());
            btnDeliverySilent.setTextColor(colorBg);
            btnDeliveryDismiss.setBackground(makeBorderedBox());
            btnDeliveryDismiss.setTextColor(colorMuted);
            tvDeliveryDesc.setText("Hidden from screen pop-ups & status bar icon. Visible when you pull down Notifications.");
        } else {
            btnDeliveryDismiss.setBackground(makeFilledButton());
            btnDeliveryDismiss.setTextColor(colorBg);
            btnDeliverySilent.setBackground(makeBorderedBox());
            btnDeliverySilent.setTextColor(colorMuted);
            tvDeliveryDesc.setText("Dismissed completely from the system shade and saved only in the log below.");
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 4201) {
            NotificationHelper.ensureSilentChannel(this);
            updatePostNotifBanner();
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

    private GradientDrawable makeFilledButton() {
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

    private void renderMode() {
        boolean isBlocklist = prefs.getNotificationFilterMode() == FocusPreferences.NOTIF_MODE_BLOCKLIST;
        if (isBlocklist) {
            btnBlocklist.setBackground(makeFilledButton());
            btnBlocklist.setTextColor(colorBg);
            btnAllowlist.setBackground(makeBorderedBox());
            btnAllowlist.setTextColor(colorMuted);
            tvModeDesc.setText("Blocks notifications only from the apps you select below.");
            int count = prefs.getBlockedNotificationPackages().size();
            tvSelectedCount.setText(count + " app(s) silenced");
        } else {
            btnAllowlist.setBackground(makeFilledButton());
            btnAllowlist.setTextColor(colorBg);
            btnBlocklist.setBackground(makeBorderedBox());
            btnBlocklist.setTextColor(colorMuted);
            tvModeDesc.setText("Blocks all apps except the ones you allow below (calls & alarms stay allowed).");
            int count = prefs.getAllowedNotificationPackages().size();
            tvSelectedCount.setText(count + " app(s) allowed");
        }
    }

    private void showSelectAppsDialog() {
        List<AppItem> apps = AppHelper.getInstalledApps(this, prefs);
        boolean isBlocklist = prefs.getNotificationFilterMode() == FocusPreferences.NOTIF_MODE_BLOCKLIST;
        Set<String> current = isBlocklist
                ? prefs.getBlockedNotificationPackages()
                : prefs.getAllowedNotificationPackages();

        String[] labels = new String[apps.size()];
        boolean[] checked = new boolean[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            AppItem app = apps.get(i);
            labels[i] = app.getDisplayLabel();
            checked[i] = current.contains(app.getPackageName());
        }

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle(isBlocklist ? "Select Apps to Silence" : "Select Apps to Allow")
                .setMultiChoiceItems(labels, checked, (dialog, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton("Save", (dialog, which) -> {
                    Set<String> next = new HashSet<>();
                    for (int i = 0; i < apps.size(); i++) {
                        if (checked[i]) {
                            next.add(apps.get(i).getPackageName());
                        }
                    }
                    if (isBlocklist) {
                        prefs.setBlockedNotificationPackages(next);
                    } else {
                        prefs.setAllowedNotificationPackages(next);
                    }
                    renderMode();
                    Toast.makeText(this, next.size() + " apps saved", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void renderDigest() {
        containerDigest.removeAllViews();
        List<NotificationDigestItem> items = prefs.getDigestItems();
        tvEmptyDigest.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        if (items.isEmpty()) return;

        Map<String, String> appNames = new HashMap<>();
        for (AppItem app : AppHelper.getInstalledApps(this, prefs)) {
            appNames.put(app.getPackageName(), app.getDisplayLabel());
        }

        for (NotificationDigestItem item : items) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(makeBorderedBox());
            card.setPadding(dp(12), dp(10), dp(12), dp(10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            card.setLayoutParams(lp);

            String label = appNames.containsKey(item.getPackageName())
                    ? appNames.get(item.getPackageName())
                    : item.getPackageName();

            TextView headerTv = new TextView(this);
            headerTv.setText(label + "  ·  " + item.getFormattedTime());
            headerTv.setTextColor(colorPrimary);
            headerTv.setTextSize(12);
            headerTv.getPaint().setFakeBoldText(true);
            card.addView(headerTv);

            if (!TextUtils.isEmpty(item.getTitle())) {
                TextView titleTv = new TextView(this);
                titleTv.setText(item.getTitle());
                titleTv.setTextColor(colorPrimary);
                titleTv.setTextSize(13);
                card.addView(titleTv);
            }

            if (!TextUtils.isEmpty(item.getText())) {
                TextView bodyTv = new TextView(this);
                bodyTv.setText(item.getText());
                bodyTv.setTextColor(colorMuted);
                bodyTv.setTextSize(12);
                card.addView(bodyTv);
            }

            containerDigest.addView(card);
        }
    }
}
