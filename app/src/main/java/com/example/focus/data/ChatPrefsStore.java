package com.example.focus.data;

import android.content.SharedPreferences;
import android.text.TextUtils;

import com.example.focus.model.ChatConversation;
import com.example.focus.util.AppLogger;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Focused repository for opt-in permission-gated chat requests, accepted threads, and blocked handles.
 * Opt-in default: allow_chat_requests = false.
 */
final class ChatPrefsStore {

    private static final String TAG = "ChatPrefsStore";

    private final SharedPreferences prefs;
    private final String keyAllowRequests;
    private final String keyConversations;
    private final String keyBlockedUsers;

    ChatPrefsStore(SharedPreferences prefs,
                   String keyAllowRequests,
                   String keyConversations,
                   String keyBlockedUsers) {
        this.prefs = prefs;
        this.keyAllowRequests = keyAllowRequests;
        this.keyConversations = keyConversations;
        this.keyBlockedUsers = keyBlockedUsers;
    }

    boolean isAllowChatRequests() {
        return prefs.getBoolean(keyAllowRequests, false);
    }

    void setAllowChatRequests(boolean allow) {
        prefs.edit().putBoolean(keyAllowRequests, allow).apply();
    }

    synchronized Set<String> getBlockedChatUsers() {
        Set<String> raw = prefs.getStringSet(keyBlockedUsers, null);
        return raw != null ? new HashSet<>(raw) : new HashSet<>();
    }

    synchronized void blockChatUser(String handle) {
        String norm = ChatConversation.normalizeHandle(handle);
        if (norm.isEmpty()) return;
        Set<String> blocked = getBlockedChatUsers();
        blocked.add(norm);
        prefs.edit().putStringSet(keyBlockedUsers, blocked).apply();
    }

    synchronized void unblockChatUser(String handle) {
        String norm = ChatConversation.normalizeHandle(handle);
        if (norm.isEmpty()) return;
        Set<String> blocked = getBlockedChatUsers();
        blocked.remove(norm);
        prefs.edit().putStringSet(keyBlockedUsers, blocked).apply();
    }

    synchronized List<ChatConversation> getConversations() {
        List<ChatConversation> list = new ArrayList<>();
        String raw = prefs.getString(keyConversations, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj != null) list.add(ChatConversation.fromJson(obj));
            }
        } catch (JSONException e) {
            AppLogger.warn(TAG, "Failed to parse chat conversations JSON", e);
        }
        Collections.sort(list, (a, b) -> Long.compare(b.updatedAtMs, a.updatedAtMs));
        return list;
    }

    synchronized void saveConversations(List<ChatConversation> list) {
        JSONArray arr = new JSONArray();
        if (list != null) {
            for (ChatConversation c : list) {
                try {
                    arr.put(c.toJson());
                } catch (JSONException e) {
                    AppLogger.warn(TAG, "Failed to serialize chat conversation", e);
                }
            }
        }
        prefs.edit().putString(keyConversations, arr.toString()).apply();
    }

    synchronized ChatConversation findConversation(String id) {
        if (TextUtils.isEmpty(id)) return null;
        for (ChatConversation c : getConversations()) {
            if (id.equals(c.id)) return c;
        }
        return null;
    }

    synchronized void upsertConversation(ChatConversation conv) {
        if (conv == null) return;
        List<ChatConversation> list = getConversations();
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(conv.id)) {
                list.set(i, conv);
                replaced = true;
                break;
            }
        }
        if (!replaced) list.add(0, conv);
        saveConversations(list);
    }

    synchronized void deleteConversation(String id) {
        if (TextUtils.isEmpty(id)) return;
        List<ChatConversation> list = getConversations();
        Iterator<ChatConversation> it = list.iterator();
        while (it.hasNext()) {
            if (id.equals(it.next().id)) {
                it.remove();
                break;
            }
        }
        saveConversations(list);
    }
}
