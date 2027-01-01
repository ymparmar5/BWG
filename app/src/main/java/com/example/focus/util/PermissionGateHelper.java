package com.example.focus.util;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.TextUtils;

import com.example.focus.service.FocusAccessibilityService;

/**
 * Single source of truth for Focus's required startup permissions:
 * 1) Default Home Launcher
 * 2) Accessibility Service (checked via live instance + Settings.Secure to avoid binding race)
 */
public final class PermissionGateHelper {

    public static final int TOTAL_REQUIRED = 2;

    private PermissionGateHelper() {}

    public static boolean isDefaultLauncher(Context context) {
        if (context == null) return false;
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_HOME);
        ResolveInfo resolve = context.getPackageManager()
                .resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY);
        return resolve != null
                && resolve.activityInfo != null
                && context.getPackageName().equals(resolve.activityInfo.packageName);
    }

    public static boolean isAccessibilityEnabled(Context context) {
        if (context == null) return false;
        if (FocusAccessibilityService.getInstance() != null) {
            return true;
        }
        try {
            int enabled = Settings.Secure.getInt(
                    context.getContentResolver(),
                    Settings.Secure.ACCESSIBILITY_ENABLED,
                    0
            );
            if (enabled != 1) return false;
            String flat = Settings.Secure.getString(
                    context.getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            );
            if (TextUtils.isEmpty(flat)) return false;

            ComponentName expected = new ComponentName(context, FocusAccessibilityService.class);
            TextUtils.SimpleStringSplitter splitter = new TextUtils.SimpleStringSplitter(':');
            splitter.setString(flat);
            while (splitter.hasNext()) {
                ComponentName cn = ComponentName.unflattenFromString(splitter.next());
                if (expected.equals(cn)) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static boolean hasOverlayPermission(Context context) {
        if (context == null) return false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return Settings.canDrawOverlays(context);
        }
        return true;
    }

    public static boolean isIgnoringBatteryOptimizations(Context context) {
        if (context == null) return false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(context.getPackageName());
        }
        return true;
    }

    public static boolean areAllRequiredGranted(Context context) {
        return isDefaultLauncher(context) && isAccessibilityEnabled(context);
    }

    public static int countGrantedRequired(boolean defaultLauncher, boolean accessibilityEnabled) {
        return (defaultLauncher ? 1 : 0) + (accessibilityEnabled ? 1 : 0);
    }

    public static boolean canProceed(boolean defaultLauncher, boolean accessibilityEnabled) {
        return defaultLauncher && accessibilityEnabled;
    }

    public static String getContinueButtonLabel(boolean defaultLauncher, boolean accessibilityEnabled) {
        int missing = TOTAL_REQUIRED - countGrantedRequired(defaultLauncher, accessibilityEnabled);
        if (missing <= 0) return "Continue to Focus";
        if (missing == 1) return "Grant 1 required permission";
        return "Grant " + missing + " required permissions";
    }
}
