package com.example.focus.ui.view;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

import androidx.annotation.Nullable;

import com.example.focus.engine.BrainRotModel;

/**
 * Compact pseudo-3D sculpted anatomical brain model rendered directly on Canvas.
 * Features directional specular lighting, dual hemisphere lobes, embossed gyri/sulci folds,
 * progressive color & decay/crack degradation mapped to BrainRotModel.rotProgress,
 * and the current watched Shorts/Reels count displayed cleanly inside the brain.
 */
public class Brain3DView extends View {

    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lobePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sulcusDarkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sulcusLightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rotSpotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fissurePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint crackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint countPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path leftLobe = new Path();
    private final Path rightLobe = new Path();
    private final Path cerebellumPath = new Path();
    private final Path[] leftSulci = new Path[4];
    private final Path[] rightSulci = new Path[4];
    private final Path[] crackPaths = new Path[3];
    private final RectF countBadgeRect = new RectF();

    private int clipCount = 0;
    private float rotProgress = 0f;
    private boolean isDarkMode = true;
    private float breathPhase = 0f;
    private ValueAnimator pulseAnimator;

    // Normalized rot spot positions inside [-1, 1] x [-1, 1] brain space
    private static final float[][] ROT_SPOTS = {
            {-0.46f, -0.32f, 0.22f, 0.18f},
            { 0.42f, -0.25f, 0.20f, 0.30f},
            {-0.38f,  0.34f, 0.24f, 0.42f},
            { 0.48f,  0.22f, 0.23f, 0.54f},
            {-0.60f,  0.02f, 0.19f, 0.64f},
            { 0.26f, -0.52f, 0.18f, 0.72f},
            {-0.22f, -0.54f, 0.16f, 0.80f},
            { 0.56f, -0.02f, 0.20f, 0.88f}
    };

    public Brain3DView(Context context) {
        super(context);
        init();
    }

    public Brain3DView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public Brain3DView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        for (int i = 0; i < leftSulci.length; i++) {
            leftSulci[i] = new Path();
            rightSulci[i] = new Path();
        }
        for (int i = 0; i < crackPaths.length; i++) {
            crackPaths[i] = new Path();
        }

        lobePaint.setStyle(Paint.Style.FILL);

        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeJoin(Paint.Join.ROUND);

        sulcusDarkPaint.setStyle(Paint.Style.STROKE);
        sulcusDarkPaint.setStrokeCap(Paint.Cap.ROUND);

        sulcusLightPaint.setStyle(Paint.Style.STROKE);
        sulcusLightPaint.setStrokeCap(Paint.Cap.ROUND);

        fissurePaint.setStyle(Paint.Style.STROKE);
        fissurePaint.setStrokeCap(Paint.Cap.ROUND);

        crackPaint.setStyle(Paint.Style.STROKE);
        crackPaint.setStrokeCap(Paint.Cap.ROUND);
        crackPaint.setStrokeJoin(Paint.Join.ROUND);

