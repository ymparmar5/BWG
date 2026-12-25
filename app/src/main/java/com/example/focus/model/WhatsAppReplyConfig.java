package com.example.focus.model;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class WhatsAppReplyConfig {

    public static final int TARGET_ALL = 0;
    public static final int TARGET_SELECTED_ONLY = 1;
    public static final int TARGET_EXCLUDE_SELECTED = 2;
    public static final int TARGET_UNKNOWN_ONLY = 3;

    public static final int REPLY_MODE_MCQ_MENU = 0;
    public static final int REPLY_MODE_DIRECT = 1;

    public static final String DEFAULT_MENU_INTRO =
            "Hi! I'm currently busy. Please reply with a number to select an option:";

    private boolean enabled;
    private int targetMode;
    private int replyMode;
    private boolean includeWhatsAppBusiness;
    private boolean replyToGroups;
    private boolean onlyDuringFocusOrBedtime;
    private int cooldownMinutes;
    private String menuIntro;
    private String directOptionId;
    private final List<String> selectedContacts;
    private final List<WhatsAppReplyOption> options;

    public WhatsAppReplyConfig() {
        this.enabled = false;
        this.targetMode = TARGET_ALL;
        this.replyMode = REPLY_MODE_MCQ_MENU;
        this.includeWhatsAppBusiness = true;
        this.replyToGroups = false;
        this.onlyDuringFocusOrBedtime = false;
        this.cooldownMinutes = 5;
        this.menuIntro = DEFAULT_MENU_INTRO;
        this.selectedContacts = new ArrayList<>();
        this.options = WhatsAppReplyOption.createDefaultOptions();
        this.directOptionId = this.options.isEmpty() ? "" : this.options.get(0).getId();
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getTargetMode() {
        return targetMode;
    }

    public void setTargetMode(int targetMode) {
        this.targetMode = targetMode;
    }

    public int getReplyMode() {
        return replyMode;
    }

    public void setReplyMode(int replyMode) {
        this.replyMode = replyMode;
    }

    public boolean isIncludeWhatsAppBusiness() {
        return includeWhatsAppBusiness;
    }

    public void setIncludeWhatsAppBusiness(boolean includeWhatsAppBusiness) {
        this.includeWhatsAppBusiness = includeWhatsAppBusiness;
    }

    public boolean isReplyToGroups() {
        return replyToGroups;
    }

    public void setReplyToGroups(boolean replyToGroups) {
        this.replyToGroups = replyToGroups;
    }

    public boolean isOnlyDuringFocusOrBedtime() {
        return onlyDuringFocusOrBedtime;
    }

    public void setOnlyDuringFocusOrBedtime(boolean onlyDuringFocusOrBedtime) {
        this.onlyDuringFocusOrBedtime = onlyDuringFocusOrBedtime;
    }

    public int getCooldownMinutes() {
        return cooldownMinutes;
    }

    public void setCooldownMinutes(int cooldownMinutes) {
        this.cooldownMinutes = Math.max(0, cooldownMinutes);
    }

    public String getMenuIntro() {
        return (menuIntro == null || menuIntro.trim().isEmpty()) ? DEFAULT_MENU_INTRO : menuIntro;
    }

    public void setMenuIntro(String menuIntro) {
        this.menuIntro = menuIntro != null ? menuIntro.trim() : DEFAULT_MENU_INTRO;
    }

    public String getDirectOptionId() {
        return directOptionId != null ? directOptionId : "";
    }

    public void setDirectOptionId(String directOptionId) {
        this.directOptionId = directOptionId != null ? directOptionId : "";
    }

    public List<String> getSelectedContacts() {
        return selectedContacts;
    }

    public void addSelectedContact(String contact) {
        if (contact == null) return;
        String trimmed = contact.trim();
        if (trimmed.isEmpty()) return;
        for (String existing : selectedContacts) {
            if (existing.equalsIgnoreCase(trimmed)) {
                return;
            }
        }
        selectedContacts.add(trimmed);
    }

    public void removeSelectedContact(String contact) {
        if (contact == null) return;
        for (int i = selectedContacts.size() - 1; i >= 0; i--) {
            if (selectedContacts.get(i).equalsIgnoreCase(contact.trim())) {
                selectedContacts.remove(i);
            }
        }
    }

    public List<WhatsAppReplyOption> getOptions() {
        return options;
    }

    public List<WhatsAppReplyOption> getEnabledOptions() {
        List<WhatsAppReplyOption> enabledList = new ArrayList<>();
        for (WhatsAppReplyOption opt : options) {
            if (opt.isEnabled() && !opt.getLabel().isEmpty() && !opt.getReplyText().isEmpty()) {
                enabledList.add(opt);
            }
        }
        return enabledList;
    }

    public WhatsAppReplyOption getDirectOption() {
        if (directOptionId != null && !directOptionId.isEmpty()) {
            for (WhatsAppReplyOption opt : options) {
                if (opt.getId().equals(directOptionId) && !opt.getReplyText().isEmpty()) {
                    return opt;
                }
            }
        }
        List<WhatsAppReplyOption> enabledList = getEnabledOptions();
        if (!enabledList.isEmpty()) {
            return enabledList.get(0);
        }
        return options.isEmpty() ? null : options.get(0);
    }

    public String buildMcqMenuMessage() {
        List<WhatsAppReplyOption> enabledList = getEnabledOptions();
        if (enabledList.isEmpty()) {
            WhatsAppReplyOption direct = getDirectOption();
            return direct != null ? direct.getReplyText() : getMenuIntro();
        }
        StringBuilder sb = new StringBuilder();
        sb.append(getMenuIntro());
        for (int i = 0; i < enabledList.size(); i++) {
            sb.append("\n").append(i + 1).append(". ").append(enabledList.get(i).getLabel());
        }
        return sb.toString();
    }

    public JSONObject toJsonObject() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("enabled", enabled);
        obj.put("targetMode", targetMode);
        obj.put("replyMode", replyMode);
        obj.put("includeWhatsAppBusiness", includeWhatsAppBusiness);
        obj.put("replyToGroups", replyToGroups);
        obj.put("onlyDuringFocusOrBedtime", onlyDuringFocusOrBedtime);
        obj.put("cooldownMinutes", cooldownMinutes);
        obj.put("menuIntro", menuIntro);
        obj.put("directOptionId", directOptionId);

        JSONArray contactsArr = new JSONArray();
        for (String c : selectedContacts) {
            contactsArr.put(c);
        }
        obj.put("selectedContacts", contactsArr);

        JSONArray optionsArr = new JSONArray();
        for (WhatsAppReplyOption opt : options) {
            optionsArr.put(opt.toJsonObject());
        }
        obj.put("options", optionsArr);
        return obj;
    }

    public static WhatsAppReplyConfig fromJsonObject(JSONObject obj) {
        WhatsAppReplyConfig cfg = new WhatsAppReplyConfig();
        if (obj == null) return cfg;

        cfg.enabled = obj.optBoolean("enabled", false);
        cfg.targetMode = obj.optInt("targetMode", TARGET_ALL);
        cfg.replyMode = obj.optInt("replyMode", REPLY_MODE_MCQ_MENU);
        cfg.includeWhatsAppBusiness = obj.optBoolean("includeWhatsAppBusiness", true);
        cfg.replyToGroups = obj.optBoolean("replyToGroups", false);
        cfg.onlyDuringFocusOrBedtime = obj.optBoolean("onlyDuringFocusOrBedtime", false);
        cfg.cooldownMinutes = Math.max(0, obj.optInt("cooldownMinutes", 5));
        cfg.menuIntro = obj.optString("menuIntro", DEFAULT_MENU_INTRO);
        cfg.directOptionId = obj.optString("directOptionId", "");

        cfg.selectedContacts.clear();
        JSONArray contactsArr = obj.optJSONArray("selectedContacts");
        if (contactsArr != null) {
            for (int i = 0; i < contactsArr.length(); i++) {
                String c = contactsArr.optString(i, "").trim();
                if (!c.isEmpty()) {
                    cfg.selectedContacts.add(c);
                }
            }
        }

        JSONArray optionsArr = obj.optJSONArray("options");
        if (optionsArr != null && optionsArr.length() > 0) {
            cfg.options.clear();
            for (int i = 0; i < optionsArr.length(); i++) {
                JSONObject optObj = optionsArr.optJSONObject(i);
                if (optObj != null) {
                    cfg.options.add(WhatsAppReplyOption.fromJsonObject(optObj));
                }
            }
        }

        return cfg;
    }
}
