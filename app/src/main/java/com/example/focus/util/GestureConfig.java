package com.example.focus.util;

/**
 * Pure-Java configuration model for the 4 Home screen swipe gestures:
 * Swipe Up, Swipe Down, Left-to-Right (right), and Right-to-Left (left).
 */
public final class GestureConfig {

    public static final String DIR_UP = "up";
    public static final String DIR_DOWN = "down";
    public static final String DIR_RIGHT = "right"; // Left to Right
    public static final String DIR_LEFT = "left";   // Right to Left

    public static final String ACTION_NONE = "none";
    public static final String ACTION_OPEN_DRAWER = "open_drawer";
    public static final String ACTION_NOTIFICATIONS = "notifications";
    public static final String ACTION_OPEN_MENU = "open_menu";
    public static final String ACTION_OPEN_SETTINGS = "open_settings";
    public static final String ACTION_OPEN_MEETINGS = "open_meetings";
    public static final String ACTION_OPEN_JOURNAL = "open_journal";
    public static final String ACTION_OPEN_TASKS = "open_tasks";
    public static final String ACTION_LOCK_SCREEN = "lock_screen";
    public static final String ACTION_OPEN_DIALER = "open_dialer";
    public static final String ACTION_OPEN_CAMERA = "open_camera";
    public static final String ACTION_LAUNCH_APP = "launch_app";

    public static final String[] ALL_ACTIONS = {
            ACTION_NONE,
            ACTION_OPEN_DRAWER,
            ACTION_NOTIFICATIONS,
            ACTION_OPEN_MENU,
            ACTION_OPEN_SETTINGS,
            ACTION_OPEN_MEETINGS,
            ACTION_OPEN_JOURNAL,
            ACTION_OPEN_TASKS,
            ACTION_LOCK_SCREEN,
            ACTION_OPEN_DIALER,
            ACTION_OPEN_CAMERA,
            ACTION_LAUNCH_APP
    };

    private GestureConfig() {}

    public static String getDefaultAction(String direction) {
        if (DIR_UP.equals(direction)) return ACTION_OPEN_DRAWER;
        if (DIR_DOWN.equals(direction)) return ACTION_NOTIFICATIONS;
        if (DIR_RIGHT.equals(direction)) return ACTION_OPEN_DIALER;
        if (DIR_LEFT.equals(direction)) return ACTION_OPEN_DRAWER;
        return ACTION_NONE;
    }

    public static String getDirectionTitle(String direction) {
        if (DIR_UP.equals(direction)) return "Swipe Up";
        if (DIR_DOWN.equals(direction)) return "Swipe Down";
        if (DIR_RIGHT.equals(direction)) return "Left → Right";
        if (DIR_LEFT.equals(direction)) return "Right → Left";
        return "Gesture";
    }

    public static String sanitizeAction(String action) {
        if (action == null) return ACTION_NONE;
        for (String valid : ALL_ACTIONS) {
            if (valid.equals(action)) return valid;
        }
        return ACTION_NONE;
    }

    public static String getActionLabel(String action) {
        if (action == null) return "Do Nothing";
        switch (action) {
            case ACTION_OPEN_DRAWER:
                return "Open App Drawer";
            case ACTION_NOTIFICATIONS:
                return "Expand Notifications";
            case ACTION_OPEN_MENU:
                return "Open Focus Hub";
            case ACTION_OPEN_SETTINGS:
                return "Open Settings";
            case ACTION_OPEN_MEETINGS:
                return "Meeting Reminders";
            case ACTION_OPEN_JOURNAL:
                return "Journal & Notes";
            case ACTION_OPEN_TASKS:
                return "Focus Tasks";
            case ACTION_LOCK_SCREEN:
                return "Lock Screen";
            case ACTION_OPEN_DIALER:
                return "Phone Dialer";
            case ACTION_OPEN_CAMERA:
                return "Camera";
            case ACTION_LAUNCH_APP:
                return "Launch Selected App...";
            default:
                return "Do Nothing";
        }
    }

    public static String[] getAllActionLabels() {
        String[] labels = new String[ALL_ACTIONS.length];
        for (int i = 0; i < ALL_ACTIONS.length; i++) {
            labels[i] = getActionLabel(ALL_ACTIONS[i]);
        }
        return labels;
    }
}
