package com.example.focus.engine;

import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

import com.example.focus.data.FocusPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;

public class AppSessionEngine {

    public static class AppSession {
        public final String packageName;
        public final String appLabel;
        public final int allocatedMinutes;
        public final long startedAtWallMs;
        public final long remainingMs;         // Remaining foreground time in ms
        public final long activeSinceWallMs;   // > 0 when actively ticking in foreground; 0 when paused

        public AppSession(String packageName,
                          String appLabel,
                          int allocatedMinutes,
                          long startedAtWallMs,
                          long remainingMs,
                          long activeSinceWallMs) {
            this.packageName = packageName != null ? packageName : "";
            this.appLabel = appLabel != null ? appLabel : this.packageName;
            this.allocatedMinutes = Math.max(0, allocatedMinutes);
            this.startedAtWallMs = startedAtWallMs;
            this.remainingMs = Math.max(0L, remainingMs);
            this.activeSinceWallMs = Math.max(0L, activeSinceWallMs);
        }

        public boolean isUnlimited() {
            return allocatedMinutes == 0;
        }

        public boolean isRunning() {
            return !isUnlimited() && activeSinceWallMs > 0L;
        }

        public JSONObject toJsonObject() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("packageName", packageName);
            obj.put("appLabel", appLabel);
            obj.put("allocatedMinutes", allocatedMinutes);
            obj.put("startedAtWallMs", startedAtWallMs);
            obj.put("remainingMs", remainingMs);
            obj.put("activeSinceWallMs", activeSinceWallMs);
            return obj;
        }

