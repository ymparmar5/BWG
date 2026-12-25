package com.example.focus.ui.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

/**
 * Smooth monochrome circular decreasing countdown ring.
 * Starts at a full 360-degree ring (progress = 1.0f) and decreases to 0.0f.
 */
public class CircularCountdownView extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcBounds = new RectF();

    private float progress = 1f; // 1f = full circle, 0f = empty
    private String centerText = "5";
    private String subText = "SEC";
    private float strokeWidthPx;

    public CircularCountdownView(Context context) {
        super(context);
        init(context);
    }

    public CircularCountdownView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public CircularCountdownView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        float density = context.getResources().getDisplayMetrics().density;
        strokeWidthPx = 8f * density;

        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(strokeWidthPx);
        trackPaint.setColor(0xFF2A2A2A);

        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeWidth(strokeWidthPx);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);
        progressPaint.setColor(Color.WHITE);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(56f * density);
        textPaint.setFakeBoldText(false);

        subTextPaint.setTextAlign(Paint.Align.CENTER);
        subTextPaint.setColor(0xFF999999);
        subTextPaint.setTextSize(11f * density);
        subTextPaint.setLetterSpacing(0.18f);
    }

    public void setDarkMode(boolean isDarkMode) {
        if (isDarkMode) {
            trackPaint.setColor(0xFF262626);
            progressPaint.setColor(Color.WHITE);
            textPaint.setColor(Color.WHITE);
            subTextPaint.setColor(0xFF8E8E8E);
        } else {
            trackPaint.setColor(0xFFE2E2E2);
            progressPaint.setColor(0xFF111111);
            textPaint.setColor(0xFF111111);
            subTextPaint.setColor(0xFF666666);
        }
        invalidate();
    }

    public void setProgress(float progress) {
        this.progress = Math.max(0f, Math.min(1f, progress));
        invalidate();
    }

    public void setCenterText(String text) {
        this.centerText = text != null ? text : "";
        invalidate();
    }

    public void setSubText(String subText) {
        this.subText = subText != null ? subText : "";
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float pad = strokeWidthPx / 2f + (4f * getResources().getDisplayMetrics().density);
        float size = Math.min(w, h);
        float left = (w - size) / 2f + pad;
        float top = (h - size) / 2f + pad;
        arcBounds.set(left, top, left + size - 2f * pad, top + size - 2f * pad);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;

        // Track ring
        canvas.drawOval(arcBounds, trackPaint);

        // Decreasing foreground arc starting at 12 o'clock (-90 deg)
        float sweep = 360f * progress;
        if (sweep > 0.5f) {
            canvas.drawArc(arcBounds, -90f, sweep, false, progressPaint);
        }

        // Countdown number centered vertically (nudged slightly up if subtext shown)
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float textCenterOffset = -(fm.ascent + fm.descent) / 2f;
        float numberY = subText.isEmpty() ? cy + textCenterOffset : cy + textCenterOffset - (6f * getResources().getDisplayMetrics().density);
        canvas.drawText(centerText, cx, numberY, textPaint);

        if (!subText.isEmpty()) {
            float subY = numberY + (22f * getResources().getDisplayMetrics().density);
            canvas.drawText(subText, cx, subY, subTextPaint);
        }
    }
}
