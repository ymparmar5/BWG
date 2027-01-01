package com.example.focus.engine;

import com.example.focus.data.FocusPreferences;
import com.example.focus.model.BlockProfile;
import com.example.focus.model.GratitudeWinItem;
import com.example.focus.model.HabitItem;
import com.example.focus.model.JournalNoteItem;
import com.example.focus.model.TodoItem;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Portable local JSON backup / restore for Journal, Notes, Tasks, Block Profiles,
 * Custom Blocked Domains, and Home Screen Customization.
 * Always-on 18+ safety protection can never be disabled by an imported backup.
 */
public class FocusBackupEngine {

    public static final int SCHEMA_VERSION = 1;

    public static class BackupData {
        public int schemaVersion = SCHEMA_VERSION;
        public long exportedAt = 0L;
        public final List<JournalNoteItem> journalNotes = new ArrayList<>();
        public final List<TodoItem> todos = new ArrayList<>();
        public final List<BlockProfile> blockProfiles = new ArrayList<>();
        public final List<GratitudeWinItem> gratitudeWins = new ArrayList<>();
        public final List<HabitItem> habits = new ArrayList<>();
        public final List<String> customBlockedDomains = new ArrayList<>();
        public final List<String> whitelistedApps = new ArrayList<>();
        public final List<String> blockedApps = new ArrayList<>();
        public final List<String> hiddenApps = new ArrayList<>();
        public final List<String> favorites = new ArrayList<>();
        public String activeExperimentJson = "";
        public String subscriptionStateJson = "";
        public JSONObject homeSettings = new JSONObject();
    }

    public static class ImportResult {
        public final boolean success;
        public final String message;
        public final int journalCount;
        public final int taskCount;
        public final int profileCount;
        public final int customDomainCount;

        public ImportResult(boolean success, String message, int journalCount, int taskCount, int profileCount, int customDomainCount) {
            this.success = success;
            this.message = message;
            this.journalCount = journalCount;
            this.taskCount = taskCount;
            this.profileCount = profileCount;
            this.customDomainCount = customDomainCount;
        }
    }

    public static String exportToJson(FocusPreferences prefs, long nowMs) throws JSONException {
        JSONObject root = new JSONObject();
        root.put("app", "Focus");
        root.put("schemaVersion", SCHEMA_VERSION);
        root.put("exportedAt", nowMs);

        JSONArray jnArr = new JSONArray();
        for (JournalNoteItem item : prefs.getJournalNotes()) {
            jnArr.put(item.toJsonObject());
        }
        root.put("journalNotes", jnArr);

        JSONArray todoArr = new JSONArray();
        for (TodoItem todo : prefs.getTodoList()) {
            todoArr.put(todo.toJsonObject());
        }
        root.put("todos", todoArr);

        JSONArray profileArr = new JSONArray();
        for (BlockProfile p : prefs.getBlockProfiles()) {
            profileArr.put(p.toJsonObject());
        }
        root.put("blockProfiles", profileArr);

        JSONArray customDomainsArr = new JSONArray();
        for (String d : prefs.getCustomBlockedDomains()) {
            customDomainsArr.put(d);
        }
        root.put("customBlockedDomains", customDomainsArr);

        JSONArray winsArr = new JSONArray();
        for (GratitudeWinItem win : prefs.getGratitudeWins()) {
            winsArr.put(win.toJsonObject());
        }
        root.put("gratitudeWins", winsArr);

        JSONArray habitsArr = new JSONArray();
        for (HabitItem habit : prefs.getHabits()) {
            habitsArr.put(habit.toJsonObject());
        }
        root.put("habits", habitsArr);

        root.put("whitelistedApps", new JSONArray(prefs.getProductiveApps()));
        root.put("blockedApps", new JSONArray(prefs.getBlockedApps()));
        root.put("hiddenApps", new JSONArray(prefs.getHiddenApps()));
        root.put("favorites", new JSONArray(prefs.getFavorites()));
        root.put("activeExperimentJson", prefs.getActiveExperimentJson());
        root.put("subscriptionStateJson", prefs.getSubscriptionStateJson());

        JSONObject home = new JSONObject();
        home.put("darkMode", prefs.isDarkMode());
        home.put("alignment", prefs.getHomeAlignment());
        home.put("favTextSizeSp", prefs.getHomeFavTextSizeSp());
        home.put("favSpacingDp", prefs.getHomeFavSpacingDp());
        home.put("maxFavorites", prefs.getHomeMaxFavorites());
        home.put("clockSizeSp", prefs.getHomeClockSizeSp());
        home.put("clockFormat", prefs.getHomeClockFormat());
        home.put("showClockMeta", prefs.isHomeShowClockMeta());
        home.put("showDate", prefs.isHomeShowDate());
        home.put("showScreenTime", prefs.isHomeShowScreenTime());
        home.put("showBrain", prefs.isHomeShowBrain());
        home.put("showShortcuts", prefs.isHomeShowShortcuts());
        home.put("bgDark", prefs.getHomeBgToneDark());
        home.put("bgLight", prefs.getHomeBgToneLight());
        home.put("greeting", prefs.getHomeGreeting());
        home.put("timeExpiredAction", prefs.getTimeExpiredAction());
        home.put("appTimePromptEnabled", prefs.isAppTimePromptEnabled());
        home.put("hapticBreathingEnabled", prefs.isHapticBreathingEnabled());
        home.put("globalIfThenPlan", prefs.getGlobalIfThenPlan());
        home.put("notifBatchEnabled", prefs.isNotifBatchEnabled());
        home.put("notifBatchTimes", prefs.getNotifBatchTimes());
        home.put("morningAnchorEnabled", prefs.isMorningAnchorEnabled());
        home.put("morningAnchorStartH", prefs.getMorningAnchorStartHour());
        home.put("morningAnchorStartM", prefs.getMorningAnchorStartMinute());
        home.put("bedtimeWindDownEnabled", prefs.isBedtimeWindDownEnabled());
        home.put("ambientNoiseMode", prefs.getAmbientNoiseMode());
        root.put("homeSettings", home);

        return root.toString(2);
    }

