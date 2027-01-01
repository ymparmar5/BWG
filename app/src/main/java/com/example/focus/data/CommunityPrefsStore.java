package com.example.focus.data;

import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/**
 * Focused repository for community profile email, discoverability flags, and public goal visibility.
 */
final class CommunityPrefsStore {

    private final SharedPreferences prefs;
    private final String keyUserEmail;
    private final String keyAllowEmailLookup;
    private final String keyShowOnLeaderboard;
    private final String keyHiddenGoalIds;

    CommunityPrefsStore(SharedPreferences prefs,
                        String keyUserEmail,
                        String keyAllowEmailLookup,
                        String keyShowOnLeaderboard,
                        String keyHiddenGoalIds) {
        this.prefs = prefs;
        this.keyUserEmail = keyUserEmail;
        this.keyAllowEmailLookup = keyAllowEmailLookup;
        this.keyShowOnLeaderboard = keyShowOnLeaderboard;
        this.keyHiddenGoalIds = keyHiddenGoalIds;
    }

    String getUserEmail() {
        return prefs.getString(keyUserEmail, "");
    }

    void setUserEmail(String email) {
        prefs.edit().putString(keyUserEmail, email != null ? email.trim().toLowerCase(java.util.Locale.US) : "").apply();
    }

    boolean isAllowEmailLookup() {
        return prefs.getBoolean(keyAllowEmailLookup, true);
    }

    void setAllowEmailLookup(boolean allow) {
        prefs.edit().putBoolean(keyAllowEmailLookup, allow).apply();
    }

    boolean isShowOnLeaderboard() {
        return prefs.getBoolean(keyShowOnLeaderboard, true);
    }

    void setShowOnLeaderboard(boolean show) {
        prefs.edit().putBoolean(keyShowOnLeaderboard, show).apply();
    }

    synchronized Set<String> getHiddenPublicGoalIds() {
        Set<String> raw = prefs.getStringSet(keyHiddenGoalIds, null);
        return raw != null ? new HashSet<>(raw) : new HashSet<>();
    }

    synchronized void setGoalPublic(String goalId, boolean isPublic) {
        if (goalId == null || goalId.trim().isEmpty()) return;
        Set<String> hidden = getHiddenPublicGoalIds();
        if (isPublic) hidden.remove(goalId);
        else hidden.add(goalId);
        prefs.edit().putStringSet(keyHiddenGoalIds, hidden).apply();
    }
}
