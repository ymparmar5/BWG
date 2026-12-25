package com.example.focus.model;

public class FocusQuote {
    public static final String CATEGORY_PROCRASTINATION = "PROCRASTINATION";
    public static final String CATEGORY_TIME = "TIME";
    public static final String CATEGORY_FOCUS = "FOCUS";

    private final String text;
    private final String author;
    private final String role;
    private final String category;

    public FocusQuote(String text, String author, String role, String category) {
        this.text = text;
        this.author = author;
        this.role = role;
        this.category = category;
    }

    public String getText() {
        return text;
    }

    public String getAuthor() {
        return author;
    }

    public String getRole() {
        return role;
    }

    public String getCategory() {
        return category;
    }

    public String getAttribution() {
        if (role == null || role.trim().isEmpty()) {
            return "— " + author;
        }
        return "— " + author + "  ·  " + role;
    }
}
