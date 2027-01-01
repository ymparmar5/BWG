package com.example.focus.model;

import java.util.ArrayList;
import java.util.List;

/**
 * View-only community profile model matching the Focus backend contract.
 * Raw email is used strictly for exact-match lookup on the backend and is never displayed publicly.
 */
public class CommunityProfile {

    public static class SharedGoal {
        public final String id;
        public final String title;
        public final String scheduleLabel;
        public final int targetDays;
        public final int completedCount;
        public final int streak;

        public SharedGoal(String id, String title, String scheduleLabel, int targetDays, int completedCount, int streak) {
            this.id = id != null ? id : "";
            this.title = title != null ? title : "";
            this.scheduleLabel = scheduleLabel != null ? scheduleLabel : "Every day";
            this.targetDays = Math.max(0, targetDays);
            this.completedCount = Math.max(0, completedCount);
            this.streak = Math.max(0, streak);
        }

        public String getProgressText() {
            if (targetDays > 0) {
                return completedCount + "/" + targetDays + "d · " + scheduleLabel + " · Streak " + streak + "d";
            }
            return scheduleLabel + " · " + completedCount + " done · Streak " + streak + "d";
        }
    }

    public final String username;
    public final String email;
    public final boolean allowEmailLookup;
    public final boolean showOnLeaderboard;
    public final boolean allowDms;
    public final int points;
    public final int streak;
    public final int level;
    public final String levelTitle;
    public int rank;
    public final List<String> badges = new ArrayList<>();
    public final List<SharedGoal> goals = new ArrayList<>();
    public final List<String> gratitudeWins = new ArrayList<>();

    public CommunityProfile(String username,
                            String email,
                            boolean allowEmailLookup,
                            boolean showOnLeaderboard,
                            boolean allowDms,
                            int points,
                            int streak,
                            int level,
                            String levelTitle) {
        this.username = username != null ? username : "@member";
        this.email = email != null ? email : "";
        this.allowEmailLookup = allowEmailLookup;
        this.showOnLeaderboard = showOnLeaderboard;
        this.allowDms = allowDms;
        this.points = Math.max(0, points);
        this.streak = Math.max(0, streak);
        this.level = Math.max(1, level);
        this.levelTitle = levelTitle != null ? levelTitle : "Seed";
        this.rank = 1;
    }
}
