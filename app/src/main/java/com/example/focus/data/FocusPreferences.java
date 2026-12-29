package com.example.focus.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import com.example.focus.engine.AppSessionEngine;
import com.example.focus.engine.BehaviorInsightsEngine;
import com.example.focus.engine.DailyRhythmEngine;
import com.example.focus.engine.NotificationBatchEngine;
import com.example.focus.engine.PointsEngine;
import com.example.focus.engine.SubscriptionEngine;
import com.example.focus.engine.RuleModel;
import com.example.focus.engine.ScheduleBlock;
import com.example.focus.model.BlockProfile;
import com.example.focus.model.GratitudeWinItem;
import com.example.focus.model.JournalNoteItem;
import com.example.focus.model.MeetingReminderItem;
import com.example.focus.model.NotificationDigestItem;
import com.example.focus.model.TodoItem;
import com.example.focus.model.WhatsAppReplyConfig;
import com.example.focus.model.WhatsAppReplyLogItem;
import com.example.focus.util.GestureConfig;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class FocusPreferences {
    private static final String PREF_NAME = "focus_production_prefs";

    public static final int NOTIF_MODE_BLOCKLIST = 0;
    public static final int NOTIF_MODE_STRICT_ALLOWLIST = 1;

    public static final int NOTIF_DELIVERY_SILENT_SHADE = 0;
    public static final int NOTIF_DELIVERY_DISMISS_ONLY = 1;

    public static final int TIME_EXPIRED_ACTION_AUTO_CLOSE = 0;
    public static final int TIME_EXPIRED_ACTION_ASK_EXTEND = 1;

    // Keys
    private static final String KEY_FAVORITES = "fav_apps_list";
    private static final String KEY_HIDDEN = "hidden_apps_set";
    private static final String KEY_ALIASES = "app_aliases_json";
    private static final String KEY_MINDFUL_DELAYS = "mindful_delays_json";
    private static final String KEY_HOURLY_LIMITS = "hourly_limits_json";
    private static final String KEY_WEEKLY_LIMITS = "weekly_limits_json";
    private static final String KEY_SCHEDULE_BLOCKS = "schedule_blocks_json";

    private static final String KEY_NOTIF_FILTER_ENABLED = "notif_filter_enabled";
    private static final String KEY_NOTIF_MODE = "notif_filter_mode";
    private static final String KEY_NOTIF_DELIVERY_MODE = "notif_delivery_mode";
    private static final String KEY_NOTIF_BLOCKED_PKGS = "notif_blocked_pkgs";
    private static final String KEY_NOTIF_ALLOWED_PKGS = "notif_allowed_pkgs";
    private static final String KEY_NOTIF_DIGEST = "notif_digest_ring_buffer";

    private static final String KEY_BLOCKER_ENABLED = "content_blocker_enabled";
    private static final String KEY_BLOCKER_DEBUG = "content_blocker_debug";
    private static final String KEY_BLOCK_YT_SHORTS = "block_youtube_shorts";
    private static final String KEY_BLOCK_IG_REELS = "block_instagram_reels";
    private static final String KEY_BLOCK_WA_STATUS = "block_whatsapp_status";
    private static final String KEY_RULES_JSON = "blocker_rules_json";
    private static final String KEY_RULES_VERSION = "blocker_rules_version";
    private static final int CURRENT_RULES_VERSION = 2;
    private static final String KEY_INSPECTOR_BUFFER = "inspector_node_buffer";
    private static final String KEY_DARK_MODE = "pref_dark_mode";

    private static final String KEY_AUTO_LAUNCH_SINGLE = "auto_launch_single_result";
    private static final String KEY_SWIPE_LEFT = "swipe_left_pkg";
    private static final String KEY_SWIPE_RIGHT = "swipe_right_pkg";
    private static final String KEY_GESTURE_ACTION_PREFIX = "gesture_action_";
    private static final String KEY_GESTURE_PKG_PREFIX = "gesture_pkg_";
    private static final String KEY_MEETING_REMINDERS = "meeting_reminders_json";

    private static final String KEY_DND_ENABLED = "dnd_automation_enabled";
    private static final String KEY_DND_START_H = "dnd_start_hour";
    private static final String KEY_DND_START_M = "dnd_start_minute";
    private static final String KEY_DND_END_H = "dnd_end_hour";
    private static final String KEY_DND_END_M = "dnd_end_minute";

    private static final String KEY_BEDTIME_ENABLED = "bedtime_mode_enabled";
    private static final String KEY_BEDTIME_START_H = "bedtime_start_hour";
    private static final String KEY_BEDTIME_START_M = "bedtime_start_minute";
    private static final String KEY_BEDTIME_END_H = "bedtime_end_hour";
    private static final String KEY_BEDTIME_END_M = "bedtime_end_minute";

    private static final String KEY_MINDFULNESS_REMINDER_ENABLED = "mindfulness_reminder_enabled";
    private static final String KEY_MINDFULNESS_REMINDER_MINUTES = "mindfulness_reminder_minutes";

    private static final String KEY_TODO_LIST = "todo_items_json";
    private static final String KEY_BLOCKED_APPS = "blocked_apps_set";
    private static final String KEY_UNLOCK_COUNT_DATE = "unlock_count_date";
    private static final String KEY_UNLOCK_COUNT = "unlock_count_today";

    private static final String KEY_BLOCK_PROFILES = "block_profiles_json_array";
    private static final String KEY_KAIZEN_STREAK = "kaizen_streak_days";
    private static final String KEY_KAIZEN_LAST_DATE = "kaizen_last_date";
    private static final String KEY_KAIZEN_GRACE_WEEK = "kaizen_grace_used_week";

    // Science-backed modifications & daily rhythm keys (all opt-in / local)
    private static final String KEY_GLOBAL_IF_THEN_PLAN = "global_if_then_plan";
    private static final String KEY_PER_APP_IF_THEN_JSON = "per_app_if_then_json";
    private static final String KEY_URGE_TRIGGER_LOGS_JSON = "urge_trigger_logs_json";
    private static final String KEY_EMERGENCY_EXIT_LOGS_JSON = "emergency_exit_logs_json";
    private static final String KEY_NOTIF_BATCH_ENABLED = "notif_batch_enabled";
    private static final String KEY_NOTIF_BATCH_TIMES = "notif_batch_times";
    private static final String KEY_NOTIF_BATCH_QUEUE_JSON = "notif_batch_queue_json";
    private static final String KEY_MORNING_ANCHOR_ENABLED = "morning_anchor_enabled";
    private static final String KEY_MORNING_ANCHOR_START_H = "morning_anchor_start_h";
    private static final String KEY_MORNING_ANCHOR_START_M = "morning_anchor_start_m";
    private static final String KEY_MORNING_ANCHOR_DURATION = "morning_anchor_duration_min";
    private static final String KEY_BEDTIME_WIND_DOWN_ENABLED = "bedtime_wind_down_enabled";
    private static final String KEY_BEDTIME_WIND_DOWN_MIN = "bedtime_wind_down_min";
    private static final String KEY_ACTIVE_EXPERIMENT_JSON = "active_experiment_json";
    private static final String KEY_AMBIENT_NOISE_MODE = "ambient_noise_mode";
    private static final String KEY_SUBSCRIPTION_STATE_JSON = "subscription_state_json";
    private static final String KEY_BLOCKED_APP_LAUNCHES = "blocked_app_launches_count";
    private static final String KEY_BLOCKED_NOTIFS = "blocked_notifs_count";
    private static final String KEY_ADULT_BLOCKER_ENABLED = "adult_site_blocker_enabled";
    private static final String KEY_CUSTOM_BLOCKED_DOMAINS = "custom_blocked_domains_set";
    private static final String KEY_DYNAMIC_BLOCKLIST_SET = "dynamic_blocklist_domains_set";
    private static final String KEY_DYNAMIC_BLOCKLIST_VERSION = "dynamic_blocklist_version";
    private static final String KEY_DYNAMIC_BLOCKLIST_UPDATED_AT = "dynamic_blocklist_updated_at";
    private static final String KEY_BLOCKLIST_FEED_URL = "blocklist_feed_url";
    private static final String KEY_BLOCKLIST_PINNED_SHA256 = "blocklist_pinned_sha256";
    private static final String KEY_ACTIVE_FOCUS_PRESET = "active_focus_preset";
    private static final String KEY_PRESET_SNAPSHOT_JSON = "preset_snapshot_json";
    private static final String KEY_HAPTIC_BREATHING_ENABLED = "haptic_breathing_enabled";
    private static final String KEY_EMERGENCY_EXIT_UNTIL_MS = "emergency_exit_until_ms";

    private static final String KEY_POINTS_TOTAL = "points_total_all_time";
    private static final String KEY_POINTS_DAILY_KEY = "points_daily_key";
    private static final String KEY_POINTS_DAILY_TOTAL = "points_daily_total";
    private static final String KEY_POINTS_DAILY_COUNTS = "points_daily_counts_json";
    private static final String KEY_POINTS_WEEK_KEY = "points_week_key";
    private static final String KEY_POINTS_WEEK_TOTAL = "points_week_total";
    private static final String KEY_URGES_CANCELED_TOTAL = "urges_canceled_total";
    private static final String KEY_GRATITUDE_WINS = "gratitude_wins_json";
    private static final String KEY_WA_REPLY_CONFIG = "wa_auto_reply_config_json";
    private static final String KEY_WA_RECENT_SENDERS = "wa_recent_senders_json";
    private static final String KEY_WA_REPLY_LOGS = "wa_reply_logs_json";

    private static final String KEY_POMO_FOCUS_MIN = "pomo_focus_min";
    private static final String KEY_POMO_SHORT_BREAK_MIN = "pomo_short_break_min";
    private static final String KEY_POMO_LONG_BREAK_MIN = "pomo_long_break_min";
    private static final String KEY_POMO_STRICT_MODE = "pomo_strict_mode";
    private static final String KEY_POMO_STATE = "pomo_state";
    private static final String KEY_POMO_RUNNING = "pomo_running";
    private static final String KEY_POMO_START_WALL_MS = "pomo_start_wall_ms";
    private static final String KEY_POMO_END_WALL_MS = "pomo_end_wall_ms";
    private static final String KEY_POMO_PAUSED_REM_MS = "pomo_paused_rem_ms";
    private static final String KEY_POMO_TASK_ID = "pomo_task_id";
    private static final String KEY_POMO_TASK_LABEL = "pomo_task_label";
    private static final String KEY_POMO_CYCLES = "pomo_cycles";
    private static final String KEY_PRODUCTIVE_APPS = "productive_apps_set";
    private static final String KEY_UNMARKED_PRODUCTIVE_APPS = "unmarked_productive_apps_set";

    private static final String KEY_GLOBAL_MINDFUL_DELAY_ENABLED = "global_mindful_delay_enabled";
    private static final String KEY_DEFAULT_MINDFUL_DELAY_SEC = "default_mindful_delay_sec";
    private static final String KEY_APP_TIME_PROMPT_ENABLED = "app_time_prompt_enabled";
    private static final String KEY_TIME_EXPIRED_ACTION = "time_expired_action";
    private static final String KEY_ACTIVE_APP_SESSION = "active_app_session_json";
    private static final String KEY_LAST_QUOTE_INDEX = "last_quote_index";
    private static final String KEY_JOURNAL_NOTES = "journal_notes_json";
    private static final String KEY_DISPLAY_CLOCK_OVERLAY = "display_clock_overlay_enabled";

    private static final String KEY_HOME_ALIGNMENT = "home_fav_alignment";
    private static final String KEY_HOME_FAV_TEXT_SIZE = "home_fav_text_size_sp";
    private static final String KEY_HOME_FAV_SPACING = "home_fav_spacing_dp";
    private static final String KEY_HOME_MAX_FAVORITES = "home_max_favorites";
    private static final String KEY_HOME_CLOCK_SIZE = "home_clock_size_sp";
    private static final String KEY_HOME_CLOCK_FORMAT = "home_clock_format";
    private static final String KEY_HOME_SHOW_CLOCK_META = "home_show_clock_meta";
    private static final String KEY_HOME_SHOW_DATE = "home_show_date";
    private static final String KEY_HOME_SHOW_SCREEN_TIME = "home_show_screen_time";
    private static final String KEY_HOME_SHOW_BRAIN = "home_show_brain";
    private static final String KEY_HOME_SHOW_SHORTCUTS = "home_show_shortcuts";
    private static final String KEY_HOME_BG_DARK = "home_bg_tone_dark";
    private static final String KEY_HOME_BG_LIGHT = "home_bg_tone_light";
    private static final String KEY_HOME_GREETING = "home_greeting_text";
    private static final String KEY_WALLPAPER_MODE = "home_wallpaper_mode";
    private static final String KEY_WALLPAPER_DIM = "home_wallpaper_dim";
    private static final String KEY_WALLPAPER_VERSION = "home_wallpaper_version";

    public static final int WALLPAPER_NONE = 0;
    public static final int WALLPAPER_MIST = 1;
    public static final int WALLPAPER_DUNES = 2;
    public static final int WALLPAPER_ECLIPSE = 3;
    public static final int WALLPAPER_CUSTOM = 4;

    public static final int WALLPAPER_DIM_SOFT = 0;
    public static final int WALLPAPER_DIM_BALANCED = 1;
    public static final int WALLPAPER_DIM_DEEP = 2;

    public static final int ALIGN_LEFT = 0;
    public static final int ALIGN_CENTER = 1;
    public static final int ALIGN_RIGHT = 2;

    public static final int CLOCK_FMT_SYSTEM = 0;
    public static final int CLOCK_FMT_12H = 1;
    public static final int CLOCK_FMT_24H = 2;

    // In-memory performance caches to eliminate GC allocations & JSON parsing in hot paths
    private Map<String, RuleModel> cachedRulesMap = null;
    private List<BlockProfile> cachedProfiles = null;
    private Set<String> cachedBlockedApps = null;
    private Set<String> cachedNotifBlocked = null;
    private Set<String> cachedNotifAllowed = null;
    private static volatile WhatsAppReplyConfig cachedWaReplyConfig = null;

    private final SharedPreferences prefs;
    private final String ownPackageName;
    private static volatile AppSessionEngine.AppSession cachedActiveSession = null;
    private static volatile boolean activeSessionLoaded = false;

    public FocusPreferences(Context context) {
        Context appCtx = context.getApplicationContext();
        this.prefs = appCtx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        this.ownPackageName = appCtx.getPackageName();
        ensureDefaultRules();
        // One-time migration: WhatsApp Status blocking is off by default
        if (!prefs.getBoolean("wa_status_default_off_v1", false)) {
            prefs.edit()
                    .putBoolean(KEY_BLOCK_WA_STATUS, false)
                    .putBoolean("wa_status_default_off_v1", true)
                    .apply();
        }
        // One-time migration: Mindful delay, time prompt, and bedtime blocking are opt-in only
        if (!prefs.getBoolean("opt_in_apps_default_v1", false)) {
            prefs.edit()
                    .putBoolean(KEY_GLOBAL_MINDFUL_DELAY_ENABLED, false)
                    .putBoolean(KEY_APP_TIME_PROMPT_ENABLED, false)
                    .putBoolean(KEY_BEDTIME_ENABLED, false)
                    .putBoolean("opt_in_apps_default_v1", true)
                    .apply();
        }
    }

    // --- FAVORITES (Max 7) ---
    public List<String> getFavorites() {
        String raw = prefs.getString(KEY_FAVORITES, "");
        if (TextUtils.isEmpty(raw)) {
            return new ArrayList<>();
        }
        return new ArrayList<>(Arrays.asList(raw.split(",")));
    }

    public void setFavorites(List<String> list) {
        if (list == null) list = new ArrayList<>();
        int max = getHomeMaxFavorites();
        if (list.size() > max) {
            list = list.subList(0, max);
        }
        prefs.edit().putString(KEY_FAVORITES, TextUtils.join(",", list)).apply();
    }

    public boolean addFavorite(String packageName) {
        List<String> favs = getFavorites();
        if (favs.contains(packageName)) return true;
        if (favs.size() >= getHomeMaxFavorites()) return false;
        favs.add(packageName);
        setFavorites(favs);
        return true;
    }

    public void removeFavorite(String packageName) {
        List<String> favs = getFavorites();
        if (favs.remove(packageName)) {
            setFavorites(favs);
        }
    }

    public boolean isFavorite(String packageName) {
        return getFavorites().contains(packageName);
    }

    // --- APP ALIASES / RENAMES ---
    public Map<String, String> getAppAliases() {
        Map<String, String> map = new HashMap<>();
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_ALIASES, "{}"));
            Iterator<String> keys = obj.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                map.put(k, obj.getString(k));
            }
        } catch (JSONException ignored) {}
        return map;
    }

    public String getAppAlias(String packageName) {
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_ALIASES, "{}"));
            return obj.optString(packageName, null);
        } catch (JSONException e) {
            return null;
        }
    }

    public void setAppAlias(String packageName, String alias) {
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_ALIASES, "{}"));
            if (alias == null || alias.trim().isEmpty()) {
                obj.remove(packageName);
            } else {
                obj.put(packageName, alias.trim());
            }
            prefs.edit().putString(KEY_ALIASES, obj.toString()).apply();
        } catch (JSONException ignored) {}
    }

    public void removeAlias(String packageName) {
        setAppAlias(packageName, null);
    }

    // --- HIDDEN APPS ---
    public Set<String> getHiddenApps() {
        return new HashSet<>(prefs.getStringSet(KEY_HIDDEN, new HashSet<>()));
    }

    public void setHiddenApps(Set<String> set) {
        prefs.edit().putStringSet(KEY_HIDDEN, set != null ? set : new HashSet<>()).apply();
    }

    public void hideApp(String packageName) {
        Set<String> set = getHiddenApps();
        set.add(packageName);
        prefs.edit().putStringSet(KEY_HIDDEN, set).apply();
    }

    public void unhideApp(String packageName) {
        Set<String> set = getHiddenApps();
        set.remove(packageName);
        prefs.edit().putStringSet(KEY_HIDDEN, set).apply();
    }

    public boolean isHidden(String packageName) {
        return getHiddenApps().contains(packageName);
    }

    // --- MINDFUL DELAYS (Opt-in per selected app; global toggle off by default) ---
    public boolean isGlobalMindfulDelayEnabled() {
        return prefs.getBoolean(KEY_GLOBAL_MINDFUL_DELAY_ENABLED, false);
    }

    public void setGlobalMindfulDelayEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_GLOBAL_MINDFUL_DELAY_ENABLED, enabled).apply();
    }

    public int getDefaultMindfulDelaySeconds() {
        return Math.max(0, prefs.getInt(KEY_DEFAULT_MINDFUL_DELAY_SEC, 5));
    }

    public void setDefaultMindfulDelaySeconds(int seconds) {
        prefs.edit().putInt(KEY_DEFAULT_MINDFUL_DELAY_SEC, Math.max(0, seconds)).apply();
    }

    public boolean hasCustomMindfulDelay(String packageName) {
        if (packageName == null) return false;
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_MINDFUL_DELAYS, "{}"));
            return obj.has(packageName);
        } catch (JSONException e) {
            return false;
        }
    }

    public int getMindfulDelaySeconds(String packageName) {
        if (packageName == null) return 0;
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_MINDFUL_DELAYS, "{}"));
            if (obj.has(packageName)) {
                return Math.max(0, obj.optInt(packageName, 0));
            }
        } catch (JSONException ignored) {}

        if (isGlobalMindfulDelayEnabled()
                && !AppSessionEngine.isExemptFromDefaultMindfulDelay(packageName, ownPackageName)) {
            return getDefaultMindfulDelaySeconds();
        }
        return 0;
    }

    public void setMindfulDelaySeconds(String packageName, int seconds) {
        if (packageName == null) return;
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_MINDFUL_DELAYS, "{}"));
            // Store 0 explicitly so disabling a specific app overrides the global default
            obj.put(packageName, Math.max(0, seconds));
            prefs.edit().putString(KEY_MINDFUL_DELAYS, obj.toString()).apply();
        } catch (JSONException ignored) {}
    }

    public void resetMindfulDelayToDefault(String packageName) {
        if (packageName == null) return;
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_MINDFUL_DELAYS, "{}"));
            obj.remove(packageName);
            prefs.edit().putString(KEY_MINDFUL_DELAYS, obj.toString()).apply();
        } catch (JSONException ignored) {}
    }

    public Set<String> getSelectedMindfulDelayApps() {
        Set<String> selected = new HashSet<>();
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_MINDFUL_DELAYS, "{}"));
            Iterator<String> keys = obj.keys();
            while (keys.hasNext()) {
                String pkg = keys.next();
                if (obj.optInt(pkg, 0) > 0) {
                    selected.add(pkg);
                }
            }
        } catch (JSONException ignored) {}
        return selected;
    }

    public void setSelectedMindfulDelayApps(Set<String> selectedPackages, int defaultSeconds) {
        int sec = Math.max(1, defaultSeconds);
        try {
            JSONObject oldObj = new JSONObject(prefs.getString(KEY_MINDFUL_DELAYS, "{}"));
            JSONObject nextObj = new JSONObject();
            if (selectedPackages != null) {
                for (String pkg : selectedPackages) {
                    if (pkg == null) continue;
                    int existing = oldObj.optInt(pkg, 0);
                    nextObj.put(pkg, existing > 0 ? existing : sec);
                }
            }
            prefs.edit().putString(KEY_MINDFUL_DELAYS, nextObj.toString()).apply();
        } catch (JSONException ignored) {}
    }

    // --- APP INTENDED TIME PROMPT & SESSION TIMEOUT (Opt-in; off by default) ---
    public boolean isAppTimePromptEnabled() {
        return prefs.getBoolean(KEY_APP_TIME_PROMPT_ENABLED, false);
    }

    public void setAppTimePromptEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_APP_TIME_PROMPT_ENABLED, enabled).apply();
    }

    public int getTimeExpiredAction() {
        return prefs.getInt(KEY_TIME_EXPIRED_ACTION, TIME_EXPIRED_ACTION_ASK_EXTEND);
    }

    public void setTimeExpiredAction(int action) {
        int safe = action == TIME_EXPIRED_ACTION_AUTO_CLOSE
                ? TIME_EXPIRED_ACTION_AUTO_CLOSE
                : TIME_EXPIRED_ACTION_ASK_EXTEND;
        prefs.edit().putInt(KEY_TIME_EXPIRED_ACTION, safe).apply();
    }

    public synchronized AppSessionEngine.AppSession getActiveAppSession() {
        if (activeSessionLoaded) {
            return cachedActiveSession;
        }
        activeSessionLoaded = true;
        String raw = prefs.getString(KEY_ACTIVE_APP_SESSION, "");
        if (TextUtils.isEmpty(raw)) {
            cachedActiveSession = null;
            return null;
        }
        try {
            cachedActiveSession = AppSessionEngine.AppSession.fromJsonObject(new JSONObject(raw));
        } catch (JSONException e) {
            cachedActiveSession = null;
        }
        return cachedActiveSession;
    }

    public synchronized void setActiveAppSession(AppSessionEngine.AppSession session) {
        activeSessionLoaded = true;
        cachedActiveSession = session;
        if (session == null) {
            prefs.edit().remove(KEY_ACTIVE_APP_SESSION).apply();
            return;
        }
        try {
            prefs.edit().putString(KEY_ACTIVE_APP_SESSION, session.toJsonObject().toString()).apply();
        } catch (JSONException ignored) {}
    }

    // --- DISPLAY CLOCK OVERLAY ---
    public boolean isDisplayClockOverlayEnabled() {
        return prefs.getBoolean(KEY_DISPLAY_CLOCK_OVERLAY, true);
    }

    public void setDisplayClockOverlayEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_DISPLAY_CLOCK_OVERLAY, enabled).apply();
    }

    // --- QUOTES ---
    public int getLastQuoteIndex() {
        return prefs.getInt(KEY_LAST_QUOTE_INDEX, -1);
    }

    public void setLastQuoteIndex(int index) {
        prefs.edit().putInt(KEY_LAST_QUOTE_INDEX, index).apply();
    }

    // --- HOURLY LIMITS (Minutes) ---
    public int getHourlyLimitMinutes(String packageName) {
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_HOURLY_LIMITS, "{}"));
            return obj.optInt(packageName, 0);
        } catch (JSONException e) {
            return 0;
        }
    }

    public void setHourlyLimitMinutes(String packageName, int minutes) {
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_HOURLY_LIMITS, "{}"));
            if (minutes <= 0) {
                obj.remove(packageName);
            } else {
                obj.put(packageName, minutes);
            }
            prefs.edit().putString(KEY_HOURLY_LIMITS, obj.toString()).apply();
        } catch (JSONException ignored) {}
    }

    public void removeHourlyLimit(String packageName) {
        setHourlyLimitMinutes(packageName, 0);
    }

    // --- WEEKLY LIMITS (Minutes) ---
    public int getWeeklyLimitMinutes(String packageName) {
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_WEEKLY_LIMITS, "{}"));
            return obj.optInt(packageName, 0);
        } catch (JSONException e) {
            return 0;
        }
    }

    public void setWeeklyLimitMinutes(String packageName, int minutes) {
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_WEEKLY_LIMITS, "{}"));
            if (minutes <= 0) {
                obj.remove(packageName);
            } else {
                obj.put(packageName, minutes);
            }
            prefs.edit().putString(KEY_WEEKLY_LIMITS, obj.toString()).apply();
        } catch (JSONException ignored) {}
    }

    public void removeWeeklyLimit(String packageName) {
        setWeeklyLimitMinutes(packageName, 0);
    }

    // --- SCHEDULE BLOCKS ---
    public ScheduleBlock getScheduleBlock(String packageName) {
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_SCHEDULE_BLOCKS, "{}"));
            JSONObject blockObj = obj.optJSONObject(packageName);
            return blockObj != null ? ScheduleBlock.fromJsonObject(blockObj) : null;
        } catch (JSONException e) {
            return null;
        }
    }

    public void setScheduleBlock(String packageName, ScheduleBlock block) {
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_SCHEDULE_BLOCKS, "{}"));
            if (block == null) {
                obj.remove(packageName);
            } else {
                obj.put(packageName, block.toJsonObject());
            }
            prefs.edit().putString(KEY_SCHEDULE_BLOCKS, obj.toString()).apply();
        } catch (JSONException ignored) {}
    }

    public void removeScheduleBlock(String packageName) {
        setScheduleBlock(packageName, null);
    }

    public Set<String> getAllMonitoredPackages() {
        Set<String> set = new HashSet<>();
        try {
            JSONObject hObj = new JSONObject(prefs.getString(KEY_HOURLY_LIMITS, "{}"));
            Iterator<String> hKeys = hObj.keys();
            while (hKeys.hasNext()) set.add(hKeys.next());

            JSONObject wObj = new JSONObject(prefs.getString(KEY_WEEKLY_LIMITS, "{}"));
            Iterator<String> wKeys = wObj.keys();
            while (wKeys.hasNext()) set.add(wKeys.next());

            JSONObject sObj = new JSONObject(prefs.getString(KEY_SCHEDULE_BLOCKS, "{}"));
            Iterator<String> sKeys = sObj.keys();
            while (sKeys.hasNext()) set.add(sKeys.next());
        } catch (JSONException ignored) {}
        return set;
    }

    // --- NOTIFICATION FILTER ---
    public boolean isNotificationFilterEnabled() {
        return prefs.getBoolean(KEY_NOTIF_FILTER_ENABLED, true);
    }

    public void setNotificationFilterEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_NOTIF_FILTER_ENABLED, enabled).apply();
    }

    public int getNotificationFilterMode() {
        return prefs.getInt(KEY_NOTIF_MODE, NOTIF_MODE_BLOCKLIST);
    }

    public void setNotificationFilterMode(int mode) {
        prefs.edit().putInt(KEY_NOTIF_MODE, mode).apply();
    }

    public int getNotificationDeliveryMode() {
        return prefs.getInt(KEY_NOTIF_DELIVERY_MODE, NOTIF_DELIVERY_SILENT_SHADE);
    }

    public void setNotificationDeliveryMode(int mode) {
        int safe = mode == NOTIF_DELIVERY_DISMISS_ONLY
                ? NOTIF_DELIVERY_DISMISS_ONLY
                : NOTIF_DELIVERY_SILENT_SHADE;
        prefs.edit().putInt(KEY_NOTIF_DELIVERY_MODE, safe).apply();
    }

    public synchronized Set<String> getBlockedNotificationPackages() {
        if (cachedNotifBlocked == null) {
            cachedNotifBlocked = new HashSet<>(prefs.getStringSet(KEY_NOTIF_BLOCKED_PKGS, new HashSet<>()));
        }
        return cachedNotifBlocked;
    }

    public synchronized void setBlockedNotificationPackages(Set<String> pkgs) {
        cachedNotifBlocked = pkgs != null ? new HashSet<>(pkgs) : new HashSet<>();
        prefs.edit().putStringSet(KEY_NOTIF_BLOCKED_PKGS, pkgs).apply();
    }

    public synchronized void blockNotification(String packageName) {
        Set<String> set = new HashSet<>(getBlockedNotificationPackages());
        set.add(packageName);
        setBlockedNotificationPackages(set);
    }

    public synchronized void unblockNotification(String packageName) {
        Set<String> set = new HashSet<>(getBlockedNotificationPackages());
        set.remove(packageName);
        setBlockedNotificationPackages(set);
    }

    public synchronized Set<String> getAllowedNotificationPackages() {
        if (cachedNotifAllowed == null) {
            cachedNotifAllowed = new HashSet<>(prefs.getStringSet(KEY_NOTIF_ALLOWED_PKGS, new HashSet<>()));
        }
        return cachedNotifAllowed;
    }

    public synchronized void setAllowedNotificationPackages(Set<String> pkgs) {
        cachedNotifAllowed = pkgs != null ? new HashSet<>(pkgs) : new HashSet<>();
        prefs.edit().putStringSet(KEY_NOTIF_ALLOWED_PKGS, pkgs).apply();
    }

    // --- SAFETY DIGEST (Ring Buffer, Max 50) ---
    public synchronized List<NotificationDigestItem> getDigestItems() {
        List<NotificationDigestItem> list = new ArrayList<>();
        String raw = prefs.getString(KEY_NOTIF_DIGEST, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                list.add(NotificationDigestItem.fromJsonObject(arr.getJSONObject(i)));
            }
        } catch (JSONException ignored) {}
        return list;
    }

    public synchronized void addDigestItem(NotificationDigestItem item) {
        List<NotificationDigestItem> list = getDigestItems();
        list.add(0, item);
        while (list.size() > 50) {
            list.remove(list.size() - 1);
        }
        JSONArray arr = new JSONArray();
        for (NotificationDigestItem it : list) {
            try {
                arr.put(it.toJsonObject());
            } catch (JSONException ignored) {}
        }
        prefs.edit().putString(KEY_NOTIF_DIGEST, arr.toString()).apply();
    }

    public void clearDigest() {
        prefs.edit().putString(KEY_NOTIF_DIGEST, "[]").apply();
    }

    // --- CONTENT BLOCKER & JSON RULES ---
    public boolean isBlockerEnabled() {
        return prefs.getBoolean(KEY_BLOCKER_ENABLED, true);
    }

    public void setBlockerEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_BLOCKER_ENABLED, enabled).apply();
    }

    public boolean isBlockYouTubeShortsEnabled() {
        return prefs.getBoolean(KEY_BLOCK_YT_SHORTS, true);
    }

    public void setBlockYouTubeShortsEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_BLOCK_YT_SHORTS, enabled).apply();
    }

    public boolean isBlockInstagramReelsEnabled() {
        return prefs.getBoolean(KEY_BLOCK_IG_REELS, true);
    }

    public void setBlockInstagramReelsEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_BLOCK_IG_REELS, enabled).apply();
    }

    public boolean isBlockWhatsAppStatusEnabled() {
        return prefs.getBoolean(KEY_BLOCK_WA_STATUS, false);
    }

    public void setBlockWhatsAppStatusEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_BLOCK_WA_STATUS, enabled).apply();
    }

    public boolean isBlockerDebugMode() {
        return prefs.getBoolean(KEY_BLOCKER_DEBUG, false);
    }

    public void setBlockerDebugMode(boolean enabled) {
        prefs.edit().putBoolean(KEY_BLOCKER_DEBUG, enabled).apply();
    }

    public String getRulesJson() {
        return prefs.getString(KEY_RULES_JSON, "");
    }

    public synchronized void setRulesJson(String json) {
        cachedRulesMap = null;
        prefs.edit().putString(KEY_RULES_JSON, json).apply();
    }

    public synchronized Map<String, RuleModel> getRulesMap() {
        if (cachedRulesMap != null) {
            return cachedRulesMap;
        }
        Map<String, RuleModel> map = new HashMap<>();
        try {
            JSONArray arr = new JSONArray(getRulesJson());
            for (int i = 0; i < arr.length(); i++) {
                RuleModel model = RuleModel.fromJsonObject(arr.getJSONObject(i));
                map.put(model.getPackageName(), model);
            }
        } catch (JSONException e) {
            cachedRulesMap = getDefaultRulesMap();
            return cachedRulesMap;
        }
        cachedRulesMap = map;
        return map;
    }

    public synchronized void resetRulesToDefault() {
        cachedRulesMap = null;
        JSONArray arr = new JSONArray();
        for (RuleModel m : getDefaultRulesMap().values()) {
            try {
                arr.put(m.toJsonObject());
            } catch (JSONException ignored) {}
        }
        setRulesJson(arr.toString());
    }

    private void ensureDefaultRules() {
        int savedVersion = prefs.getInt(KEY_RULES_VERSION, 0);
        if (TextUtils.isEmpty(getRulesJson()) || savedVersion < CURRENT_RULES_VERSION) {
            resetRulesToDefault();
            prefs.edit().putInt(KEY_RULES_VERSION, CURRENT_RULES_VERSION).apply();
        }
    }

    public static Map<String, RuleModel> getDefaultRulesMap() {
        Map<String, RuleModel> map = new HashMap<>();

        // 1. YouTube Shorts Rules (no bare "Shorts" description or root watch_while_layout whitelist)
        Set<String> ytBlockedIds = new HashSet<>(Arrays.asList(
                "reel_player_page_view", "reel_recycler", "shorts_container",
                "reel_player_fragment_container", "reel_watch_fragment_container",
                "reel_player_view", "shorts_video_player",
                "reel_player_overlay_container", "reel_progress_bar",
                "reel_player_underlay", "reel_watch_player",
                "shorts_pivot_button", "reel_dyn_remix",
                "reel_dyn_comment", "reel_dyn_share",
                "reel_time_bar", "reel_player_header"
        ));
        Set<String> ytBlockedDescs = new HashSet<>(Arrays.asList(
                "Shorts player", "Remix this Short", "More actions for this Short",
                "Next Short", "Previous Short", "Pause Short", "Play Short",
                "View Shorts", "Use this sound"
        ));
        Set<String> ytTabKeywords = new HashSet<>(Arrays.asList("Shorts"));
        Set<String> ytWhitelist = new HashSet<>(Arrays.asList(
                "watch_player", "movie_player", "video_title"
        ));
        map.put("com.google.android.youtube", new RuleModel("com.google.android.youtube",
                ytBlockedIds, ytBlockedDescs, ytTabKeywords, ytWhitelist));

        // 2. Instagram Reels Rules (removed feed_tab whitelist — feed_tab stays visible even inside Reels!)
        Set<String> igBlockedIds = new HashSet<>(Arrays.asList(
                "clips_video_container", "clips_viewer_view_pager", "reel_viewer_root",
                "clips_swipe_refresh_layout", "clips_viewer_root", "clips_viewer_fragment",
                "reel_viewer_image_view", "clips_media_info_component",
                "clips_ufi_component", "clips_overlay_container",
                "clips_viewer_video_layout", "clips_viewer_pager"
        ));
        Set<String> igBlockedDescs = new HashSet<>(Arrays.asList(
                "Reel viewer", "Swipe up for next reel", "Reels video player"
        ));
        Set<String> igTabKeywords = new HashSet<>(Arrays.asList("Reels", "Reel"));
        Set<String> igWhitelist = new HashSet<>(Arrays.asList(
                "direct_inbox", "thread_container"
        ));
        map.put("com.instagram.android", new RuleModel("com.instagram.android",
                igBlockedIds, igBlockedDescs, igTabKeywords, igWhitelist));

        // 3. WhatsApp Status / Updates Rules
        Set<String> waBlockedIds = new HashSet<>(Arrays.asList(
                "status_playback_fragment_container", "status_view_pager", "pager_holder",
                "status_playback_container", "status_playback_fragment", "status_page_container"
        ));
        Set<String> waBlockedDescs = new HashSet<>(Arrays.asList(
                "Status playback", "Viewing status", "Status tab"
        ));
        Set<String> waTabKeywords = new HashSet<>(Arrays.asList("Status", "Updates"));
        Set<String> waWhitelist = new HashSet<>(Arrays.asList(
                "conversation_layout", "entry", "send"
        ));
        map.put("com.whatsapp", new RuleModel("com.whatsapp",
                waBlockedIds, waBlockedDescs, waTabKeywords, waWhitelist));

        return map;
    }

    // --- LIVE INSPECTOR NODE BUFFER (Max 30) ---
    public synchronized List<String> getInspectorBuffer() {
        List<String> list = new ArrayList<>();
        String raw = prefs.getString(KEY_INSPECTOR_BUFFER, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                list.add(arr.getString(i));
            }
        } catch (JSONException ignored) {}
        return list;
    }

    public synchronized void addInspectorLog(String logEntry) {
        List<String> list = getInspectorBuffer();
        list.add(0, logEntry);
        while (list.size() > 30) {
            list.remove(list.size() - 1);
        }
        JSONArray arr = new JSONArray();
        for (String entry : list) {
            arr.put(entry);
        }
        prefs.edit().putString(KEY_INSPECTOR_BUFFER, arr.toString()).apply();
    }

    public void clearInspectorBuffer() {
        prefs.edit().putString(KEY_INSPECTOR_BUFFER, "[]").apply();
    }

    public List<String> getInspectorLogs() {
        return getInspectorBuffer();
    }

    public void clearInspectorLogs() {
        clearInspectorBuffer();
    }

    // --- LAUNCHER UI PREFERENCES ---
    public boolean isAutoLaunchSingle() {
        return prefs.getBoolean(KEY_AUTO_LAUNCH_SINGLE, false);
    }

    public void setAutoLaunchSingle(boolean autoLaunch) {
        prefs.edit().putBoolean(KEY_AUTO_LAUNCH_SINGLE, autoLaunch).apply();
    }

    public boolean isDarkMode() {
        return prefs.getBoolean(KEY_DARK_MODE, true);
    }

    public void setDarkMode(boolean darkMode) {
        prefs.edit().putBoolean(KEY_DARK_MODE, darkMode).apply();
    }

    public String getSwipeLeftPackage() {
        return prefs.getString(KEY_SWIPE_LEFT, null);
    }

    public void setSwipeLeftPackage(String pkg) {
        prefs.edit().putString(KEY_SWIPE_LEFT, pkg).apply();
    }

    public String getSwipeRightPackage() {
        return prefs.getString(KEY_SWIPE_RIGHT, null);
    }

    public void setSwipeRightPackage(String pkg) {
        prefs.edit().putString(KEY_SWIPE_RIGHT, pkg).apply();
    }

    // --- 4-DIRECTION HOME GESTURES ---
    public String getGestureAction(String direction) {
        String key = KEY_GESTURE_ACTION_PREFIX + direction;
        if (prefs.contains(key)) {
            return GestureConfig.sanitizeAction(prefs.getString(key, GestureConfig.getDefaultAction(direction)));
        }
        // Migrate legacy swipe left/right app overrides seamlessly
        if (GestureConfig.DIR_LEFT.equals(direction)) {
            String legacy = getSwipeLeftPackage();
            if (!TextUtils.isEmpty(legacy)) return GestureConfig.ACTION_LAUNCH_APP;
        } else if (GestureConfig.DIR_RIGHT.equals(direction)) {
            String legacy = getSwipeRightPackage();
            if (!TextUtils.isEmpty(legacy)) return GestureConfig.ACTION_LAUNCH_APP;
        }
        return GestureConfig.getDefaultAction(direction);
    }

    public String getGesturePackage(String direction) {
        String key = KEY_GESTURE_PKG_PREFIX + direction;
        if (prefs.contains(key)) {
            return prefs.getString(key, null);
        }
        if (GestureConfig.DIR_LEFT.equals(direction)) return getSwipeLeftPackage();
        if (GestureConfig.DIR_RIGHT.equals(direction)) return getSwipeRightPackage();
        return null;
    }

    public void setGestureBinding(String direction, String action, String packageName) {
        String safeAction = GestureConfig.sanitizeAction(action);
        String pkg = GestureConfig.ACTION_LAUNCH_APP.equals(safeAction) ? packageName : null;
        SharedPreferences.Editor ed = prefs.edit()
                .putString(KEY_GESTURE_ACTION_PREFIX + direction, safeAction)
                .putString(KEY_GESTURE_PKG_PREFIX + direction, pkg);
        // Keep legacy keys in sync
        if (GestureConfig.DIR_LEFT.equals(direction)) {
            ed.putString(KEY_SWIPE_LEFT, pkg);
        } else if (GestureConfig.DIR_RIGHT.equals(direction)) {
            ed.putString(KEY_SWIPE_RIGHT, pkg);
        }
        ed.apply();
    }

    public void resetGesturesToDefault() {
        prefs.edit()
                .remove(KEY_SWIPE_LEFT)
                .remove(KEY_SWIPE_RIGHT)
                .remove(KEY_GESTURE_ACTION_PREFIX + GestureConfig.DIR_UP)
                .remove(KEY_GESTURE_ACTION_PREFIX + GestureConfig.DIR_DOWN)
                .remove(KEY_GESTURE_ACTION_PREFIX + GestureConfig.DIR_LEFT)
                .remove(KEY_GESTURE_ACTION_PREFIX + GestureConfig.DIR_RIGHT)
                .remove(KEY_GESTURE_PKG_PREFIX + GestureConfig.DIR_UP)
                .remove(KEY_GESTURE_PKG_PREFIX + GestureConfig.DIR_DOWN)
                .remove(KEY_GESTURE_PKG_PREFIX + GestureConfig.DIR_LEFT)
                .remove(KEY_GESTURE_PKG_PREFIX + GestureConfig.DIR_RIGHT)
                .apply();
    }

    // --- DND AUTOMATION ---
    public boolean isDndAutomationEnabled() {
        return prefs.getBoolean(KEY_DND_ENABLED, false);
    }

    public void setDndAutomationEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_DND_ENABLED, enabled).apply();
    }

    public int getDndStartHour() {
        return prefs.getInt(KEY_DND_START_H, 22);
    }

    public int getDndStartMinute() {
        return prefs.getInt(KEY_DND_START_M, 0);
    }

    public void setDndStartTime(int h, int m) {
        prefs.edit().putInt(KEY_DND_START_H, h).putInt(KEY_DND_START_M, m).apply();
    }

    public int getDndEndHour() {
        return prefs.getInt(KEY_DND_END_H, 7);
    }

    public int getDndEndMinute() {
        return prefs.getInt(KEY_DND_END_M, 0);
    }

    public void setDndEndTime(int h, int m) {
        prefs.edit().putInt(KEY_DND_END_H, h).putInt(KEY_DND_END_M, m).apply();
    }

    // --- BEDTIME ("BAD TIME" DOWNTIME - Opt-in; off by default) ---
    public boolean isBedtimeModeEnabled() {
        return prefs.getBoolean(KEY_BEDTIME_ENABLED, false);
    }

    public void setBedtimeModeEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_BEDTIME_ENABLED, enabled).apply();
    }

    public int getBedtimeStartHour() {
        return prefs.getInt(KEY_BEDTIME_START_H, 22);
    }

    public int getBedtimeStartMinute() {
        return prefs.getInt(KEY_BEDTIME_START_M, 0);
    }

    public void setBedtimeStartTime(int h, int m) {
        prefs.edit().putInt(KEY_BEDTIME_START_H, h).putInt(KEY_BEDTIME_START_M, m).apply();
    }

    public int getBedtimeEndHour() {
        return prefs.getInt(KEY_BEDTIME_END_H, 7);
    }

    public int getBedtimeEndMinute() {
        return prefs.getInt(KEY_BEDTIME_END_M, 0);
    }

    public void setBedtimeEndTime(int h, int m) {
        prefs.edit().putInt(KEY_BEDTIME_END_H, h).putInt(KEY_BEDTIME_END_M, m).apply();
    }

    public boolean isBedtimeActiveNow() {
        if (!isBedtimeModeEnabled()) return false;
        Calendar cal = Calendar.getInstance();
        int nowH = cal.get(Calendar.HOUR_OF_DAY);
        int nowM = cal.get(Calendar.MINUTE);
        int nowTotal = nowH * 60 + nowM;

        int startTotal = getBedtimeStartHour() * 60 + getBedtimeStartMinute();
        int endTotal = getBedtimeEndHour() * 60 + getBedtimeEndMinute();

        if (startTotal == endTotal) return false;
        if (startTotal < endTotal) {
            return nowTotal >= startTotal && nowTotal < endTotal;
        } else {
            // Over midnight (e.g. 22:00 to 07:00)
            return nowTotal >= startTotal || nowTotal < endTotal;
        }
    }

    public long getNextBedtimeEndWallMs() {
        return com.example.focus.engine.UsageTrackerEngine.getNextTimeOfDayWallMs(
                System.currentTimeMillis(),
                getBedtimeEndHour(),
                getBedtimeEndMinute()
        );
    }

    // --- MINDFULNESS CONTINUOUS SCREEN TIMER (e.g. 30 MIN) ---
    public boolean isMindfulnessReminderEnabled() {
        return prefs.getBoolean(KEY_MINDFULNESS_REMINDER_ENABLED, true);
    }

    public void setMindfulnessReminderEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_MINDFULNESS_REMINDER_ENABLED, enabled).apply();
    }

    public int getMindfulnessReminderMinutes() {
        return prefs.getInt(KEY_MINDFULNESS_REMINDER_MINUTES, 30);
    }

    public void setMindfulnessReminderMinutes(int minutes) {
        prefs.edit().putInt(KEY_MINDFULNESS_REMINDER_MINUTES, minutes).apply();
    }

    // --- BLOCKED APPS (STRICT APP BLOCKER) ---
    public synchronized Set<String> getBlockedApps() {
        if (cachedBlockedApps == null) {
            cachedBlockedApps = new HashSet<>(prefs.getStringSet(KEY_BLOCKED_APPS, new HashSet<>()));
        }
        return cachedBlockedApps;
    }

    public synchronized void setBlockedApps(Set<String> set) {
        cachedBlockedApps = set != null ? new HashSet<>(set) : new HashSet<>();
        prefs.edit().putStringSet(KEY_BLOCKED_APPS, set).apply();
    }

    public boolean isAppBlocked(String packageName) {
        if (packageName == null) return false;
        return getBlockedApps().contains(packageName);
    }

    public synchronized void addBlockedApp(String packageName) {
        Set<String> set = new HashSet<>(getBlockedApps());
        set.add(packageName);
        setBlockedApps(set);
    }

    public synchronized void removeBlockedApp(String packageName) {
        Set<String> set = new HashSet<>(getBlockedApps());
        set.remove(packageName);
        setBlockedApps(set);
    }

    // --- UNLOCK COUNT TRACKER ---
    public synchronized int getTodayUnlockCount() {
        long now = System.currentTimeMillis();
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);
        String todayKey = cal.get(Calendar.YEAR) + "-" + cal.get(Calendar.DAY_OF_YEAR);

        String savedDate = prefs.getString(KEY_UNLOCK_COUNT_DATE, "");
        if (!todayKey.equals(savedDate)) {
            prefs.edit().putString(KEY_UNLOCK_COUNT_DATE, todayKey).putInt(KEY_UNLOCK_COUNT, 0).apply();
            return 0;
        }
        return prefs.getInt(KEY_UNLOCK_COUNT, 0);
    }

    public synchronized void incrementTodayUnlockCount() {
        int current = getTodayUnlockCount();
        prefs.edit().putInt(KEY_UNLOCK_COUNT, current + 1).apply();
    }

    // --- MINIMALIST TO-DO LIST ---
    public synchronized List<TodoItem> getTodoList() {
        List<TodoItem> list = new ArrayList<>();
        String raw = prefs.getString(KEY_TODO_LIST, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                list.add(TodoItem.fromJsonObject(arr.getJSONObject(i)));
            }
        } catch (JSONException ignored) {}
        return list;
    }

    public synchronized void saveTodoList(List<TodoItem> list) {
        JSONArray arr = new JSONArray();
        if (list != null) {
            for (TodoItem item : list) {
                try {
                    arr.put(item.toJsonObject());
                } catch (JSONException ignored) {}
            }
        }
        prefs.edit().putString(KEY_TODO_LIST, arr.toString()).apply();
    }

    public synchronized void addTodo(String text) {
        if (TextUtils.isEmpty(text)) return;
        List<TodoItem> list = getTodoList();
        list.add(0, new TodoItem(text.trim()));
        saveTodoList(list);
    }

    public synchronized void toggleTodo(String id) {
        List<TodoItem> list = getTodoList();
        boolean justCompleted = false;
        for (TodoItem item : list) {
            if (item.getId().equals(id)) {
                boolean nextState = !item.isCompleted();
                item.setCompleted(nextState);
                justCompleted = nextState;
                break;
            }
        }
        saveTodoList(list);
        if (justCompleted) {
            PointsEngine.awardTaskCompleted(this);
        }
    }

    public synchronized void deleteTodo(String id) {
        List<TodoItem> list = getTodoList();
        Iterator<TodoItem> it = list.iterator();
        while (it.hasNext()) {
            if (it.next().getId().equals(id)) {
                it.remove();
                break;
            }
        }
        saveTodoList(list);
    }

    // --- ADULT & WEBSITE BLOCKER (ALWAYS ON — NO DISABLE TOGGLE IN UI) ---
    public boolean isAdultSiteBlockerEnabled() {
        return true;
    }

    public void setAdultSiteBlockerEnabled(boolean enabled) {
        // Strict always-on 18+ safety protection: cannot be disabled.
        prefs.edit().putBoolean(KEY_ADULT_BLOCKER_ENABLED, true).apply();
    }

    public synchronized Set<String> getCustomBlockedDomains() {
        return new HashSet<>(prefs.getStringSet(KEY_CUSTOM_BLOCKED_DOMAINS, new HashSet<>()));
    }

    public synchronized void addCustomBlockedDomain(String entry) {
        if (entry == null) return;
        String clean = com.example.focus.engine.WebBlockerEngine.normalizeDomainInput(entry);
        if (clean.isEmpty()) return;
        Set<String> set = getCustomBlockedDomains();
        set.add(clean);
        prefs.edit().putStringSet(KEY_CUSTOM_BLOCKED_DOMAINS, set).apply();
    }

    public synchronized void removeCustomBlockedDomain(String entry) {
        if (entry == null) return;
        String clean = com.example.focus.engine.WebBlockerEngine.normalizeDomainInput(entry);
        Set<String> set = getCustomBlockedDomains();
        set.remove(entry.trim().toLowerCase(java.util.Locale.US));
        set.remove(clean);
        prefs.edit().putStringSet(KEY_CUSTOM_BLOCKED_DOMAINS, set).apply();
    }

    public synchronized void setCustomBlockedDomains(Set<String> entries) {
        Set<String> cleanSet = new HashSet<>();
        if (entries != null) {
            for (String e : entries) {
                String clean = com.example.focus.engine.WebBlockerEngine.normalizeDomainInput(e);
                if (!clean.isEmpty()) cleanSet.add(clean);
            }
        }
        prefs.edit().putStringSet(KEY_CUSTOM_BLOCKED_DOMAINS, cleanSet).apply();
    }

    // --- DYNAMIC ADDITIVE BLOCKLIST RULE PACK ---
    public synchronized Set<String> getDynamicBlocklistDomains() {
        return new HashSet<>(prefs.getStringSet(KEY_DYNAMIC_BLOCKLIST_SET, new HashSet<>()));
    }

    public int getDynamicBlocklistVersion() {
        return prefs.getInt(KEY_DYNAMIC_BLOCKLIST_VERSION, 0);
    }

    public long getDynamicBlocklistUpdatedAt() {
        return prefs.getLong(KEY_DYNAMIC_BLOCKLIST_UPDATED_AT, 0L);
    }

    public synchronized void setDynamicBlocklist(int version, long updatedAt, Set<String> domains) {
        prefs.edit()
                .putInt(KEY_DYNAMIC_BLOCKLIST_VERSION, version)
                .putLong(KEY_DYNAMIC_BLOCKLIST_UPDATED_AT, updatedAt)
                .putStringSet(KEY_DYNAMIC_BLOCKLIST_SET, domains != null ? new HashSet<>(domains) : new HashSet<>())
                .apply();
    }

    public String getBlocklistFeedUrl() {
        return prefs.getString(KEY_BLOCKLIST_FEED_URL, "");
    }

    public void setBlocklistFeedUrl(String url) {
        prefs.edit().putString(KEY_BLOCKLIST_FEED_URL, url != null ? url.trim() : "").apply();
    }

    public String getBlocklistPinnedSha256() {
        return prefs.getString(KEY_BLOCKLIST_PINNED_SHA256, "");
    }

    public void setBlocklistPinnedSha256(String sha256) {
        prefs.edit().putString(KEY_BLOCKLIST_PINNED_SHA256, sha256 != null ? sha256.trim().toLowerCase(java.util.Locale.US) : "").apply();
    }

    public synchronized Set<String> getAllExtraBlockedEntries() {
        Set<String> merged = getCustomBlockedDomains();
        merged.addAll(getDynamicBlocklistDomains());
        return merged;
    }

    // --- FOCUS MODE PRESETS ---
    public int getActiveFocusPreset() {
        return prefs.getInt(KEY_ACTIVE_FOCUS_PRESET, 0);
    }

    public void setActiveFocusPreset(int preset) {
        prefs.edit().putInt(KEY_ACTIVE_FOCUS_PRESET, preset).apply();
    }

    public String getPresetSnapshotJson() {
        return prefs.getString(KEY_PRESET_SNAPSHOT_JSON, "");
    }

    public void setPresetSnapshotJson(String json) {
        prefs.edit().putString(KEY_PRESET_SNAPSHOT_JSON, json != null ? json : "").apply();
    }

    // --- HAPTIC BREATHING ---
    public boolean isHapticBreathingEnabled() {
        return prefs.getBoolean(KEY_HAPTIC_BREATHING_ENABLED, true);
    }

    public void setHapticBreathingEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_HAPTIC_BREATHING_ENABLED, enabled).apply();
    }

    // --- EMERGENCY EXIT (TEMPORARY PAUSE — AUTO-RESUMES, 18+ STAYS ON) ---
    public static boolean isTimestampActive(long untilMs, long nowMs) {
        return untilMs > 0L && nowMs < untilMs;
    }

    public long getEmergencyExitUntilMs() {
        return prefs.getLong(KEY_EMERGENCY_EXIT_UNTIL_MS, 0L);
    }

    public boolean isEmergencyExitActive() {
        long until = getEmergencyExitUntilMs();
        long now = System.currentTimeMillis();
        if (until > 0L && now >= until) {
            prefs.edit().putLong(KEY_EMERGENCY_EXIT_UNTIL_MS, 0L).apply();
            return false;
        }
        return isTimestampActive(until, now);
    }

    public void startEmergencyExit(int minutes) {
        int safeMinutes = Math.max(1, Math.min(60, minutes));
        long until = System.currentTimeMillis() + (safeMinutes * 60_000L);
        prefs.edit().putLong(KEY_EMERGENCY_EXIT_UNTIL_MS, until).apply();
    }

    public void clearEmergencyExit() {
        prefs.edit().putLong(KEY_EMERGENCY_EXIT_UNTIL_MS, 0L).apply();
    }

    // --- BLOCK PROFILES (NAMED BLOCKS, PERIODS & SCHEDULES) ---
    public synchronized List<BlockProfile> getBlockProfiles() {
        if (cachedProfiles != null) {
            return new ArrayList<>(cachedProfiles);
        }
        List<BlockProfile> list = new ArrayList<>();
        String raw = prefs.getString(KEY_BLOCK_PROFILES, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                list.add(BlockProfile.fromJsonObject(arr.getJSONObject(i)));
            }
        } catch (JSONException ignored) {}
        cachedProfiles = new ArrayList<>(list);
        return list;
    }

    public synchronized void saveBlockProfiles(List<BlockProfile> list) {
        cachedProfiles = list != null ? new ArrayList<>(list) : new ArrayList<>();
        JSONArray arr = new JSONArray();
        if (list != null) {
            for (BlockProfile p : list) {
                try {
                    arr.put(p.toJsonObject());
                } catch (JSONException ignored) {}
            }
        }
        prefs.edit().putString(KEY_BLOCK_PROFILES, arr.toString()).apply();
    }

    public synchronized void saveBlockProfile(BlockProfile profile) {
        if (profile == null) return;
        List<BlockProfile> list = getBlockProfiles();
        boolean found = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getId().equals(profile.getId())) {
                list.set(i, profile);
                found = true;
                break;
            }
        }
        if (!found) {
            list.add(profile);
        }
        saveBlockProfiles(list);
    }

    public synchronized void deleteBlockProfile(String id) {
        List<BlockProfile> list = getBlockProfiles();
        Iterator<BlockProfile> it = list.iterator();
        while (it.hasNext()) {
            if (it.next().getId().equals(id)) {
                it.remove();
                break;
            }
        }
        saveBlockProfiles(list);
    }

    public BlockProfile getActiveBlockProfileForPackage(Context context, String packageName) {
        List<BlockProfile> profiles = getBlockProfiles();
        for (BlockProfile profile : profiles) {
            if (profile.isActiveNow(context, packageName)) {
                return profile;
            }
        }
        return null;
    }

    // --- KAIZEN 1% IMPROVEMENT STREAK ---
    public int getKaizenStreak() {
        return prefs.getInt(KEY_KAIZEN_STREAK, 0);
    }

    public boolean isKaizenRecordedToday() {
        long now = System.currentTimeMillis();
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);
        String todayKey = cal.get(Calendar.YEAR) + "-" + cal.get(Calendar.DAY_OF_YEAR);
        String lastDate = prefs.getString(KEY_KAIZEN_LAST_DATE, "");
        return todayKey.equals(lastDate);
    }

    public synchronized void recordKaizenWinToday() {
        if (isKaizenRecordedToday()) return;

        long now = System.currentTimeMillis();
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);
        String todayKey = cal.get(Calendar.YEAR) + "-" + cal.get(Calendar.DAY_OF_YEAR);
        String weekKey = PointsEngine.getWeekKey(now);

        cal.add(Calendar.DAY_OF_YEAR, -1);
        String yesterdayKey = cal.get(Calendar.YEAR) + "-" + cal.get(Calendar.DAY_OF_YEAR);

        cal.add(Calendar.DAY_OF_YEAR, -1);
        String twoDaysAgoKey = cal.get(Calendar.YEAR) + "-" + cal.get(Calendar.DAY_OF_YEAR);

        String lastDate = prefs.getString(KEY_KAIZEN_LAST_DATE, "");
        String graceWeek = prefs.getString(KEY_KAIZEN_GRACE_WEEK, "");
        PointsEngine.StreakResult res = PointsEngine.evaluateStreakWithGrace(
                lastDate, getKaizenStreak(), graceWeek,
                todayKey, yesterdayKey, twoDaysAgoKey, weekKey
        );

        prefs.edit()
                .putString(KEY_KAIZEN_LAST_DATE, todayKey)
                .putInt(KEY_KAIZEN_STREAK, res.newStreak)
                .putString(KEY_KAIZEN_GRACE_WEEK, res.graceUsedWeekKey)
                .apply();
    }

    public boolean isGraceDayUsedThisWeek() {
        String currentWeek = PointsEngine.getWeekKey(System.currentTimeMillis());
        return currentWeek.equals(prefs.getString(KEY_KAIZEN_GRACE_WEEK, ""));
    }

    // --- IF-THEN REPLACEMENT PLANS ---
    public String getGlobalIfThenPlan() {
        return prefs.getString(KEY_GLOBAL_IF_THEN_PLAN, "");
    }

    public void setGlobalIfThenPlan(String plan) {
        prefs.edit().putString(KEY_GLOBAL_IF_THEN_PLAN, plan != null ? plan.trim() : "").apply();
    }

    public String getIfThenPlanForPackage(String packageName) {
        if (TextUtils.isEmpty(packageName)) return "";
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_PER_APP_IF_THEN_JSON, "{}"));
            return obj.optString(packageName, "");
        } catch (JSONException e) {
            return "";
        }
    }

    public void setIfThenPlanForPackage(String packageName, String plan) {
        if (TextUtils.isEmpty(packageName)) return;
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_PER_APP_IF_THEN_JSON, "{}"));
            if (plan == null || plan.trim().isEmpty()) {
                obj.remove(packageName);
            } else {
                obj.put(packageName, plan.trim());
            }
            prefs.edit().putString(KEY_PER_APP_IF_THEN_JSON, obj.toString()).apply();
        } catch (JSONException ignored) {}
    }

    public String resolveIfThenPlan(String packageName) {
        String appSpecific = getIfThenPlanForPackage(packageName);
        if (!appSpecific.isEmpty()) return appSpecific;
        return getGlobalIfThenPlan();
    }

    // --- URGE TRIGGER CHECK-IN LOGS (LOCAL RING BUFFER) ---
    public synchronized void recordUrgeTrigger(String packageName, String trigger, long nowMs) {
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_URGE_TRIGGER_LOGS_JSON, "[]"));
            JSONArray next = new JSONArray();
            next.put(BehaviorInsightsEngine.buildTriggerEntry(packageName, trigger, nowMs));
            int limit = Math.min(arr.length(), 199);
            for (int i = 0; i < limit; i++) {
                next.put(arr.get(i));
            }
            prefs.edit().putString(KEY_URGE_TRIGGER_LOGS_JSON, next.toString()).apply();
        } catch (JSONException ignored) {}
    }

    public String getUrgeTriggerLogsJson() {
        return prefs.getString(KEY_URGE_TRIGGER_LOGS_JSON, "[]");
    }

    public void clearUrgeTriggerLogs() {
        prefs.edit().putString(KEY_URGE_TRIGGER_LOGS_JSON, "[]").apply();
    }

    // --- EMERGENCY EXIT REASON LOGS (LOCAL RING BUFFER) ---
    public synchronized void recordEmergencyExitReason(int minutes, String reason, long nowMs) {
        try {
            JSONArray arr = new JSONArray(prefs.getString(KEY_EMERGENCY_EXIT_LOGS_JSON, "[]"));
            JSONArray next = new JSONArray();
            next.put(BehaviorInsightsEngine.buildExitEntry(minutes, reason, nowMs));
            int limit = Math.min(arr.length(), 99);
            for (int i = 0; i < limit; i++) {
                next.put(arr.get(i));
            }
            prefs.edit().putString(KEY_EMERGENCY_EXIT_LOGS_JSON, next.toString()).apply();
        } catch (JSONException ignored) {}
    }

    public String getEmergencyExitLogsJson() {
        return prefs.getString(KEY_EMERGENCY_EXIT_LOGS_JSON, "[]");
    }

    // --- NOTIFICATION BATCHING WINDOWS (OPT-IN, OFF BY DEFAULT) ---
    public boolean isNotifBatchEnabled() {
        return prefs.getBoolean(KEY_NOTIF_BATCH_ENABLED, false);
    }

    public void setNotifBatchEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_NOTIF_BATCH_ENABLED, enabled).apply();
    }

    public String getNotifBatchTimes() {
        return prefs.getString(KEY_NOTIF_BATCH_TIMES, NotificationBatchEngine.DEFAULT_BATCH_TIMES);
    }

    public void setNotifBatchTimes(String rawTimes) {
        List<Integer> parsed = NotificationBatchEngine.parseBatchTimes(rawTimes);
        prefs.edit().putString(KEY_NOTIF_BATCH_TIMES, NotificationBatchEngine.formatBatchTimes(parsed)).apply();
    }

    public synchronized void queueBatchedNotification(NotificationBatchEngine.QueuedItem item) {
        if (item == null) return;
        List<NotificationBatchEngine.QueuedItem> list =
                NotificationBatchEngine.parseQueue(prefs.getString(KEY_NOTIF_BATCH_QUEUE_JSON, "[]"));
        list.add(item);
        if (list.size() > 80) {
            list = list.subList(list.size() - 80, list.size());
        }
        prefs.edit().putString(KEY_NOTIF_BATCH_QUEUE_JSON, NotificationBatchEngine.serializeQueue(list)).apply();
    }

    public synchronized List<NotificationBatchEngine.QueuedItem> popBatchedNotifications() {
        List<NotificationBatchEngine.QueuedItem> list =
                NotificationBatchEngine.parseQueue(prefs.getString(KEY_NOTIF_BATCH_QUEUE_JSON, "[]"));
        prefs.edit().putString(KEY_NOTIF_BATCH_QUEUE_JSON, "[]").apply();
        return list;
    }

    public int getBatchedNotificationCount() {
        return NotificationBatchEngine.parseQueue(prefs.getString(KEY_NOTIF_BATCH_QUEUE_JSON, "[]")).size();
    }

    // --- DAILY RHYTHM: MORNING ANCHOR & BEDTIME WIND-DOWN (OPT-IN) ---
    public boolean isMorningAnchorEnabled() {
        return prefs.getBoolean(KEY_MORNING_ANCHOR_ENABLED, false);
    }

    public void setMorningAnchorEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_MORNING_ANCHOR_ENABLED, enabled).apply();
    }

    public int getMorningAnchorStartHour() {
        return prefs.getInt(KEY_MORNING_ANCHOR_START_H, DailyRhythmEngine.DEFAULT_MORNING_HOUR);
    }

    public int getMorningAnchorStartMinute() {
        return prefs.getInt(KEY_MORNING_ANCHOR_START_M, DailyRhythmEngine.DEFAULT_MORNING_MINUTE);
    }

    public void setMorningAnchorStartTime(int hour, int minute) {
        prefs.edit()
                .putInt(KEY_MORNING_ANCHOR_START_H, Math.max(0, Math.min(23, hour)))
                .putInt(KEY_MORNING_ANCHOR_START_M, Math.max(0, Math.min(59, minute)))
                .apply();
    }

    public int getMorningAnchorDurationMinutes() {
        return prefs.getInt(KEY_MORNING_ANCHOR_DURATION, DailyRhythmEngine.DEFAULT_MORNING_DURATION_MIN);
    }

    public void setMorningAnchorDurationMinutes(int minutes) {
        prefs.edit().putInt(KEY_MORNING_ANCHOR_DURATION, Math.max(10, Math.min(120, minutes))).apply();
    }

    public boolean isBedtimeWindDownEnabled() {
        return prefs.getBoolean(KEY_BEDTIME_WIND_DOWN_ENABLED, false);
    }

    public void setBedtimeWindDownEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_BEDTIME_WIND_DOWN_ENABLED, enabled).apply();
    }

    public int getBedtimeWindDownMinutes() {
        return prefs.getInt(KEY_BEDTIME_WIND_DOWN_MIN, DailyRhythmEngine.DEFAULT_WIND_DOWN_MINUTES);
    }

    public void setBedtimeWindDownMinutes(int minutes) {
        prefs.edit().putInt(KEY_BEDTIME_WIND_DOWN_MIN, Math.max(15, Math.min(120, minutes))).apply();
    }

    // --- 7-DAY SELF-EXPERIMENT ---
    public String getActiveExperimentJson() {
        return prefs.getString(KEY_ACTIVE_EXPERIMENT_JSON, "");
    }

    public void setActiveExperimentJson(String json) {
        prefs.edit().putString(KEY_ACTIVE_EXPERIMENT_JSON, json != null ? json : "").apply();
    }

    public void clearActiveExperiment() {
        prefs.edit().remove(KEY_ACTIVE_EXPERIMENT_JSON).apply();
    }

    // --- AMBIENT BROWN / PINK NOISE ---
    public int getAmbientNoiseMode() {
        return prefs.getInt(KEY_AMBIENT_NOISE_MODE, 0);
    }

    public void setAmbientNoiseMode(int mode) {
        prefs.edit().putInt(KEY_AMBIENT_NOISE_MODE, Math.max(0, Math.min(2, mode))).apply();
    }

    // --- STATIC SUBSCRIPTION & UNIQUE USERNAME (READY TO SWAP TO BACKEND) ---
    public String getSubscriptionStateJson() {
        return prefs.getString(KEY_SUBSCRIPTION_STATE_JSON, "");
    }

    public void setSubscriptionStateJson(String json) {
        prefs.edit().putString(KEY_SUBSCRIPTION_STATE_JSON, json != null ? json : "").apply();
    }

    public void clearSubscriptionState() {
        prefs.edit().remove(KEY_SUBSCRIPTION_STATE_JSON).apply();
    }

    public SubscriptionEngine.SubscriptionState getSubscriptionState() {
        return SubscriptionEngine.SubscriptionState.fromJson(getSubscriptionStateJson());
    }

    public boolean isPaidUser() {
        return getSubscriptionState().isActive(System.currentTimeMillis());
    }

    // --- BLOCKED METRICS (FOR WEEKLY REPORTS) ---
    public int getBlockedAppLaunchesCount() {
        return prefs.getInt(KEY_BLOCKED_APP_LAUNCHES, 0);
    }

    public synchronized void incrementBlockedAppLaunchesCount() {
        int c = getBlockedAppLaunchesCount();
        prefs.edit().putInt(KEY_BLOCKED_APP_LAUNCHES, c + 1).apply();
    }

    public int getBlockedNotificationsCount() {
        return prefs.getInt(KEY_BLOCKED_NOTIFS, 0);
    }

    public synchronized void incrementBlockedNotificationsCount() {
        int c = getBlockedNotificationsCount();
        prefs.edit().putInt(KEY_BLOCKED_NOTIFS, c + 1).apply();
    }

    // --- ADULT & MISLEADING SITE BLOCKER (ALWAYS ON) ---
    public boolean isAdultBlockerEnabled() {
        return true;
    }

    public void setAdultBlockerEnabled(boolean enabled) {
        // Strict always-on 18+ safety protection: cannot be disabled.
        prefs.edit().putBoolean(KEY_ADULT_BLOCKER_ENABLED, true).apply();
    }

    // --- WHATSAPP AUTO-REPLIER (MCQ & PREDEFINED MESSAGES) ---
    public synchronized WhatsAppReplyConfig getWhatsAppReplyConfig() {
        if (cachedWaReplyConfig != null) {
            return cachedWaReplyConfig;
        }
        String raw = prefs.getString(KEY_WA_REPLY_CONFIG, "");
        if (TextUtils.isEmpty(raw)) {
            cachedWaReplyConfig = new WhatsAppReplyConfig();
            return cachedWaReplyConfig;
        }
        try {
            cachedWaReplyConfig = WhatsAppReplyConfig.fromJsonObject(new JSONObject(raw));
        } catch (JSONException e) {
            cachedWaReplyConfig = new WhatsAppReplyConfig();
        }
        return cachedWaReplyConfig;
    }

    public synchronized void saveWhatsAppReplyConfig(WhatsAppReplyConfig config) {
        if (config == null) {
            config = new WhatsAppReplyConfig();
        }
        cachedWaReplyConfig = config;
        try {
            prefs.edit().putString(KEY_WA_REPLY_CONFIG, config.toJsonObject().toString()).apply();
        } catch (JSONException ignored) {}
    }

    public synchronized List<String> getRecentWhatsAppSenders() {
        List<String> list = new ArrayList<>();
        String raw = prefs.getString(KEY_WA_RECENT_SENDERS, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                String s = arr.optString(i, "").trim();
                if (!s.isEmpty()) list.add(s);
            }
        } catch (JSONException ignored) {}
        return list;
    }

    public synchronized void addRecentWhatsAppSender(String sender) {
        if (sender == null) return;
        String clean = sender.trim();
        if (clean.isEmpty()) return;

        List<String> list = getRecentWhatsAppSenders();
        // Move to front if already present (avoid unnecessary writes if already at index 0)
        if (!list.isEmpty() && list.get(0).equalsIgnoreCase(clean)) {
            return;
        }
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).equalsIgnoreCase(clean)) {
                list.remove(i);
            }
        }
        list.add(0, clean);
        while (list.size() > 30) {
            list.remove(list.size() - 1);
        }
        JSONArray arr = new JSONArray();
        for (String s : list) {
            arr.put(s);
        }
        prefs.edit().putString(KEY_WA_RECENT_SENDERS, arr.toString()).apply();
    }

    public synchronized List<WhatsAppReplyLogItem> getWhatsAppReplyLogs() {
        List<WhatsAppReplyLogItem> list = new ArrayList<>();
        String raw = prefs.getString(KEY_WA_REPLY_LOGS, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj != null) {
                    list.add(WhatsAppReplyLogItem.fromJsonObject(obj));
                }
            }
        } catch (JSONException ignored) {}
        return list;
    }

    public synchronized void addWhatsAppReplyLog(WhatsAppReplyLogItem item) {
        if (item == null) return;
        List<WhatsAppReplyLogItem> list = getWhatsAppReplyLogs();
        list.add(0, item);
        while (list.size() > 20) {
            list.remove(list.size() - 1);
        }
        JSONArray arr = new JSONArray();
        for (WhatsAppReplyLogItem log : list) {
            try {
                arr.put(log.toJsonObject());
            } catch (JSONException ignored) {}
        }
        prefs.edit().putString(KEY_WA_REPLY_LOGS, arr.toString()).apply();
    }

    public synchronized void clearWhatsAppReplyLogs() {
        prefs.edit().putString(KEY_WA_REPLY_LOGS, "[]").apply();
    }

    // --- POMODORO DURATIONS, STRICT MODE & PERSISTED TIMER STATE ---
    public int getPomodoroFocusMinutes() {
        return Math.max(1, prefs.getInt(KEY_POMO_FOCUS_MIN, 25));
    }

    public int getPomodoroShortBreakMinutes() {
        return Math.max(1, prefs.getInt(KEY_POMO_SHORT_BREAK_MIN, 5));
    }

    public int getPomodoroLongBreakMinutes() {
        return Math.max(1, prefs.getInt(KEY_POMO_LONG_BREAK_MIN, 15));
    }

    public void setPomodoroDurations(int focusMinutes, int shortBreakMinutes, int longBreakMinutes) {
        prefs.edit()
                .putInt(KEY_POMO_FOCUS_MIN, Math.max(1, focusMinutes))
                .putInt(KEY_POMO_SHORT_BREAK_MIN, Math.max(1, shortBreakMinutes))
                .putInt(KEY_POMO_LONG_BREAK_MIN, Math.max(1, longBreakMinutes))
                .apply();
    }

    public boolean isPomodoroStrictMode() {
        return prefs.getBoolean(KEY_POMO_STRICT_MODE, true);
    }

    public void setPomodoroStrictMode(boolean enabled) {
        prefs.edit().putBoolean(KEY_POMO_STRICT_MODE, enabled).apply();
    }

    public int getPomodoroState() {
        return prefs.getInt(KEY_POMO_STATE, 0);
    }

    public boolean isPomodoroRunning() {
        return prefs.getBoolean(KEY_POMO_RUNNING, false);
    }

    public long getPomodoroStartWallMs() {
        return prefs.getLong(KEY_POMO_START_WALL_MS, 0L);
    }

    public long getPomodoroEndWallMs() {
        return prefs.getLong(KEY_POMO_END_WALL_MS, 0L);
    }

    public long getPomodoroPausedRemainingMs() {
        return prefs.getLong(KEY_POMO_PAUSED_REM_MS, 0L);
    }

    public String getPomodoroTaskId() {
        String id = prefs.getString(KEY_POMO_TASK_ID, "");
        return TextUtils.isEmpty(id) ? null : id;
    }

    public String getPomodoroTaskLabel() {
        return prefs.getString(KEY_POMO_TASK_LABEL, "Focus Session");
    }

    public int getPomodoroCycles() {
        return prefs.getInt(KEY_POMO_CYCLES, 0);
    }

    public void savePomodoroRuntime(int state,
                                    boolean running,
                                    long startWallMs,
                                    long endWallMs,
                                    long pausedRemainingMs,
                                    String taskId,
                                    String taskLabel,
                                    int completedCycles) {
        prefs.edit()
                .putInt(KEY_POMO_STATE, state)
                .putBoolean(KEY_POMO_RUNNING, running)
                .putLong(KEY_POMO_START_WALL_MS, Math.max(0L, startWallMs))
                .putLong(KEY_POMO_END_WALL_MS, Math.max(0L, endWallMs))
                .putLong(KEY_POMO_PAUSED_REM_MS, Math.max(0L, pausedRemainingMs))
                .putString(KEY_POMO_TASK_ID, taskId != null ? taskId : "")
                .putString(KEY_POMO_TASK_LABEL, taskLabel != null ? taskLabel : "Focus Session")
                .putInt(KEY_POMO_CYCLES, Math.max(0, completedCycles))
                .apply();
    }

    public synchronized void addTaskActualDuration(String taskId, long deltaMs, boolean completedPomodoro) {
        if (TextUtils.isEmpty(taskId) || deltaMs <= 0L) return;
        List<TodoItem> list = getTodoList();
        boolean changed = false;
        for (TodoItem item : list) {
            if (taskId.equals(item.getId())) {
                item.addActualDurationMs(deltaMs);
                if (completedPomodoro) {
                    item.incrementPomodoro();
                }
                changed = true;
                break;
            }
        }
        if (changed) {
            saveTodoList(list);
            // Pomodoro points and Kaizen streak are awarded directly in PomodoroEngine.completeExpiredSession()
            // so both task-linked and general focus sessions count once.
        }
    }

    // --- PRODUCTIVE APPS CLASSIFICATION ---
    public Set<String> getProductiveApps() {
        return new HashSet<>(prefs.getStringSet(KEY_PRODUCTIVE_APPS, new HashSet<>()));
    }

    public void setProductiveApps(Set<String> pkgs) {
        prefs.edit().putStringSet(KEY_PRODUCTIVE_APPS, pkgs != null ? new HashSet<>(pkgs) : new HashSet<>()).apply();
    }

    public Set<String> getUnmarkedProductiveApps() {
        return new HashSet<>(prefs.getStringSet(KEY_UNMARKED_PRODUCTIVE_APPS, new HashSet<>()));
    }

    public void markAppProductive(String packageName, boolean productive) {
        if (TextUtils.isEmpty(packageName)) return;
        Set<String> prod = getProductiveApps();
        Set<String> unmarked = getUnmarkedProductiveApps();
        if (productive) {
            prod.add(packageName);
            unmarked.remove(packageName);
        } else {
            prod.remove(packageName);
            unmarked.add(packageName);
        }
        prefs.edit()
                .putStringSet(KEY_PRODUCTIVE_APPS, prod)
                .putStringSet(KEY_UNMARKED_PRODUCTIVE_APPS, unmarked)
                .apply();
    }

    // --- JOURNAL & NOTES ---
    public synchronized List<JournalNoteItem> getJournalNotes() {
        List<JournalNoteItem> list = new ArrayList<>();
        String raw = prefs.getString(KEY_JOURNAL_NOTES, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj != null) {
                    list.add(JournalNoteItem.fromJsonObject(obj));
                }
            }
        } catch (JSONException ignored) {}
        return list;
    }

    public synchronized void saveJournalNotes(List<JournalNoteItem> list) {
        JSONArray arr = new JSONArray();
        if (list != null) {
            for (JournalNoteItem item : list) {
                try {
                    arr.put(item.toJsonObject());
                } catch (JSONException ignored) {}
            }
        }
        prefs.edit().putString(KEY_JOURNAL_NOTES, arr.toString()).apply();
    }

    public synchronized void upsertJournalNote(JournalNoteItem item) {
        if (item == null) return;
        List<JournalNoteItem> list = getJournalNotes();
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getId().equals(item.getId())) {
                list.set(i, item);
                replaced = true;
                break;
            }
        }
        if (!replaced) {
            list.add(0, item);
        }
        saveJournalNotes(list);
    }

    public synchronized void deleteJournalNote(String id) {
        if (TextUtils.isEmpty(id)) return;
        List<JournalNoteItem> list = getJournalNotes();
        Iterator<JournalNoteItem> it = list.iterator();
        while (it.hasNext()) {
            if (it.next().getId().equals(id)) {
                it.remove();
                break;
            }
        }
        saveJournalNotes(list);
    }

    // --- HOME SCREEN CUSTOMIZATION ---
    public int getHomeAlignment() {
        return prefs.getInt(KEY_HOME_ALIGNMENT, ALIGN_LEFT);
    }

    public void setHomeAlignment(int alignment) {
        int safe = (alignment == ALIGN_CENTER || alignment == ALIGN_RIGHT) ? alignment : ALIGN_LEFT;
        prefs.edit().putInt(KEY_HOME_ALIGNMENT, safe).apply();
    }

    public int getHomeFavTextSizeSp() {
        return prefs.getInt(KEY_HOME_FAV_TEXT_SIZE, 22);
    }

    public void setHomeFavTextSizeSp(int sp) {
        prefs.edit().putInt(KEY_HOME_FAV_TEXT_SIZE, Math.max(14, Math.min(32, sp))).apply();
    }

    public int getHomeFavSpacingDp() {
        return prefs.getInt(KEY_HOME_FAV_SPACING, 10);
    }

    public void setHomeFavSpacingDp(int dp) {
        prefs.edit().putInt(KEY_HOME_FAV_SPACING, Math.max(4, Math.min(24, dp))).apply();
    }

    public int getHomeMaxFavorites() {
        return Math.max(3, Math.min(10, prefs.getInt(KEY_HOME_MAX_FAVORITES, 7)));
    }

    public void setHomeMaxFavorites(int max) {
        prefs.edit().putInt(KEY_HOME_MAX_FAVORITES, Math.max(3, Math.min(10, max))).apply();
    }

    public int getHomeClockSizeSp() {
        return prefs.getInt(KEY_HOME_CLOCK_SIZE, 58);
    }

    public void setHomeClockSizeSp(int sp) {
        prefs.edit().putInt(KEY_HOME_CLOCK_SIZE, Math.max(36, Math.min(82, sp))).apply();
    }

    public int getHomeClockFormat() {
        return prefs.getInt(KEY_HOME_CLOCK_FORMAT, CLOCK_FMT_SYSTEM);
    }

    public void setHomeClockFormat(int format) {
        int safe = (format == CLOCK_FMT_12H || format == CLOCK_FMT_24H) ? format : CLOCK_FMT_SYSTEM;
        prefs.edit().putInt(KEY_HOME_CLOCK_FORMAT, safe).apply();
    }

    public boolean isHomeShowClockMeta() {
        return prefs.getBoolean(KEY_HOME_SHOW_CLOCK_META, true);
    }

    public void setHomeShowClockMeta(boolean show) {
        prefs.edit().putBoolean(KEY_HOME_SHOW_CLOCK_META, show).apply();
    }

    public boolean isHomeShowDate() {
        return prefs.getBoolean(KEY_HOME_SHOW_DATE, true);
    }

    public void setHomeShowDate(boolean show) {
        prefs.edit().putBoolean(KEY_HOME_SHOW_DATE, show).apply();
    }

    public boolean isHomeShowScreenTime() {
        return prefs.getBoolean(KEY_HOME_SHOW_SCREEN_TIME, true);
    }

    public void setHomeShowScreenTime(boolean show) {
        prefs.edit().putBoolean(KEY_HOME_SHOW_SCREEN_TIME, show).apply();
    }

    public boolean isHomeShowBrain() {
        return prefs.getBoolean(KEY_HOME_SHOW_BRAIN, true);
    }

    public void setHomeShowBrain(boolean show) {
        prefs.edit().putBoolean(KEY_HOME_SHOW_BRAIN, show).apply();
    }

    public boolean isHomeShowShortcuts() {
        return prefs.getBoolean(KEY_HOME_SHOW_SHORTCUTS, true);
    }

    public void setHomeShowShortcuts(boolean show) {
        prefs.edit().putBoolean(KEY_HOME_SHOW_SHORTCUTS, show).apply();
    }

    public int getHomeBgToneDark() {
        return prefs.getInt(KEY_HOME_BG_DARK, 0xFF000000);
    }

    public void setHomeBgToneDark(int color) {
        prefs.edit().putInt(KEY_HOME_BG_DARK, color).apply();
    }

    public int getHomeBgToneLight() {
        return prefs.getInt(KEY_HOME_BG_LIGHT, 0xFFFFFFFF);
    }

    public void setHomeBgToneLight(int color) {
        prefs.edit().putInt(KEY_HOME_BG_LIGHT, color).apply();
    }

    public String getHomeGreeting() {
        return prefs.getString(KEY_HOME_GREETING, "");
    }

    public void setHomeGreeting(String greeting) {
        prefs.edit().putString(KEY_HOME_GREETING, greeting != null ? greeting.trim() : "").apply();
    }

    // --- WALLPAPER & GLASS BACKGROUND ---
    public int getWallpaperMode() {
        return prefs.getInt(KEY_WALLPAPER_MODE, WALLPAPER_MIST);
    }

    public void setWallpaperMode(int mode) {
        int safe = (mode >= WALLPAPER_NONE && mode <= WALLPAPER_CUSTOM) ? mode : WALLPAPER_MIST;
        prefs.edit().putInt(KEY_WALLPAPER_MODE, safe).apply();
    }

    public int getWallpaperDim() {
        return prefs.getInt(KEY_WALLPAPER_DIM, WALLPAPER_DIM_BALANCED);
    }

    public void setWallpaperDim(int dim) {
        int safe = (dim >= WALLPAPER_DIM_SOFT && dim <= WALLPAPER_DIM_DEEP) ? dim : WALLPAPER_DIM_BALANCED;
        prefs.edit().putInt(KEY_WALLPAPER_DIM, safe).apply();
    }

    public long getWallpaperVersion() {
        return prefs.getLong(KEY_WALLPAPER_VERSION, 0L);
    }

    public void bumpWallpaperVersion() {
        prefs.edit().putLong(KEY_WALLPAPER_VERSION, System.currentTimeMillis()).apply();
    }

    public void resetHomeCustomizationToDefault() {
        prefs.edit()
                .remove(KEY_HOME_ALIGNMENT)
                .remove(KEY_HOME_FAV_TEXT_SIZE)
                .remove(KEY_HOME_FAV_SPACING)
                .remove(KEY_HOME_MAX_FAVORITES)
                .remove(KEY_HOME_CLOCK_SIZE)
                .remove(KEY_HOME_CLOCK_FORMAT)
                .remove(KEY_HOME_SHOW_CLOCK_META)
                .remove(KEY_HOME_SHOW_DATE)
                .remove(KEY_HOME_SHOW_SCREEN_TIME)
                .remove(KEY_HOME_SHOW_BRAIN)
                .remove(KEY_HOME_SHOW_SHORTCUTS)
                .remove(KEY_HOME_BG_DARK)
                .remove(KEY_HOME_BG_LIGHT)
                .remove(KEY_HOME_GREETING)
                .remove(KEY_WALLPAPER_MODE)
                .remove(KEY_WALLPAPER_DIM)
                .remove(KEY_SWIPE_LEFT)
                .remove(KEY_SWIPE_RIGHT)
                .apply();
    }

    // --- FOCUS POINTS LEDGER (READY FOR PHASE 2 COMMUNITY LEADERBOARD) ---
    public int getTotalPoints() {
        return Math.max(0, prefs.getInt(KEY_POINTS_TOTAL, 0));
    }

    public int getTodayPoints(String todayKey) {
        if (todayKey == null) return 0;
        String saved = prefs.getString(KEY_POINTS_DAILY_KEY, "");
        return todayKey.equals(saved) ? Math.max(0, prefs.getInt(KEY_POINTS_DAILY_TOTAL, 0)) : 0;
    }

    public int getWeeklyPoints(String weekKey) {
        if (weekKey == null) return 0;
        String saved = prefs.getString(KEY_POINTS_WEEK_KEY, "");
        return weekKey.equals(saved) ? Math.max(0, prefs.getInt(KEY_POINTS_WEEK_TOTAL, 0)) : 0;
    }

    public int getDailyActionCount(String todayKey, String actionKey) {
        if (todayKey == null || actionKey == null) return 0;
        String saved = prefs.getString(KEY_POINTS_DAILY_KEY, "");
        if (!todayKey.equals(saved)) return 0;
        try {
            JSONObject obj = new JSONObject(prefs.getString(KEY_POINTS_DAILY_COUNTS, "{}"));
            return obj.optInt(actionKey, 0);
        } catch (JSONException e) {
            return 0;
        }
    }

    public synchronized void recordPointsAward(String todayKey, String weekKey, String actionKey, int points) {
        if (points <= 0) return;

        int total = getTotalPoints() + points;
        int dayTotal = getTodayPoints(todayKey) + points;
        int weekTotal = getWeeklyPoints(weekKey) + points;

        JSONObject counts;
        String savedDay = prefs.getString(KEY_POINTS_DAILY_KEY, "");
        if (todayKey.equals(savedDay)) {
            try {
                counts = new JSONObject(prefs.getString(KEY_POINTS_DAILY_COUNTS, "{}"));
            } catch (JSONException e) {
                counts = new JSONObject();
            }
        } else {
            counts = new JSONObject();
        }
        try {
            counts.put(actionKey, counts.optInt(actionKey, 0) + 1);
        } catch (JSONException ignored) {}

        prefs.edit()
                .putInt(KEY_POINTS_TOTAL, total)
                .putString(KEY_POINTS_DAILY_KEY, todayKey)
                .putInt(KEY_POINTS_DAILY_TOTAL, dayTotal)
                .putString(KEY_POINTS_DAILY_COUNTS, counts.toString())
                .putString(KEY_POINTS_WEEK_KEY, weekKey)
                .putInt(KEY_POINTS_WEEK_TOTAL, weekTotal)
                .apply();
    }

    public int getTotalUrgesCanceled() {
        return Math.max(0, prefs.getInt(KEY_URGES_CANCELED_TOTAL, 0));
    }

    public synchronized void incrementTotalUrgesCanceled() {
        prefs.edit().putInt(KEY_URGES_CANCELED_TOTAL, getTotalUrgesCanceled() + 1).apply();
    }

    // --- GRATITUDE & LIFE WINS (PHASE 1 LOCAL, PHASE 2 PUBLIC PROFILE READY) ---
    public synchronized List<GratitudeWinItem> getGratitudeWins() {
        List<GratitudeWinItem> list = new ArrayList<>();
        String raw = prefs.getString(KEY_GRATITUDE_WINS, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj != null) {
                    list.add(GratitudeWinItem.fromJsonObject(obj));
                }
            }
        } catch (JSONException ignored) {}
        return list;
    }

    public synchronized void saveGratitudeWins(List<GratitudeWinItem> list) {
        JSONArray arr = new JSONArray();
        if (list != null) {
            for (GratitudeWinItem item : list) {
                try {
                    arr.put(item.toJsonObject());
                } catch (JSONException ignored) {}
            }
        }
        prefs.edit().putString(KEY_GRATITUDE_WINS, arr.toString()).apply();
    }

    public synchronized void upsertGratitudeWin(GratitudeWinItem item) {
        if (item == null) return;
        List<GratitudeWinItem> list = getGratitudeWins();
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getId().equals(item.getId())) {
                list.set(i, item);
                replaced = true;
                break;
            }
        }
        if (!replaced) {
            list.add(0, item);
        }
        saveGratitudeWins(list);
    }

    public synchronized void deleteGratitudeWin(String id) {
        if (TextUtils.isEmpty(id)) return;
        List<GratitudeWinItem> list = getGratitudeWins();
        Iterator<GratitudeWinItem> it = list.iterator();
        while (it.hasNext()) {
            if (it.next().getId().equals(id)) {
                it.remove();
                break;
            }
        }
        saveGratitudeWins(list);
    }

    // --- MEETING REMINDERS ---
    public synchronized List<MeetingReminderItem> getMeetingReminders() {
        List<MeetingReminderItem> list = new ArrayList<>();
        String raw = prefs.getString(KEY_MEETING_REMINDERS, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj != null) {
                    list.add(MeetingReminderItem.fromJsonObject(obj));
                }
            }
        } catch (JSONException ignored) {}
        return list;
    }

    public synchronized void saveMeetingReminders(List<MeetingReminderItem> list) {
        JSONArray arr = new JSONArray();
        if (list != null) {
            for (MeetingReminderItem item : list) {
                try {
                    arr.put(item.toJsonObject());
                } catch (JSONException ignored) {}
            }
        }
        prefs.edit().putString(KEY_MEETING_REMINDERS, arr.toString()).apply();
    }

    public synchronized void upsertMeetingReminder(MeetingReminderItem item) {
        if (item == null) return;
        List<MeetingReminderItem> list = getMeetingReminders();
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getId().equals(item.getId())) {
                list.set(i, item);
                replaced = true;
                break;
            }
        }
        if (!replaced) {
            list.add(item);
        }
        java.util.Collections.sort(list, (a, b) -> Long.compare(a.getMeetingTimeMs(), b.getMeetingTimeMs()));
        saveMeetingReminders(list);
    }

    public synchronized void setMeetingCompleted(String id, boolean completed) {
        if (TextUtils.isEmpty(id)) return;
        List<MeetingReminderItem> list = getMeetingReminders();
        for (MeetingReminderItem item : list) {
            if (id.equals(item.getId())) {
                item.setCompleted(completed);
                break;
            }
        }
        saveMeetingReminders(list);
    }

    public synchronized void deleteMeetingReminder(String id) {
        if (TextUtils.isEmpty(id)) return;
        List<MeetingReminderItem> list = getMeetingReminders();
        Iterator<MeetingReminderItem> it = list.iterator();
        while (it.hasNext()) {
            if (id.equals(it.next().getId())) {
                it.remove();
                break;
            }
        }
        saveMeetingReminders(list);
    }
}

