package com.example.focus.engine;

import com.example.focus.model.CommunityProfile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Pure JVM logic for exact-match email profile lookup, privacy checks,
 * leaderboard ranking, and highest-scorer selection.
 */
public final class ProfileDirectoryEngine {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    );

    private ProfileDirectoryEngine() {}

    public static String normalizeEmail(String raw) {
        if (raw == null) return "";
        return raw.trim().toLowerCase(Locale.US);
    }

    public static boolean isValidEmail(String raw) {
        String norm = normalizeEmail(raw);
        return !norm.isEmpty() && norm.length() <= 254 && EMAIL_PATTERN.matcher(norm).matches();
    }

    /**
     * Strict exact-match email lookup; hides profiles that turned off email discoverability
     * (unless viewerEmail matches the owner's own email).
     */
    public static CommunityProfile findByExactEmail(List<CommunityProfile> directory,
                                                    String rawQueryEmail,
                                                    String viewerEmail) {
        if (directory == null || !isValidEmail(rawQueryEmail)) return null;
        String target = normalizeEmail(rawQueryEmail);
        String viewer = normalizeEmail(viewerEmail);
        for (CommunityProfile p : directory) {
            String candidate = normalizeEmail(p.email);
            if (target.equals(candidate)) {
                if (p.allowEmailLookup || target.equals(viewer)) {
                    return p;
                }
                return null;
            }
        }
        return null;
    }

    public static List<CommunityProfile> rankLeaderboard(List<CommunityProfile> users) {
        List<CommunityProfile> visible = new ArrayList<>();
        if (users != null) {
            for (CommunityProfile p : users) {
                if (p.showOnLeaderboard) visible.add(p);
            }
        }
        Collections.sort(visible, (a, b) -> {
            int byPts = Integer.compare(b.points, a.points);
            if (byPts != 0) return byPts;
            int byStreak = Integer.compare(b.streak, a.streak);
            if (byStreak != 0) return byStreak;
            return a.username.compareToIgnoreCase(b.username);
        });
        for (int i = 0; i < visible.size(); i++) {
            visible.get(i).rank = i + 1;
        }
        return visible;
    }

    public static CommunityProfile getHighestScorer(List<CommunityProfile> ranked) {
        if (ranked == null || ranked.isEmpty()) return null;
        return ranked.get(0);
    }
}
