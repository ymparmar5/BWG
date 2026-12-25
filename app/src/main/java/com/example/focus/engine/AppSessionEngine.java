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
        public final long expiresAtWallMs; // 0 means approved without time limit

        public AppSession(String packageName,
                          String appLabel,
                          int allocatedMinutes,
                          long startedAtWallMs,
                          long expiresAtWallMs) {
            this.packageName = packageName != null ? packageName : "";
            this.appLabel = appLabel != null ? appLabel : this.packageName;
            this.allocatedMinutes = Math.max(0, allocatedMinutes);
            this.startedAtWallMs = startedAtWallMs;
            this.expiresAtWallMs = expiresAtWallMs;
        }

        public boolean isUnlimited() {
            return allocatedMinutes == 0 && expiresAtWallMs == 0L;
        }

        public JSONObject toJsonObject() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("packageName", packageName);
            obj.put("appLabel", appLabel);
            obj.put("allocatedMinutes", allocatedMinutes);
            obj.put("startedAtWallMs", startedAtWallMs);
            obj.put("expiresAtWallMs", expiresAtWallMs);
            return obj;
        }

        public static AppSession fromJsonObject(JSONObject obj) {
            if (obj == null) return null;
            String pkg = obj.optString("packageName", "");
            if (pkg.isEmpty()) return null;
            return new AppSession(
                    pkg,
                    obj.optString("appLabel", pkg),
                    obj.optInt("allocatedMinutes", 0),
                    obj.optLong("startedAtWallMs", 0L),
                    obj.optLong("expiresAtWallMs", 0L)
            );
        }
    }

    public static AppSession createSession(String packageName, String appLabel, int minutes, long nowMs) {
        if (minutes <= 0) {
            return new AppSession(packageName, appLabel, 0, nowMs, 0L);
        }
        long expiresAt = nowMs + (minutes * 60_000L);
        return new AppSession(packageName, appLabel, minutes, nowMs, expiresAt);
    }

    public static AppSession extendSession(AppSession existing, String packageName, String appLabel, int addMinutes, long nowMs) {
        int safeAdd = Math.max(1, addMinutes);
        if (existing != null && packageName != null && packageName.equals(existing.packageName)) {
            long baseMs = Math.max(nowMs, existing.expiresAtWallMs);
            return new AppSession(
                    packageName,
                    appLabel != null ? appLabel : existing.appLabel,
                    existing.allocatedMinutes + safeAdd,
                    existing.startedAtWallMs > 0L ? existing.startedAtWallMs : nowMs,
                    baseMs + (safeAdd * 60_000L)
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
        return nowMs < session.expiresAtWallMs;
    }

    public static boolean isSessionExpired(AppSession session, String packageName, long nowMs) {
        if (session == null || packageName == null || !packageName.equals(session.packageName)) {
            return false;
        }
        if (session.isUnlimited()) {
            return false;
        }
        return session.expiresAtWallMs > 0L && nowMs >= session.expiresAtWallMs;
    }

    public static long getRemainingMs(AppSession session, long nowMs) {
        if (session == null || session.isUnlimited()) {
            return -1L;
        }
        return Math.max(0L, session.expiresAtWallMs - nowMs);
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

        // Explicit well-known payment & UPI packages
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

        // Safe package-segment heuristics for other UPI / banking apps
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
        // Check default input method (keyboard)
        try {
            String ime = Settings.Secure.getString(context.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
            if (ime != null && ime.startsWith(packageName + "/")) {
                return true;
            }
        } catch (Exception ignored) {}

        // Only prompt for launchable user apps, never transient system dialogs/services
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
