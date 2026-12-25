package com.example.focus.ui;

import android.Manifest;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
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
import com.example.focus.engine.WhatsAppReplyEngine;
import com.example.focus.model.WhatsAppReplyConfig;
import com.example.focus.model.WhatsAppReplyLogItem;
import com.example.focus.model.WhatsAppReplyOption;
import com.example.focus.util.NotificationHelper;
import com.example.focus.util.ThemeHelper;

import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class WhatsAppAutoReplyActivity extends AppCompatActivity {

    private FocusPreferences prefs;
    private WhatsAppReplyConfig config;
    private boolean isDarkMode;
    private int colorBg;
    private int colorPrimary;
    private int colorMuted;
    private int colorDivider;

    private View bannerNotifPerm;
    private SwitchCompat switchEnabled;
    private SwitchCompat switchIncludeBusiness;
    private SwitchCompat switchReplyGroups;
    private SwitchCompat switchOnlyFocus;

    private TextView chipTargetAll;
    private TextView chipTargetSelected;
    private TextView chipTargetExclude;
    private TextView chipTargetUnknown;
    private TextView tvTargetModeHint;
    private static final int REQ_READ_CONTACTS = 7201;
    private View sectionSelectedContacts;
    private LinearLayout containerSelectedContacts;
    private TextView tvEmptyContacts;

    private TextView chipReplyMcq;
    private TextView chipReplyDirect;
    private TextView tvReplyModeHint;

    private TextView chipCd1;
    private TextView chipCd5;
    private TextView chipCd15;
    private TextView chipCd30;
    private TextView chipCd60;

    private View sectionMcqIntro;
    private EditText editMenuIntro;

    private LinearLayout containerOptions;
    private TextView tvPreview;
    private LinearLayout containerLogs;
    private TextView tvEmptyLogs;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        isDarkMode = prefs.isDarkMode();
        ThemeHelper.applyTheme(this, isDarkMode);
        super.onCreate(savedInstanceState);

        colorBg = isDarkMode ? Color.BLACK : Color.WHITE;
        colorPrimary = isDarkMode ? Color.WHITE : 0xFF111111;
        colorMuted = isDarkMode ? 0xFF999999 : 0xFF666666;
        colorDivider = isDarkMode ? 0xFF2E2E2E : 0xFFDCDCDC;

        config = loadWorkingCopy();
        setContentView(R.layout.activity_whatsapp_reply);

        initViews();
        setupListeners();
        renderAll();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updatePermissionBanner();
        renderTargetSection();
        renderLogs();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        renderTargetSection();
    }

    private WhatsAppReplyConfig loadWorkingCopy() {
        WhatsAppReplyConfig stored = prefs.getWhatsAppReplyConfig();
        try {
            return WhatsAppReplyConfig.fromJsonObject(stored.toJsonObject());
        } catch (Exception e) {
            return new WhatsAppReplyConfig();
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

    private GradientDrawable makeFilledPill(int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(colorPrimary);
        gd.setCornerRadius(dp(radiusDp));
        return gd;
    }

    private GradientDrawable makeOutlinedPill(int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(colorBg);
        gd.setCornerRadius(dp(radiusDp));
        gd.setStroke(dp(1), colorDivider);
        return gd;
    }

    private int getDialogTheme() {
        return isDarkMode
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
    }

    private void initViews() {
        ImageView btnBack = findViewById(R.id.btn_wa_back);
        btnBack.setColorFilter(colorPrimary);
        ImageView headerIcon = findViewById(R.id.icon_wa_header);
        headerIcon.setColorFilter(colorPrimary);

        TextView btnSave = findViewById(R.id.btn_wa_save);
        btnSave.setBackground(makeFilledPill(6));
        btnSave.setTextColor(colorBg);

        bannerNotifPerm = findViewById(R.id.banner_wa_notif_perm);
        bannerNotifPerm.setBackground(makeBorderedBox());

        findViewById(R.id.card_wa_master).setBackground(makeBorderedBox());
        findViewById(R.id.card_wa_target).setBackground(makeBorderedBox());
        findViewById(R.id.card_wa_mode).setBackground(makeBorderedBox());
        findViewById(R.id.card_wa_options).setBackground(makeBorderedBox());
        findViewById(R.id.card_wa_preview).setBackground(makeBorderedBox());
        findViewById(R.id.card_wa_logs).setBackground(makeBorderedBox());

        findViewById(R.id.btn_add_contact_manual).setBackground(makeBorderedBox());
        findViewById(R.id.btn_pick_from_notifs).setBackground(makeBorderedBox());
        findViewById(R.id.btn_add_wa_option).setBackground(makeBorderedBox());

        switchEnabled = findViewById(R.id.switch_wa_reply_enabled);
        switchIncludeBusiness = findViewById(R.id.switch_wa_include_business);
        switchReplyGroups = findViewById(R.id.switch_wa_reply_groups);
        switchOnlyFocus = findViewById(R.id.switch_wa_only_focus);

        chipTargetAll = findViewById(R.id.chip_target_all);
        chipTargetSelected = findViewById(R.id.chip_target_selected);
        chipTargetExclude = findViewById(R.id.chip_target_exclude);
        chipTargetUnknown = findViewById(R.id.chip_target_unknown);
        tvTargetModeHint = findViewById(R.id.tv_target_mode_hint);
        sectionSelectedContacts = findViewById(R.id.section_selected_contacts);
        containerSelectedContacts = findViewById(R.id.container_selected_contacts);
        tvEmptyContacts = findViewById(R.id.tv_empty_contacts);

        chipReplyMcq = findViewById(R.id.chip_reply_mcq);
        chipReplyDirect = findViewById(R.id.chip_reply_direct);
        tvReplyModeHint = findViewById(R.id.tv_reply_mode_hint);

        chipCd1 = findViewById(R.id.chip_cd_1);
        chipCd5 = findViewById(R.id.chip_cd_5);
        chipCd15 = findViewById(R.id.chip_cd_15);
        chipCd30 = findViewById(R.id.chip_cd_30);
        chipCd60 = findViewById(R.id.chip_cd_60);

        sectionMcqIntro = findViewById(R.id.section_mcq_intro);
        sectionMcqIntro.setBackground(makeBorderedBox());
        editMenuIntro = findViewById(R.id.edit_wa_menu_intro);

        containerOptions = findViewById(R.id.container_wa_options);
        tvPreview = findViewById(R.id.tv_wa_preview);
        containerLogs = findViewById(R.id.container_wa_logs);
        tvEmptyLogs = findViewById(R.id.tv_empty_wa_logs);

        switchEnabled.setChecked(config.isEnabled());
        switchIncludeBusiness.setChecked(config.isIncludeWhatsAppBusiness());
        switchReplyGroups.setChecked(config.isReplyToGroups());
        switchOnlyFocus.setChecked(config.isOnlyDuringFocusOrBedtime());
        editMenuIntro.setText(config.getMenuIntro());
    }

    private void setupListeners() {
        findViewById(R.id.btn_wa_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_wa_save).setOnClickListener(v -> saveConfigAndNotify());
        bannerNotifPerm.setOnClickListener(v -> NotificationHelper.openNotificationListenerSettings(this));

        switchEnabled.setOnCheckedChangeListener((b, checked) -> {
            config.setEnabled(checked);
            if (checked && !NotificationHelper.hasNotificationListenerPermission(this)) {
                Toast.makeText(this, "Enable Notification Access for auto-replies to work.", Toast.LENGTH_LONG).show();
            }
        });
        switchIncludeBusiness.setOnCheckedChangeListener((b, checked) -> config.setIncludeWhatsAppBusiness(checked));
        switchReplyGroups.setOnCheckedChangeListener((b, checked) -> config.setReplyToGroups(checked));
        switchOnlyFocus.setOnCheckedChangeListener((b, checked) -> config.setOnlyDuringFocusOrBedtime(checked));

        chipTargetAll.setOnClickListener(v -> {
            config.setTargetMode(WhatsAppReplyConfig.TARGET_ALL);
            renderTargetSection();
        });
        chipTargetSelected.setOnClickListener(v -> {
            config.setTargetMode(WhatsAppReplyConfig.TARGET_SELECTED_ONLY);
            renderTargetSection();
        });
        chipTargetExclude.setOnClickListener(v -> {
            config.setTargetMode(WhatsAppReplyConfig.TARGET_EXCLUDE_SELECTED);
            renderTargetSection();
        });
        chipTargetUnknown.setOnClickListener(v -> {
            config.setTargetMode(WhatsAppReplyConfig.TARGET_UNKNOWN_ONLY);
            if (!WhatsAppReplyEngine.hasReadContactsPermission(this) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, REQ_READ_CONTACTS);
            }
            renderTargetSection();
        });
        tvTargetModeHint.setOnClickListener(v -> {
            if (config.getTargetMode() == WhatsAppReplyConfig.TARGET_UNKNOWN_ONLY
                    && !WhatsAppReplyEngine.hasReadContactsPermission(this)
                    && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, REQ_READ_CONTACTS);
            }
        });

        findViewById(R.id.btn_add_contact_manual).setOnClickListener(v -> showAddContactDialog());
        findViewById(R.id.btn_pick_from_notifs).setOnClickListener(v -> showPickFromNotificationsDialog());

        chipReplyMcq.setOnClickListener(v -> {
            config.setReplyMode(WhatsAppReplyConfig.REPLY_MODE_MCQ_MENU);
            renderReplyModeSection();
            renderOptions();
            renderPreview();
        });
        chipReplyDirect.setOnClickListener(v -> {
            config.setReplyMode(WhatsAppReplyConfig.REPLY_MODE_DIRECT);
            renderReplyModeSection();
            renderOptions();
            renderPreview();
        });

        chipCd1.setOnClickListener(v -> setCooldown(1));
        chipCd5.setOnClickListener(v -> setCooldown(5));
        chipCd15.setOnClickListener(v -> setCooldown(15));
        chipCd30.setOnClickListener(v -> setCooldown(30));
        chipCd60.setOnClickListener(v -> setCooldown(60));

        editMenuIntro.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                config.setMenuIntro(s != null ? s.toString() : "");
                renderPreview();
            }
        });

        findViewById(R.id.btn_add_wa_option).setOnClickListener(v -> showOptionEditorDialog(null));
        findViewById(R.id.btn_reset_wa_options).setOnClickListener(v -> confirmResetDefaults());
        findViewById(R.id.btn_clear_wa_logs).setOnClickListener(v -> {
            prefs.clearWhatsAppReplyLogs();
            renderLogs();
            Toast.makeText(this, "Reply log cleared", Toast.LENGTH_SHORT).show();
        });
    }

    private void setCooldown(int minutes) {
        config.setCooldownMinutes(minutes);
        renderCooldownChips();
    }

    private void saveConfigAndNotify() {
        config.setMenuIntro(editMenuIntro.getText() != null ? editMenuIntro.getText().toString() : "");
        prefs.saveWhatsAppReplyConfig(config);
        Toast.makeText(this,
                config.isEnabled() ? "WhatsApp Replier saved & active" : "WhatsApp Replier saved",
                Toast.LENGTH_SHORT).show();
    }

    private void renderAll() {
        updatePermissionBanner();
        renderTargetSection();
        renderReplyModeSection();
        renderCooldownChips();
        renderOptions();
        renderPreview();
        renderLogs();
    }

    private void updatePermissionBanner() {
        bannerNotifPerm.setVisibility(
                NotificationHelper.hasNotificationListenerPermission(this) ? View.GONE : View.VISIBLE);
    }

    private void stylePill(TextView pill, boolean selected) {
        pill.setBackground(selected ? makeFilledPill(6) : makeOutlinedPill(6));
        pill.setTextColor(selected ? colorBg : colorMuted);
    }

    private void renderTargetSection() {
        int mode = config.getTargetMode();
        stylePill(chipTargetAll, mode == WhatsAppReplyConfig.TARGET_ALL);
        stylePill(chipTargetExclude, mode == WhatsAppReplyConfig.TARGET_EXCLUDE_SELECTED);
        stylePill(chipTargetSelected, mode == WhatsAppReplyConfig.TARGET_SELECTED_ONLY);
        stylePill(chipTargetUnknown, mode == WhatsAppReplyConfig.TARGET_UNKNOWN_ONLY);

        if (mode == WhatsAppReplyConfig.TARGET_ALL) {
            tvTargetModeHint.setText("Replies to every incoming WhatsApp message (all contacts & unknown numbers).");
            sectionSelectedContacts.setVisibility(View.GONE);
        } else if (mode == WhatsAppReplyConfig.TARGET_SELECTED_ONLY) {
            tvTargetModeHint.setText("Include Only: replies strictly to the numbers or contacts listed below.");
            sectionSelectedContacts.setVisibility(View.VISIBLE);
            renderSelectedContacts();
        } else if (mode == WhatsAppReplyConfig.TARGET_EXCLUDE_SELECTED) {
            tvTargetModeHint.setText("Exclude These: replies to everyone EXCEPT the numbers or contacts listed below.");
            sectionSelectedContacts.setVisibility(View.VISIBLE);
            renderSelectedContacts();
        } else {
            boolean hasContactsPerm = WhatsAppReplyEngine.hasReadContactsPermission(this);
            tvTargetModeHint.setText(hasContactsPerm
                    ? "Unknown Only: replies strictly to unsaved numbers not in your Phone Contacts."
                    : "Unknown Only: detects unsaved phone numbers from WhatsApp titles. Tap here to allow Contacts access for stricter matching.");
            sectionSelectedContacts.setVisibility(View.GONE);
        }
    }

    private void renderSelectedContacts() {
        containerSelectedContacts.removeAllViews();
        List<String> contacts = config.getSelectedContacts();
        tvEmptyContacts.setVisibility(contacts.isEmpty() ? View.VISIBLE : View.GONE);

        for (String contact : contacts) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(makeBorderedBox());
            row.setPadding(dp(10), dp(8), dp(10), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(6);
            row.setLayoutParams(lp);

            TextView nameTv = new TextView(this);
            nameTv.setText(contact);
            nameTv.setTextColor(colorPrimary);
            nameTv.setTextSize(13);
            nameTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(nameTv);

            TextView removeBtn = new TextView(this);
            removeBtn.setText("Remove");
            removeBtn.setTextColor(colorMuted);
            removeBtn.setTextSize(11);
            removeBtn.setPadding(dp(8), dp(4), dp(4), dp(4));
            removeBtn.setOnClickListener(v -> {
                config.removeSelectedContact(contact);
                renderSelectedContacts();
            });
            row.addView(removeBtn);

            containerSelectedContacts.addView(row);
        }
    }

    private void renderReplyModeSection() {
        boolean isMcq = config.getReplyMode() == WhatsAppReplyConfig.REPLY_MODE_MCQ_MENU;
        stylePill(chipReplyMcq, isMcq);
        stylePill(chipReplyDirect, !isMcq);
        sectionMcqIntro.setVisibility(isMcq ? View.VISIBLE : View.GONE);

        if (isMcq) {
            tvReplyModeHint.setText("Sends a numbered MCQ menu. When they reply 1, 2, 3..., the matching message is sent.");
        } else {
            tvReplyModeHint.setText("Immediately sends the single selected predefined message below.");
        }
    }

    private void renderCooldownChips() {
        int cd = config.getCooldownMinutes();
        stylePill(chipCd1, cd == 1);
        stylePill(chipCd5, cd == 5);
        stylePill(chipCd15, cd == 15);
        stylePill(chipCd30, cd == 30);
        stylePill(chipCd60, cd == 60);
    }

    private void renderOptions() {
        containerOptions.removeAllViews();
        List<WhatsAppReplyOption> options = config.getOptions();
        boolean isMcq = config.getReplyMode() == WhatsAppReplyConfig.REPLY_MODE_MCQ_MENU;
        WhatsAppReplyOption directOpt = config.getDirectOption();
        String directId = directOpt != null ? directOpt.getId() : "";

        int mcqIndex = 1;
        for (int i = 0; i < options.size(); i++) {
            final int pos = i;
            final WhatsAppReplyOption opt = options.get(i);
            final boolean isDirect = opt.getId().equals(directId);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(makeBorderedBox());
            card.setPadding(dp(12), dp(10), dp(12), dp(10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(8);
            card.setLayoutParams(lp);

            LinearLayout topRow = new LinearLayout(this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView badge = new TextView(this);
            boolean activeBadge = isMcq ? opt.isEnabled() : isDirect;
            badge.setText(isMcq ? (opt.isEnabled() ? String.valueOf(mcqIndex++) : "-") : (isDirect ? "✓" : "○"));
            badge.setBackground(activeBadge ? makeFilledPill(14) : makeOutlinedPill(14));
            badge.setTextColor(activeBadge ? colorBg : colorMuted);
            badge.setGravity(Gravity.CENTER);
            badge.setTextSize(12);
            badge.setLayoutParams(new LinearLayout.LayoutParams(dp(26), dp(26)));
            topRow.addView(badge);

            TextView labelTv = new TextView(this);
            labelTv.setText(opt.getLabel());
            labelTv.setTextColor(colorPrimary);
            labelTv.setTextSize(14);
            labelTv.getPaint().setFakeBoldText(true);
            LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            labelLp.setMarginStart(dp(10));
            labelTv.setLayoutParams(labelLp);
            topRow.addView(labelTv);

            if (isMcq) {
                CheckBox chk = new CheckBox(this);
                chk.setChecked(opt.isEnabled());
                chk.setButtonTintList(ColorStateList.valueOf(colorPrimary));
                chk.setOnCheckedChangeListener((b, checked) -> {
                    opt.setEnabled(checked);
                    renderOptions();
                    renderPreview();
                });
                topRow.addView(chk);
            } else {
                TextView pickBtn = new TextView(this);
                pickBtn.setText(isDirect ? "SELECTED" : "SELECT");
                pickBtn.setTextColor(isDirect ? colorPrimary : colorMuted);
                pickBtn.setTextSize(11);
                pickBtn.setPadding(dp(8), dp(4), dp(4), dp(4));
                pickBtn.setOnClickListener(v -> {
                    config.setDirectOptionId(opt.getId());
                    renderOptions();
                    renderPreview();
                });
                topRow.addView(pickBtn);
            }
            card.addView(topRow);

            TextView replyTv = new TextView(this);
            replyTv.setText(opt.getReplyText());
            replyTv.setTextColor(colorMuted);
            replyTv.setTextSize(12);
            LinearLayout.LayoutParams replyLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            replyLp.topMargin = dp(6);
            replyTv.setLayoutParams(replyLp);
            card.addView(replyTv);

            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.setGravity(Gravity.END);
            LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            actLp.topMargin = dp(6);
            actions.setLayoutParams(actLp);

            if (pos > 0) {
                TextView upBtn = makeMiniAction("↑", colorMuted);
                upBtn.setOnClickListener(v -> {
                    Collections.swap(options, pos, pos - 1);
                    renderOptions();
                    renderPreview();
                });
                actions.addView(upBtn);
            }

            if (pos < options.size() - 1) {
                TextView downBtn = makeMiniAction("↓", colorMuted);
                downBtn.setOnClickListener(v -> {
                    Collections.swap(options, pos, pos + 1);
                    renderOptions();
                    renderPreview();
                });
                actions.addView(downBtn);
            }

            TextView editBtn = makeMiniAction("Edit", colorPrimary);
            editBtn.setOnClickListener(v -> showOptionEditorDialog(opt));
            actions.addView(editBtn);

            TextView delBtn = makeMiniAction("Delete", colorMuted);
            delBtn.setOnClickListener(v -> {
                if (options.size() <= 1) {
                    Toast.makeText(this, "Keep at least one reply option", Toast.LENGTH_SHORT).show();
                    return;
                }
                options.remove(pos);
                renderOptions();
                renderPreview();
            });
            actions.addView(delBtn);

            card.addView(actions);
            containerOptions.addView(card);
        }
    }

    private TextView makeMiniAction(String label, int color) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(color);
        tv.setTextSize(12);
        tv.setPadding(dp(12), dp(4), dp(4), dp(4));
        return tv;
    }

    private void renderPreview() {
        if (config.getReplyMode() == WhatsAppReplyConfig.REPLY_MODE_MCQ_MENU) {
            tvPreview.setText(config.buildMcqMenuMessage());
        } else {
            WhatsAppReplyOption direct = config.getDirectOption();
            tvPreview.setText(direct != null ? direct.getReplyText() : "No message configured.");
        }
    }

    private void renderLogs() {
        containerLogs.removeAllViews();
        List<WhatsAppReplyLogItem> logs = prefs.getWhatsAppReplyLogs();
        tvEmptyLogs.setVisibility(logs.isEmpty() ? View.VISIBLE : View.GONE);
        SimpleDateFormat fmt = new SimpleDateFormat("dd MMM, HH:mm", Locale.US);

        for (WhatsAppReplyLogItem log : logs) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setBackground(makeBorderedBox());
            row.setPadding(dp(10), dp(8), dp(10), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(6);
            row.setLayoutParams(lp);

            TextView header = new TextView(this);
            header.setText(log.getSender() + "  ·  " + fmt.format(new Date(log.getTimestampMs())));
            header.setTextColor(colorPrimary);
            header.setTextSize(12);
            header.getPaint().setFakeBoldText(true);
            row.addView(header);

            if (!TextUtils.isEmpty(log.getIncomingText())) {
                TextView inTv = new TextView(this);
                inTv.setText("In: " + log.getIncomingText());
                inTv.setTextColor(colorMuted);
                inTv.setTextSize(12);
                row.addView(inTv);
            }

            TextView outTv = new TextView(this);
            outTv.setText("Replied: " + log.getReplySent());
            outTv.setTextColor(colorMuted);
            outTv.setTextSize(12);
            outTv.setMaxLines(2);
            outTv.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(outTv);

            containerLogs.addView(row);
        }
    }

    private void showAddContactDialog() {
        EditText input = new EditText(this);
        input.setHint("e.g. +91 98765 43210 or Rahul");
        input.setTextColor(colorPrimary);
        input.setHintTextColor(colorMuted);
        input.setPadding(dp(16), dp(12), dp(16), dp(12));

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Add Number or Contact")
                .setMessage("Enter a phone number or contact name as shown in WhatsApp notifications.")
                .setView(input)
                .setPositiveButton("Add", (d, w) -> {
                    String val = input.getText() != null ? input.getText().toString().trim() : "";
                    if (!val.isEmpty()) {
                        config.addSelectedContact(val);
                        renderSelectedContacts();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showPickFromNotificationsDialog() {
        List<String> recent = prefs.getRecentWhatsAppSenders();
        if (recent.isEmpty()) {
            Toast.makeText(this,
                    "No WhatsApp senders captured yet. Wait for a notification or add manually.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        String[] items = recent.toArray(new String[0]);
        boolean[] checked = new boolean[items.length];
        for (int i = 0; i < items.length; i++) {
            for (String existing : config.getSelectedContacts()) {
                if (existing.equalsIgnoreCase(items[i])) {
                    checked[i] = true;
                    break;
                }
            }
        }

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Select from Recent Notifications")
                .setMultiChoiceItems(items, checked, (dialog, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton("Apply", (dialog, which) -> {
                    for (int i = 0; i < items.length; i++) {
                        if (checked[i]) {
                            config.addSelectedContact(items[i]);
                        } else {
                            config.removeSelectedContact(items[i]);
                        }
                    }
                    renderSelectedContacts();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showOptionEditorDialog(@Nullable final WhatsAppReplyOption existing) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(20), dp(12), dp(20), dp(4));

        EditText labelInput = new EditText(this);
        labelInput.setHint("MCQ Label (e.g. Ask for Appointment)");
        labelInput.setTextColor(colorPrimary);
        labelInput.setHintTextColor(colorMuted);
        if (existing != null) labelInput.setText(existing.getLabel());
        container.addView(labelInput);

        EditText replyInput = new EditText(this);
        replyInput.setHint("Full predefined reply message...");
        replyInput.setTextColor(colorPrimary);
        replyInput.setHintTextColor(colorMuted);
        replyInput.setMinLines(3);
        if (existing != null) replyInput.setText(existing.getReplyText());
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rLp.topMargin = dp(10);
        replyInput.setLayoutParams(rLp);
        container.addView(replyInput);

        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle(existing == null ? "Add MCQ Option" : "Edit MCQ Option")
                .setView(container)
                .setPositiveButton("Save", (d, w) -> {
                    String label = labelInput.getText() != null ? labelInput.getText().toString().trim() : "";
                    String reply = replyInput.getText() != null ? replyInput.getText().toString().trim() : "";
                    if (label.isEmpty() || reply.isEmpty()) {
                        Toast.makeText(this, "Both label and reply message are required", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (existing == null) {
                        config.getOptions().add(new WhatsAppReplyOption(label, reply, true));
                    } else {
                        existing.setLabel(label);
                        existing.setReplyText(reply);
                    }
                    renderOptions();
                    renderPreview();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmResetDefaults() {
        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Reset Default MCQ Options?")
                .setMessage("This replaces your options with the default presets.")
                .setPositiveButton("Reset", (d, w) -> {
                    config.getOptions().clear();
                    config.getOptions().addAll(WhatsAppReplyOption.createDefaultOptions());
                    if (!config.getOptions().isEmpty()) {
                        config.setDirectOptionId(config.getOptions().get(0).getId());
                    }
                    config.setMenuIntro(WhatsAppReplyConfig.DEFAULT_MENU_INTRO);
                    editMenuIntro.setText(config.getMenuIntro());
                    renderOptions();
                    renderPreview();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
