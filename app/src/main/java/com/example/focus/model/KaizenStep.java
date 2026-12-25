package com.example.focus.model;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

public class KaizenStep {
    private final String id;
    private String title;
    private int estimatedMinutes;
    private long actualDurationMs;
    private boolean completed;
    private long startedAtMs;

    public KaizenStep(String title, int estimatedMinutes) {
        this(UUID.randomUUID().toString(), title, estimatedMinutes, 0L, false, 0L);
    }

    public KaizenStep(String id,
                      String title,
                      int estimatedMinutes,
                      long actualDurationMs,
                      boolean completed,
                      long startedAtMs) {
        this.id = (id == null || id.trim().isEmpty()) ? UUID.randomUUID().toString() : id;
        this.title = title != null ? title.trim() : "";
        this.estimatedMinutes = Math.max(1, estimatedMinutes);
        this.actualDurationMs = Math.max(0L, actualDurationMs);
        this.completed = completed;
        this.startedAtMs = Math.max(0L, startedAtMs);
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

    public int getEstimatedMinutes() {
        return estimatedMinutes;
    }

    public void setEstimatedMinutes(int estimatedMinutes) {
        this.estimatedMinutes = Math.max(1, estimatedMinutes);
    }

    public long getActualDurationMs() {
        return actualDurationMs;
    }

    public void setActualDurationMs(long actualDurationMs) {
        this.actualDurationMs = Math.max(0L, actualDurationMs);
    }

    public boolean isCompleted() {
        return completed;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }

    public long getStartedAtMs() {
        return startedAtMs;
    }

    public boolean isRunning() {
        return startedAtMs > 0L;
    }

    public long getLiveActualMs(long nowMs) {
        if (startedAtMs > 0L && nowMs > startedAtMs) {
            return actualDurationMs + (nowMs - startedAtMs);
        }
        return actualDurationMs;
    }

    public void start(long nowMs) {
        if (startedAtMs <= 0L) {
            startedAtMs = nowMs;
        }
    }

    public long stop(long nowMs) {
        if (startedAtMs <= 0L) {
            return 0L;
        }
        long delta = nowMs > startedAtMs ? (nowMs - startedAtMs) : 0L;
        actualDurationMs += delta;
        startedAtMs = 0L;
        return delta;
    }

    public JSONObject toJsonObject() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("title", title);
        obj.put("estimatedMinutes", estimatedMinutes);
        obj.put("actualDurationMs", actualDurationMs);
        obj.put("completed", completed);
        obj.put("startedAtMs", startedAtMs);
        return obj;
    }

    public static KaizenStep fromJsonObject(JSONObject obj) {
        return new KaizenStep(
                obj.optString("id", UUID.randomUUID().toString()),
                obj.optString("title", ""),
                obj.optInt("estimatedMinutes", 5),
                obj.optLong("actualDurationMs", 0L),
                obj.optBoolean("completed", false),
                obj.optLong("startedAtMs", 0L)
        );
    }
}
