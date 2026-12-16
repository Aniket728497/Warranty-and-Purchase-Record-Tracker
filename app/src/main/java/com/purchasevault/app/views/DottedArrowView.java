package com.purchasevault.app.views;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.google.android.material.color.MaterialColors;
import com.purchasevault.app.R;

/**
 * Lightweight custom view drawing a hand-drawn-style dotted lavender arrow
 * with a subtle mid-way spiral, revealed top-to-bottom on each app bootup.
 */
public class DottedArrowView extends View {

    private static boolean hasAnimatedThisBoot = false;

    private final Paint shaftPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint headPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shaftPath = new Path();
    private final Path headPath = new Path();
    private final Path partialShaftPath = new Path();
    private final Path partialHeadPath = new Path();
    private final PathMeasure shaftMeasure = new PathMeasure();
    private final PathMeasure headMeasure = new PathMeasure();

    private float drawProgress = hasAnimatedThisBoot ? 1f : 0f;
    @Nullable
    private ValueAnimator drawAnimator;

    public DottedArrowView(Context context) {
        super(context);
        init(context);
    }

    public DottedArrowView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public DottedArrowView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(@NonNull Context context) {
        int primaryColor = MaterialColors.getColor(
                this,
                com.google.android.material.R.attr.colorPrimary,
                ContextCompat.getColor(context, R.color.pv_dark_primary)
        );

        float strokeWidth = dpToPx(2f);

        shaftPaint.setStyle(Paint.Style.STROKE);
        shaftPaint.setStrokeWidth(strokeWidth);
        shaftPaint.setStrokeCap(Paint.Cap.ROUND);
        shaftPaint.setStrokeJoin(Paint.Join.ROUND);
        shaftPaint.setColor(primaryColor);
        shaftPaint.setAlpha(210);
        shaftPaint.setPathEffect(new DashPathEffect(new float[]{dpToPx(4.5f), dpToPx(5.5f)}, 0f));

        headPaint.setStyle(Paint.Style.STROKE);
        headPaint.setStrokeWidth(strokeWidth);
        headPaint.setStrokeCap(Paint.Cap.ROUND);
        headPaint.setStrokeJoin(Paint.Join.ROUND);
        headPaint.setColor(primaryColor);
        headPaint.setAlpha(225);

        setClickable(false);
        setFocusable(false);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) {
            return;
        }

        float startX = w * 0.44f;
        float startY = h * 0.04f;
        float endX = w * 0.49f;
        float endY = h * 0.93f;

        shaftPath.reset();
        shaftPath.moveTo(startX, startY);

        // Pronounced rightward sweep into the mid-way spiral
        shaftPath.quadTo(w * 0.80f, h * 0.16f, w * 0.62f, h * 0.46f);

        // Subtle single hand-drawn loop/spiral midway
        shaftPath.cubicTo(
                w * 0.56f, h * 0.57f,
                w * 0.36f, h * 0.56f,
                w * 0.39f, h * 0.47f
        );
        shaftPath.cubicTo(
                w * 0.42f, h * 0.39f,
                w * 0.66f, h * 0.44f,
                w * 0.65f, h * 0.60f
        );

        // Sweeping curve down to just above the central '+' button
        shaftPath.quadTo(w * 0.64f, h * 0.78f, endX, endY);
        shaftMeasure.setPath(shaftPath, false);

        // Crisp arrowhead pointing toward the central '+' button
        float headLength = dpToPx(9.5f);
        headPath.reset();
        headPath.moveTo(endX - headLength * 0.72f, endY - headLength * 0.85f);
        headPath.lineTo(endX, endY);
        headPath.lineTo(endX + headLength * 0.92f, endY - headLength * 0.42f);
        headMeasure.setPath(headPath, false);
    }

    public void startBootAnimationIfNeeded() {
        if (hasAnimatedThisBoot) {
            drawProgress = 1f;
            invalidate();
            return;
        }
        hasAnimatedThisBoot = true;

        if (!ValueAnimator.areAnimatorsEnabled()) {
            drawProgress = 1f;
            invalidate();
            return;
        }

        if (drawAnimator != null) {
            drawAnimator.cancel();
        }
        drawProgress = 0f;
        drawAnimator = ValueAnimator.ofFloat(0f, 1f);
        drawAnimator.setDuration(1250);
        drawAnimator.setInterpolator(new DecelerateInterpolator());
        drawAnimator.addUpdateListener(anim -> {
            drawProgress = (float) anim.getAnimatedValue();
            invalidate();
        });
        drawAnimator.start();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (drawProgress <= 0f) {
            return;
        }

        float shaftFraction = Math.min(1f, drawProgress / 0.86f);
        partialShaftPath.reset();
        float shaftLength = shaftMeasure.getLength();
        if (shaftLength > 0f && shaftFraction > 0f) {
            shaftMeasure.getSegment(0f, shaftLength * shaftFraction, partialShaftPath, true);
            canvas.drawPath(partialShaftPath, shaftPaint);
        }

        if (drawProgress > 0.86f) {
            float headFraction = Math.min(1f, (drawProgress - 0.86f) / 0.14f);
            partialHeadPath.reset();
            float headLength = headMeasure.getLength();
            if (headLength > 0f) {
                headMeasure.getSegment(0f, headLength * headFraction, partialHeadPath, true);
                canvas.drawPath(partialHeadPath, headPaint);
            }
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (drawAnimator != null) {
            drawAnimator.cancel();
            drawAnimator = null;
        }
    }

    private float dpToPx(float dp) {
        return dp * getResources().getDisplayMetrics().density;
    }
}
