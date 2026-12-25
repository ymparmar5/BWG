package com.example.focus.ui.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

public class MonochromePieChartView extends View {

    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sepPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centerValuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centerSubPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();

    private long productiveMs = 0L;
    private long otherMs = 0L;
    private long distractingMs = 0L;
    private String centerValue = "0m";
    private String centerSub = "0% prod";

    private int colorBg = Color.BLACK;
    private int colorProductive = Color.WHITE;
    private int colorOther = 0xFF8C8C8C;
    private int colorDistracting = 0xFF3A3A3A;
    private int colorEmptyRing = 0xFF242424;

    public MonochromePieChartView(Context context) {
        super(context);
        init();
    }

    public MonochromePieChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        arcPaint.setStyle(Paint.Style.STROKE);
        sepPaint.setStyle(Paint.Style.STROKE);
        sepPaint.setStrokeWidth(dp(2));

        centerValuePaint.setTextAlign(Paint.Align.CENTER);
        centerValuePaint.setTextSize(sp(18));
        centerValuePaint.setFakeBoldText(true);

        centerSubPaint.setTextAlign(Paint.Align.CENTER);
        centerSubPaint.setTextSize(sp(11));
    }

    public void setDarkMode(boolean isDarkMode) {
        if (isDarkMode) {
            colorBg = Color.BLACK;
            colorProductive = Color.WHITE;
            colorOther = 0xFF8A8A8A;
            colorDistracting = 0xFF3A3A3A;
            colorEmptyRing = 0xFF262626;
        } else {
            colorBg = Color.WHITE;
            colorProductive = 0xFF111111;
            colorOther = 0xFF888888;
            colorDistracting = 0xFFCFCFCF;
            colorEmptyRing = 0xFFE6E6E6;
        }
        sepPaint.setColor(colorBg);
        centerValuePaint.setColor(colorProductive);
        centerSubPaint.setColor(colorOther);
        invalidate();
    }

    public void setData(long productiveMs, long otherMs, long distractingMs, String totalLabel, int productivePct) {
        this.productiveMs = Math.max(0L, productiveMs);
        this.otherMs = Math.max(0L, otherMs);
        this.distractingMs = Math.max(0L, distractingMs);
        this.centerValue = totalLabel != null ? totalLabel : "0m";
        this.centerSub = productivePct + "% productive";
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int w = getWidth();
        int h = getHeight();
        int size = Math.min(w, h);
        if (size <= 0) return;

        float stroke = size * 0.16f;
        arcPaint.setStrokeWidth(stroke);

        float pad = stroke / 2f + dp(4);
        float cx = w / 2f;
        float cy = h / 2f;
        float radius = (size / 2f) - pad;
        oval.set(cx - radius, cy - radius, cx + radius, cy + radius);

        long total = productiveMs + otherMs + distractingMs;
        if (total <= 0L) {
            arcPaint.setColor(colorEmptyRing);
            canvas.drawArc(oval, 0f, 360f, false, arcPaint);
        } else {
            float startAngle = -90f;
            float prodSweep = (productiveMs * 360f) / total;
            float otherSweep = (otherMs * 360f) / total;
            float distSweep = Math.max(0f, 360f - prodSweep - otherSweep);

            if (prodSweep > 0f) {
                arcPaint.setColor(colorProductive);
                canvas.drawArc(oval, startAngle, prodSweep, false, arcPaint);
                startAngle += prodSweep;
            }
            if (otherSweep > 0f) {
                arcPaint.setColor(colorOther);
                canvas.drawArc(oval, startAngle, otherSweep, false, arcPaint);
                startAngle += otherSweep;
            }
            if (distSweep > 0f) {
                arcPaint.setColor(colorDistracting);
                canvas.drawArc(oval, startAngle, distSweep, false, arcPaint);
            }

            // Crisp background divider lines between active slices
            int nonZeroSlices = (productiveMs > 0L ? 1 : 0) + (otherMs > 0L ? 1 : 0) + (distractingMs > 0L ? 1 : 0);
            if (nonZeroSlices > 1) {
                float angle = -90f;
                drawDivider(canvas, cx, cy, radius - stroke / 2f, radius + stroke / 2f, angle);
                if (prodSweep > 0f) {
                    angle += prodSweep;
                    drawDivider(canvas, cx, cy, radius - stroke / 2f, radius + stroke / 2f, angle);
                }
                if (otherSweep > 0f) {
                    angle += otherSweep;
                    drawDivider(canvas, cx, cy, radius - stroke / 2f, radius + stroke / 2f, angle);
                }
            }
        }

        // Center text
        float valueBaseline = cy + dp(2);
        canvas.drawText(centerValue, cx, valueBaseline, centerValuePaint);
        canvas.drawText(centerSub, cx, valueBaseline + dp(16), centerSubPaint);
    }

    private void drawDivider(Canvas canvas, float cx, float cy, float innerR, float outerR, float angleDeg) {
        double rad = Math.toRadians(angleDeg);
        float cos = (float) Math.cos(rad);
        float sin = (float) Math.sin(rad);
        canvas.drawLine(cx + cos * innerR, cy + sin * innerR, cx + cos * outerR, cy + sin * outerR, sepPaint);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private float sp(float v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }
}
