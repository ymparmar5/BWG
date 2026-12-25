package com.example.focus.model;

public class AchievementBadge {
    public final String id;
    public final String title;
    public final String description;
    public final int current;
    public final int target;
    public final boolean unlocked;

    public AchievementBadge(String id, String title, String description, int current, int target) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.target = Math.max(1, target);
        this.current = Math.max(0, Math.min(this.target, current));
        this.unlocked = current >= this.target;
    }
}