        public static AppSession fromJsonObject(JSONObject obj) {
            if (obj == null) return null;
            String pkg = obj.optString("packageName", "");
            if (pkg.isEmpty()) return null;
            int allocated = obj.optInt("allocatedMinutes", 0);
            long started = obj.optLong("startedAtWallMs", 0L);

            if (obj.has("remainingMs")) {
                return new AppSession(
                        pkg,
                        obj.optString("appLabel", pkg),
                        allocated,
                        started,
                        obj.optLong("remainingMs", 0L),
                        obj.optLong("activeSinceWallMs", 0L)
                );
            }

            // Backward compatibility with legacy wall-clock sessions
            long legacyExpires = obj.optLong("expiresAtWallMs", 0L);
            long rem = allocated == 0 ? 0L : Math.max(0L, legacyExpires - System.currentTimeMillis());
            return new AppSession(
                    pkg,
                    obj.optString("appLabel", pkg),
                    allocated,
                    started,
                    rem,
                    0L
            );
        }
    }

    /**
     * Creates a new session in paused state; it starts ticking as soon as the target app
     * enters the foreground on screen (so switching away or locking the screen freezes it).
     */
    public static AppSession createSession(String packageName, String appLabel, int minutes, long nowMs) {
        if (minutes <= 0) {
            return new AppSession(packageName, appLabel, 0, nowMs, 0L, 0L);
        }
        long totalMs = minutes * 60_000L;
        return new AppSession(packageName, appLabel, minutes, nowMs, totalMs, 0L);
    }

    public static AppSession resumeSession(AppSession session, String packageName, long nowMs) {
        if (session == null || packageName == null || !packageName.equals(session.packageName)) {
            return session;
        }
        if (session.isUnlimited() || session.activeSinceWallMs > 0L) {
            return session;
        }
        if (session.remainingMs <= 0L) {
            return session;
        }
        return new AppSession(
                session.packageName,
                session.appLabel,
                session.allocatedMinutes,
                session.startedAtWallMs > 0L ? session.startedAtWallMs : nowMs,
                session.remainingMs,
                nowMs
        );
    }

    public static AppSession pauseSession(AppSession session, long nowMs) {
        if (session == null || session.isUnlimited() || session.activeSinceWallMs <= 0L) {
            return session;
        }
        long elapsed = Math.max(0L, nowMs - session.activeSinceWallMs);
        long nextRemaining = Math.max(0L, session.remainingMs - elapsed);
        return new AppSession(
                session.packageName,
                session.appLabel,
                session.allocatedMinutes,
                session.startedAtWallMs,
                nextRemaining,
                0L
        );
    }

    public static AppSession extendSession(AppSession existing, String packageName, String appLabel, int addMinutes, long nowMs) {
        int safeAdd = Math.max(1, addMinutes);
        long addMs = safeAdd * 60_000L;
        if (existing != null && packageName != null && packageName.equals(existing.packageName)) {
            long currentRem = existing.isUnlimited() ? 0L : getRemainingMs(existing, nowMs);
            return new AppSession(
                    packageName,
                    appLabel != null ? appLabel : existing.appLabel,
                    existing.allocatedMinutes + safeAdd,
                    existing.startedAtWallMs > 0L ? existing.startedAtWallMs : nowMs,
                    currentRem + addMs,
                    0L
            );
        }
        return createSession(packageName, appLabel, safeAdd, nowMs);
    }

    public static boolean isSessionActive(AppSession session, String packageName, long nowMs) {
        if (session == null || packageName == null || !packageName.equals(session.packageName)) {
            return false;
        }
        if (session.isUnlimited()) {
            return true;
        }
        return getRemainingMs(session, nowMs) > 0L;
    }

    public static boolean isSessionExpired(AppSession session, String packageName, long nowMs) {
        if (session == null || packageName == null || !packageName.equals(session.packageName)) {
            return false;
        }
        if (session.isUnlimited()) {
            return false;
        }
        return getRemainingMs(session, nowMs) <= 0L;
    }

    public static long getRemainingMs(AppSession session, long nowMs) {
        if (session == null || session.isUnlimited()) {
            return -1L;
        }
        if (session.activeSinceWallMs <= 0L) {
            return Math.max(0L, session.remainingMs);
        }
        long elapsed = Math.max(0L, nowMs - session.activeSinceWallMs);
        return Math.max(0L, session.remainingMs - elapsed);
    }

    public static String formatRemaining(long remainingMs) {
        if (remainingMs < 0L) return "";
        long totalSeconds = (long) Math.ceil(remainingMs / 1000.0);
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        if (hours > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.US, "%02d:%02d", minutes, seconds);
    }

    public static void startSession(FocusPreferences prefs, String packageName, String appLabel, int minutes, long nowMs) {
        if (prefs == null || packageName == null || packageName.isEmpty()) return;
        prefs.setActiveAppSession(createSession(packageName, appLabel, minutes, nowMs));
    }

    public static void pauseActiveSession(FocusPreferences prefs, long nowMs) {
        if (prefs == null) return;
        AppSession cur = prefs.getActiveAppSession();
        if (cur != null && cur.isRunning()) {
            prefs.setActiveAppSession(pauseSession(cur, nowMs));
        }
    }

    public static void resumeActiveSessionIfMatches(FocusPreferences prefs, String packageName, long nowMs) {
        if (prefs == null || packageName == null) return;
        AppSession cur = prefs.getActiveAppSession();
        if (cur != null && packageName.equals(cur.packageName) && !cur.isUnlimited() && !cur.isRunning()) {
            prefs.setActiveAppSession(resumeSession(cur, packageName, nowMs));
        }
    }

    public static AppSession extendActiveSession(FocusPreferences prefs, String packageName, String appLabel, int addMinutes, long nowMs) {
        AppSession current = prefs != null ? prefs.getActiveAppSession() : null;
        AppSession next = extendSession(current, packageName, appLabel, addMinutes, nowMs);
        if (prefs != null) {
            prefs.setActiveAppSession(next);
        }
        return next;
    }

    public static void clearSession(FocusPreferences prefs) {
        if (prefs != null) {
            prefs.setActiveAppSession(null);
        }
    }

    /**
     * Returns true for Google Pay, UPI, wallet, and banking apps so Focus NEVER shows
     * a mindful delay, bedtime block, mindfulness popup, or floating overlay over payments.
     */
    public static boolean isPaymentOrBankingApp(String packageName) {
        if (packageName == null || packageName.trim().isEmpty()) return false;
        String lower = packageName.toLowerCase(Locale.US);

        if (lower.equals("com.google.android.apps.nbu.paisa.user")   // Google Pay (India)
                || lower.equals("com.google.android.apps.walletnfcrel") // Google Wallet / GPay
                || lower.equals("com.phonepe.app")
                || lower.equals("com.phonepe.app.business")
                || lower.equals("net.one97.paytm")
                || lower.equals("com.paytm.business")
                || lower.equals("in.org.npci.upiapp")                // BHIM UPI
                || lower.equals("in.amazon.mshop.android.shopping")  // Amazon Pay
                || lower.equals("com.dreamplug.androidapp")          // CRED
                || lower.equals("com.mobikwik_new")
                || lower.equals("com.freecharge.android")
                || lower.equals("com.fampay.in")
                || lower.equals("com.naviapp")
                || lower.equals("com.sliceit.android")
                || lower.equals("money.jupiter")
                || lower.equals("com.epifi.paisa")
                || lower.equals("com.paypal.android.p2pmobile")
                || lower.equals("com.venmo")
                || lower.equals("com.squareup.cash")
                || lower.equals("com.sbi.lotusintouch")              // YONO SBI
                || lower.equals("com.snapwork.hdfc")                 // HDFC Bank
                || lower.equals("com.csam.icici.bank.imobile")       // iMobile ICICI
                || lower.equals("com.axis.mobile")                   // Axis Mobile
                || lower.equals("com.msf.kbank.mobile")) {           // Kotak
            return true;
        }

        return lower.contains(".paisa")
                || lower.contains(".upi")
                || lower.contains(".paytm")
                || lower.contains(".phonepe")
                || lower.contains(".bhim")
                || lower.contains("netbanking")
                || lower.contains("mobilebanking")
                || lower.contains(".bank.")
                || lower.endsWith(".bank")
                || lower.contains(".yono");
    }

    public static boolean isExemptFromDefaultMindfulDelay(String packageName, String ownPackageName) {
        if (packageName == null || packageName.trim().isEmpty()) return true;
        if (packageName.equals(ownPackageName)) return true;
        if ("com.example.focus.settings".equals(packageName)) return true;
        if ("android".equals(packageName)) return true;
        if ("com.android.systemui".equals(packageName)) return true;
        if ("com.android.settings".equals(packageName)) return true;
        if (isPaymentOrBankingApp(packageName)) return true;
        String lower = packageName.toLowerCase(Locale.US);
        return lower.contains("incallui")
                || lower.contains("telecom")
                || lower.contains("emergency")
                || lower.contains("packageinstaller")
                || lower.contains("permissioncontroller")
                || lower.contains("nexuslauncher")
                || lower.contains("inputmethod")
                || lower.contains("honeyboard")
                || lower.contains("gboard")
                || lower.contains("swiftkey")
                || lower.contains("keyguard");
    }

    public static boolean isExemptFromAccessibilityPrompt(Context context, String packageName) {
        if (context == null || packageName == null || packageName.trim().isEmpty()) {
            return true;
        }
        if (isExemptFromDefaultMindfulDelay(packageName, context.getPackageName())) {
            return true;
        }
        try {
            String ime = Settings.Secure.getString(context.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
            if (ime != null && ime.startsWith(packageName + "/")) {
                return true;
            }
        } catch (Exception ignored) {}

        try {
            Intent launch = context.getPackageManager().getLaunchIntentForPackage(packageName);
            if (launch == null) {
                return true;
            }
        } catch (Exception ignored) {
            return true;
        }
        return false;
    }
}
