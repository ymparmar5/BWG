package com.example.focus.model;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Local model mirroring the Focus backend permission-gated text chat contract:
 * status = "pending" | "accepted" | "declined".
 * Zero messages may be sent until status == "accepted".
 */
public class ChatConversation {

    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_ACCEPTED = "accepted";
    public static final String STATUS_DECLINED = "declined";

    public static class ChatMessage {
        public final String id;
        public final String sender;
        public final String text;
        public final boolean fromMe;
        public final long createdAtMs;

        public ChatMessage(String id, String sender, String text, boolean fromMe, long createdAtMs) {
            this.id = (id != null && !id.isEmpty()) ? id : UUID.randomUUID().toString();
            this.sender = sender != null ? sender : "";
            this.text = text != null ? text : "";
            this.fromMe = fromMe;
            this.createdAtMs = createdAtMs;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("id", id);
            obj.put("sender", sender);
            obj.put("text", text);
            obj.put("fromMe", fromMe);
            obj.put("createdAtMs", createdAtMs);
            return obj;
        }

        public static ChatMessage fromJson(JSONObject obj) {
            return new ChatMessage(
                    obj.optString("id", UUID.randomUUID().toString()),
                    obj.optString("sender", ""),
                    obj.optString("text", ""),
                    obj.optBoolean("fromMe", false),
                    obj.optLong("createdAtMs", System.currentTimeMillis())
            );
        }
    }

    public final String id;
    public String peerUsername;
    public String status;
    public boolean requestedByMe;
    public String introNote;
    public long updatedAtMs;
    public final List<ChatMessage> messages = new ArrayList<>();

    public ChatConversation(String id,
                            String peerUsername,
                            String status,
                            boolean requestedByMe,
                            String introNote,
                            long updatedAtMs) {
        this.id = (id != null && !id.isEmpty()) ? id : UUID.randomUUID().toString();
        this.peerUsername = normalizeHandle(peerUsername);
        this.status = status != null ? status : STATUS_PENDING;
        this.requestedByMe = requestedByMe;
        this.introNote = introNote != null ? introNote.trim() : "";
        this.updatedAtMs = updatedAtMs;
    }

    public static String normalizeHandle(String raw) {
        if (raw == null) return "";
        String clean = raw.trim().toLowerCase(java.util.Locale.US);
        if (clean.startsWith("@")) clean = clean.substring(1);
        return clean.isEmpty() ? "" : "@" + clean;
    }

    public boolean isAccepted() {
        return STATUS_ACCEPTED.equals(status);
    }

    public boolean isPending() {
        return STATUS_PENDING.equals(status);
    }

    public boolean isIncomingPending() {
        return isPending() && !requestedByMe;
    }

    public boolean isOutgoingPending() {
        return isPending() && requestedByMe;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("peerUsername", peerUsername);
        obj.put("status", status);
        obj.put("requestedByMe", requestedByMe);
        obj.put("introNote", introNote);
        obj.put("updatedAtMs", updatedAtMs);
        JSONArray arr = new JSONArray();
        for (ChatMessage m : messages) {
            arr.put(m.toJson());
        }
        obj.put("messages", arr);
        return obj;
    }

    public static ChatConversation fromJson(JSONObject obj) {
        ChatConversation c = new ChatConversation(
                obj.optString("id", UUID.randomUUID().toString()),
                obj.optString("peerUsername", ""),
                obj.optString("status", STATUS_PENDING),
                obj.optBoolean("requestedByMe", false),
                obj.optString("introNote", ""),
                obj.optLong("updatedAtMs", System.currentTimeMillis())
        );
        JSONArray arr = obj.optJSONArray("messages");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject m = arr.optJSONObject(i);
                if (m != null) c.messages.add(ChatMessage.fromJson(m));
            }
        }
        return c;
    }
}
