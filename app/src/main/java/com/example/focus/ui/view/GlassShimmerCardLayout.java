package com.example.focus.ui.view;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.focus.R;

/**
 * Monochrome glass card container with an optional soft light band shimmer
 * driven by Sensor.TYPE_ROTATION_VECTOR relative to the orientation when opened.
 * Unregisters cleanly in stopShimmer() (onPause) and disables itself in battery saver,
 * when system animations are off, or when the device has no rotation-vector sensor.
 */
public class GlassShimmerCardLayout extends LinearLayout implements SensorEventListener {

    private static final float MAX_TILT_RAD = 0.65f;
    private static final float SMOOTHING_ALPHA = 0.18f;
    private static final float INVALIDATE_EPSILON = 0.004f;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shimmerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF cardRect = new RectF();
    private final RectF borderRect = new RectF();
    private final Path clipPath = new Path();

    private final float[] rotationMatrix = new float[9];
    private final float[] orientationAngles = new float[3];

    private float cornerRadiusPx;
    private float borderWidthPx;
    private int shimmerPeakColor;

    private SensorManager sensorManager;
    private Sensor rotationSensor;
    private boolean isRegistered = false;
    private boolean shimmerActive = false;

    private boolean hasBaseline = false;
    private float basePitch = 0f;
    private float baseRoll = 0f;
    private float currentOffset = 0f;
    private float lastDrawnOffset = Float.NaN;

    public GlassShimmerCardLayout(Context context) {
        super(context);
        init(context);
    }

    public GlassShimmerCardLayout(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public GlassShimmerCardLayout(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        setWillNotDraw(false);
        cornerRadiusPx = getResources().getDimension(R.dimen.glass_corner_radius);
        borderWidthPx = getResources().getDimension(R.dimen.glass_border_width);

        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(resolveThemeColor(context, R.attr.focusSurfaceColor, R.color.theme_surface_dark));

        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(borderWidthPx);
        borderPaint.setColor(resolveThemeColor(context, R.attr.focusBorderColor, R.color.theme_border_dark));

        shimmerPeakColor = resolveThemeColor(context, R.attr.focusShimmerColor, R.color.shimmer_band_dark);
        shimmerPaint.setStyle(Paint.Style.FILL);

        sensorManager = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager != null) {
            rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        }
    }

    /**
     * Starts listening for rotation vector updates relative to the current orientation.
     * Safe no-op when battery saver is enabled, animations are off, or no sensor exists.
     */
    public void startShimmer() {
        hasBaseline = false;
        currentOffset = 0f;
        lastDrawnOffset = Float.NaN;

        if (!canRunShimmer() || sensorManager == null || rotationSensor == null) {
            shimmerActive = false;
            invalidate();
            return;
        }

        shimmerActive = true;
        if (!isRegistered) {
            isRegistered = sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_UI);
            if (!isRegistered) {
                shimmerActive = false;
            }
        }
        invalidate();
    }

    /**
     * Unregisters the sensor listener immediately. Call from Activity.onPause().
     */
    public void stopShimmer() {
        if (isRegistered && sensorManager != null) {
            sensorManager.unregisterListener(this);
            isRegistered = false;
        }
        shimmerActive = false;
        hasBaseline = false;
        currentOffset = 0f;
        invalidate();
    }

    private boolean canRunShimmer() {
        Context context = getContext();
        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        if (pm != null && pm.isPowerSaveMode()) {
            return false;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ValueAnimator.areAnimatorsEnabled()) {
            return false;
        }
        float animatorScale = Settings.Global.getFloat(
                context.getContentResolver(),
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
        );
        return animatorScale > 0f;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (!shimmerActive || event == null || event.sensor.getType() != Sensor.TYPE_ROTATION_VECTOR) {
            return;
        }
        try {
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values);
            SensorManager.getOrientation(rotationMatrix, orientationAngles);
        } catch (IllegalArgumentException ignored) {
            return;
        }

        float pitch = orientationAngles[1];
        float roll = orientationAngles[2];

        if (!hasBaseline) {
            basePitch = pitch;
            baseRoll = roll;
            hasBaseline = true;
            return;
        }

        float dRoll = clamp(wrapAngle(roll - baseRoll), -MAX_TILT_RAD, MAX_TILT_RAD) / MAX_TILT_RAD;
        float dPitch = clamp(wrapAngle(pitch - basePitch), -MAX_TILT_RAD, MAX_TILT_RAD) / MAX_TILT_RAD;
        float targetOffset = clamp((dRoll * 0.75f) + (dPitch * 0.25f), -1f, 1f);

        currentOffset += (targetOffset - currentOffset) * SMOOTHING_ALPHA;
        if (Float.isNaN(lastDrawnOffset) || Math.abs(currentOffset - lastDrawnOffset) > INVALIDATE_EPSILON) {
            lastDrawnOffset = currentOffset;
            invalidate();
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // Not needed for subtle visual highlight.
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        cardRect.set(0f, 0f, w, h);
        float halfStroke = borderWidthPx / 2f;
        borderRect.set(halfStroke, halfStroke, w - halfStroke, h - halfStroke);
        clipPath.reset();
        clipPath.addRoundRect(cardRect, cornerRadiusPx, cornerRadiusPx, Path.Direction.CW);
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w > 0 && h > 0) {
            canvas.drawRoundRect(cardRect, cornerRadiusPx, cornerRadiusPx, fillPaint);

            if (shimmerActive && hasBaseline) {
                float bandWidth = Math.max(w * 0.48f, 1f);
                float centerX = (w * 0.5f) + (currentOffset * w * 0.65f);
                float slant = h * 0.28f;
                shimmerPaint.setShader(new LinearGradient(
                        centerX - bandWidth * 0.5f,
                        0f,
                        centerX + bandWidth * 0.5f,
                        slant,
                        new int[]{Color.TRANSPARENT, shimmerPeakColor, Color.TRANSPARENT},
                        new float[]{0f, 0.5f, 1f},
                        Shader.TileMode.CLAMP
                ));
                canvas.save();
                canvas.clipPath(clipPath);
                canvas.drawRect(cardRect, shimmerPaint);
                canvas.restore();
            }

            canvas.drawRoundRect(borderRect, cornerRadiusPx, cornerRadiusPx, borderPaint);
        }
        super.dispatchDraw(canvas);
    }

    @Override
    protected void onDetachedFromWindow() {
        stopShimmer();
        super.onDetachedFromWindow();
    }

    private int resolveThemeColor(Context context, int attrRes, int fallbackColorRes) {
        TypedValue tv = new TypedValue();
        if (context.getTheme().resolveAttribute(attrRes, tv, true)) {
            if (tv.resourceId != 0) {
                return ContextCompat.getColor(context, tv.resourceId);
            }
            return tv.data;
        }
        return ContextCompat.getColor(context, fallbackColorRes);
    }

    private static float wrapAngle(float radians) {
        while (radians > Math.PI) radians -= (float) (2.0 * Math.PI);
        while (radians < -Math.PI) radians += (float) (2.0 * Math.PI);
        return radians;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
