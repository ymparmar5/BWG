package com.example.focus.ui.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.focus.R;

/**
 * Smooth monochrome circular decreasing countdown ring.
 * Starts at a full 360-degree ring (progress = 1.0f) and decreases to 0.0f.
 * All colors and dimensions come from theme tokens and dimens.xml.
 */
public class CircularCountdownView extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcBounds = new RectF();

    private float progress = 1f;
    private String centerText = "5";
    private String subText = "SEC";
    private float strokeWidthPx;
    private float ringPaddingPx;
    private float textOffsetYPx;
    private float subTextGapPx;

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
        strokeWidthPx = getResources().getDimension(R.dimen.progress_ring_stroke);
        ringPaddingPx = getResources().getDimension(R.dimen.progress_ring_padding);
        textOffsetYPx = getResources().getDimension(R.dimen.progress_ring_text_offset_y);
        subTextGapPx = getResources().getDimension(R.dimen.progress_ring_subtext_gap);

        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(strokeWidthPx);
        trackPaint.setColor(resolveThemeColor(context, R.attr.focusRingTrackColor, R.color.ring_track_dark));

        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeWidth(strokeWidthPx);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);
        progressPaint.setColor(resolveThemeColor(context, R.attr.focusRingProgressColor, R.color.ring_progress_dark));

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(resolveThemeColor(context, android.R.attr.textColorPrimary, R.color.theme_text_dark));
        textPaint.setTextSize(getResources().getDimension(R.dimen.progress_ring_text_size));
        textPaint.setFakeBoldText(false);

        subTextPaint.setTextAlign(Paint.Align.CENTER);
        subTextPaint.setColor(resolveThemeColor(context, android.R.attr.textColorSecondary, R.color.theme_subtext_dark));
        subTextPaint.setTextSize(getResources().getDimension(R.dimen.progress_ring_subtext_size));
        subTextPaint.setLetterSpacing(0.18f);
    }

    public void setDarkMode(boolean isDarkMode) {
        Context context = getContext();
        trackPaint.setColor(ContextCompat.getColor(
                context,
                isDarkMode ? R.color.ring_track_dark : R.color.ring_track_light
        ));
        progressPaint.setColor(ContextCompat.getColor(
                context,
                isDarkMode ? R.color.ring_progress_dark : R.color.ring_progress_light
        ));
        textPaint.setColor(ContextCompat.getColor(
                context,
                isDarkMode ? R.color.theme_text_dark : R.color.theme_text_light
        ));
        subTextPaint.setColor(ContextCompat.getColor(
                context,
                isDarkMode ? R.color.theme_subtext_dark : R.color.theme_subtext_light
        ));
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
        float pad = strokeWidthPx / 2f + ringPaddingPx;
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

        canvas.drawOval(arcBounds, trackPaint);

        float sweep = 360f * progress;
        if (sweep > 0.5f) {
            canvas.drawArc(arcBounds, -90f, sweep, false, progressPaint);
        }

        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float textCenterOffset = -(fm.ascent + fm.descent) / 2f;
        float numberY = subText.isEmpty() ? cy + textCenterOffset : cy + textCenterOffset - textOffsetYPx;
        canvas.drawText(centerText, cx, numberY, textPaint);

        if (!subText.isEmpty()) {
            float subY = numberY + subTextGapPx;
            canvas.drawText(subText, cx, subY, subTextPaint);
        }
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
}
