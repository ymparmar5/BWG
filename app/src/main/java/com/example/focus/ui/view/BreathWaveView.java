package com.example.focus.ui.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import com.example.focus.engine.BreathingEngine;
import com.example.focus.model.BreathingProtocol;

/**
 * Monochrome animated breathing wave visualizer.
 * Draws a continuous breath curve scrolling smoothly around a centered indicator dot that glides
 * vertically UP on inhale, holds along the plateau, and drifts DOWN on exhale.
 */
public class BreathWaveView extends View {

    private final Paint guidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wavePastPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint waveFuturePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stemPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path fullPath = new Path();
    private final Path pastPath = new Path();
    private final Path fillPath = new Path();

    private BreathingProtocol protocol;
    private long elapsedMs = 0L;
    private boolean isRunning = false;
    private int colorPrimary = 0xFFFFFFFF;
    private int colorSecondary = 0x99FFFFFF;
    private int colorGuide = 0x33FFFFFF;
    private int lastHeight = -1;

    public BreathWaveView(Context context) {
        super(context);
        init();
    }

    public BreathWaveView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        guidePaint.setStyle(Paint.Style.STROKE);
        guidePaint.setStrokeWidth(dp(1));

        waveFuturePaint.setStyle(Paint.Style.STROKE);
        waveFuturePaint.setStrokeWidth(dp(2));
        waveFuturePaint.setStrokeCap(Paint.Cap.ROUND);
        waveFuturePaint.setStrokeJoin(Paint.Join.ROUND);

        wavePastPaint.setStyle(Paint.Style.STROKE);
        wavePastPaint.setStrokeWidth(dp(3.2f));
        wavePastPaint.setStrokeCap(Paint.Cap.ROUND);
        wavePastPaint.setStrokeJoin(Paint.Join.ROUND);

        stemPaint.setStyle(Paint.Style.STROKE);
        stemPaint.setStrokeWidth(dp(1.2f));

        haloPaint.setStyle(Paint.Style.FILL);
        dotPaint.setStyle(Paint.Style.FILL);
        fillPaint.setStyle(Paint.Style.FILL);

        applyColors();
    }

    public void setColors(int primary, int secondary, int divider) {
        this.colorPrimary = primary;
        this.colorSecondary = secondary;
        this.colorGuide = divider;
        lastHeight = -1;
        applyColors();
        invalidate();
    }

    private void applyColors() {
        guidePaint.setColor(colorGuide);
        wavePastPaint.setColor(colorPrimary);
        waveFuturePaint.setColor(withAlpha(colorSecondary, 110));
        stemPaint.setColor(withAlpha(colorPrimary, 90));
        haloPaint.setColor(withAlpha(colorPrimary, 38));
        dotPaint.setColor(colorPrimary);
    }

    public void setProtocol(BreathingProtocol protocol) {
        this.protocol = protocol;
        invalidate();
    }

    public void setState(long elapsedMs, boolean isRunning) {
        this.elapsedMs = Math.max(0L, elapsedMs);
        this.isRunning = isRunning;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        BreathingProtocol active = protocol != null ? protocol : BreathingEngine.getAllProtocols().get(0);

        float padV = dp(26);
        float topY = padV;
        float bottomY = h - padV;
        float ampH = Math.max(dp(40), bottomY - topY);
        float centerX = w * 0.42f;

        if (lastHeight != h) {
            lastHeight = h;
            fillPaint.setShader(new LinearGradient(
                    0f, topY, 0f, bottomY,
                    withAlpha(colorPrimary, 34),
                    withAlpha(colorPrimary, 0),
                    Shader.TileMode.CLAMP
            ));
        }

        // Subtle horizontal top/bottom breath boundary guides
        canvas.drawLine(0f, topY, w, topY, guidePaint);
        canvas.drawLine(0f, bottomY, w, bottomY, guidePaint);

        // Show ~1.1 cycles across the canvas width centered on current elapsedMs
        long spanMs = Math.max(active.cycleDurationMs, 9000L);
        int samples = 96;
        fullPath.reset();
        pastPath.reset();
        fillPath.reset();

        float currentLevel = BreathingEngine.sampleLevel(active, elapsedMs);
        float currentY = bottomY - currentLevel * ampH;

        for (int i = 0; i <= samples; i++) {
            float frac = i / (float) samples;
            float x = frac * w;
            float offsetFrac = (x - centerX) / w;
            long sampleTime = elapsedMs + Math.round(offsetFrac * spanMs);
            float level = BreathingEngine.sampleLevel(active, sampleTime);
            float y = bottomY - level * ampH;

            if (i == 0) {
                fullPath.moveTo(x, y);
                pastPath.moveTo(x, y);
                fillPath.moveTo(x, bottomY);
                fillPath.lineTo(x, y);
            } else {
                fullPath.lineTo(x, y);
                if (x <= centerX) {
                    pastPath.lineTo(x, y);
                    fillPath.lineTo(x, y);
                }
            }
        }
        pastPath.lineTo(centerX, currentY);
        fillPath.lineTo(centerX, currentY);
        fillPath.lineTo(centerX, bottomY);
        fillPath.close();

        // Soft shaded trail under completed breath wave
        canvas.drawPath(fillPath, fillPaint);
        // Upcoming path (subtle)
        canvas.drawPath(fullPath, waveFuturePaint);
        // Active / trailing wave line (crisp primary monochrome)
        canvas.drawPath(pastPath, wavePastPaint);

        // Vertical guide stem moving with the breath dot
        canvas.drawLine(centerX, bottomY, centerX, currentY, stemPaint);

        // Pulsing monochrome halo + crisp leading dot
        float haloRadius = isRunning ? dp(14) + currentLevel * dp(10) : dp(13);
        canvas.drawCircle(centerX, currentY, haloRadius, haloPaint);
        canvas.drawCircle(centerX, currentY, dp(6.5f), dotPaint);
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((Math.max(0, Math.min(255, alpha))) << 24);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