    public static BackupData parseBackupJson(String json) throws JSONException {
        if (json == null || json.trim().isEmpty()) {
            throw new JSONException("Backup file is empty");
        }
        JSONObject root = new JSONObject(json);
        String app = root.optString("app", "");
        if (!app.isEmpty() && !"Focus".equalsIgnoreCase(app)) {
            throw new JSONException("Not a Focus backup file");
        }
        int version = root.optInt("schemaVersion", 0);
        if (version <= 0 || version > SCHEMA_VERSION) {
            throw new JSONException("Unsupported backup version: " + version);
        }

        BackupData data = new BackupData();
        data.schemaVersion = version;
        data.exportedAt = root.optLong("exportedAt", 0L);

        JSONArray jnArr = root.optJSONArray("journalNotes");
        if (jnArr != null) {
            for (int i = 0; i < jnArr.length(); i++) {
                JSONObject obj = jnArr.optJSONObject(i);
                if (obj != null) data.journalNotes.add(JournalNoteItem.fromJsonObject(obj));
            }
        }

        JSONArray todoArr = root.optJSONArray("todos");
        if (todoArr != null) {
            for (int i = 0; i < todoArr.length(); i++) {
                JSONObject obj = todoArr.optJSONObject(i);
                if (obj != null) data.todos.add(TodoItem.fromJsonObject(obj));
            }
        }

        JSONArray profileArr = root.optJSONArray("blockProfiles");
        if (profileArr != null) {
            for (int i = 0; i < profileArr.length(); i++) {
                JSONObject obj = profileArr.optJSONObject(i);
                if (obj != null) data.blockProfiles.add(BlockProfile.fromJsonObject(obj));
            }
        }

        JSONArray domainArr = root.optJSONArray("customBlockedDomains");
        if (domainArr != null) {
            for (int i = 0; i < domainArr.length(); i++) {
                String d = domainArr.optString(i, "").trim().toLowerCase(java.util.Locale.US);
                if (!d.isEmpty()) data.customBlockedDomains.add(d);
            }
        }

        JSONArray winsArr = root.optJSONArray("gratitudeWins");
        if (winsArr != null) {
            for (int i = 0; i < winsArr.length(); i++) {
                JSONObject obj = winsArr.optJSONObject(i);
                if (obj != null) data.gratitudeWins.add(GratitudeWinItem.fromJsonObject(obj));
            }
        }

        JSONArray habitsArr = root.optJSONArray("habits");
        if (habitsArr != null) {
            for (int i = 0; i < habitsArr.length(); i++) {
                JSONObject obj = habitsArr.optJSONObject(i);
                if (obj != null) data.habits.add(HabitItem.fromJsonObject(obj));
            }
        }

        readStringList(root.optJSONArray("whitelistedApps"), data.whitelistedApps);
        readStringList(root.optJSONArray("blockedApps"), data.blockedApps);
        readStringList(root.optJSONArray("hiddenApps"), data.hiddenApps);
        readStringList(root.optJSONArray("favorites"), data.favorites);
        data.activeExperimentJson = root.optString("activeExperimentJson", "");
        data.subscriptionStateJson = root.optString("subscriptionStateJson", "");

        JSONObject home = root.optJSONObject("homeSettings");
        if (home != null) {
            data.homeSettings = home;
        }
        return data;
    }