        countPaint.setTextAlign(Paint.Align.CENTER);
        countPaint.setFakeBoldText(true);
    }

    public void setDarkMode(boolean darkMode) {
        this.isDarkMode = darkMode;
        invalidate();
    }

    public void setClipCount(int count) {
        this.clipCount = Math.max(0, count);
        BrainRotModel.BrainRotState state = BrainRotModel.evaluate(this.clipCount);
        this.rotProgress = state.rotProgress;
        invalidate();
    }

    public void setAnimatePulse(boolean animate) {
        if (animate) {
            if (pulseAnimator == null) {
                pulseAnimator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2.0));
                pulseAnimator.setDuration(3600L);
                pulseAnimator.setRepeatCount(ValueAnimator.INFINITE);
                pulseAnimator.setInterpolator(new LinearInterpolator());
                pulseAnimator.addUpdateListener(anim -> {
                    breathPhase = (float) anim.getAnimatedValue();
                    invalidate();
                });
            }
            if (!pulseAnimator.isRunning()) {
                pulseAnimator.start();
            }
        } else if (pulseAnimator != null) {
            pulseAnimator.cancel();
            breathPhase = 0f;
            invalidate();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        setAnimatePulse(true);
    }

    @Override
    protected void onDetachedFromWindow() {
        setAnimatePulse(false);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        float minDim = Math.min(w, h);
        float cx = w / 2f;
        float cy = h / 2f;
        float r = minDim * 0.40f;

        // Subtle organic 3D float/breath (dims and shrinks slightly as rot increases)
        float breathScale = 1f + (float) Math.sin(breathPhase) * (0.022f * (1f - rotProgress * 0.4f));
        float rotShrink = 1f - rotProgress * 0.08f;
        float scale = breathScale * rotShrink;

        buildGeometry(cx, cy, r);

        // Soft 3D grounded ambient shadow below the brain
        int shadowColor = Color.argb(
                Math.round((isDarkMode ? 120 : 55) * (0.85f + 0.15f * rotProgress)),
                rotProgress > 0.65f ? 32 : 0,
                rotProgress > 0.65f ? 28 : 0,
                rotProgress > 0.65f ? 10 : 0
        );
        shadowPaint.setShader(new RadialGradient(
                cx, cy + r * 0.92f, r * 0.85f,
                new int[]{shadowColor, Color.TRANSPARENT},
                new float[]{0f, 1f},
                Shader.TileMode.CLAMP
        ));
        canvas.drawOval(cx - r * 0.95f, cy + r * 0.65f, cx + r * 0.95f, cy + r * 1.15f, shadowPaint);

        // Slight color-palette morphing from healthy 3D pink/coral -> mauve -> bruised olive -> necrotic brown-green
        int highlightColor = interpolateStages(rotProgress,
                0xFFFFD8DE, 0xFFE6C2C7, 0xFFC0AEB0, 0xFF919468, 0xFF5D6040);
        int midColor = interpolateStages(rotProgress,
                0xFFE996A8, 0xFFC78494, 0xFF8B737D, 0xFF606244, 0xFF3A3C26);
        int deepShadowColor = interpolateStages(rotProgress,
                0xFF9F4961, 0xFF7A4557, 0xFF4F3E48, 0xFF343523, 0xFF1B1C11);
        int rimColor = interpolateStages(rotProgress,
                0xFFFFECF0, 0xFFD9B2B9, 0xFFA29299, 0xFF747855, 0xFF494B31);
        int sulcusShadow = interpolateStages(rotProgress,
                0x887A2A42, 0x995B2B3B, 0xAA34242E, 0xBB1E1F13, 0xDD0D0D08);
        int sulcusSpec = interpolateStages(rotProgress,
                0x66FFFFFF, 0x44FFF0F2, 0x30E0D0D6, 0x20B4B988, 0x16808458);

        canvas.save();
        canvas.scale(scale, scale, cx, cy);

        // Subtle animated specular light shift to sell the 3D volume
        float lightShiftX = (float) Math.cos(breathPhase) * r * 0.08f;
        float lightShiftY = (float) Math.sin(breathPhase) * r * 0.06f;

        // Cerebellum base lobe (adds unmistakable 3D depth underneath)
        RadialGradient cereShader = new RadialGradient(
                cx - r * 0.12f, cy + r * 0.62f, r * 0.65f,
                new int[]{darken(midColor, 0.85f), darken(deepShadowColor, 0.78f)},
                new float[]{0f, 1f},
                Shader.TileMode.CLAMP
        );
        lobePaint.setShader(cereShader);
        canvas.drawPath(cerebellumPath, lobePaint);

        // Left hemisphere 3D shaded volume
        RadialGradient leftShader = new RadialGradient(
                cx - r * 0.48f + lightShiftX, cy - r * 0.42f + lightShiftY, r * 1.25f,
                new int[]{highlightColor, midColor, deepShadowColor},
                new float[]{0f, 0.48f, 1f},
                Shader.TileMode.CLAMP
        );
        lobePaint.setShader(leftShader);
        canvas.drawPath(leftLobe, lobePaint);

        // Right hemisphere 3D shaded volume
        RadialGradient rightShader = new RadialGradient(
                cx + r * 0.24f + lightShiftX, cy - r * 0.36f + lightShiftY, r * 1.20f,
                new int[]{highlightColor, midColor, deepShadowColor},
                new float[]{0f, 0.45f, 1f},
                Shader.TileMode.CLAMP
        );
        lobePaint.setShader(rightShader);
        canvas.drawPath(rightLobe, lobePaint);

        // Embossed 3D cortical folds (gyri/sulci: shadow + adjacent specular ridge)
        float foldStroke = Math.max(1.4f, minDim * 0.028f);
        sulcusDarkPaint.setColor(sulcusShadow);
        sulcusDarkPaint.setStrokeWidth(foldStroke);
        sulcusLightPaint.setColor(sulcusSpec);
        sulcusLightPaint.setStrokeWidth(foldStroke * 0.65f);

        for (int i = 0; i < leftSulci.length; i++) {
            canvas.save();
            canvas.translate(0f, foldStroke * 0.45f);
            canvas.drawPath(leftSulci[i], sulcusLightPaint);
            canvas.drawPath(rightSulci[i], sulcusLightPaint);
            canvas.restore();
            canvas.drawPath(leftSulci[i], sulcusDarkPaint);
            canvas.drawPath(rightSulci[i], sulcusDarkPaint);
        }

        // Progressive decay/rot blotches appearing organically as rotProgress rises
        if (rotProgress > 0.16f) {
            for (float[] spot : ROT_SPOTS) {
                if (rotProgress <= spot[3]) continue;
                float intensity = Math.min(1f, (rotProgress - spot[3]) / 0.25f);
                float sx = cx + spot[0] * r;
                float sy = cy + spot[1] * r;
                float sr = spot[2] * r * (0.75f + 0.35f * intensity);
                int coreColor = Color.argb(Math.round(165f * intensity), 36, 40, 20);
                rotSpotPaint.setShader(new RadialGradient(
                        sx, sy, sr,
                        new int[]{coreColor, Color.TRANSPARENT},
                        new float[]{0f, 1f},
                        Shader.TileMode.CLAMP
                ));
                canvas.drawCircle(sx, sy, sr, rotSpotPaint);
            }
        }

        // Subtle dark stress cracks in late stages (Strained -> Rotten)
        if (rotProgress > 0.50f) {
            float crackAlpha = Math.min(1f, (rotProgress - 0.50f) / 0.40f);
            crackPaint.setColor(Color.argb(Math.round(210 * crackAlpha), 18, 20, 10));
            crackPaint.setStrokeWidth(Math.max(1f, minDim * 0.018f));
            for (Path cp : crackPaths) {
                canvas.drawPath(cp, crackPaint);
            }
        }

        // Central longitudinal fissure (recessed line between left and right hemispheres)
        fissurePaint.setColor(darken(deepShadowColor, 0.65f));
        fissurePaint.setStrokeWidth(Math.max(1.5f, minDim * 0.030f));
        canvas.drawLine(cx, cy - r * 0.80f, cx, cy + r * 0.72f, fissurePaint);

        // Crisp 3D rim light outline around both lobes
        rimPaint.setColor(Color.argb(isDarkMode ? 120 : 90,
                Color.red(rimColor), Color.green(rimColor), Color.blue(rimColor)));
        rimPaint.setStrokeWidth(Math.max(1f, minDim * 0.018f));
        canvas.drawPath(leftLobe, rimPaint);
        canvas.drawPath(rightLobe, rimPaint);

        // Specular 3D gloss highlights on top-left curve of each hemisphere
        Paint glossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        glossPaint.setColor(Color.argb(Math.round(135f * (1f - rotProgress * 0.78f)), 255, 255, 255));
        canvas.drawOval(cx - r * 0.62f, cy - r * 0.66f, cx - r * 0.24f, cy - r * 0.44f, glossPaint);
        glossPaint.setColor(Color.argb(Math.round(95f * (1f - rotProgress * 0.78f)), 255, 255, 255));
        canvas.drawOval(cx + r * 0.14f, cy - r * 0.62f, cx + r * 0.44f, cy - r * 0.44f, glossPaint);

        // Crisp high-contrast count badge centered RIGHT INSIDE the 3D brain
        String text = clipCount > 999 ? "999+" : String.valueOf(clipCount);
        float textSize = text.length() >= 4 ? minDim * 0.20f
                : text.length() == 3 ? minDim * 0.24f
                : minDim * 0.29f;
        countPaint.setTextSize(textSize);

        float textWidth = countPaint.measureText(text);
        float badgePadX = minDim * 0.075f;
        float badgeH = textSize * 1.22f;
        float badgeW = Math.max(badgeH, textWidth + badgePadX * 2f);
        countBadgeRect.set(cx - badgeW / 2f, cy - badgeH / 2f, cx + badgeW / 2f, cy + badgeH / 2f);

        badgePaint.setColor(Color.argb(190, 10, 10, 10));
        canvas.drawRoundRect(countBadgeRect, badgeH / 2f, badgeH / 2f, badgePaint);
        badgePaint.setStyle(Paint.Style.STROKE);
        badgePaint.setStrokeWidth(Math.max(1f, minDim * 0.014f));
        badgePaint.setColor(Color.argb(130, 255, 255, 255));
        canvas.drawRoundRect(countBadgeRect, badgeH / 2f, badgeH / 2f, badgePaint);
        badgePaint.setStyle(Paint.Style.FILL);

        countPaint.setColor(rotProgress >= 0.90f ? 0xFFE6E3A6 : Color.WHITE);
        Paint.FontMetrics fm = countPaint.getFontMetrics();
        float textY = cy - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(text, cx, textY, countPaint);

        canvas.restore();
    }

    private void buildGeometry(float cx, float cy, float r) {
        // Left cerebral hemisphere (scalloped organic lobes)
        leftLobe.reset();
        leftLobe.moveTo(cx, cy - r * 0.78f);
        leftLobe.cubicTo(cx - r * 0.24f, cy - r * 0.98f, cx - r * 0.70f, cy - r * 0.88f, cx - r * 0.74f, cy - r * 0.46f);
        leftLobe.cubicTo(cx - r * 1.04f, cy - r * 0.36f, cx - r * 1.08f, cy + r * 0.14f, cx - r * 0.84f, cy + r * 0.32f);
        leftLobe.cubicTo(cx - r * 0.92f, cy + r * 0.68f, cx - r * 0.56f, cy + r * 0.86f, cx - r * 0.22f, cy + r * 0.74f);
        leftLobe.cubicTo(cx - r * 0.08f, cy + r * 0.78f, cx, cy + r * 0.72f, cx, cy + r * 0.64f);
        leftLobe.close();

        // Right cerebral hemisphere (mirrored organically)
        rightLobe.reset();
        rightLobe.moveTo(cx, cy - r * 0.78f);
        rightLobe.cubicTo(cx + r * 0.24f, cy - r * 0.98f, cx + r * 0.70f, cy - r * 0.88f, cx + r * 0.74f, cy - r * 0.46f);
        rightLobe.cubicTo(cx + r * 1.04f, cy - r * 0.36f, cx + r * 1.08f, cy + r * 0.14f, cx + r * 0.84f, cy + r * 0.32f);
        rightLobe.cubicTo(cx + r * 0.92f, cy + r * 0.68f, cx + r * 0.56f, cy + r * 0.86f, cx + r * 0.22f, cy + r * 0.74f);
        rightLobe.cubicTo(cx + r * 0.08f, cy + r * 0.78f, cx, cy + r * 0.72f, cx, cy + r * 0.64f);
        rightLobe.close();

        // Cerebellum nestled under posterior base
        cerebellumPath.reset();
        cerebellumPath.moveTo(cx - r * 0.48f, cy + r * 0.56f);
        cerebellumPath.cubicTo(cx - r * 0.44f, cy + r * 0.96f, cx + r * 0.44f, cy + r * 0.96f, cx + r * 0.48f, cy + r * 0.56f);
        cerebellumPath.close();

        // Left sulci curves
        leftSulci[0].reset();
        leftSulci[0].moveTo(cx - r * 0.20f, cy - r * 0.60f);
        leftSulci[0].cubicTo(cx - r * 0.46f, cy - r * 0.68f, cx - r * 0.66f, cy - r * 0.42f, cx - r * 0.48f, cy - r * 0.26f);

        leftSulci[1].reset();
        leftSulci[1].moveTo(cx - r * 0.72f, cy - r * 0.14f);
        leftSulci[1].cubicTo(cx - r * 0.84f, cy + r * 0.08f, cx - r * 0.62f, cy + r * 0.22f, cx - r * 0.46f, cy + r * 0.08f);

        leftSulci[2].reset();
        leftSulci[2].moveTo(cx - r * 0.18f, cy + r * 0.22f);
        leftSulci[2].cubicTo(cx - r * 0.36f, cy + r * 0.42f, cx - r * 0.68f, cy + r * 0.34f, cx - r * 0.62f, cy + r * 0.58f);

        leftSulci[3].reset();
        leftSulci[3].moveTo(cx - r * 0.22f, cy - r * 0.30f);
        leftSulci[3].quadTo(cx - r * 0.38f, cy - r * 0.10f, cx - r * 0.18f, cy + r * 0.06f);

        // Right sulci curves
        rightSulci[0].reset();
        rightSulci[0].moveTo(cx + r * 0.20f, cy - r * 0.60f);
        rightSulci[0].cubicTo(cx + r * 0.46f, cy - r * 0.68f, cx + r * 0.66f, cy - r * 0.42f, cx + r * 0.48f, cy - r * 0.26f);

        rightSulci[1].reset();
        rightSulci[1].moveTo(cx + r * 0.72f, cy - r * 0.14f);
        rightSulci[1].cubicTo(cx + r * 0.84f, cy + r * 0.08f, cx + r * 0.62f, cy + r * 0.22f, cx + r * 0.46f, cy + r * 0.08f);

        rightSulci[2].reset();
        rightSulci[2].moveTo(cx + r * 0.18f, cy + r * 0.22f);
        rightSulci[2].cubicTo(cx + r * 0.36f, cy + r * 0.42f, cx + r * 0.68f, cy + r * 0.34f, cx + r * 0.62f, cy + r * 0.58f);

        rightSulci[3].reset();
        rightSulci[3].moveTo(cx + r * 0.22f, cy - r * 0.30f);
        rightSulci[3].quadTo(cx + r * 0.38f, cy - r * 0.10f, cx + r * 0.18f, cy + r * 0.06f);

        // Late-stage cracks
        crackPaths[0].reset();
        crackPaths[0].moveTo(cx - r * 0.52f, cy - r * 0.48f);
        crackPaths[0].lineTo(cx - r * 0.40f, cy - r * 0.30f);
        crackPaths[0].lineTo(cx - r * 0.50f, cy - r * 0.14f);

        crackPaths[1].reset();
        crackPaths[1].moveTo(cx + r * 0.44f, cy - r * 0.40f);
        crackPaths[1].lineTo(cx + r * 0.34f, cy - r * 0.22f);
        crackPaths[1].lineTo(cx + r * 0.48f, cy - r * 0.04f);

        crackPaths[2].reset();
        crackPaths[2].moveTo(cx + r * 0.28f, cy + r * 0.36f);
        crackPaths[2].lineTo(cx + r * 0.42f, cy + r * 0.46f);
        crackPaths[2].lineTo(cx + r * 0.36f, cy + r * 0.62f);
    }

    private static int interpolateStages(float t, int c0, int c1, int c2, int c3, int c4) {
        float clamped = Math.max(0f, Math.min(1f, t));
        if (clamped < 0.25f) return blendColor(c0, c1, clamped / 0.25f);
        if (clamped < 0.50f) return blendColor(c1, c2, (clamped - 0.25f) / 0.25f);
        if (clamped < 0.75f) return blendColor(c2, c3, (clamped - 0.50f) / 0.25f);
        return blendColor(c3, c4, (clamped - 0.75f) / 0.25f);
    }

    private static int blendColor(int from, int to, float ratio) {
        float inv = 1f - ratio;
        int a = Math.round(Color.alpha(from) * inv + Color.alpha(to) * ratio);
        int red = Math.round(Color.red(from) * inv + Color.red(to) * ratio);
        int g = Math.round(Color.green(from) * inv + Color.green(to) * ratio);
        int b = Math.round(Color.blue(from) * inv + Color.blue(to) * ratio);
        return Color.argb(a, red, g, b);
    }

    private static int darken(int color, float factor) {
        int a = Color.alpha(color);
        int red = Math.round(Color.red(color) * factor);
        int g = Math.round(Color.green(color) * factor);
        int b = Math.round(Color.blue(color) * factor);
        return Color.argb(a, red, g, b);
    }
}
