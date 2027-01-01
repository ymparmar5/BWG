package com.example.focus.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.focus.R;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.FocusBackupEngine;
import com.example.focus.engine.PointsEngine;
import com.example.focus.model.JournalNoteItem;
import com.example.focus.util.ThemeHelper;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class JournalNotesActivity extends AppCompatActivity {

    public static final String EXTRA_INITIAL_TAB = "initial_tab"; // 0 = Journal, 1 = Notes
    public static final String EXTRA_DRAFT_TITLE = "draft_title";
    public static final String EXTRA_DRAFT_BODY = "draft_body";

    private FocusPreferences prefs;

    private final ActivityResultLauncher<Intent> exportBackupLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                Intent data = result.getData();
                if (result.getResultCode() == RESULT_OK && data != null && data.getData() != null) {
                    Uri uri = data.getData();
                    try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                        String json = FocusBackupEngine.exportToJson(prefs, System.currentTimeMillis());
                        if (os != null) {
                            os.write(json.getBytes(StandardCharsets.UTF_8));
                            os.flush();
                        }
                        Toast.makeText(this, "Backup exported successfully", Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Toast.makeText(this, "Export failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                }
            });

    private static final String[] JOURNAL_PROMPTS = {
            "What matters most today?",
            "What distracted you most, and how will you eliminate it tomorrow?",
            "Write one honest win from today.",
            "What single task will make today feel meaningful?",
            "Where did your time go today — intentionally or passively?",
            "What is one habit you want to strengthen by 1% today?",
            "What is on your mind that you can let go of right now?"
    };

    private static final String[] MOODS = {"Focused", "Calm", "Grateful", "Tired", "Stressed", "Reflective"};

    private boolean isDarkMode;
    private int colorBg;
    private int colorCard;
    private int colorPrimary;
    private int colorMuted;
    private int colorDivider;

    private int activeTab = JournalNoteItem.TYPE_JOURNAL;
    private String searchQuery = "";

    private TextView tabJournal;
    private TextView tabNotes;
    private TextView btnAdd;
    private View cardPrompt;
    private LinearLayout containerItems;
    private TextView tvEmpty;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        isDarkMode = prefs.isDarkMode();
        ThemeHelper.applyTheme(this, isDarkMode);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_journal_notes);

        colorBg = isDarkMode ? Color.BLACK : Color.WHITE;
        colorCard = isDarkMode ? 0xFF0E0E0E : 0xFFF7F7F7;
        colorPrimary = isDarkMode ? Color.WHITE : 0xFF111111;
        colorMuted = isDarkMode ? 0xFF999999 : 0xFF666666;
        colorDivider = isDarkMode ? 0xFF2E2E2E : 0xFFDCDCDC;

        activeTab = getIntent().getIntExtra(EXTRA_INITIAL_TAB, JournalNoteItem.TYPE_JOURNAL);
        if (activeTab != JournalNoteItem.TYPE_NOTE) {
            activeTab = JournalNoteItem.TYPE_JOURNAL;
        }

        ImageView btnBack = findViewById(R.id.btn_jn_back);
        btnBack.setColorFilter(colorPrimary);
        btnBack.setOnClickListener(v -> finish());

        ImageView headerIcon = findViewById(R.id.icon_jn_header);
        headerIcon.setColorFilter(colorPrimary);

        TextView btnExport = findViewById(R.id.btn_jn_export);
        btnExport.setBackground(makeBorderedBox(colorBg));
        btnExport.setTextColor(colorMuted);
        btnExport.setOnClickListener(v -> launchExportBackup());

        btnAdd = findViewById(R.id.btn_jn_add);
        btnAdd.setBackground(makeFilledBox());
        btnAdd.setTextColor(colorBg);
        btnAdd.setOnClickListener(v -> openEditorDialog(null, activeTab));

        tabJournal = findViewById(R.id.tab_journal);
        tabNotes = findViewById(R.id.tab_notes);
        tabJournal.setOnClickListener(v -> {
            activeTab = JournalNoteItem.TYPE_JOURNAL;
            renderTabsAndList();
        });
        tabNotes.setOnClickListener(v -> {
            activeTab = JournalNoteItem.TYPE_NOTE;
            renderTabsAndList();
        });

        EditText searchInput = findViewById(R.id.input_jn_search);
        searchInput.setBackground(makeBorderedBox(colorCard));
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s != null ? s.toString() : "";
                renderList();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        cardPrompt = findViewById(R.id.card_journal_prompt);
        cardPrompt.setBackground(makeBorderedBox(colorCard));
        TextView tvPrompt = findViewById(R.id.tv_journal_prompt);
        int dayIdx = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % JOURNAL_PROMPTS.length;
        String todayPrompt = JOURNAL_PROMPTS[dayIdx];
        tvPrompt.setText(todayPrompt);
        cardPrompt.setOnClickListener(v -> {
            JournalNoteItem draft = new JournalNoteItem(JournalNoteItem.TYPE_JOURNAL, todayPrompt, "", "");
            openEditorDialog(draft, JournalNoteItem.TYPE_JOURNAL, true);
        });

        containerItems = findViewById(R.id.container_jn_items);
        tvEmpty = findViewById(R.id.tv_jn_empty);

        renderTabsAndList();

        String draftTitle = getIntent().getStringExtra(EXTRA_DRAFT_TITLE);
        String draftBody = getIntent().getStringExtra(EXTRA_DRAFT_BODY);
        if (!TextUtils.isEmpty(draftTitle) || !TextUtils.isEmpty(draftBody)) {
            JournalNoteItem draft = new JournalNoteItem(
                    JournalNoteItem.TYPE_JOURNAL,
                    draftTitle != null ? draftTitle : "Evening Reflection",
                    draftBody != null ? draftBody : "",
                    "Reflective"
            );
            getIntent().removeExtra(EXTRA_DRAFT_TITLE);
            getIntent().removeExtra(EXTRA_DRAFT_BODY);
            openEditorDialog(draft, JournalNoteItem.TYPE_JOURNAL, true);
        }
    }

    private void launchExportBackup() {
        String date = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "focus-backup-" + date + ".json");
        try {
            exportBackupLauncher.launch(intent);
        } catch (Exception e) {
            Toast.makeText(this, "No file picker available", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isDarkMode != prefs.isDarkMode()) {
            recreate();
            return;
        }
        renderTabsAndList();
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

    private void renderTabsAndList() {
        List<JournalNoteItem> all = prefs.getJournalNotes();
        int jCount = JournalNoteItem.filterAndSort(all, JournalNoteItem.TYPE_JOURNAL, "").size();
        int nCount = JournalNoteItem.filterAndSort(all, JournalNoteItem.TYPE_NOTE, "").size();

        tabJournal.setText("JOURNAL (" + jCount + ")");
        tabNotes.setText("NOTES (" + nCount + ")");

        boolean isJournal = activeTab == JournalNoteItem.TYPE_JOURNAL;
        if (isJournal) {
            tabJournal.setBackground(makeFilledBox());
            tabJournal.setTextColor(colorBg);
            tabNotes.setBackground(makeBorderedBox(colorBg));
            tabNotes.setTextColor(colorMuted);
        } else {
            tabNotes.setBackground(makeFilledBox());
            tabNotes.setTextColor(colorBg);
            tabJournal.setBackground(makeBorderedBox(colorBg));
            tabJournal.setTextColor(colorMuted);
        }
        cardPrompt.setVisibility(isJournal ? View.VISIBLE : View.GONE);
        renderList();
    }

    private void renderList() {
        containerItems.removeAllViews();
        List<JournalNoteItem> items = JournalNoteItem.filterAndSort(prefs.getJournalNotes(), activeTab, searchQuery);
        tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        if (items.isEmpty()) {
            tvEmpty.setText(activeTab == JournalNoteItem.TYPE_JOURNAL
                    ? "No journal entries yet.\nTap today's reflection or + NEW to write."
                    : "No notes yet.\nTap + NEW to jot something down.");
            return;
        }

        for (JournalNoteItem item : items) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(makeBorderedBox(colorBg));
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(10);
            card.setLayoutParams(lp);
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(v -> openEditorDialog(item, item.getType()));
            card.setOnLongClickListener(v -> {
                showItemOptionsDialog(item);
                return true;
            });

            // Meta row (date/time + pinned + mood)
            LinearLayout metaRow = new LinearLayout(this);
            metaRow.setOrientation(LinearLayout.HORIZONTAL);
            metaRow.setGravity(Gravity.CENTER_VERTICAL);

            String meta = item.getFormattedDate() + "  ·  " + item.getFormattedTime();
            if (item.isPinned()) {
                meta = "PINNED  ·  " + meta;
            }
            TextView metaTv = new TextView(this);
            metaTv.setText(meta);
            metaTv.setTextColor(colorMuted);
            metaTv.setTextSize(11);
            metaTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            metaRow.addView(metaTv);

            if (!TextUtils.isEmpty(item.getMood())) {
                TextView moodTv = new TextView(this);
                moodTv.setText(item.getMood().toUpperCase());
                moodTv.setTextSize(9);
                moodTv.setTextColor(colorPrimary);
                moodTv.setBackground(makeBorderedBox(colorCard));
                moodTv.setPadding(dp(7), dp(2), dp(7), dp(2));
                metaRow.addView(moodTv);
            }
            card.addView(metaRow);

            if (!TextUtils.isEmpty(item.getTitle())) {
                TextView titleTv = new TextView(this);
                titleTv.setText(item.getTitle());
                titleTv.setTextColor(colorPrimary);
                titleTv.setTextSize(15);
                titleTv.getPaint().setFakeBoldText(true);
                LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                tLp.topMargin = dp(6);
                titleTv.setLayoutParams(tLp);
                card.addView(titleTv);
            }

            if (!TextUtils.isEmpty(item.getContent())) {
                TextView bodyTv = new TextView(this);
                bodyTv.setText(item.getContent());
                bodyTv.setTextColor(colorMuted);
                bodyTv.setTextSize(13);
                bodyTv.setMaxLines(4);
                bodyTv.setEllipsize(TextUtils.TruncateAt.END);
                bodyTv.setLineSpacing(dp(2), 1f);
                LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                bLp.topMargin = dp(4);
                bodyTv.setLayoutParams(bLp);
                card.addView(bodyTv);
            }

            containerItems.addView(card);
        }
    }

    private void showItemOptionsDialog(JournalNoteItem item) {
        String pinLabel = item.isPinned() ? "Unpin" : "Pin to Top";
        String[] options = {"Edit", pinLabel, "Share", "Delete"};
        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle(TextUtils.isEmpty(item.getTitle())
                        ? (item.isJournal() ? "Journal Entry" : "Note")
                        : item.getTitle())
                .setItems(options, (d, which) -> {
                    if (which == 0) {
                        openEditorDialog(item, item.getType());
                    } else if (which == 1) {
                        item.setPinned(!item.isPinned());
                        prefs.upsertJournalNote(item);
                        renderTabsAndList();
                    } else if (which == 2) {
                        shareItem(item);
                    } else if (which == 3) {
                        confirmDelete(item);
                    }
                })
                .show();
    }

    private void shareItem(JournalNoteItem item) {
        StringBuilder sb = new StringBuilder();
        if (!TextUtils.isEmpty(item.getTitle())) sb.append(item.getTitle()).append("\n\n");
        sb.append(item.getContent());
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("text/plain");
        share.putExtra(Intent.EXTRA_TEXT, sb.toString());
        try {
            startActivity(Intent.createChooser(share, "Share"));
        } catch (Exception ignored) {}
    }

    private void confirmDelete(JournalNoteItem item) {
        new AlertDialog.Builder(this, getDialogTheme())
                .setTitle("Delete Entry")
                .setMessage("Are you sure you want to delete this " + (item.isJournal() ? "journal entry" : "note") + "?")
                .setPositiveButton("Delete", (d, w) -> {
                    prefs.deleteJournalNote(item.getId());
                    renderTabsAndList();
                    Toast.makeText(this, "Deleted", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void openEditorDialog(@Nullable JournalNoteItem existing, int type) {
        openEditorDialog(existing, type, false);
    }

    private void openEditorDialog(@Nullable JournalNoteItem existing, int type, boolean isDraft) {
        boolean isEdit = existing != null && !isDraft;
        boolean isJournal = type == JournalNoteItem.TYPE_JOURNAL;

        ScrollView scroll = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(14), dp(20), dp(8));
        scroll.addView(form);

        EditText titleInput = new EditText(this);
        titleInput.setHint(isJournal ? "Title (optional)" : "Note title");
        titleInput.setTextColor(colorPrimary);
        titleInput.setHintTextColor(colorMuted);
        titleInput.setSingleLine(true);
        if (existing != null) titleInput.setText(existing.getTitle());
        form.addView(titleInput);

        EditText bodyInput = new EditText(this);
        bodyInput.setHint(isJournal ? "Write your reflection..." : "Write your note...");
        bodyInput.setTextColor(colorPrimary);
        bodyInput.setHintTextColor(colorMuted);
        bodyInput.setMinLines(5);
        bodyInput.setGravity(Gravity.TOP | Gravity.START);
        if (existing != null) bodyInput.setText(existing.getContent());
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bodyLp.topMargin = dp(8);
        bodyInput.setLayoutParams(bodyLp);
        form.addView(bodyInput);

        final String[] selectedMood = {existing != null ? existing.getMood() : ""};
        if (isJournal) {
            TextView moodLabel = new TextView(this);
            moodLabel.setText("MOOD (OPTIONAL)");
            moodLabel.setTextSize(10);
            moodLabel.setTextColor(colorMuted);
            LinearLayout.LayoutParams mlLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            mlLp.topMargin = dp(14);
            mlLp.bottomMargin = dp(6);
            moodLabel.setLayoutParams(mlLp);
            form.addView(moodLabel);

            TextView[] moodViews = new TextView[MOODS.length];
            LinearLayout row1 = new LinearLayout(this);
            row1.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout row2 = new LinearLayout(this);
            row2.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams r2Lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            r2Lp.topMargin = dp(6);
            row2.setLayoutParams(r2Lp);

            Runnable refreshMoods = () -> {
                for (int i = 0; i < MOODS.length; i++) {
                    boolean sel = MOODS[i].equals(selectedMood[0]);
                    moodViews[i].setBackground(sel ? makeFilledBox() : makeBorderedBox(colorCard));
                    moodViews[i].setTextColor(sel ? colorBg : colorPrimary);
                }
            };

            for (int i = 0; i < MOODS.length; i++) {
                final String mood = MOODS[i];
                TextView tv = new TextView(this);
                tv.setText(mood);
                tv.setTextSize(11);
                tv.setGravity(Gravity.CENTER);
                tv.setPadding(dp(8), dp(7), dp(8), dp(7));
                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                if (i % 3 != 2) cLp.setMarginEnd(dp(6));
                tv.setLayoutParams(cLp);
                tv.setOnClickListener(v -> {
                    selectedMood[0] = mood.equals(selectedMood[0]) ? "" : mood;
                    refreshMoods.run();
                });
                moodViews[i] = tv;
                if (i < 3) row1.addView(tv);
                else row2.addView(tv);
            }
            refreshMoods.run();
            form.addView(row1);
            form.addView(row2);
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this, getDialogTheme())
                .setTitle(isEdit
                        ? (isJournal ? "Edit Journal Entry" : "Edit Note")
                        : (isJournal ? "New Journal Entry" : "New Note"))
                .setView(scroll)
                .setPositiveButton("Save", (d, w) -> {
                    String title = titleInput.getText().toString().trim();
                    String body = bodyInput.getText().toString().trim();
                    if (title.isEmpty() && body.isEmpty()) {
                        Toast.makeText(this, "Entry is empty", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    long now = System.currentTimeMillis();
                    JournalNoteItem target;
                    if (isEdit) {
                        target = existing;
                        target.setTitle(title);
                        target.setContent(body);
                        target.setMood(selectedMood[0]);
                        target.setUpdatedAt(now);
                    } else {
                        target = new JournalNoteItem(type, title, body, selectedMood[0]);
                    }
                    prefs.upsertJournalNote(target);
                    int pts = (!isEdit && isJournal) ? PointsEngine.awardJournalEntry(prefs) : 0;
                    renderTabsAndList();
                    Toast.makeText(this, pts > 0 ? "Saved (+" + pts + " pts)" : "Saved", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null);

        if (isEdit) {
            builder.setNeutralButton("Delete", (d, w) -> confirmDelete(existing));
        }

        builder.show();
    }
}