    public static ImportResult applyBackup(FocusPreferences prefs, String json, boolean replaceExisting) {
        try {
            BackupData data = parseBackupJson(json);

            // Journal & Notes
            if (replaceExisting) {
                prefs.saveJournalNotes(data.journalNotes);
            } else {
                Map<String, JournalNoteItem> merged = new LinkedHashMap<>();
                for (JournalNoteItem cur : prefs.getJournalNotes()) merged.put(cur.getId(), cur);
                for (JournalNoteItem incoming : data.journalNotes) {
                    JournalNoteItem prev = merged.get(incoming.getId());
                    if (prev == null || incoming.getUpdatedAt() >= prev.getUpdatedAt()) {
                        merged.put(incoming.getId(), incoming);
                    }
                }
                prefs.saveJournalNotes(new ArrayList<>(merged.values()));
            }

            // Tasks
            if (replaceExisting) {
                prefs.saveTodoList(data.todos);
            } else {
                Map<String, TodoItem> merged = new LinkedHashMap<>();
                for (TodoItem cur : prefs.getTodoList()) merged.put(cur.getId(), cur);
                for (TodoItem incoming : data.todos) merged.put(incoming.getId(), incoming);
                prefs.saveTodoList(new ArrayList<>(merged.values()));
            }

            // Block Profiles
            if (replaceExisting) {
                prefs.saveBlockProfiles(data.blockProfiles);
            } else {
                Map<String, BlockProfile> merged = new HashMap<>();
                for (BlockProfile cur : prefs.getBlockProfiles()) merged.put(cur.getId(), cur);
                for (BlockProfile incoming : data.blockProfiles) merged.put(incoming.getId(), incoming);
                prefs.saveBlockProfiles(new ArrayList<>(merged.values()));
            }

            // Custom blocked domains are STRICTLY additive (never drop existing blocks)
            for (String domain : data.customBlockedDomains) {
                prefs.addCustomBlockedDomain(domain);
            }

            // Gratitude wins
            if (replaceExisting) {
                prefs.saveGratitudeWins(data.gratitudeWins);
            } else {
                Map<String, GratitudeWinItem> merged = new LinkedHashMap<>();
                for (GratitudeWinItem cur : prefs.getGratitudeWins()) merged.put(cur.getId(), cur);
                for (GratitudeWinItem incoming : data.gratitudeWins) merged.put(incoming.getId(), incoming);
                prefs.saveGratitudeWins(new ArrayList<>(merged.values()));
            }

            // Habits & recurring goals
            if (replaceExisting) {
                prefs.saveHabits(data.habits);
            } else if (!data.habits.isEmpty()) {
                Map<String, HabitItem> merged = new LinkedHashMap<>();
                for (HabitItem cur : prefs.getHabits()) merged.put(cur.getId(), cur);
                for (HabitItem incoming : data.habits) {
                    HabitItem prev = merged.get(incoming.getId());
                    if (prev == null) {
                        merged.put(incoming.getId(), incoming);
                    } else {
                        for (String d : prev.getCompletedDates()) {
                            incoming.setCompletedOn(d, true);
                        }
                        for (Map.Entry<String, String> e : prev.getDailyNotes().entrySet()) {
                            if (incoming.getDailyNote(e.getKey()).isEmpty()) {
                                incoming.setDailyNote(e.getKey(), e.getValue());
                            }
                        }
                        merged.put(incoming.getId(), incoming);
                    }
                }
                prefs.saveHabits(new ArrayList<>(merged.values()));
            }

            // Home settings
            JSONObject h = data.homeSettings;
            if (h != null && h.length() > 0) {
                if (h.has("darkMode")) prefs.setDarkMode(h.optBoolean("darkMode"));
                if (h.has("alignment")) prefs.setHomeAlignment(h.optInt("alignment"));
                if (h.has("favTextSizeSp")) prefs.setHomeFavTextSizeSp(h.optInt("favTextSizeSp"));
                if (h.has("favSpacingDp")) prefs.setHomeFavSpacingDp(h.optInt("favSpacingDp"));
                if (h.has("maxFavorites")) prefs.setHomeMaxFavorites(h.optInt("maxFavorites"));
                if (h.has("clockSizeSp")) prefs.setHomeClockSizeSp(h.optInt("clockSizeSp"));
                if (h.has("clockFormat")) prefs.setHomeClockFormat(h.optInt("clockFormat"));
                if (h.has("showClockMeta")) prefs.setHomeShowClockMeta(h.optBoolean("showClockMeta"));
                if (h.has("showDate")) prefs.setHomeShowDate(h.optBoolean("showDate"));
                if (h.has("showScreenTime")) prefs.setHomeShowScreenTime(h.optBoolean("showScreenTime"));
                if (h.has("showBrain")) prefs.setHomeShowBrain(h.optBoolean("showBrain"));
                if (h.has("showShortcuts")) prefs.setHomeShowShortcuts(h.optBoolean("showShortcuts"));
                if (h.has("bgDark")) prefs.setHomeBgToneDark(h.optInt("bgDark"));
                if (h.has("bgLight")) prefs.setHomeBgToneLight(h.optInt("bgLight"));
                if (h.has("greeting")) prefs.setHomeGreeting(h.optString("greeting", ""));
                if (h.has("timeExpiredAction")) prefs.setTimeExpiredAction(h.optInt("timeExpiredAction"));
                if (h.has("appTimePromptEnabled")) prefs.setAppTimePromptEnabled(h.optBoolean("appTimePromptEnabled"));
                if (h.has("hapticBreathingEnabled")) prefs.setHapticBreathingEnabled(h.optBoolean("hapticBreathingEnabled"));
                if (h.has("globalIfThenPlan")) prefs.setGlobalIfThenPlan(h.optString("globalIfThenPlan", ""));
                if (h.has("notifBatchEnabled")) prefs.setNotifBatchEnabled(h.optBoolean("notifBatchEnabled"));
                if (h.has("notifBatchTimes")) prefs.setNotifBatchTimes(h.optString("notifBatchTimes", ""));
                if (h.has("morningAnchorEnabled")) prefs.setMorningAnchorEnabled(h.optBoolean("morningAnchorEnabled"));
                if (h.has("morningAnchorStartH") && h.has("morningAnchorStartM")) {
                    prefs.setMorningAnchorStartTime(h.optInt("morningAnchorStartH"), h.optInt("morningAnchorStartM"));
                }
                if (h.has("bedtimeWindDownEnabled")) prefs.setBedtimeWindDownEnabled(h.optBoolean("bedtimeWindDownEnabled"));
                if (h.has("ambientNoiseMode")) prefs.setAmbientNoiseMode(h.optInt("ambientNoiseMode"));
            }

            // Lists & whitelist (explicit-only)
            if (!data.whitelistedApps.isEmpty() || replaceExisting) {
                prefs.setProductiveApps(replaceExisting
                        ? new java.util.HashSet<>(data.whitelistedApps)
                        : mergeSets(prefs.getProductiveApps(), data.whitelistedApps));
            }
            if (!data.blockedApps.isEmpty() || replaceExisting) {
                prefs.setBlockedApps(replaceExisting
                        ? new java.util.HashSet<>(data.blockedApps)
                        : mergeSets(prefs.getBlockedApps(), data.blockedApps));
            }
            if (!data.hiddenApps.isEmpty() || replaceExisting) {
                prefs.setHiddenApps(replaceExisting
                        ? new java.util.HashSet<>(data.hiddenApps)
                        : mergeSets(prefs.getHiddenApps(), data.hiddenApps));
            }
            if (!data.favorites.isEmpty() || replaceExisting) {
                prefs.setFavorites(data.favorites);
            }
            if (!data.activeExperimentJson.isEmpty() || replaceExisting) {
                prefs.setActiveExperimentJson(data.activeExperimentJson);
            }
            if (!data.subscriptionStateJson.isEmpty() || replaceExisting) {
                prefs.setSubscriptionStateJson(data.subscriptionStateJson);
            }

            // Guarantee always-on 18+ protection stays enforced
            prefs.setAdultBlockerEnabled(true);

            String summary = "Restored " + data.journalNotes.size() + " journal/notes, "
                    + data.todos.size() + " tasks, "
                    + data.blockProfiles.size() + " profiles, +"
                    + data.customBlockedDomains.size() + " blocked domains.";
            return new ImportResult(true, summary,
                    data.journalNotes.size(), data.todos.size(), data.blockProfiles.size(), data.customBlockedDomains.size());
        } catch (Exception e) {
            return new ImportResult(false, "Import failed: " + e.getMessage(), 0, 0, 0, 0);
        }
    }

    private static void readStringList(JSONArray arr, List<String> out) {
        if (arr == null || out == null) return;
        for (int i = 0; i < arr.length(); i++) {
            String s = arr.optString(i, "").trim();
            if (!s.isEmpty()) out.add(s);
        }
    }

    private static Set<String> mergeSets(Set<String> existing, List<String> incoming) {
        Set<String> merged = new java.util.HashSet<>(existing != null ? existing : java.util.Collections.emptySet());
        if (incoming != null) merged.addAll(incoming);
        return merged;
    }
}
