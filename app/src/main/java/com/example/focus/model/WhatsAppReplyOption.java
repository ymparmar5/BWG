package com.example.focus.model;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class WhatsAppReplyOption {
    private final String id;
    private String label;
    private String replyText;
    private boolean enabled;

    public WhatsAppReplyOption(String label, String replyText, boolean enabled) {
        this(UUID.randomUUID().toString(), label, replyText, enabled);
    }

    public WhatsAppReplyOption(String id, String label, String replyText, boolean enabled) {
        this.id = (id == null || id.trim().isEmpty()) ? UUID.randomUUID().toString() : id;
        this.label = label != null ? label.trim() : "";
        this.replyText = replyText != null ? replyText.trim() : "";
        this.enabled = enabled;
    }

    public String getId() {
        return id;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label != null ? label.trim() : "";
    }

    public String getReplyText() {
        return replyText;
    }

    public void setReplyText(String replyText) {
        this.replyText = replyText != null ? replyText.trim() : "";
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public JSONObject toJsonObject() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("label", label);
        obj.put("replyText", replyText);
        obj.put("enabled", enabled);
        return obj;
    }

    public static WhatsAppReplyOption fromJsonObject(JSONObject obj) {
        String id = obj.optString("id", UUID.randomUUID().toString());
        String label = obj.optString("label", "");
        String replyText = obj.optString("replyText", "");
        boolean enabled = obj.optBoolean("enabled", true);
        return new WhatsAppReplyOption(id, label, replyText, enabled);
    }

    public static List<WhatsAppReplyOption> createDefaultOptions() {
        List<WhatsAppReplyOption> list = new ArrayList<>();
        list.add(new WhatsAppReplyOption(
                "opt_appointment",
                "Ask for Appointment",
                "Hi! I'm currently unavailable. If you'd like to schedule an appointment, please reply with your preferred date and time.",
                true
        ));
        list.add(new WhatsAppReplyOption(
                "opt_important",
                "Is This Work Important?",
                "Got your message. If this is urgent or important work, please call me directly or reply with 'URGENT' and brief details.",
                true
        ));
        list.add(new WhatsAppReplyOption(
                "opt_call_later",
                "Will Call Later",
                "Thanks for reaching out! I'm busy right now and will call you back later.",
                true
        ));
        list.add(new WhatsAppReplyOption(
                "opt_meeting",
                "Busy / In a Meeting",
                "I'm currently in a focus session / meeting and will reply as soon as I'm free.",
                true
        ));
        list.add(new WhatsAppReplyOption(
                "opt_details",
                "Leave Details",
                "Please drop your full message or details here and I'll check it during my next break.",
                true
        ));
        return list;
    }
}
