package com.example.focus.model;

import org.json.JSONException;
import org.json.JSONObject;

public class WhatsAppReplyLogItem {
    private final String sender;
    private final String incomingText;
    private final String replySent;
    private final long timestampMs;

    public WhatsAppReplyLogItem(String sender, String incomingText, String replySent, long timestampMs) {
        this.sender = sender != null ? sender : "";
        this.incomingText = incomingText != null ? incomingText : "";
        this.replySent = replySent != null ? replySent : "";
        this.timestampMs = timestampMs;
    }

    public String getSender() {
        return sender;
    }

    public String getIncomingText() {
        return incomingText;
    }

    public String getReplySent() {
        return replySent;
    }

    public long getTimestampMs() {
        return timestampMs;
    }

    public JSONObject toJsonObject() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("sender", sender);
        obj.put("incomingText", incomingText);
        obj.put("replySent", replySent);
        obj.put("timestampMs", timestampMs);
        return obj;
    }

    public static WhatsAppReplyLogItem fromJsonObject(JSONObject obj) {
        return new WhatsAppReplyLogItem(
                obj.optString("sender", ""),
                obj.optString("incomingText", ""),
                obj.optString("replySent", ""),
                obj.optLong("timestampMs", 0L)
        );
    }
}
