package com.example.focus.engine;

import android.Manifest;
import android.app.Notification;
import android.app.RemoteInput;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.service.notification.StatusBarNotification;
import android.util.Log;

import com.example.focus.data.FocusPreferences;
import com.example.focus.model.BlockProfile;
import com.example.focus.model.WhatsAppReplyConfig;
import com.example.focus.model.WhatsAppReplyLogItem;
import com.example.focus.model.WhatsAppReplyOption;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class WhatsAppReplyEngine {

    private static final String TAG = "WhatsAppReplyEngine";
    public static final String PKG_WHATSAPP = "com.whatsapp";
    public static final String PKG_WHATSAPP_BUSINESS = "com.whatsapp.w4b";

    // Window after sending an MCQ menu during which a numeric reply (1, 2, 3...) is answered immediately
    public static final long MCQ_MENU_ACTIVE_WINDOW_MS = 10 * 60 * 1000L; // 10 minutes
    private static final int MAX_MEMORY_ENTRIES = 100;

    // Lightweight in-memory state (zero disk writes per notification)
    private static final Map<String, Long> lastReplyTimestamps = new HashMap<>();
    private static final Map<String, Long> pendingMenuTimestamps = new HashMap<>();

    public static synchronized void clearRuntimeState() {
        lastReplyTimestamps.clear();
        pendingMenuTimestamps.clear();
    }

    public static boolean isWhatsAppPackage(String packageName, boolean includeBusiness) {
        if (packageName == null) return false;
        if (PKG_WHATSAPP.equals(packageName)) return true;
        return includeBusiness && PKG_WHATSAPP_BUSINESS.equals(packageName);
    }

    public static String normalizePhoneDigits(String value) {
        if (value == null) return "";
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c >= '0' && c <= '9') {
                digits.append(c);
            }
        }
        return digits.toString();
    }

    public static boolean matchesContact(String sender, String rule) {
        if (sender == null || rule == null) return false;
        String cleanSender = sender.trim();
        String cleanRule = rule.trim();
        if (cleanSender.isEmpty() || cleanRule.isEmpty()) return false;

        // 1. Direct case-insensitive substring match (works for contact names like "Rahul" or numbers)
        if (cleanSender.toLowerCase(Locale.US).contains(cleanRule.toLowerCase(Locale.US))) {
            return true;
        }

        // 2. Normalized phone digit match (e.g. "+91 98765-43210" matches "9876543210" or "09876543210")
        String ruleDigits = normalizePhoneDigits(cleanRule);
        String senderDigits = normalizePhoneDigits(cleanSender);
        if (ruleDigits.length() >= 7 && senderDigits.length() >= 7) {
            if (senderDigits.endsWith(ruleDigits) || ruleDigits.endsWith(senderDigits)) {
                return true;
            }
            // Compare last 10 digits when country codes differ
            if (ruleDigits.length() >= 10 && senderDigits.length() >= 10) {
                String ruleTail = ruleDigits.substring(ruleDigits.length() - 10);
                String senderTail = senderDigits.substring(senderDigits.length() - 10);
                return ruleTail.equals(senderTail);
            }
        }

        return false;
    }

    /**
     * Heuristic fallback when READ_CONTACTS is not granted:
     * WhatsApp shows unsaved senders as a phone number (e.g. "+91 98765 43210")
     * or with a "~" unsaved-profile prefix, whereas saved contacts show their name.
     */
    public static boolean looksLikeUnsavedNumber(String sender) {
        if (sender == null) return false;
        String clean = sender.trim()
                .replace("\u202A", "")
                .replace("\u202C", "")
                .replace("\u202D", "")
                .replace("\u200E", "")
                .replace("\u200F", "")
                .replace("\u00A0", " ")
                .trim();
        if (clean.isEmpty()) return false;
        if (clean.startsWith("~")) return true;

        int digitCount = 0;
        for (int i = 0; i < clean.length(); i++) {
            char c = clean.charAt(i);
            if (c >= '0' && c <= '9') {
                digitCount++;
            } else if (c != '+' && c != '-' && c != '(' && c != ')' && c != ' ') {
                return false;
            }
        }
        return digitCount >= 7;
    }

    public static boolean hasReadContactsPermission(Context context) {
        if (context == null) return false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return context.checkSelfPermission(Manifest.permission.READ_CONTACTS)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    public static boolean isKnownContact(Context context, String sender) {
        if (sender == null || sender.trim().isEmpty()) return false;
        if (!hasReadContactsPermission(context)) {
            return !looksLikeUnsavedNumber(sender);
        }

        String clean = sender.trim();
        String digits = normalizePhoneDigits(clean);
        if (digits.length() >= 7) {
            Cursor c = null;
            try {
                Uri uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(clean));
                c = context.getContentResolver().query(uri, new String[]{ContactsContract.PhoneLookup._ID}, null, null, null);
                if (c != null && c.moveToFirst()) {
                    return true;
                }
            } catch (Exception ignored) {
            } finally {
                if (c != null) c.close();
            }
            return false;
        }

        Cursor c = null;
        try {
            c = context.getContentResolver().query(
                    ContactsContract.Contacts.CONTENT_URI,
                    new String[]{ContactsContract.Contacts._ID},
                    ContactsContract.Contacts.DISPLAY_NAME_PRIMARY + " = ? COLLATE NOCASE",
                    new String[]{clean},
                    null
            );
            if (c != null && c.moveToFirst()) {
                return true;
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        // If sender looks like a saved name (no phone digits) and Contacts didn't match,
        // still avoid falsely treating WhatsApp display names from saved contacts as unknown
        // when the sender lacks a phone number.
        return !looksLikeUnsavedNumber(clean);
    }

    public static boolean shouldReplyToSender(String sender, WhatsAppReplyConfig config) {
        return shouldReplyToSender(sender, config, !looksLikeUnsavedNumber(sender));
    }

    public static boolean shouldReplyToSender(String sender, WhatsAppReplyConfig config, boolean isKnown) {
        if (sender == null || sender.trim().isEmpty() || config == null) {
            return false;
        }

        int mode = config.getTargetMode();
        if (mode == WhatsAppReplyConfig.TARGET_ALL) {
            return true;
        }
        if (mode == WhatsAppReplyConfig.TARGET_UNKNOWN_ONLY) {
            return !isKnown;
        }

        boolean matchedAny = false;
        for (String rule : config.getSelectedContacts()) {
            if (matchesContact(sender, rule)) {
                matchedAny = true;
                break;
            }
        }

        if (mode == WhatsAppReplyConfig.TARGET_SELECTED_ONLY) {
            return matchedAny;
        } else if (mode == WhatsAppReplyConfig.TARGET_EXCLUDE_SELECTED) {
            return !matchedAny;
        }
        return true;
    }

    /**
     * Parses a user's MCQ reply such as "1", "2.", "#3", or "option 2".
     * Returns 0-based index into enabled options, or -1 if not a valid choice.
     */
    public static int parseMcqChoiceIndex(String incomingText, int enabledOptionCount) {
        if (incomingText == null || enabledOptionCount <= 0) return -1;
        String cleaned = incomingText.trim().toLowerCase(Locale.US);
        if (cleaned.isEmpty()) return -1;

        if (cleaned.startsWith("option ")) {
            cleaned = cleaned.substring("option ".length()).trim();
        }
        if (cleaned.startsWith("#")) {
            cleaned = cleaned.substring(1).trim();
        }
        while (cleaned.endsWith(".") || cleaned.endsWith(")") || cleaned.endsWith(":")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1).trim();
        }

        if (cleaned.isEmpty() || cleaned.length() > 2) return -1;
        for (int i = 0; i < cleaned.length(); i++) {
            if (!Character.isDigit(cleaned.charAt(i))) {
                return -1;
            }
        }

        try {
            int choice = Integer.parseInt(cleaned);
            if (choice >= 1 && choice <= enabledOptionCount) {
                return choice - 1;
            }
        } catch (NumberFormatException ignored) {
        }
        return -1;
    }

    public static synchronized String computeReplyMessage(String sender,
                                                          String incomingText,
                                                          WhatsAppReplyConfig config,
                                                          long nowMs) {
        return computeReplyMessage(sender, incomingText, config, nowMs, !looksLikeUnsavedNumber(sender));
    }

    public static synchronized String computeReplyMessage(String sender,
                                                          String incomingText,
                                                          WhatsAppReplyConfig config,
                                                          long nowMs,
                                                          boolean isKnownContact) {
        if (config == null || !config.isEnabled()) return null;
        if (!shouldReplyToSender(sender, config, isKnownContact)) return null;

        String key = sender.trim().toLowerCase(Locale.US);
        pruneMapsIfNeeded();

        if (config.getReplyMode() == WhatsAppReplyConfig.REPLY_MODE_MCQ_MENU) {
            List<WhatsAppReplyOption> enabledOptions = config.getEnabledOptions();
            Long menuSentAt = pendingMenuTimestamps.get(key);
            boolean menuActive = menuSentAt != null && (nowMs - menuSentAt) <= MCQ_MENU_ACTIVE_WINDOW_MS;

            // If user replies with a valid MCQ option number while menu is active, send it immediately!
            if (menuActive && !enabledOptions.isEmpty()) {
                int choiceIdx = parseMcqChoiceIndex(incomingText, enabledOptions.size());
                if (choiceIdx >= 0) {
                    WhatsAppReplyOption chosen = enabledOptions.get(choiceIdx);
                    pendingMenuTimestamps.remove(key);
                    lastReplyTimestamps.put(key, nowMs);
                    return chosen.getReplyText();
                }
            }

            // Otherwise check cooldown before sending another MCQ menu
            long cooldownMs = config.getCooldownMinutes() * 60_000L;
            Long lastSent = lastReplyTimestamps.get(key);
            if (lastSent != null && cooldownMs > 0 && (nowMs - lastSent) < cooldownMs) {
                return null;
            }

            String menuMessage = config.buildMcqMenuMessage();
            if (menuMessage == null || menuMessage.trim().isEmpty()) {
                return null;
            }
            lastReplyTimestamps.put(key, nowMs);
            if (!enabledOptions.isEmpty()) {
                pendingMenuTimestamps.put(key, nowMs);
            }
            return menuMessage;
        } else {
            // Direct single predefined reply mode
            long cooldownMs = config.getCooldownMinutes() * 60_000L;
            Long lastSent = lastReplyTimestamps.get(key);
            if (lastSent != null && cooldownMs > 0 && (nowMs - lastSent) < cooldownMs) {
                return null;
            }

            WhatsAppReplyOption direct = config.getDirectOption();
            if (direct == null || direct.getReplyText().trim().isEmpty()) {
                return null;
            }
            lastReplyTimestamps.put(key, nowMs);
            return direct.getReplyText();
        }
    }

    private static void pruneMapsIfNeeded() {
        if (lastReplyTimestamps.size() > MAX_MEMORY_ENTRIES) {
            lastReplyTimestamps.clear();
        }
        if (pendingMenuTimestamps.size() > MAX_MEMORY_ENTRIES) {
            pendingMenuTimestamps.clear();
        }
    }

    public static boolean isGroupNotification(String title, Bundle extras) {
        if (extras != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                if (extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)) {
                    return true;
                }
            }
            CharSequence convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE);
            if (convTitle != null && convTitle.length() > 0) {
                return true;
            }
        }
        if (title != null && title.contains(": ") && !title.startsWith("+")) {
            return true;
        }
        return false;
    }

    public static String extractSenderName(Bundle extras) {
        if (extras == null) return "";
        CharSequence convTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE);
        if (convTitle != null && convTitle.length() > 0) {
            return convTitle.toString().trim();
        }
        CharSequence title = extras.getCharSequence(Notification.EXTRA_TITLE);
        return title != null ? title.toString().trim() : "";
    }

    public static String extractMessageText(Bundle extras) {
        if (extras == null) return "";
        CharSequence text = extras.getCharSequence(Notification.EXTRA_TEXT);
        return text != null ? text.toString().trim() : "";
    }

    public static Notification.Action findReplyAction(Notification notification) {
        if (notification == null) return null;

        if (notification.actions != null) {
            for (Notification.Action action : notification.actions) {
                if (hasRemoteInput(action)) {
                    return action;
                }
            }
        }

        Notification.WearableExtender wearable = new Notification.WearableExtender(notification);
        for (Notification.Action action : wearable.getActions()) {
            if (hasRemoteInput(action)) {
                return action;
            }
        }

        return null;
    }

    private static boolean hasRemoteInput(Notification.Action action) {
        if (action == null || action.actionIntent == null) return false;
        RemoteInput[] inputs = action.getRemoteInputs();
        return inputs != null && inputs.length > 0;
    }

    private static boolean sendRemoteInputReply(Context context, Notification.Action action, String replyText) {
        try {
            RemoteInput[] remoteInputs = action.getRemoteInputs();
            if (remoteInputs == null || remoteInputs.length == 0) return false;

            Intent intent = new Intent();
            Bundle bundle = new Bundle();
            for (RemoteInput input : remoteInputs) {
                bundle.putCharSequence(input.getResultKey(), replyText);
            }
            RemoteInput.addResultsToIntent(remoteInputs, intent, bundle);
            action.actionIntent.send(context, 0, intent);
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed to send WhatsApp RemoteInput reply", e);
            return false;
        }
    }

    /**
     * Evaluates an incoming notification from WhatsApp / WhatsApp Business.
     * Records recent senders for the contact picker even if auto-reply is disabled,
     * then sends a RemoteInput reply if all configured rules match.
     */
    public static boolean evaluateAndReply(Context context, StatusBarNotification sbn, FocusPreferences prefs) {
        if (context == null || sbn == null || prefs == null) return false;

        String pkg = sbn.getPackageName();
        // Ultra-fast bypass for all non-WhatsApp notifications
        if (!PKG_WHATSAPP.equals(pkg) && !PKG_WHATSAPP_BUSINESS.equals(pkg)) {
            return false;
        }

        Notification notification = sbn.getNotification();
        if (notification == null) return false;

        // Ignore summary, ongoing, call, alarm, and progress notifications
        int flags = notification.flags;
        if ((flags & Notification.FLAG_GROUP_SUMMARY) != 0) return false;
        if ((flags & Notification.FLAG_ONGOING_EVENT) != 0) return false;
        String cat = notification.category;
        if (Notification.CATEGORY_CALL.equals(cat)
                || Notification.CATEGORY_ALARM.equals(cat)
                || Notification.CATEGORY_PROGRESS.equals(cat)
                || Notification.CATEGORY_SERVICE.equals(cat)) {
            return false;
        }

        Bundle extras = notification.extras;
        String sender = extractSenderName(extras);
        String incomingText = extractMessageText(extras);
        if (sender.isEmpty()) return false;

        // Avoid capturing WhatsApp system notices (e.g., "Checking for new messages", "WhatsApp")
        String senderLower = sender.toLowerCase(Locale.US);
        if (senderLower.equals("whatsapp") || senderLower.equals("whatsapp business")
                || senderLower.contains("checking for new messages")
                || senderLower.contains("backup in progress")) {
            return false;
        }

        // Ignore WhatsApp's own summary text ("3 messages from 2 chats")
        String lowerText = incomingText.toLowerCase(Locale.US);
        if (lowerText.matches("^\\d+\\s+new\\s+messages?.*") || lowerText.matches("^\\d+\\s+messages?\\s+from\\s+\\d+.*")) {
            return false;
        }

        Notification.Action replyAction = findReplyAction(notification);
        if (replyAction == null) {
            return false;
        }

        boolean isGroup = isGroupNotification(sender, extras);

        // Save sender to recent notification contacts list so user can easily pick them in UI
        prefs.addRecentWhatsAppSender(sender);

        WhatsAppReplyConfig config = prefs.getWhatsAppReplyConfig();
        if (!config.isEnabled()) return false;
        if (!isWhatsAppPackage(pkg, config.isIncludeWhatsAppBusiness())) return false;
        if (isGroup && !config.isReplyToGroups()) return false;

        // Optional focus-only mode: reply only during bedtime or active Block Profile for WhatsApp
        if (config.isOnlyDuringFocusOrBedtime()) {
            boolean bedtimeActive = prefs.isBedtimeActiveNow();
            BlockProfile profile = prefs.getActiveBlockProfileForPackage(context, pkg);
            if (!bedtimeActive && profile == null) {
                return false;
            }
        }

        long now = System.currentTimeMillis();
        boolean isKnown = true;
        if (config.getTargetMode() == WhatsAppReplyConfig.TARGET_UNKNOWN_ONLY) {
            isKnown = isKnownContact(context, sender);
        }
        String replyText = computeReplyMessage(sender, incomingText, config, now, isKnown);
        if (replyText == null || replyText.isEmpty()) {
            return false;
        }

        boolean sent = sendRemoteInputReply(context, replyAction, replyText);
        if (sent) {
            prefs.addWhatsAppReplyLog(new WhatsAppReplyLogItem(sender, incomingText, replyText, now));
            Log.d(TAG, "Sent WhatsApp auto-reply to: " + sender);
        }
        return sent;
    }
}
