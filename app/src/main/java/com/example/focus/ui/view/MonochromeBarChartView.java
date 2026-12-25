package com.example.focus.ui.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

public class MonochromeBarChartView extends View {

    public interface OnBarSelectedListener {
        void onBarSelected(int index);
    }

    private final Paint totalPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint prodPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint emptyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint baseLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private long[] totalValues = new long[0];
    private long[] productiveValues = new long[0];
    private String[] labels = new String[0];
    private int selectedIndex = -1;
    private OnBarSelectedListener listener;

    private int colorPrimary = Color.WHITE;
    private int colorMuted = 0xFF555555;
    private int colorEmpty = 0xFF222222;
    private int colorLine = 0xFF2E2E2E;
    private int colorLabel = 0xFF999999;

    public MonochromeBarChartView(Context context) {
        super(context);
        init();
    }

    public MonochromeBarChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTextSize(sp(10));
        baseLinePaint.setStrokeWidth(dp(1));
        highlightPaint.setStyle(Paint.Style.STROKE);
        highlightPaint.setStrokeWidth(dp(1.5f));
    }

    public void setDarkMode(boolean isDarkMode) {
        if (isDarkMode) {
            colorPrimary = Color.WHITE;
            colorMuted = 0xFF5C5C5C;
            colorEmpty = 0xFF242424;
            colorLine = 0xFF2E2E2E;
            colorLabel = 0xFF999999;
        } else {
            colorPrimary = 0xFF111111;
            colorMuted = 0xFFB0B0B0;
            colorEmpty = 0xFFE8E8E8;
            colorLine = 0xFFDCDCDC;
            colorLabel = 0xFF666666;
        }
        prodPaint.setColor(colorPrimary);
        totalPaint.setColor(colorMuted);
        emptyPaint.setColor(colorEmpty);
        baseLinePaint.setColor(colorLine);
        labelPaint.setColor(colorLabel);
        highlightPaint.setColor(colorPrimary);
        invalidate();
    }

    public void setOnBarSelectedListener(OnBarSelectedListener listener) {
        this.listener = listener;
    }

    public void setData(long[] totalValues, long[] productiveValues, String[] labels, int selectedIndex) {
        this.totalValues = totalValues != null ? totalValues : new long[0];
        this.productiveValues = productiveValues != null ? productiveValues : new long[0];
        this.labels = labels != null ? labels : new String[0];
        this.selectedIndex = selectedIndex;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int count = totalValues.length;
        int w = getWidth();
        int h = getHeight();
        if (count == 0 || w <= 0 || h <= 0) return;

        float labelArea = dp(20);
        float topPad = dp(8);
        float bottomY = h - labelArea;
        float chartHeight = Math.max(dp(16), bottomY - topPad);

        canvas.drawLine(0f, bottomY, w, bottomY, baseLinePaint);

        long maxVal = 1L;
        for (long v : totalValues) {
            if (v > maxVal) maxVal = v;
        }

        float slotW = (float) w / count;
        float gap = count > 15 ? dp(1.5f) : dp(4f);
        float barW = Math.max(dp(2), slotW - gap);

        // Choose label stride so text never overlaps
        int labelStride = 1;
        if (count > 20) labelStride = 6;
        else if (count > 10) labelStride = 3;

        for (int i = 0; i < count; i++) {
            float left = i * slotW + (slotW - barW) / 2f;
            float right = left + barW;
            long total = Math.max(0L, totalValues[i]);
            long prod = i < productiveValues.length ? Math.max(0L, Math.min(total, productiveValues[i])) : 0L;

            if (total <= 0L) {
                canvas.drawRect(left, bottomY - dp(2), right, bottomY, emptyPaint);
            } else {
                float totalH = Math.max(dp(4), (total * chartHeight) / maxVal);
                float totalTop = bottomY - totalH;
                canvas.drawRect(left, totalTop, right, bottomY, totalPaint);

                if (prod > 0L) {
                    float prodH = Math.max(dp(2), (prod * totalH) / total);
                    canvas.drawRect(left, bottomY - prodH, right, bottomY, prodPaint);
                }

                if (i == selectedIndex) {
                    canvas.drawRect(left - dp(1), totalTop - dp(1), right + dp(1), bottomY, highlightPaint);
                }
            }

            if (i < labels.length && labels[i] != null && (i % labelStride == 0 || i == count - 1)) {
                labelPaint.setColor(i == selectedIndex ? colorPrimary : colorLabel);
                canvas.drawText(labels[i], left + barW / 2f, h - dp(4), labelPaint);
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int count = totalValues.length;
        if (count == 0 || getWidth() <= 0) return super.onTouchEvent(event);

        int action = event.getAction();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            int idx = (int) ((event.getX() / getWidth()) * count);
            idx = Math.max(0, Math.min(count - 1, idx));
            if (idx != selectedIndex) {
                selectedIndex = idx;
                invalidate();
                if (listener != null) {
                    listener.onBarSelected(idx);
                }
            }
            return true;
        }
        return super.onTouchEvent(event);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private float sp(float v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }
}
