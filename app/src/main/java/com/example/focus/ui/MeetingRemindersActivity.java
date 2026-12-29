package com.example.focus.ui;

import android.Manifest;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.focus.R;
import com.example.focus.automation.MeetingReminderManager;
import com.example.focus.data.FocusPreferences;
import com.example.focus.model.JournalNoteItem;
import com.example.focus.model.MeetingReminderItem;
import com.example.focus.util.NotificationHelper;
import com.example.focus.util.ThemeHelper;
import com.example.focus.util.WallpaperHelper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Create, edit, tick off, and schedule local Meeting Reminders with high-priority notifications.
 */
public class MeetingRemindersActivity extends AppCompatActivity {

    private static final int REQ_POST_NOTIF = 7101;
    private static final int[] REMIND_OPTIONS = {0, 5, 10, 15, 30, 60};
    private static final String[] REMIND_LABELS = {"At start", "5m", "10m", "15m", "30m", "1h"};

    private FocusPreferences prefs;
    private boolean showDoneTab = false;
    private int primaryColor;
    private int secondaryColor;

    private LinearLayout bannerPerm;
    private TextView tabUpcoming;
    private TextView tabDone;
    private TextView tvSummary;
    private LinearLayout containerList;
    private TextView tvEmpty;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        ThemeHelper.applyTheme(this, prefs.isDarkMode());
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_meeting_reminders);

        MeetingReminderManager.ensureChannel(this);

        primaryColor = resolveColor(android.R.attr.textColorPrimary, R.color.theme_text_dark);
        secondaryColor = resolveColor(android.R.attr.textColorSecondary, R.color.theme_subtext_dark);

        ImageView btnBack = findViewById(R.id.btn_meetings_back);
        btnBack.setColorFilter(primaryColor);
        btnBack.setOnClickListener(v -> finish());

        Button btnAdd = findViewById(R.id.btn_meeting_add);
        btnAdd.setOnClickListener(v -> showMeetingEditor(null));

        bannerPerm = findViewById(R.id.banner_meeting_perm);
        findViewById(R.id.btn_meeting_grant_notif).setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_POST_NOTIF);
            }
        });

        tabUpcoming = findViewById(R.id.tab_meetings_upcoming);
        tabDone = findViewById(R.id.tab_meetings_done);
        tabUpcoming.setOnClickListener(v -> {
            showDoneTab = false;
            renderScreen();
        });
        tabDone.setOnClickListener(v -> {
            showDoneTab = true;
            renderScreen();
        });

        tvSummary = findViewById(R.id.tv_meetings_summary);
        containerList = findViewById(R.id.container_meetings_list);
        tvEmpty = findViewById(R.id.tv_meetings_empty);
    }

    @Override
    protected void onResume() {
        super.onResume();
        WallpaperHelper.applyToActivity(this, prefs, true);
        renderScreen();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        renderScreen();
    }

    private void promptOpenLoopNote(String meetingTitle) {
        EditText input = new EditText(this);
        input.setHint("Next tiny step to remember?");
        int pad = getResources().getDimensionPixelSize(R.dimen.space_lg);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(pad, getResources().getDimensionPixelSize(R.dimen.space_sm), pad, 0);
        box.addView(input);

        new AlertDialog.Builder(this, R.style.Theme_Focus_Dialog)
                .setTitle("Park Open Loop")
                .setMessage("Save one follow-up from \"" + meetingTitle + "\" to Notes.")
                .setView(box)
                .setPositiveButton("Save", (d, w) -> {
                    String text = input.getText() != null ? input.getText().toString().trim() : "";
                    if (!text.isEmpty()) {
                        prefs.upsertJournalNote(new JournalNoteItem(
                                JournalNoteItem.TYPE_NOTE,
                                "Follow-up · " + meetingTitle,
                                text,
                                ""
                        ));
                        Toast.makeText(this, "Saved to Notes", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Skip", null)
                .show();
    }

    private void renderScreen() {
        bannerPerm.setVisibility(NotificationHelper.hasPostNotificationsPermission(this) ? View.GONE : View.VISIBLE);
        tabUpcoming.setSelected(!showDoneTab);
        tabDone.setSelected(showDoneTab);

        List<MeetingReminderItem> all = prefs.getMeetingReminders();
        List<MeetingReminderItem> upcoming = new ArrayList<>();
        List<MeetingReminderItem> done = new ArrayList<>();
        for (MeetingReminderItem item : all) {
            if (item.isCompleted()) done.add(item);
            else upcoming.add(item);
        }

        List<MeetingReminderItem> active = showDoneTab ? done : upcoming;
        tvSummary.setText(showDoneTab
                ? done.size() + " completed meeting(s)"
                : upcoming.size() + " upcoming meeting(s)");

        containerList.removeAllViews();
        tvEmpty.setVisibility(active.isEmpty() ? View.VISIBLE : View.GONE);
        if (active.isEmpty()) {
            tvEmpty.setText(showDoneTab
                    ? "No completed meetings yet."
                    : "No upcoming meetings.\nTap + Add to set a reminder.");
            return;
        }

        long now = System.currentTimeMillis();
        int spaceSm = getResources().getDimensionPixelSize(R.dimen.space_sm);
        int spaceMd = getResources().getDimensionPixelSize(R.dimen.space_md);

        for (MeetingReminderItem item : active) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundResource(R.drawable.bg_list_row_glass);
            card.setPadding(spaceMd, spaceMd, spaceMd, spaceMd);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cLp.bottomMargin = spaceSm;
            card.setLayoutParams(cLp);
            card.setOnClickListener(v -> showMeetingEditor(item));

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            CheckBox cb = new CheckBox(this);
            cb.setChecked(item.isCompleted());
            cb.setOnCheckedChangeListener((b, checked) -> {
                prefs.setMeetingCompleted(item.getId(), checked);
                item.setCompleted(checked);
                if (checked) {
                    MeetingReminderManager.cancelReminder(this, item.getId());
                    promptOpenLoopNote(item.getTitle());
                } else {
                    MeetingReminderManager.scheduleReminder(this, item);
                }
                renderScreen();
            });
            top.addView(cb);

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            tLp.setMarginStart(getResources().getDimensionPixelSize(R.dimen.space_xs));
            textCol.setLayoutParams(tLp);

            TextView titleTv = new TextView(this);
            titleTv.setText(item.getTitle());
            titleTv.setTextColor(primaryColor);
            titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            titleTv.getPaint().setFakeBoldText(true);
            textCol.addView(titleTv);

            String meta = item.getFormattedDateTime() + "  ·  " + item.getFormattedRemindBefore();
            if (item.isPastDue(now)) {
                meta = "Past time  ·  " + meta;
            }
            TextView metaTv = new TextView(this);
            metaTv.setText(meta);
            metaTv.setTextColor(secondaryColor);
            metaTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            textCol.addView(metaTv);

            top.addView(textCol);

            TextView btnDelete = new TextView(this);
            btnDelete.setText("×");
            btnDelete.setTextColor(secondaryColor);
            btnDelete.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
            btnDelete.setPadding(dp(10), dp(4), dp(6), dp(4));
            btnDelete.setOnClickListener(v -> confirmDelete(item));
            top.addView(btnDelete);

            card.addView(top);

            if (!TextUtils.isEmpty(item.getLocationOrLink())) {
                TextView locTv = new TextView(this);
                locTv.setText(item.getLocationOrLink());
                locTv.setTextColor(primaryColor);
                locTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                locTv.setPadding(dp(36), dp(6), 0, 0);
                String raw = item.getLocationOrLink();
                if (raw.startsWith("http://") || raw.startsWith("https://")) {
                    locTv.setOnClickListener(v -> {
                        try {
                            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(raw)));
                        } catch (Exception ignored) {
                            Toast.makeText(this, "Cannot open link", Toast.LENGTH_SHORT).show();
                        }
                    });
                }
                card.addView(locTv);
            }

            if (!TextUtils.isEmpty(item.getNotes())) {
                TextView notesTv = new TextView(this);
                notesTv.setText(item.getNotes());
                notesTv.setTextColor(secondaryColor);
                notesTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                notesTv.setPadding(dp(36), dp(4), 0, 0);
                card.addView(notesTv);
            }

            containerList.addView(card);
        }
    }

    private void confirmDelete(MeetingReminderItem item) {
        new AlertDialog.Builder(this, R.style.Theme_Focus_Dialog)
                .setTitle("Delete Meeting")
                .setMessage("Remove \"" + item.getTitle() + "\"?")
                .setPositiveButton("Delete", (d, w) -> {
                    MeetingReminderManager.cancelReminder(this, item.getId());
                    prefs.deleteMeetingReminder(item.getId());
                    renderScreen();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showMeetingEditor(@Nullable MeetingReminderItem existing) {
        Calendar chosenCal = Calendar.getInstance();
        if (existing != null) {
            chosenCal.setTimeInMillis(existing.getMeetingTimeMs());
        } else {
            chosenCal.add(Calendar.HOUR_OF_DAY, 1);
            chosenCal.set(Calendar.MINUTE, 0);
            chosenCal.set(Calendar.SECOND, 0);
            chosenCal.set(Calendar.MILLISECOND, 0);
        }
        final int[] selectedRemindMin = {existing != null ? existing.getRemindBeforeMinutes() : 10};

        ScrollView scroll = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int pad = getResources().getDimensionPixelSize(R.dimen.space_lg);
        form.setPadding(pad, dp(12), pad, dp(8));
        scroll.addView(form);

        EditText titleInput = new EditText(this);
        titleInput.setHint("Meeting title");
        titleInput.setSingleLine(true);
        if (existing != null) titleInput.setText(existing.getTitle());
        form.addView(titleInput);

        TextView dateTimeBtn = new TextView(this);
        dateTimeBtn.setBackgroundResource(R.drawable.bg_input_glass);
        dateTimeBtn.setTextColor(primaryColor);
        dateTimeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        dateTimeBtn.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams dtLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dtLp.topMargin = dp(10);
        dateTimeBtn.setLayoutParams(dtLp);
        SimpleDateFormat fmt = new SimpleDateFormat("EEE, MMM d, yyyy · HH:mm", Locale.getDefault());
        dateTimeBtn.setText("When: " + fmt.format(chosenCal.getTime()));
        dateTimeBtn.setOnClickListener(v -> {
            new DatePickerDialog(this, (dpView, year, month, day) -> {
                chosenCal.set(Calendar.YEAR, year);
                chosenCal.set(Calendar.MONTH, month);
                chosenCal.set(Calendar.DAY_OF_MONTH, day);
                new TimePickerDialog(this, (tpView, hour, minute) -> {
                    chosenCal.set(Calendar.HOUR_OF_DAY, hour);
                    chosenCal.set(Calendar.MINUTE, minute);
                    chosenCal.set(Calendar.SECOND, 0);
                    chosenCal.set(Calendar.MILLISECOND, 0);
                    dateTimeBtn.setText("When: " + fmt.format(chosenCal.getTime()));
                }, chosenCal.get(Calendar.HOUR_OF_DAY), chosenCal.get(Calendar.MINUTE), true).show();
            }, chosenCal.get(Calendar.YEAR), chosenCal.get(Calendar.MONTH), chosenCal.get(Calendar.DAY_OF_MONTH)).show();
        });
        form.addView(dateTimeBtn);

        TextView remindLabel = new TextView(this);
        remindLabel.setText("REMIND ME BEFORE");
        remindLabel.setTextColor(secondaryColor);
        remindLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        LinearLayout.LayoutParams rlLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlLp.topMargin = dp(14);
        rlLp.bottomMargin = dp(6);
        remindLabel.setLayoutParams(rlLp);
        form.addView(remindLabel);

        LinearLayout chipRow1 = new LinearLayout(this);
        chipRow1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout chipRow2 = new LinearLayout(this);
        chipRow2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r2Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        r2Lp.topMargin = dp(6);
        chipRow2.setLayoutParams(r2Lp);

        List<TextView> chips = new ArrayList<>();
        Runnable syncChips = () -> {
            for (int i = 0; i < chips.size(); i++) {
                chips.get(i).setSelected(REMIND_OPTIONS[i] == selectedRemindMin[0]);
            }
        };

        for (int i = 0; i < REMIND_OPTIONS.length; i++) {
            final int mins = REMIND_OPTIONS[i];
            TextView chip = new TextView(this);
            chip.setText(REMIND_LABELS[i]);
            chip.setBackgroundResource(R.drawable.bg_chip_glass);
            chip.setTextColor(ContextCompat.getColorStateList(this, R.color.focus_chip_text));
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(8), dp(8), dp(8), dp(8));
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMarginEnd(i % 3 < 2 ? dp(6) : 0);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                selectedRemindMin[0] = mins;
                syncChips.run();
            });
            chips.add(chip);
            if (i < 3) chipRow1.addView(chip);
            else chipRow2.addView(chip);
        }
        syncChips.run();
        form.addView(chipRow1);
        form.addView(chipRow2);

        EditText linkInput = new EditText(this);
        linkInput.setHint("Location or meeting link (optional)");
        linkInput.setSingleLine(true);
        LinearLayout.LayoutParams liLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        liLp.topMargin = dp(12);
        linkInput.setLayoutParams(liLp);
        if (existing != null) linkInput.setText(existing.getLocationOrLink());
        form.addView(linkInput);

        EditText notesInput = new EditText(this);
        notesInput.setHint("Notes / agenda (optional)");
        LinearLayout.LayoutParams niLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        niLp.topMargin = dp(10);
        notesInput.setLayoutParams(niLp);
        if (existing != null) notesInput.setText(existing.getNotes());
        form.addView(notesInput);

        new AlertDialog.Builder(this, R.style.Theme_Focus_Dialog)
                .setTitle(existing == null ? "New Meeting Reminder" : "Edit Meeting Reminder")
                .setView(scroll)
                .setPositiveButton("Save", (d, w) -> {
                    String title = titleInput.getText().toString().trim();
                    if (title.isEmpty()) {
                        Toast.makeText(this, "Enter a meeting title", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String link = linkInput.getText().toString().trim();
                    String notes = notesInput.getText().toString().trim();
                    MeetingReminderItem saved;
                    if (existing != null) {
                        existing.setTitle(title);
                        existing.setMeetingTimeMs(chosenCal.getTimeInMillis());
                        existing.setRemindBeforeMinutes(selectedRemindMin[0]);
                        existing.setLocationOrLink(link);
                        existing.setNotes(notes);
                        existing.setCompleted(false);
                        saved = existing;
                    } else {
                        saved = new MeetingReminderItem(title, chosenCal.getTimeInMillis(), selectedRemindMin[0], link, notes);
                    }
                    prefs.upsertMeetingReminder(saved);
                    MeetingReminderManager.scheduleReminder(this, saved);
                    renderScreen();
                    Toast.makeText(this, "Reminder set (" + saved.getFormattedRemindBefore() + ")", Toast.LENGTH_SHORT).show();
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
