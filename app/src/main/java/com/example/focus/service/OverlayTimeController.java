package com.example.focus.service;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.focus.MainActivity;
import com.example.focus.data.DashboardStore;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.AppSessionEngine;
import com.example.focus.ui.view.Brain3DView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Lightweight, draggable overlay shown at the top of the display:
 * - Current clock time (+ remaining session countdown when an app timer is active)
 * - Compact 3D Brain Shorts/Reels counter while Shorts/Reels are unblocked in YT/IG
 */
public class OverlayTimeController {

    private final Context appContext;
    private final FocusPreferences prefs;
    private final WindowManager windowManager;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat clockFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());

    private LinearLayout containerView;
    private Brain3DView brainView;
    private TextView pillView;
    private WindowManager.LayoutParams layoutParams;
    private boolean isAttached = false;
    private String foregroundPkg = "";

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isAttached) return;
            updateContent();
            handler.postDelayed(this, 1000L);
        }
    };

    public OverlayTimeController(Context context, FocusPreferences prefs) {
        this.appContext = context.getApplicationContext();
        this.prefs = prefs;
        this.windowManager = (WindowManager) appContext.getSystemService(Context.WINDOW_SERVICE);
    }

    public void onForegroundPackageChanged(String packageName) {
        this.foregroundPkg = packageName != null ? packageName : "";
        refreshVisibility();
    }

    public void onWatchedCountUpdated() {
        handler.post(() -> {
            if (isAttached && brainView != null) {
                int count = DashboardStore.getInstance(appContext).getTotalShortsAndReelsWatchedToday();
                brainView.setClipCount(count);
            }
            refreshVisibility();
        });
    }

    public void onScreenOff() {
        hide();
    }

    private boolean isUnblockedShortFeedApp(String pkg) {
        if ("com.google.android.youtube".equals(pkg)) {
            return !prefs.isBlockerEnabled() || !prefs.isBlockYouTubeShortsEnabled();
        }
        if ("com.instagram.android".equals(pkg)) {
            return !prefs.isBlockerEnabled() || !prefs.isBlockInstagramReelsEnabled();
        }
        return false;
    }

    public void refreshVisibility() {
        if (appContext == null || windowManager == null) return;
        if (!canDrawOverlays()) {
            hide();
            return;
        }

        boolean ownApp = appContext.getPackageName().equals(foregroundPkg);
        boolean isPaymentApp = AppSessionEngine.isPaymentOrBankingApp(foregroundPkg);
        if (ownApp || isPaymentApp || prefs.isEmergencyExitActive()) {
            // Never draw any overlay over Focus, payment/UPI/banking apps, or during Emergency Exit
            hide();
            return;
        }
        AppSessionEngine.AppSession session = prefs.getActiveAppSession();
        long now = System.currentTimeMillis();
        boolean hasTimedSession = !foregroundPkg.isEmpty()
                && !ownApp
                && session != null
                && !session.isUnlimited()
                && AppSessionEngine.isSessionActive(session, foregroundPkg, now);

        boolean showBrain = !ownApp && isUnblockedShortFeedApp(foregroundPkg) && prefs.isHomeShowBrain();
        boolean showClock = prefs.isDisplayClockOverlayEnabled() && !ownApp && !foregroundPkg.isEmpty();

        if (hasTimedSession || showClock || showBrain) {
            show();
            updateContent();
        } else {
            hide();
        }
    }

    private boolean canDrawOverlays() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return Settings.canDrawOverlays(appContext);
        }
        return true;
    }

    private int dp(int val) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, val, appContext.getResources().getDisplayMetrics()));
    }

    @SuppressLint("ClickableViewAccessibility")
    private void show() {
        handler.post(() -> {
            if (isAttached) return;
            try {
                boolean dark = prefs.isDarkMode();
                containerView = new LinearLayout(appContext);
                containerView.setOrientation(LinearLayout.HORIZONTAL);
                containerView.setGravity(Gravity.CENTER_VERTICAL);

                // Small 3D Brain (shown when inside YT/IG with Shorts/Reels unblocked)
                brainView = new Brain3DView(appContext);
                brainView.setDarkMode(dark);
                brainView.setClipCount(DashboardStore.getInstance(appContext).getTotalShortsAndReelsWatchedToday());
                LinearLayout.LayoutParams brainLp = new LinearLayout.LayoutParams(dp(48), dp(48));
                brainLp.setMarginEnd(dp(6));
                brainView.setLayoutParams(brainLp);
                containerView.addView(brainView);

                // Clock / Session Timer Pill
                pillView = new TextView(appContext);
                pillView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                pillView.setTextColor(dark ? Color.WHITE : 0xFF111111);
                pillView.getPaint().setFakeBoldText(true);
                pillView.setPadding(dp(10), dp(5), dp(10), dp(5));

                GradientDrawable bg = new GradientDrawable();
                bg.setColor(dark ? 0xCC0D0D0D : 0xDDFFFFFF);
                bg.setCornerRadius(dp(16));
                bg.setStroke(dp(1), dark ? 0x66FFFFFF : 0x44000000);
                pillView.setBackground(bg);
                containerView.addView(pillView);

                int overlayType = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE;

                layoutParams = new WindowManager.LayoutParams(
                        WindowManager.LayoutParams.WRAP_CONTENT,
                        WindowManager.LayoutParams.WRAP_CONTENT,
                        overlayType,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                        PixelFormat.TRANSLUCENT
                );
                layoutParams.gravity = Gravity.TOP | Gravity.END;
                layoutParams.x = dp(12);
                layoutParams.y = dp(38);

                containerView.setOnTouchListener(new View.OnTouchListener() {
                    private int initialX;
                    private int initialY;
                    private float initialTouchX;
                    private float initialTouchY;
                    private boolean moved;

                    @Override
                    public boolean onTouch(View v, MotionEvent event) {
                        switch (event.getAction()) {
                            case MotionEvent.ACTION_DOWN:
                                initialX = layoutParams.x;
                                initialY = layoutParams.y;
                                initialTouchX = event.getRawX();
                                initialTouchY = event.getRawY();
                                moved = false;
                                return true;
                            case MotionEvent.ACTION_MOVE:
                                float dx = event.getRawX() - initialTouchX;
                                float dy = event.getRawY() - initialTouchY;
                                if (Math.abs(dx) > 6 || Math.abs(dy) > 6) {
                                    moved = true;
                                }
                                layoutParams.x = Math.max(0, initialX - Math.round(dx));
                                layoutParams.y = Math.max(0, initialY + Math.round(dy));
                                if (isAttached && containerView != null) {
                                    try {
                                        windowManager.updateViewLayout(containerView, layoutParams);
                                    } catch (Exception ignored) {
                                    }
                                }
                                return true;
                            case MotionEvent.ACTION_UP:
                                if (!moved) {
                                    Intent home = new Intent(appContext, MainActivity.class);
                                    home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                                    appContext.startActivity(home);
                                }
                                return true;
                        }
                        return false;
                    }
                });

                windowManager.addView(containerView, layoutParams);
                isAttached = true;
                updateContent();
                handler.removeCallbacks(tickRunnable);
                handler.postDelayed(tickRunnable, 1000L);
            } catch (Exception ignored) {
                isAttached = false;
            }
        });
    }

    private void updateContent() {
        if (!isAttached || containerView == null) return;
        long now = System.currentTimeMillis();

        boolean showBrain = isUnblockedShortFeedApp(foregroundPkg) && prefs.isHomeShowBrain();
        if (brainView != null) {
            brainView.setVisibility(showBrain ? View.VISIBLE : View.GONE);
            if (showBrain) {
                brainView.setDarkMode(prefs.isDarkMode());
                brainView.setClipCount(DashboardStore.getInstance(appContext).getTotalShortsAndReelsWatchedToday());
            }
        }

        AppSessionEngine.AppSession session = prefs.getActiveAppSession();
        boolean hasTimedSession = session != null && !session.isUnlimited()
                && AppSessionEngine.isSessionActive(session, foregroundPkg, now);
        boolean showClock = prefs.isDisplayClockOverlayEnabled();

        if (pillView != null) {
            if (hasTimedSession || showClock) {
                pillView.setVisibility(View.VISIBLE);
                String clock = clockFormat.format(new Date(now));
                if (hasTimedSession) {
                    String rem = AppSessionEngine.formatRemaining(AppSessionEngine.getRemainingMs(session, now));
                    pillView.setText(clock + "  ·  " + rem);
                } else {
                    pillView.setText(clock);
                }
            } else {
                pillView.setVisibility(View.GONE);
            }
        }
    }

    public void hide() {
        handler.post(() -> {
            handler.removeCallbacks(tickRunnable);
            if (isAttached && containerView != null && windowManager != null) {
                try {
                    windowManager.removeView(containerView);
                } catch (Exception ignored) {}
            }
            isAttached = false;
            containerView = null;
            brainView = null;
            pillView = null;
        });
    }
}
