package com.example.focus.engine;

import com.example.focus.model.ChatConversation;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Pure JVM rules for permission-gated, under-18-safe text chat.
 * Mirrors backend/src/modules/chat.ts and backend/src/modules/moderation.ts.
 */
public final class ChatPermissionEngine {

    private static final Pattern UNSAFE_TEXT = Pattern.compile(
            "\\b(f+u+c+k+|sh[i1]t|b[i1]tch|a[s$]{2}hole|bastard|d[i1]ck|p[u0]ssy|c[u*]nt|"
                    + "porn|nudes?|sext(?:ing)?|onlyfans|rape|sexual|horny|hentai|sexcam|"
                    + "kill yourself|go die|self[- ]?harm)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern URL_PATTERN = Pattern.compile(
            "(?:https?://|www\\.)\\S+|\\b[a-z0-9-]+\\.(?:com|net|org|io|co|me|app|xyz|info|dev|gg|ly|ee|be|gl|ru|tk|in|tv|uk|cc|to|sh|is)(?:/\\S*)?",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern HANDLE_PATTERN = Pattern.compile("^@?[a-z0-9_]{3,28}$", Pattern.CASE_INSENSITIVE);

    private ChatPermissionEngine() {}

    public static boolean isValidUsername(String raw) {
        if (raw == null) return false;
        return HANDLE_PATTERN.matcher(raw.trim()).matches();
    }

    public static boolean isSafeText(String text) {
        if (text == null) return false;
        String trimmed = text.trim();
        if (trimmed.isEmpty() || trimmed.length() > 1000) return false;
        if (UNSAFE_TEXT.matcher(trimmed).find()) return false;
        if (URL_PATTERN.matcher(trimmed).find()) return false;
        return true;
    }

    public static boolean canAcceptOrDecline(ChatConversation conv) {
        return conv != null && conv.isIncomingPending();
    }

    public static boolean canSendMessage(ChatConversation conv, boolean isBlocked, String text) {
        if (conv == null || isBlocked) return false;
        if (!conv.isAccepted()) return false;
        return isSafeText(text);
    }

    public static boolean isUserBlocked(Set<String> blockedHandles, String username) {
        if (blockedHandles == null || username == null) return false;
        String normalized = ChatConversation.normalizeHandle(username).toLowerCase(Locale.US);
        return blockedHandles.contains(normalized);
    }

    public static String checkRequestError(String rawHandle, String introNote, Set<String> blockedHandles) {
        if (!isValidUsername(rawHandle)) {
            return "Enter a valid @username (3–28 letters, numbers, or _).";
        }
        String normalized = ChatConversation.normalizeHandle(rawHandle);
        if (isUserBlocked(blockedHandles, normalized)) {
            return "You blocked " + normalized + ". Unblock them first to send a request.";
        }
        if (introNote != null && !introNote.trim().isEmpty() && !isSafeText(introNote)) {
            return "Remove links or unsafe words from your intro note.";
        }
        return null;
    }
}
