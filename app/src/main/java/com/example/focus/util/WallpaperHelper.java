package com.example.focus.util;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.net.Uri;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;

import com.example.focus.data.FocusPreferences;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Provides custom gallery wallpapers and atmospheric monochrome presets so glassmorphic
 * cards show genuine translucency & frosted depth on API 24–34 (zero external libraries).
 */
public final class WallpaperHelper {

    private static final String FILE_CUSTOM_WALLPAPER = "focus_wallpaper.jpg";
    private static final String TAG_BG = "focus_wallpaper_bg";
    private static final String TAG_SCRIM = "focus_wallpaper_scrim";
    private static final int MAX_DIM_PX = 1440;

    private static String cachedKey = null;
    private static Bitmap cachedSharp = null;
    private static Bitmap cachedBlurred = null;

    private WallpaperHelper() {}

    public static File getCustomWallpaperFile(Context context) {
        return new File(context.getFilesDir(), FILE_CUSTOM_WALLPAPER);
    }

    public static boolean hasCustomWallpaper(Context context) {
        File f = getCustomWallpaperFile(context);
        return f.exists() && f.length() > 0;
    }

    public static String getWallpaperLabel(int mode) {
        switch (mode) {
            case FocusPreferences.WALLPAPER_NONE:
                return "Flat";
            case FocusPreferences.WALLPAPER_MIST:
                return "Mist";
            case FocusPreferences.WALLPAPER_DUNES:
                return "Dunes";
            case FocusPreferences.WALLPAPER_ECLIPSE:
                return "Eclipse";
            case FocusPreferences.WALLPAPER_CUSTOM:
                return "Photo";
            default:
                return "Mist";
        }
    }

    public static boolean saveCustomWallpaperFromUri(Context context, Uri uri) {
        if (context == null || uri == null) return false;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream is = context.getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(is, null, bounds);
            }
            int sample = 1;
            int maxSide = Math.max(bounds.outWidth, bounds.outHeight);
            while (maxSide / sample > MAX_DIM_PX) {
                sample *= 2;
            }
            BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
            decodeOpts.inSampleSize = sample;
            Bitmap decoded;
            try (InputStream is = context.getContentResolver().openInputStream(uri)) {
                decoded = BitmapFactory.decodeStream(is, null, decodeOpts);
            }
            if (decoded == null) return false;

