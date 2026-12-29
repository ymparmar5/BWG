package com.example.focus.engine;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.example.focus.data.DashboardStore;
import com.example.focus.data.FocusPreferences;

import java.util.ArrayList;
import java.util.List;

public class PomodoroEngine {

    public static final int STATE_IDLE = 0;
    public static final int STATE_WORK = 1;
    public static final int STATE_SHORT_BREAK = 2;
    public static final int STATE_LONG_BREAK = 3;

    // Ultradian & Classic Cycle Presets (focus / short break / long break in minutes)
    public static final int[] PRESET_CLASSIC = {25, 5, 15};
    public static final int[] PRESET_ULTRADIAN_50 = {50, 10, 20};
    public static final int[] PRESET_ULTRADIAN_90 = {90, 20, 30};

    private static final String[] OFFLINE_BREAK_CUES = {
            "20-20-20 eye rest: look 20 ft away for 20s",
            "Stand up, roll shoulders, and stretch for 2 min",
            "Drink a full glass of water away from the screen",
            "5 slow breaths: 4s inhale, 6s exhale",
            "Walk around briefly — avoid scrolling feeds on breaks"
    };

    public static String getBreakCue(int completedCycles) {
        int idx = Math.abs(completedCycles) % OFFLINE_BREAK_CUES.length;
        return OFFLINE_BREAK_CUES[idx];
    }

    public interface OnPomodoroTickListener {
        void onTick(long remainingSeconds, int state, String taskLabel);
        void onStateChanged(int newState, int completedCycles);
    }

    private static PomodoroEngine instance;

    private Context appContext;
    private int currentState = STATE_IDLE;
    private boolean isRunning = false;
    private long startWallMs = 0L;
    private long endWallMs = 0L;
    private long pausedRemainingMs = 25 * 60_000L;
    private int completedCycles = 0;

    private String activeTaskId = null;
    private String activeTaskLabel = "Focus Session";

