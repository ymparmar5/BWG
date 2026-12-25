package com.example.focus.model;

import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class JournalNoteItem {
    public static final int TYPE_JOURNAL = 0;
    public static final int TYPE_NOTE = 1;

    private final String id;
    private final int type;
    private String title;
    private String content;
    private String mood;
    private boolean pinned;
    private final long createdAt;
    private long updatedAt;

    public JournalNoteItem(int type, String title, String content, String mood) {
        this(UUID.randomUUID().toString(), type, title, content, mood, false,
                System.currentTimeMillis(), System.currentTimeMillis());
    }

    public JournalNoteItem(String id, int type, String title, String content, String mood,
                           boolean pinned, long createdAt, long updatedAt) {
        this.id = id != null && !id.isEmpty() ? id : UUID.randomUUID().toString();
        this.type = type == TYPE_NOTE ? TYPE_NOTE : TYPE_JOURNAL;
        this.title = title != null ? title : "";
        this.content = content != null ? content : "";
        this.mood = mood != null ? mood : "";
        this.pinned = pinned;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public String getId() {
        return id;
    }

    public int getType() {
        return type;
    }

    public boolean isJournal() {
        return type == TYPE_JOURNAL;
    }

    public boolean isNote() {
        return type == TYPE_NOTE;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title != null ? title : "";
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content != null ? content : "";
    }

    public String getMood() {
        return mood;
    }

    public void setMood(String mood) {
        this.mood = mood != null ? mood : "";
    }

    public boolean isPinned() {
        return pinned;
    }

    public void setPinned(boolean pinned) {
        this.pinned = pinned;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(long updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getFormattedDate() {
        SimpleDateFormat sdf = new SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault());
        return sdf.format(new Date(createdAt));
    }

    public String getFormattedTime() {
        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm", Locale.getDefault());
        return sdf.format(new Date(updatedAt));
    }

    public String getDateKey() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        return sdf.format(new Date(createdAt));
    }

    public JSONObject toJsonObject() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("type", type);
        obj.put("title", title);
        obj.put("content", content);
        obj.put("mood", mood);
        obj.put("pinned", pinned);
        obj.put("createdAt", createdAt);
        obj.put("updatedAt", updatedAt);
        return obj;
    }

    public static JournalNoteItem fromJsonObject(JSONObject obj) {
        if (obj == null) return new JournalNoteItem(TYPE_NOTE, "", "", "");
        return new JournalNoteItem(
                obj.optString("id", UUID.randomUUID().toString()),
                obj.optInt("type", TYPE_JOURNAL),
                obj.optString("title", ""),
                obj.optString("content", ""),
                obj.optString("mood", ""),
                obj.optBoolean("pinned", false),
                obj.optLong("createdAt", System.currentTimeMillis()),
                obj.optLong("updatedAt", System.currentTimeMillis())
        );
    }

    public static List<JournalNoteItem> filterAndSort(List<JournalNoteItem> all, int type, String query) {
        List<JournalNoteItem> out = new ArrayList<>();
        String q = query != null ? query.trim().toLowerCase(Locale.US) : "";
        if (all != null) {
            for (JournalNoteItem item : all) {
                if (item.getType() != type) continue;
                if (!q.isEmpty()) {
                    boolean matchTitle = item.getTitle().toLowerCase(Locale.US).contains(q);
                    boolean matchBody = item.getContent().toLowerCase(Locale.US).contains(q);
                    boolean matchMood = item.getMood().toLowerCase(Locale.US).contains(q);
                    if (!matchTitle && !matchBody && !matchMood) continue;
                }
                out.add(item);
            }
        }
        Collections.sort(out, (a, b) -> {
            if (a.isPinned() != b.isPinned()) {
                return a.isPinned() ? -1 : 1;
            }
            return Long.compare(b.getUpdatedAt(), a.getUpdatedAt());
        });
        return out;
    }
}