            File outFile = getCustomWallpaperFile(context);
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                decoded.compress(Bitmap.CompressFormat.JPEG, 88, fos);
                fos.flush();
            }
            decoded.recycle();
            invalidateCache();
            FocusPreferences prefs = new FocusPreferences(context);
            prefs.setWallpaperMode(FocusPreferences.WALLPAPER_CUSTOM);
            prefs.bumpWallpaperVersion();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static void clearCustomWallpaper(Context context) {
        File f = getCustomWallpaperFile(context);
        if (f.exists()) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
        invalidateCache();
        FocusPreferences prefs = new FocusPreferences(context);
        if (prefs.getWallpaperMode() == FocusPreferences.WALLPAPER_CUSTOM) {
            prefs.setWallpaperMode(FocusPreferences.WALLPAPER_MIST);
        }
        prefs.bumpWallpaperVersion();
    }

    public static void invalidateCache() {
        cachedKey = null;
        cachedSharp = null;
        cachedBlurred = null;
    }

    public static int getScrimColor(boolean isDark, int dimLevel) {
        int alpha;
        if (isDark) {
            alpha = dimLevel == FocusPreferences.WALLPAPER_DIM_SOFT ? 0x33
                    : (dimLevel == FocusPreferences.WALLPAPER_DIM_DEEP ? 0x99 : 0x62);
            return Color.argb(alpha, 10, 10, 10);
        } else {
            alpha = dimLevel == FocusPreferences.WALLPAPER_DIM_SOFT ? 0x2E
                    : (dimLevel == FocusPreferences.WALLPAPER_DIM_DEEP ? 0x8F : 0x58);
            return Color.argb(alpha, 242, 242, 242);
        }
    }

    /**
     * Renders the active wallpaper behind the Activity's root layout.
     * Pass frosted=true for Control Panel / Settings / sub-screens, false for crisp Home wallpaper.
     */
    public static void applyToActivity(Activity activity, FocusPreferences prefs, boolean frosted) {
        if (activity == null || prefs == null) return;
        Window window = activity.getWindow();
        if (window == null) return;

        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null || content.getChildCount() == 0) return;

        boolean isDark = prefs.isDarkMode();
        int mode = prefs.getWallpaperMode();
        if (mode == FocusPreferences.WALLPAPER_CUSTOM && !hasCustomWallpaper(activity)) {
            mode = FocusPreferences.WALLPAPER_MIST;
        }

        View existingBg = content.findViewWithTag(TAG_BG);
        View existingScrim = content.findViewWithTag(TAG_SCRIM);

        // Locate the actual layout root (after any injected wallpaper views)
        View layoutRoot = null;
        for (int i = 0; i < content.getChildCount(); i++) {
            View child = content.getChildAt(i);
            Object tag = child.getTag();
            if (!TAG_BG.equals(tag) && !TAG_SCRIM.equals(tag)) {
                layoutRoot = child;
                break;
            }
        }

        if (mode == FocusPreferences.WALLPAPER_NONE) {
            if (existingBg != null) content.removeView(existingBg);
            if (existingScrim != null) content.removeView(existingScrim);
            int flatBg = isDark ? 0xFF0D0D0D : 0xFFF2F2F2;
            if (layoutRoot != null) layoutRoot.setBackgroundColor(flatBg);
            window.setStatusBarColor(flatBg);
            window.setNavigationBarColor(flatBg);
            return;
        }

        Bitmap bmp = loadOrCreateBitmap(activity, mode, isDark, prefs.getWallpaperVersion(), frosted);
        if (bmp == null) return;

        ImageView bgView;
        if (existingBg instanceof ImageView) {
            bgView = (ImageView) existingBg;
        } else {
            bgView = new ImageView(activity);
            bgView.setTag(TAG_BG);
            bgView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            bgView.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            content.addView(bgView, 0);
        }
        bgView.setImageBitmap(bmp);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            bgView.setRenderEffect(frosted
                    ? RenderEffect.createBlurEffect(34f, 34f, Shader.TileMode.CLAMP)
                    : null);
        }

        View scrimView;
        if (existingScrim != null) {
            scrimView = existingScrim;
        } else {
            scrimView = new View(activity);
            scrimView.setTag(TAG_SCRIM);
            scrimView.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            content.addView(scrimView, 1);
        }
        scrimView.setBackgroundColor(getScrimColor(isDark, prefs.getWallpaperDim()));

        if (layoutRoot != null) {
            layoutRoot.setBackgroundColor(Color.TRANSPARENT);
        }
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
    }

    private static Bitmap loadOrCreateBitmap(Context context, int mode, boolean isDark, long version, boolean frosted) {
        String key = mode + "|" + isDark + "|" + version;
        if (!key.equals(cachedKey) || cachedSharp == null) {
            cachedSharp = (mode == FocusPreferences.WALLPAPER_CUSTOM)
                    ? loadCustomBitmap(context)
                    : generatePresetBitmap(mode, isDark);
            cachedBlurred = null;
            cachedKey = key;
        }
        if (cachedSharp == null) return null;
        if (frosted && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            if (cachedBlurred == null) {
                cachedBlurred = fastFrostBlur(cachedSharp);
            }
            return cachedBlurred != null ? cachedBlurred : cachedSharp;
        }
        return cachedSharp;
    }

    private static Bitmap loadCustomBitmap(Context context) {
        try {
            File f = getCustomWallpaperFile(context);
            if (!f.exists()) return null;
            return BitmapFactory.decodeFile(f.getAbsolutePath());
        } catch (Exception e) {
            return null;
        }
    }

    private static Bitmap generatePresetBitmap(int mode, boolean isDark) {
        int w = 720;
        int h = 1280;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        if (mode == FocusPreferences.WALLPAPER_MIST) {
            p.setShader(new LinearGradient(0, 0, w, h,
                    isDark ? new int[]{0xFF0A0A0A, 0xFF1D1D1D, 0xFF0E0E0E}
                            : new int[]{0xFFE6E6E6, 0xFFF5F5F5, 0xFFD9D9D9},
                    null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);

            p.setShader(new RadialGradient(w * 0.18f, h * 0.22f, w * 0.78f,
                    isDark ? 0x80FFFFFF : 0xBFFFFFFF, Color.TRANSPARENT, Shader.TileMode.CLAMP));
            c.drawCircle(w * 0.18f, h * 0.22f, w * 0.78f, p);

            p.setShader(new RadialGradient(w * 0.85f, h * 0.62f, w * 0.72f,
                    isDark ? 0x66A8A8A8 : 0x80808080, Color.TRANSPARENT, Shader.TileMode.CLAMP));
            c.drawCircle(w * 0.85f, h * 0.62f, w * 0.72f, p);

            p.setShader(new RadialGradient(w * 0.35f, h * 0.88f, w * 0.65f,
                    isDark ? 0x48FFFFFF : 0x99FFFFFF, Color.TRANSPARENT, Shader.TileMode.CLAMP));
            c.drawCircle(w * 0.35f, h * 0.88f, w * 0.65f, p);
        } else if (mode == FocusPreferences.WALLPAPER_DUNES) {
            c.drawColor(isDark ? 0xFF0C0C0C : 0xFFECECEC);
            for (int i = 0; i < 4; i++) {
                Path path = new Path();
                float baseY = h * (0.20f + i * 0.21f);
                path.moveTo(0, h);
                path.lineTo(0, baseY);
                path.cubicTo(w * 0.33f, baseY - 140 + i * 25, w * 0.66f, baseY + 130 - i * 15, w, baseY - 40);
                path.lineTo(w, h);
                path.close();
                p.setShader(new LinearGradient(0, baseY - 140, 0, h,
                        isDark ? new int[]{Color.argb(55 + i * 22, 235, 235, 235), 0xFF0A0A0A}
                                : new int[]{Color.argb(65 + i * 18, 95, 95, 95), 0xFFF5F5F5},
                        null, Shader.TileMode.CLAMP));
                c.drawPath(path, p);
            }
        } else {
            // WALLPAPER_ECLIPSE
            c.drawColor(isDark ? 0xFF080808 : 0xFFEAEAEA);
            p.setShader(new RadialGradient(w * 0.5f, h * 0.38f, w * 0.72f,
                    isDark ? new int[]{0xAAFFFFFF, 0x33B0B0B0, Color.TRANSPARENT}
                            : new int[]{0xCCFFFFFF, 0x66888888, Color.TRANSPARENT},
                    new float[]{0.32f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(w * 0.5f, h * 0.38f, w * 0.72f, p);

            p.setShader(null);
            p.setColor(isDark ? 0xFF0C0C0C : 0xFFE2E2E2);
            c.drawCircle(w * 0.5f, h * 0.38f, w * 0.28f, p);
        }
        return bmp;
    }

    /**
     * Lightweight multi-pass downscale/upscale frost blur for API 24–30 (zero external dependencies).
     */
    private static Bitmap fastFrostBlur(Bitmap source) {
        try {
            int smallW = Math.max(24, source.getWidth() / 16);
            int smallH = Math.max(24, source.getHeight() / 16);
            Bitmap mid = Bitmap.createScaledBitmap(source, Math.max(48, source.getWidth() / 6), Math.max(48, source.getHeight() / 6), true);
            Bitmap tiny = Bitmap.createScaledBitmap(mid, smallW, smallH, true);
            Bitmap smooth = Bitmap.createScaledBitmap(tiny, smallW * 3, smallH * 3, true);
            if (mid != source) mid.recycle();
            if (tiny != smooth) tiny.recycle();
            return smooth;
        } catch (Exception e) {
            return source;
        }
    }
}
