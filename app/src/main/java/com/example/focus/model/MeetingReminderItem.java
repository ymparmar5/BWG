package com.example.focus.model;

import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;

/**
 * Local meeting reminder entry scheduled via AlarmManager.
 */
public class MeetingReminderItem {

    private final String id;
    private String title;
    private long meetingTimeMs;
    private int remindBeforeMinutes;
    private String locationOrLink;
    private String notes;
    private boolean completed;
    private final long createdAt;

    public MeetingReminderItem(String title,
                               long meetingTimeMs,
                               int remindBeforeMinutes,
                               String locationOrLink,
                               String notes) {
        this(UUID.randomUUID().toString(), title, meetingTimeMs, remindBeforeMinutes,
                locationOrLink, notes, false, System.currentTimeMillis());
    }

    public MeetingReminderItem(String id,
                               String title,
                               long meetingTimeMs,
                               int remindBeforeMinutes,
                               String locationOrLink,
                               String notes,
                               boolean completed,
                               long createdAt) {
        this.id = (id != null && !id.isEmpty()) ? id : UUID.randomUUID().toString();
        this.title = title != null ? title.trim() : "";
        this.meetingTimeMs = meetingTimeMs;
        this.remindBeforeMinutes = Math.max(0, remindBeforeMinutes);
        this.locationOrLink = locationOrLink != null ? locationOrLink.trim() : "";
        this.notes = notes != null ? notes.trim() : "";
        this.completed = completed;
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title != null ? title.trim() : "";
    }

    public long getMeetingTimeMs() {
        return meetingTimeMs;
    }

    public void setMeetingTimeMs(long meetingTimeMs) {
        this.meetingTimeMs = meetingTimeMs;
    }

    public int getRemindBeforeMinutes() {
        return remindBeforeMinutes;
    }

    public void setRemindBeforeMinutes(int remindBeforeMinutes) {
        this.remindBeforeMinutes = Math.max(0, remindBeforeMinutes);
    }

    public String getLocationOrLink() {
        return locationOrLink;
    }

    public void setLocationOrLink(String locationOrLink) {
        this.locationOrLink = locationOrLink != null ? locationOrLink.trim() : "";
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes != null ? notes.trim() : "";
    }

    public boolean isCompleted() {
        return completed;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public long getTriggerTimeMs() {
        return meetingTimeMs - (remindBeforeMinutes * 60_000L);
    }

    public boolean isPastDue(long nowMs) {
        return !completed && meetingTimeMs < nowMs;
    }

    public String getFormattedDateTime() {
        return new SimpleDateFormat("EEE, MMM d · HH:mm", Locale.getDefault()).format(new Date(meetingTimeMs));
    }

    public String getFormattedTimeOnly() {
        return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(meetingTimeMs));
    }

    public String getFormattedRemindBefore() {
        if (remindBeforeMinutes <= 0) return "At start time";
        if (remindBeforeMinutes == 60) return "1h before";
        return remindBeforeMinutes + "m before";
    }

    public JSONObject toJsonObject() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("title", title);
        obj.put("meetingTimeMs", meetingTimeMs);
        obj.put("remindBeforeMinutes", remindBeforeMinutes);
        obj.put("locationOrLink", locationOrLink);
        obj.put("notes", notes);
        obj.put("completed", completed);
        obj.put("createdAt", createdAt);
        return obj;
    }

    public static MeetingReminderItem fromJsonObject(JSONObject obj) {
        if (obj == null) {
            return new MeetingReminderItem("", System.currentTimeMillis(), 10, "", "");
        }
        return new MeetingReminderItem(
                obj.optString("id", UUID.randomUUID().toString()),
                obj.optString("title", ""),
                obj.optLong("meetingTimeMs", System.currentTimeMillis()),
                obj.optInt("remindBeforeMinutes", 10),
                obj.optString("locationOrLink", ""),
                obj.optString("notes", ""),
                obj.optBoolean("completed", false),
                obj.optLong("createdAt", System.currentTimeMillis())
        );
    }
}