    private final List<OnPomodoroTickListener> listeners = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());

    // Runs ONLY while a UI listener is actively registered (zero background polling).
    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isRunning || listeners.isEmpty()) {
                return;
            }
            if (appContext != null) {
                syncFromPrefs(appContext);
            }
            notifyTick();
            if (isRunning && !listeners.isEmpty()) {
                handler.postDelayed(this, 1000L);
            }
        }
    };

    private PomodoroEngine() {}

    public static synchronized PomodoroEngine getInstance() {
        if (instance == null) {
            instance = new PomodoroEngine();
        }
        return instance;
    }

    /**
     * Checks persisted timestamp state without polling loops or keeping a background service alive.
     * Automatically flushes completed work sessions and clears strict mode once time expires.
     */
    public static boolean isStrictFocusActive(Context context) {
        return getStrictFocusEndWallMs(context) > 0L;
    }

    public static long getStrictFocusEndWallMs(Context context) {
        if (context == null) return 0L;
        PomodoroEngine engine = getInstance();
        synchronized (engine) {
            engine.syncFromPrefs(context);
            FocusPreferences prefs = new FocusPreferences(context);
            if (engine.isRunning
                    && engine.currentState == STATE_WORK
                    && prefs.isPomodoroStrictMode()
                    && System.currentTimeMillis() < engine.endWallMs) {
                return engine.endWallMs;
            }
            return 0L;
        }
    }

    public synchronized void init(Context context) {
        if (context != null) {
            this.appContext = context.getApplicationContext();
            syncFromPrefs(this.appContext);
        }
    }

    public synchronized void syncFromPrefs(Context context) {
        if (context == null) return;
        this.appContext = context.getApplicationContext();
        FocusPreferences prefs = new FocusPreferences(this.appContext);

        this.currentState = prefs.getPomodoroState();
        this.isRunning = prefs.isPomodoroRunning();
        this.startWallMs = prefs.getPomodoroStartWallMs();
        this.endWallMs = prefs.getPomodoroEndWallMs();
        this.pausedRemainingMs = prefs.getPomodoroPausedRemainingMs();
        this.activeTaskId = prefs.getPomodoroTaskId();
        this.activeTaskLabel = prefs.getPomodoroTaskLabel();
        this.completedCycles = prefs.getPomodoroCycles();

        if (currentState == STATE_IDLE && !isRunning && pausedRemainingMs <= 0L) {
            pausedRemainingMs = prefs.getPomodoroFocusMinutes() * 60_000L;
        }

        if (isRunning && endWallMs > 0L) {
            long now = System.currentTimeMillis();
            if (now >= endWallMs) {
                completeExpiredSession(prefs, endWallMs);
            }
        }
    }

    private void completeExpiredSession(FocusPreferences prefs, long finishWallMs) {
        int previousState = currentState;
        isRunning = false;

        if (previousState == STATE_WORK) {
            flushElapsedWork(prefs, finishWallMs, true);
            PointsEngine.awardPomodoro(prefs);
            prefs.recordKaizenWinToday();
            completedCycles++;
            boolean isLongBreak = (completedCycles % 4 == 0);
            int breakMinutes = isLongBreak
                    ? prefs.getPomodoroLongBreakMinutes()
                    : prefs.getPomodoroShortBreakMinutes();
            currentState = isLongBreak ? STATE_LONG_BREAK : STATE_SHORT_BREAK;
            startWallMs = 0L;
            endWallMs = 0L;
            pausedRemainingMs = breakMinutes * 60_000L;
        } else {
            currentState = STATE_IDLE;
            startWallMs = 0L;
            endWallMs = 0L;
            pausedRemainingMs = prefs.getPomodoroFocusMinutes() * 60_000L;
        }

        persist(prefs);
        notifyStateChanged();
        notifyTick();
    }

    private void flushElapsedWork(FocusPreferences prefs, long endTimestampMs, boolean completedPomodoro) {
        if (currentState != STATE_WORK || startWallMs <= 0L) {
            return;
        }
        long clampedEnd = endWallMs > 0L ? Math.min(endTimestampMs, endWallMs) : endTimestampMs;
        long elapsedMs = clampedEnd - startWallMs;
        startWallMs = 0L;
        if (elapsedMs <= 0L) {
            return;
        }
        String taskId = (activeTaskId != null && !activeTaskId.isEmpty()) ? activeTaskId : "general_focus";
        String taskLabel = (activeTaskLabel != null && !activeTaskLabel.isEmpty()) ? activeTaskLabel : "Focus Session";
        if (appContext != null) {
            DashboardStore.getInstance(appContext).recordTaskDuration(taskId, taskLabel, elapsedMs, clampedEnd);
        }
        if (activeTaskId != null && !activeTaskId.isEmpty()) {
            prefs.addTaskActualDuration(activeTaskId, elapsedMs, completedPomodoro);
        }
    }

    private void persist(FocusPreferences prefs) {
        prefs.savePomodoroRuntime(
                currentState,
                isRunning,
                startWallMs,
                endWallMs,
                pausedRemainingMs,
                activeTaskId,
                activeTaskLabel,
                completedCycles
        );
    }

    public synchronized void registerListener(OnPomodoroTickListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
            if (appContext != null) {
                syncFromPrefs(appContext);
            }
            listener.onTick(getRemainingSeconds(), currentState, activeTaskLabel);
            if (isRunning && listeners.size() == 1) {
                handler.removeCallbacks(tickRunnable);
                handler.postDelayed(tickRunnable, 1000L);
            }
        }
    }

    public synchronized void unregisterListener(OnPomodoroTickListener listener) {
        listeners.remove(listener);
        if (listeners.isEmpty()) {
            handler.removeCallbacks(tickRunnable);
        }
    }

    public synchronized boolean isWorkSessionActive() {
        if (appContext != null) {
            syncFromPrefs(appContext);
        }
        return isRunning && currentState == STATE_WORK && System.currentTimeMillis() < endWallMs;
    }

    public synchronized boolean isRunning() {
        return isRunning;
    }

    public synchronized int getCurrentState() {
        return currentState;
    }

    public synchronized long getRemainingSeconds() {
        if (isRunning && endWallMs > 0L) {
            long remMs = Math.max(0L, endWallMs - System.currentTimeMillis());
            return (remMs + 999L) / 1000L;
        }
        return Math.max(0L, (pausedRemainingMs + 999L) / 1000L);
    }

    public synchronized long getCurrentUnsavedElapsedMs(String taskId) {
        if (!isRunning || currentState != STATE_WORK || startWallMs <= 0L) {
            return 0L;
        }
        if (taskId == null || !taskId.equals(activeTaskId)) {
            return 0L;
        }
        long now = System.currentTimeMillis();
        long clamped = endWallMs > 0L ? Math.min(now, endWallMs) : now;
        return Math.max(0L, clamped - startWallMs);
    }

    public synchronized int getCompletedCycles() {
        return completedCycles;
    }

    public synchronized String getActiveTaskLabel() {
        return activeTaskLabel != null && !activeTaskLabel.isEmpty() ? activeTaskLabel : "Focus Session";
    }

    public synchronized long getEndWallMs() {
        return isRunning ? endWallMs : 0L;
    }

    public synchronized String getActiveTaskId() {
        return activeTaskId;
    }

    public synchronized void startWorkSession(String taskId, String taskLabel, int minutes) {
        startWorkSession(appContext, taskId, taskLabel, minutes);
    }

    public synchronized void startWorkSession(Context context, String taskId, String taskLabel, int minutes) {
        if (context != null) {
            this.appContext = context.getApplicationContext();
        }
        handler.removeCallbacks(tickRunnable);
        FocusPreferences prefs = appContext != null ? new FocusPreferences(appContext) : null;

        long now = System.currentTimeMillis();
        if (prefs != null && isRunning && currentState == STATE_WORK) {
            flushElapsedWork(prefs, now, false);
        }

        int safeMinutes = Math.max(1, minutes);
        this.activeTaskId = taskId;
        this.activeTaskLabel = (taskLabel != null && !taskLabel.trim().isEmpty()) ? taskLabel.trim() : "Focus Session";
        this.currentState = STATE_WORK;
        this.pausedRemainingMs = safeMinutes * 60_000L;
        this.startWallMs = now;
        this.endWallMs = now + pausedRemainingMs;
        this.isRunning = true;

        if (prefs != null) {
            persist(prefs);
        }
        notifyStateChanged();
        notifyTick();
        if (!listeners.isEmpty()) {
            handler.postDelayed(tickRunnable, 1000L);
        }
    }

    public synchronized void startBreak(boolean isLongBreak, int minutes) {
        startBreak(appContext, isLongBreak, minutes);
    }

    public synchronized void startBreak(Context context, boolean isLongBreak, int minutes) {
        if (context != null) {
            this.appContext = context.getApplicationContext();
        }
        handler.removeCallbacks(tickRunnable);
        FocusPreferences prefs = appContext != null ? new FocusPreferences(appContext) : null;

        long now = System.currentTimeMillis();
        if (prefs != null && isRunning && currentState == STATE_WORK) {
            flushElapsedWork(prefs, now, false);
        }

        int safeMinutes = Math.max(1, minutes);
        this.currentState = isLongBreak ? STATE_LONG_BREAK : STATE_SHORT_BREAK;
        this.pausedRemainingMs = safeMinutes * 60_000L;
        this.startWallMs = now;
        this.endWallMs = now + pausedRemainingMs;
        this.isRunning = true;

        if (prefs != null) {
            persist(prefs);
        }
        notifyStateChanged();
        notifyTick();
        if (!listeners.isEmpty()) {
            handler.postDelayed(tickRunnable, 1000L);
        }
    }

    public synchronized void pause() {
        pause(appContext);
    }

    public synchronized void pause(Context context) {
        if (context != null) {
            this.appContext = context.getApplicationContext();
        }
        if (!isRunning) return;

        long now = System.currentTimeMillis();
        pausedRemainingMs = Math.max(0L, endWallMs - now);
        FocusPreferences prefs = appContext != null ? new FocusPreferences(appContext) : null;
        if (prefs != null && currentState == STATE_WORK) {
            flushElapsedWork(prefs, now, false);
        }

        isRunning = false;
        startWallMs = 0L;
        endWallMs = 0L;
        handler.removeCallbacks(tickRunnable);

        if (prefs != null) {
            persist(prefs);
        }
        notifyStateChanged();
        notifyTick();
    }

    public synchronized void resume() {
        resume(appContext);
    }

    public synchronized void resume(Context context) {
        if (context != null) {
            this.appContext = context.getApplicationContext();
        }
        if (isRunning || currentState == STATE_IDLE) return;

        long now = System.currentTimeMillis();
        if (pausedRemainingMs <= 0L) {
            pausedRemainingMs = 60_000L;
        }
        startWallMs = now;
        endWallMs = now + pausedRemainingMs;
        isRunning = true;

        if (appContext != null) {
            persist(new FocusPreferences(appContext));
        }
        notifyStateChanged();
        notifyTick();
        if (!listeners.isEmpty()) {
            handler.removeCallbacks(tickRunnable);
            handler.postDelayed(tickRunnable, 1000L);
        }
    }

    public synchronized void reset() {
        reset(appContext);
    }

    public synchronized void reset(Context context) {
        if (context != null) {
            this.appContext = context.getApplicationContext();
        }
        handler.removeCallbacks(tickRunnable);
        FocusPreferences prefs = appContext != null ? new FocusPreferences(appContext) : null;

        long now = System.currentTimeMillis();
        if (prefs != null && isRunning && currentState == STATE_WORK) {
            flushElapsedWork(prefs, now, false);
        }

        isRunning = false;
        currentState = STATE_IDLE;
        startWallMs = 0L;
        endWallMs = 0L;
        pausedRemainingMs = (prefs != null ? prefs.getPomodoroFocusMinutes() : 25) * 60_000L;

        if (prefs != null) {
            persist(prefs);
        }
        notifyStateChanged();
        notifyTick();
    }

    private void notifyTick() {
        long rem = getRemainingSeconds();
        for (OnPomodoroTickListener l : new ArrayList<>(listeners)) {
            try {
                l.onTick(rem, currentState, getActiveTaskLabel());
            } catch (Exception ignored) {}
        }
    }

    private void notifyStateChanged() {
        for (OnPomodoroTickListener l : new ArrayList<>(listeners)) {
            try {
                l.onStateChanged(currentState, completedCycles);
            } catch (Exception ignored) {}
        }
    }
}
