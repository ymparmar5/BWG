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
import android.widget.TextView;

import com.example.focus.MainActivity;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.AppSessionEngine;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Lightweight, draggable monochrome pill overlay displaying current clock time
 * and (when an app session timer is active) the remaining time on screen.
 */
public class OverlayTimeController {

    private final Context appContext;
    private final FocusPreferences prefs;
    private final WindowManager windowManager;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat clockFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());

    private TextView pillView;
    private WindowManager.LayoutParams layoutParams;
    private boolean isAttached = false;
    private String foregroundPkg = "";

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isAttached) return;
            updateText();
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

    public void onScreenOff() {
        hide();
    }

    public void refreshVisibility() {
        if (appContext == null || windowManager == null) return;
        if (!canDrawOverlays()) {
            hide();
            return;
        }

        boolean ownApp = appContext.getPackageName().equals(foregroundPkg);
        AppSessionEngine.AppSession session = prefs.getActiveAppSession();
        long now = System.currentTimeMillis();
        boolean hasTimedSession = !foregroundPkg.isEmpty()
                && !ownApp
                && session != null
                && !session.isUnlimited()
                && AppSessionEngine.isSessionActive(session, foregroundPkg, now);

        boolean showAlways = prefs.isDisplayClockOverlayEnabled() && !ownApp && !foregroundPkg.isEmpty();
        if (hasTimedSession || showAlways) {
            show();
            updateText();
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
                layoutParams.y = dp(40);

                pillView.setOnTouchListener(new View.OnTouchListener() {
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
                                if (isAttached) {
                                    windowManager.updateViewLayout(pillView, layoutParams);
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

                windowManager.addView(pillView, layoutParams);
                isAttached = true;
                updateText();
                handler.removeCallbacks(tickRunnable);
                handler.postDelayed(tickRunnable, 1000L);
            } catch (Exception ignored) {
                isAttached = false;
            }
        });
    }

    private void updateText() {
        if (pillView == null || !isAttached) return;
        long now = System.currentTimeMillis();
        String clock = clockFormat.format(new Date(now));
        AppSessionEngine.AppSession session = prefs.getActiveAppSession();
        if (session != null && !session.isUnlimited() && AppSessionEngine.isSessionActive(session, foregroundPkg, now)) {
            String rem = AppSessionEngine.formatRemaining(AppSessionEngine.getRemainingMs(session, now));
            pillView.setText(clock + "  ·  " + rem);
        } else {
            pillView.setText(clock);
        }
    }

    public void hide() {
        handler.post(() -> {
            handler.removeCallbacks(tickRunnable);
            if (isAttached && pillView != null && windowManager != null) {
                try {
                    windowManager.removeView(pillView);
                } catch (Exception ignored) {}
            }
            isAttached = false;
            pillView = null;
        });
    }
}
