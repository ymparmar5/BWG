package com.example.focus.model;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class TodoItem {

    // Eisenhower Matrix Quadrants
    public static final int QUADRANT_NONE = 0;
    public static final int QUADRANT_Q1_DO = 1;         // Urgent & Important (Do First)
    public static final int QUADRANT_Q2_SCHEDULE = 2;   // Not Urgent, Important (Deep Focus / Schedule)
    public static final int QUADRANT_Q3_DELEGATE = 3;   // Urgent, Not Important (Quick / Delegate)
    public static final int QUADRANT_Q4_ELIMINATE = 4;  // Not Urgent, Not Important (Eliminate / Drop)

    private final String id;
    private String text;
    private boolean isCompleted;
    private final long createdAt;

    // Productivity System Extensions
    private int eisenhowerQuadrant;
    private boolean isKaizen;                 // Micro-step / 1% improvement (< 5 mins)
    private int pomodorosCompleted;           // Completed 25m pomodoros
    private int pomodorosEstimated;           // Target estimated pomodoros (e.g. 1, 2, 4)
    private int plannedMinutes;               // Planned time estimate in minutes
    private long actualDurationMs;            // Measured actual focus time in milliseconds
    private int startMinutesOfDay;            // Daily timetable start (0..1439), or -1 if unscheduled
    private String woopObstacle = "";         // Optional WOOP obstacle
    private String woopPlan = "";             // Optional WOOP If-Then plan
    private final List<KaizenStep> steps = new ArrayList<>();

    public TodoItem(String text) {
        this(UUID.randomUUID().toString(), text, false, System.currentTimeMillis(), QUADRANT_NONE, false, 0, 1);
    }

    public TodoItem(String id, String text, boolean isCompleted, long createdAt) {
        this(id, text, isCompleted, createdAt, QUADRANT_NONE, false, 0, 1);
    }

    public TodoItem(String id, String text, boolean isCompleted, long createdAt,
                    int eisenhowerQuadrant, boolean isKaizen, int pomodorosCompleted, int pomodorosEstimated) {
        this.id = id;
        this.text = text;
        this.isCompleted = isCompleted;
        this.createdAt = createdAt;
        this.eisenhowerQuadrant = eisenhowerQuadrant;
        this.isKaizen = isKaizen;
        this.pomodorosCompleted = pomodorosCompleted;
        this.pomodorosEstimated = Math.max(1, pomodorosEstimated);
        this.plannedMinutes = this.pomodorosEstimated * 25;
        this.actualDurationMs = 0L;
        this.startMinutesOfDay = -1;
    }

    public String getId() {
        return id;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public String getTitle() {
        return text;
    }

    public void setTitle(String title) {
        this.text = title;
    }

    public boolean isCompleted() {
        return isCompleted;
    }

    public void setCompleted(boolean completed) {
        isCompleted = completed;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public int getEisenhowerQuadrant() {
        return eisenhowerQuadrant;
    }

    public void setEisenhowerQuadrant(int quadrant) {
        this.eisenhowerQuadrant = quadrant;
    }

    public boolean isKaizen() {
        return isKaizen;
    }

    public void setKaizen(boolean kaizen) {
        isKaizen = kaizen;
    }

    public int getPomodorosCompleted() {
        return pomodorosCompleted;
    }

    public void setPomodorosCompleted(int completed) {
        this.pomodorosCompleted = completed;
    }

    public void incrementPomodoro() {
        this.pomodorosCompleted++;
    }

    public int getPomodorosEstimated() {
        return pomodorosEstimated;
    }

    public void setPomodorosEstimated(int estimated) {
        this.pomodorosEstimated = Math.max(1, estimated);
    }

    public int getPlannedMinutes() {
        return plannedMinutes;
    }

    public void setPlannedMinutes(int plannedMinutes) {
        this.plannedMinutes = Math.max(1, plannedMinutes);
    }

    public long getActualDurationMs() {
        return actualDurationMs;
    }

    public void setActualDurationMs(long actualDurationMs) {
        this.actualDurationMs = Math.max(0L, actualDurationMs);
    }

    public void addActualDurationMs(long deltaMs) {
        if (deltaMs > 0L) {
            this.actualDurationMs += deltaMs;
        }
    }

    public int getStartMinutesOfDay() {
        return startMinutesOfDay;
    }

    public void setStartMinutesOfDay(int startMinutesOfDay) {
        if (startMinutesOfDay < 0 || startMinutesOfDay >= 1440) {
            this.startMinutesOfDay = -1;
        } else {
            this.startMinutesOfDay = startMinutesOfDay;
        }
    }

    public boolean hasScheduledTime() {
        return startMinutesOfDay >= 0 && startMinutesOfDay < 1440;
    }

    public String getFormattedTimeSlot() {
        if (!hasScheduledTime()) return "No time";
        int startH = startMinutesOfDay / 60;
        int startM = startMinutesOfDay % 60;
        int endTotal = (startMinutesOfDay + Math.max(1, plannedMinutes)) % 1440;
        int endH = endTotal / 60;
        int endM = endTotal % 60;
        return String.format(Locale.US, "%02d:%02d – %02d:%02d", startH, startM, endH, endM);
    }

    public List<KaizenStep> getSteps() {
        return steps;
    }

    public int getCompletedStepsCount() {
        int count = 0;
        for (KaizenStep step : steps) {
            if (step.isCompleted()) count++;
        }
        return count;
    }

    public int getTotalStepsEstimatedMinutes() {
        int total = 0;
        for (KaizenStep step : steps) {
            total += step.getEstimatedMinutes();
        }
        return total;
    }

    public long getTotalStepsActualMs(long nowMs) {
        long total = 0L;
        for (KaizenStep step : steps) {
            total += step.getLiveActualMs(nowMs);
        }
        return total;
    }

    public long stopActiveStep(long nowMs) {
        long totalStopped = 0L;
        for (KaizenStep step : steps) {
            if (step.isRunning()) {
                totalStopped += step.stop(nowMs);
            }
        }
        return totalStopped;
    }

    public long startStep(String stepId, long nowMs) {
        long stoppedMs = stopActiveStep(nowMs);
        for (KaizenStep step : steps) {
            if (step.getId().equals(stepId)) {
                step.start(nowMs);
                break;
            }
        }
        return stoppedMs;
    }

    public boolean areAllStepsCompleted() {
        if (steps.isEmpty()) return false;
        for (KaizenStep step : steps) {
            if (!step.isCompleted()) return false;
        }
        return true;
    }

    public String getQuadrantBadge() {
        switch (eisenhowerQuadrant) {
            case QUADRANT_Q1_DO:
                return "Q1: DO FIRST";
            case QUADRANT_Q2_SCHEDULE:
                return "💎 Q2: DEEP FOCUS";
            case QUADRANT_Q3_DELEGATE:
                return "⏳ Q3: QUICK";
            case QUADRANT_Q4_ELIMINATE:
                return "🚫 Q4: DROP";
            default:
                return "";
        }
    }

    public String getWoopObstacle() {
        return woopObstacle != null ? woopObstacle : "";
    }

    public void setWoopObstacle(String woopObstacle) {
        this.woopObstacle = woopObstacle != null ? woopObstacle.trim() : "";
    }

    public String getWoopPlan() {
        return woopPlan != null ? woopPlan : "";
    }

    public void setWoopPlan(String woopPlan) {
        this.woopPlan = woopPlan != null ? woopPlan.trim() : "";
    }

    public JSONObject toJsonObject() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("text", text);
        obj.put("isCompleted", isCompleted);
        obj.put("createdAt", createdAt);
        obj.put("eisenhowerQuadrant", eisenhowerQuadrant);
        obj.put("isKaizen", isKaizen);
        obj.put("pomodorosCompleted", pomodorosCompleted);
        obj.put("pomodorosEstimated", pomodorosEstimated);
        obj.put("plannedMinutes", plannedMinutes);
        obj.put("actualDurationMs", actualDurationMs);
        obj.put("startMinutesOfDay", startMinutesOfDay);
        if (!getWoopObstacle().isEmpty()) obj.put("woopObstacle", getWoopObstacle());
        if (!getWoopPlan().isEmpty()) obj.put("woopPlan", getWoopPlan());
        JSONArray stepsArr = new JSONArray();
        for (KaizenStep step : steps) {
            stepsArr.put(step.toJsonObject());
        }
        obj.put("steps", stepsArr);
        return obj;
    }

    public static TodoItem fromJsonObject(JSONObject obj) {
        String id = obj.optString("id", UUID.randomUUID().toString());
        String text = obj.optString("text", "");
        boolean completed = obj.optBoolean("isCompleted", false);
        long time = obj.optLong("createdAt", System.currentTimeMillis());
        int quadrant = obj.optInt("eisenhowerQuadrant", QUADRANT_NONE);
        boolean kaizen = obj.optBoolean("isKaizen", false);
        int pCompleted = obj.optInt("pomodorosCompleted", 0);
        int pEstimated = obj.optInt("pomodorosEstimated", 1);
        TodoItem item = new TodoItem(id, text, completed, time, quadrant, kaizen, pCompleted, pEstimated);
        item.setPlannedMinutes(obj.optInt("plannedMinutes", Math.max(1, pEstimated) * 25));
        item.setActualDurationMs(obj.optLong("actualDurationMs", 0L));
        item.setStartMinutesOfDay(obj.optInt("startMinutesOfDay", -1));
        item.setWoopObstacle(obj.optString("woopObstacle", ""));
        item.setWoopPlan(obj.optString("woopPlan", ""));
        JSONArray stepsArr = obj.optJSONArray("steps");
        if (stepsArr != null) {
            for (int i = 0; i < stepsArr.length(); i++) {
                JSONObject stepObj = stepsArr.optJSONObject(i);
                if (stepObj != null) {
                    item.steps.add(KaizenStep.fromJsonObject(stepObj));
                }
            }
        }
        return item;
    }
}
