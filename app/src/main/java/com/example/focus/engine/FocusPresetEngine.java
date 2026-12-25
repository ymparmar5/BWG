package com.example.focus.engine;

import android.app.NotificationManager;
import android.content.Context;
import android.os.Build;

import com.example.focus.data.FocusPreferences;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * One-tap Focus Mode Presets combining Shorts/Reels blocking, notification filtering,
 * DND automation, mindful delay duration, and bedtime enforcement.
 * Saves a snapshot when entering a preset from NORMAL so switching back restores user preferences.
 */
public class FocusPresetEngine {

    public static final int PRESET_NORMAL = 0;
    public static final int PRESET_STUDY = 1;
    public static final int PRESET_DEEP_WORK = 2;
    public static final int PRESET_SLEEP = 3;

    public static String getPresetName(int preset) {
        switch (preset) {
            case PRESET_STUDY:
                return "Study";
            case PRESET_DEEP_WORK:
                return "Deep Work";
            case PRESET_SLEEP:
                return "Sleep";
            default:
                return "Normal";
        }
    }

    public static String getPresetShortSubtitle(int preset) {
        switch (preset) {
            case PRESET_STUDY:
                return "Block feeds · Silent · 10s pause";
            case PRESET_DEEP_WORK:
                return "Strict allowlist · DND · 10s pause";
            case PRESET_SLEEP:
                return "Bedtime · DND · Silent shade";
            default:
                return "Your regular settings";
        }
    }

    public static int getNextPreset(int current) {
        switch (current) {
            case PRESET_NORMAL:
                return PRESET_STUDY;
            case PRESET_STUDY:
                return PRESET_DEEP_WORK;
            case PRESET_DEEP_WORK:
                return PRESET_SLEEP;
            default:
                return PRESET_NORMAL;
        }
    }

    public static String buildSnapshotJson(FocusPreferences prefs) {
        JSONObject obj = new JSONObject();
        try {
            obj.put("blockerEnabled", prefs.isBlockerEnabled());
            obj.put("ytShorts", prefs.isBlockYouTubeShortsEnabled());
            obj.put("igReels", prefs.isBlockInstagramReelsEnabled());
            obj.put("waStatus", prefs.isBlockWhatsAppStatusEnabled());
            obj.put("notifEnabled", prefs.isNotificationFilterEnabled());
            obj.put("notifMode", prefs.getNotificationFilterMode());
            obj.put("notifDelivery", prefs.getNotificationDeliveryMode());
            obj.put("globalDelayEnabled", prefs.isGlobalMindfulDelayEnabled());
            obj.put("defaultDelaySec", prefs.getDefaultMindfulDelaySeconds());
            obj.put("bedtimeEnabled", prefs.isBedtimeModeEnabled());
        } catch (JSONException ignored) {}
        return obj.toString();
    }

