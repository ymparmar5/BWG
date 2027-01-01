package com.example.focus.data;

import android.content.SharedPreferences;
import android.text.TextUtils;

import com.example.focus.model.HabitItem;
import com.example.focus.util.AppLogger;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Focused repository for Habits & Recurring Goals.
 * Shares the exact same SharedPreferences file as FocusPreferences.
 */
final class HabitsPrefsStore {

    private static final String TAG = "HabitsPrefsStore";

    private final SharedPreferences prefs;
    private final String keyHabitsJson;

    HabitsPrefsStore(SharedPreferences prefs, String keyHabitsJson) {
        this.prefs = prefs;
        this.keyHabitsJson = keyHabitsJson;
    }

    synchronized List<HabitItem> getHabits() {
        List<HabitItem> list = new ArrayList<>();
        String raw = prefs.getString(keyHabitsJson, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj != null) {
                    list.add(HabitItem.fromJsonObject(obj));
                }
            }
        } catch (JSONException e) {
            AppLogger.warn(TAG, "Failed to parse habits JSON", e);
        }
        return list;
    }

    synchronized void saveHabits(List<HabitItem> list) {
        JSONArray arr = new JSONArray();
        if (list != null) {
            for (HabitItem item : list) {
                try {
                    arr.put(item.toJsonObject());
                } catch (JSONException e) {
                    AppLogger.warn(TAG, "Failed to serialize habit item", e);
                }
            }
        }
        prefs.edit().putString(keyHabitsJson, arr.toString()).apply();
    }

    synchronized void upsertHabit(HabitItem item) {
        if (item == null) return;
        List<HabitItem> list = getHabits();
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
        saveHabits(list);
    }

    synchronized HabitItem findHabit(String id) {
        if (TextUtils.isEmpty(id)) return null;
        for (HabitItem item : getHabits()) {
            if (id.equals(item.getId())) return item;
        }
        return null;
    }

    synchronized boolean setHabitCompleted(String id, String dateKey, boolean completed) {
        if (TextUtils.isEmpty(id) || TextUtils.isEmpty(dateKey)) return false;
        List<HabitItem> list = getHabits();
        boolean changed = false;
        for (HabitItem item : list) {
            if (id.equals(item.getId())) {
                boolean wasDone = item.isCompletedOn(dateKey);
                item.setCompletedOn(dateKey, completed);
                changed = (completed && !wasDone);
                break;
            }
        }
        saveHabits(list);
        return changed;
    }

    synchronized void setHabitDailyNote(String id, String dateKey, String note) {
        if (TextUtils.isEmpty(id) || TextUtils.isEmpty(dateKey)) return;
        List<HabitItem> list = getHabits();
        for (HabitItem item : list) {
            if (id.equals(item.getId())) {
                item.setDailyNote(dateKey, note);
                break;
            }
        }
        saveHabits(list);
    }

    synchronized void deleteHabit(String id) {
        if (TextUtils.isEmpty(id)) return;
        List<HabitItem> list = getHabits();
        Iterator<HabitItem> it = list.iterator();
        while (it.hasNext()) {
            if (id.equals(it.next().getId())) {
                it.remove();
                break;
            }
        }
        saveHabits(list);
    }
}
