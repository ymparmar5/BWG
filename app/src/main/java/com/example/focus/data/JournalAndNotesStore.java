package com.example.focus.data;

import android.content.SharedPreferences;
import android.text.TextUtils;

import com.example.focus.model.GratitudeWinItem;
import com.example.focus.model.JournalNoteItem;
import com.example.focus.model.MeetingReminderItem;
import com.example.focus.util.AppLogger;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/**
 * Focused repository for Journal/Notes, Gratitude Wins, and Meeting Reminders.
 * Shares the exact same SharedPreferences file and keys as FocusPreferences.
 */
final class JournalAndNotesStore {

    private static final String TAG = "JournalAndNotesStore";

    private final SharedPreferences prefs;
    private final String keyJournalNotes;
    private final String keyGratitudeWins;
    private final String keyMeetingReminders;

    JournalAndNotesStore(SharedPreferences prefs,
                         String keyJournalNotes,
                         String keyGratitudeWins,
                         String keyMeetingReminders) {
        this.prefs = prefs;
        this.keyJournalNotes = keyJournalNotes;
        this.keyGratitudeWins = keyGratitudeWins;
        this.keyMeetingReminders = keyMeetingReminders;
    }

    // --- JOURNAL & NOTES ---
    synchronized List<JournalNoteItem> getJournalNotes() {
        List<JournalNoteItem> list = new ArrayList<>();
        String raw = prefs.getString(keyJournalNotes, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj != null) {
                    list.add(JournalNoteItem.fromJsonObject(obj));
                }
            }
        } catch (JSONException e) {
            AppLogger.warn(TAG, "Failed to parse journal notes JSON", e);
        }
        return list;
    }

    synchronized void saveJournalNotes(List<JournalNoteItem> list) {
        JSONArray arr = new JSONArray();
        if (list != null) {
            for (JournalNoteItem item : list) {
                try {
                    arr.put(item.toJsonObject());
                } catch (JSONException e) {
                    AppLogger.warn(TAG, "Failed to serialize journal note", e);
                }
            }
        }
        prefs.edit().putString(keyJournalNotes, arr.toString()).apply();
    }

    synchronized void upsertJournalNote(JournalNoteItem item) {
        if (item == null) return;
        List<JournalNoteItem> list = getJournalNotes();
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getId().equals(item.getId())) {
                list.set(i, item);
                replaced = true;
                break;
            }
        }
        if (!replaced) {
            list.add(0, item);
        }
        saveJournalNotes(list);
    }

    synchronized void deleteJournalNote(String id) {
        if (TextUtils.isEmpty(id)) return;
        List<JournalNoteItem> list = getJournalNotes();
        Iterator<JournalNoteItem> it = list.iterator();
        while (it.hasNext()) {
            if (it.next().getId().equals(id)) {
                it.remove();
                break;
            }
        }
        saveJournalNotes(list);
    }

    // --- GRATITUDE & LIFE WINS ---
    synchronized List<GratitudeWinItem> getGratitudeWins() {
        List<GratitudeWinItem> list = new ArrayList<>();
        String raw = prefs.getString(keyGratitudeWins, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj != null) {
                    list.add(GratitudeWinItem.fromJsonObject(obj));
                }
            }
        } catch (JSONException e) {
            AppLogger.warn(TAG, "Failed to parse gratitude wins JSON", e);
        }
        return list;
    }

    synchronized void saveGratitudeWins(List<GratitudeWinItem> list) {
        JSONArray arr = new JSONArray();
        if (list != null) {
            for (GratitudeWinItem item : list) {
                try {
                    arr.put(item.toJsonObject());
                } catch (JSONException e) {
                    AppLogger.warn(TAG, "Failed to serialize gratitude win", e);
                }
            }
        }
        prefs.edit().putString(keyGratitudeWins, arr.toString()).apply();
    }

    synchronized void upsertGratitudeWin(GratitudeWinItem item) {
        if (item == null) return;
        List<GratitudeWinItem> list = getGratitudeWins();
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getId().equals(item.getId())) {
                list.set(i, item);
                replaced = true;
                break;
            }
        }
        if (!replaced) {
            list.add(0, item);
        }
        saveGratitudeWins(list);
    }

    synchronized void deleteGratitudeWin(String id) {
        if (TextUtils.isEmpty(id)) return;
        List<GratitudeWinItem> list = getGratitudeWins();
        Iterator<GratitudeWinItem> it = list.iterator();
        while (it.hasNext()) {
            if (it.next().getId().equals(id)) {
                it.remove();
                break;
            }
        }
        saveGratitudeWins(list);
    }

    // --- MEETING REMINDERS ---
    synchronized List<MeetingReminderItem> getMeetingReminders() {
        List<MeetingReminderItem> list = new ArrayList<>();
        String raw = prefs.getString(keyMeetingReminders, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj != null) {
                    list.add(MeetingReminderItem.fromJsonObject(obj));
                }
            }
        } catch (JSONException e) {
            AppLogger.warn(TAG, "Failed to parse meeting reminders JSON", e);
        }
        return list;
    }

    synchronized void saveMeetingReminders(List<MeetingReminderItem> list) {
        JSONArray arr = new JSONArray();
        if (list != null) {
            for (MeetingReminderItem item : list) {
                try {
                    arr.put(item.toJsonObject());
                } catch (JSONException e) {
                    AppLogger.warn(TAG, "Failed to serialize meeting reminder", e);
                }
            }
        }
        prefs.edit().putString(keyMeetingReminders, arr.toString()).apply();
    }

    synchronized void upsertMeetingReminder(MeetingReminderItem item) {
        if (item == null) return;
        List<MeetingReminderItem> list = getMeetingReminders();
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getId().equals(item.getId())) {
                list.set(i, item);
                replaced = true;
                break;
            }
        }
        if (!replaced) {
            list.add(item);
        }
        Collections.sort(list, (a, b) -> Long.compare(a.getMeetingTimeMs(), b.getMeetingTimeMs()));
        saveMeetingReminders(list);
    }

    synchronized void setMeetingCompleted(String id, boolean completed) {
        if (TextUtils.isEmpty(id)) return;
        List<MeetingReminderItem> list = getMeetingReminders();
        for (MeetingReminderItem item : list) {
            if (id.equals(item.getId())) {
                item.setCompleted(completed);
                break;
            }
        }
        saveMeetingReminders(list);
    }

    synchronized void deleteMeetingReminder(String id) {
        if (TextUtils.isEmpty(id)) return;
        List<MeetingReminderItem> list = getMeetingReminders();
        Iterator<MeetingReminderItem> it = list.iterator();
        while (it.hasNext()) {
            if (id.equals(it.next().getId())) {
                it.remove();
                break;
            }
        }
        saveMeetingReminders(list);
    }
}