    public static void applyPreset(Context context, FocusPreferences prefs, int targetPreset) {
        if (prefs == null) return;
        int current = prefs.getActiveFocusPreset();
        int safeTarget = (targetPreset >= PRESET_NORMAL && targetPreset <= PRESET_SLEEP)
                ? targetPreset : PRESET_NORMAL;

        // Snapshot user's custom settings once when leaving NORMAL
        if (current == PRESET_NORMAL && safeTarget != PRESET_NORMAL) {
            prefs.setPresetSnapshotJson(buildSnapshotJson(prefs));
        }

        if (safeTarget == PRESET_NORMAL) {
            restoreSnapshot(prefs);
            prefs.setActiveFocusPreset(PRESET_NORMAL);
            applyDndIfAllowed(context, false);
            return;
        }

        if (safeTarget == PRESET_STUDY) {
            prefs.setBlockerEnabled(true);
            prefs.setBlockYouTubeShortsEnabled(true);
            prefs.setBlockInstagramReelsEnabled(true);
            prefs.setBlockWhatsAppStatusEnabled(false);
            prefs.setNotificationFilterEnabled(true);
            prefs.setNotificationFilterMode(FocusPreferences.NOTIF_MODE_BLOCKLIST);
            prefs.setNotificationDeliveryMode(FocusPreferences.NOTIF_DELIVERY_SILENT_SHADE);
            prefs.setGlobalMindfulDelayEnabled(true);
            prefs.setDefaultMindfulDelaySeconds(10);
            applyDndIfAllowed(context, false);
        } else if (safeTarget == PRESET_DEEP_WORK) {
            prefs.setBlockerEnabled(true);
            prefs.setBlockYouTubeShortsEnabled(true);
            prefs.setBlockInstagramReelsEnabled(true);
            prefs.setBlockWhatsAppStatusEnabled(false);
            prefs.setNotificationFilterEnabled(true);
            prefs.setNotificationFilterMode(FocusPreferences.NOTIF_MODE_STRICT_ALLOWLIST);
            prefs.setNotificationDeliveryMode(FocusPreferences.NOTIF_DELIVERY_SILENT_SHADE);
            prefs.setGlobalMindfulDelayEnabled(true);
            prefs.setDefaultMindfulDelaySeconds(10);
            applyDndIfAllowed(context, true);
        } else if (safeTarget == PRESET_SLEEP) {
            prefs.setBlockerEnabled(true);
            prefs.setBlockYouTubeShortsEnabled(true);
            prefs.setBlockInstagramReelsEnabled(true);
            prefs.setBlockWhatsAppStatusEnabled(false);
            prefs.setBedtimeModeEnabled(true);
            prefs.setNotificationFilterEnabled(true);
            prefs.setNotificationFilterMode(FocusPreferences.NOTIF_MODE_STRICT_ALLOWLIST);
            prefs.setNotificationDeliveryMode(FocusPreferences.NOTIF_DELIVERY_SILENT_SHADE);
            prefs.setGlobalMindfulDelayEnabled(true);
            prefs.setDefaultMindfulDelaySeconds(15);
            applyDndIfAllowed(context, true);
        }

        prefs.setActiveFocusPreset(safeTarget);
    }

    private static void restoreSnapshot(FocusPreferences prefs) {
        String raw = prefs.getPresetSnapshotJson();
        if (raw == null || raw.trim().isEmpty()) return;
        try {
            JSONObject obj = new JSONObject(raw);
            if (obj.has("blockerEnabled")) prefs.setBlockerEnabled(obj.getBoolean("blockerEnabled"));
            if (obj.has("ytShorts")) prefs.setBlockYouTubeShortsEnabled(obj.getBoolean("ytShorts"));
            if (obj.has("igReels")) prefs.setBlockInstagramReelsEnabled(obj.getBoolean("igReels"));
            if (obj.has("waStatus")) prefs.setBlockWhatsAppStatusEnabled(obj.getBoolean("waStatus"));
            if (obj.has("notifEnabled")) prefs.setNotificationFilterEnabled(obj.getBoolean("notifEnabled"));
            if (obj.has("notifMode")) prefs.setNotificationFilterMode(obj.getInt("notifMode"));
            if (obj.has("notifDelivery")) prefs.setNotificationDeliveryMode(obj.getInt("notifDelivery"));
            if (obj.has("globalDelayEnabled")) prefs.setGlobalMindfulDelayEnabled(obj.getBoolean("globalDelayEnabled"));
            if (obj.has("defaultDelaySec")) prefs.setDefaultMindfulDelaySeconds(obj.getInt("defaultDelaySec"));
            if (obj.has("bedtimeEnabled")) prefs.setBedtimeModeEnabled(obj.getBoolean("bedtimeEnabled"));
        } catch (JSONException ignored) {}
        prefs.setPresetSnapshotJson("");
    }

    private static void applyDndIfAllowed(Context context, boolean enableDnd) {
        if (context == null) return;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return;
        try {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null || !nm.isNotificationPolicyAccessGranted()) return;
            nm.setInterruptionFilter(enableDnd
                    ? NotificationManager.INTERRUPTION_FILTER_PRIORITY
                    : NotificationManager.INTERRUPTION_FILTER_ALL);
        } catch (Exception ignored) {}
    }
}
