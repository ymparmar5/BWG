package com.example.focus.model;

import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;

/**
 * A positive life milestone or gratitude win (e.g. "I passed with 90%!").
 * Includes an isPublic flag so entries are ready for Phase 2 read-only community profiles.
 */
public class GratitudeWinItem {

    public static final String CAT_ACADEMIC = "ACADEMIC";
    public static final String CAT_HABIT = "HABIT";
    public static final String CAT_HEALTH = "HEALTH";
    public static final String CAT_GRATITUDE = "GRATITUDE";
    public static final String CAT_PERSONAL = "PERSONAL";

    private final String id;
    private String message;
    private String category;
    private boolean isPublic;
    private int reactionsCount;
    private final long createdAt;

    public GratitudeWinItem(String message, String category, boolean isPublic) {
        this(UUID.randomUUID().toString(), message, category, isPublic, 0, System.currentTimeMillis());
    }

    public GratitudeWinItem(String id, String message, String category, boolean isPublic, int reactionsCount, long createdAt) {
        this.id = (id != null && !id.isEmpty()) ? id : UUID.randomUUID().toString();
        this.message = message != null ? message.trim() : "";
        this.category = (category != null && !category.trim().isEmpty()) ? category.trim().toUpperCase(Locale.US) : CAT_PERSONAL;
        this.isPublic = isPublic;
        this.reactionsCount = Math.max(0, reactionsCount);
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message != null ? message.trim() : "";
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = (category != null && !category.trim().isEmpty()) ? category.trim().toUpperCase(Locale.US) : CAT_PERSONAL;
    }

    public boolean isPublic() {
        return isPublic;
    }

    public void setPublic(boolean isPublic) {
        this.isPublic = isPublic;
    }

    public int getReactionsCount() {
        return reactionsCount;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public String getFormattedDate() {
        return new SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(new Date(createdAt));
    }

    public JSONObject toJsonObject() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("message", message);
        obj.put("category", category);
        obj.put("isPublic", isPublic);
        obj.put("reactionsCount", reactionsCount);
        obj.put("createdAt", createdAt);
        return obj;
    }

    public static GratitudeWinItem fromJsonObject(JSONObject obj) {
        if (obj == null) return new GratitudeWinItem("", CAT_PERSONAL, true);
        return new GratitudeWinItem(
                obj.optString("id", UUID.randomUUID().toString()),
                obj.optString("message", ""),
                obj.optString("category", CAT_PERSONAL),
                obj.optBoolean("isPublic", true),
                obj.optInt("reactionsCount", 0),
                obj.optLong("createdAt", System.currentTimeMillis())
        );
    }
}
