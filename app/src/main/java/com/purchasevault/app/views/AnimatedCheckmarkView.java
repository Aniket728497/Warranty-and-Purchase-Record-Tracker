package com.purchasevault.app.views;

import android.animation.AnimatorSet;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.purchasevault.app.R;

/**
 * Custom lightweight view that animates a muted mint circular background scaling in,
 * followed by a progressively drawn checkmark and a subtle settling animation.
 */
public class AnimatedCheckmarkView extends View {

    private final Paint circlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint checkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path fullCheckPath = new Path();
    private final Path partialCheckPath = new Path();
    private final PathMeasure pathMeasure = new PathMeasure();

    private float circleScale = 0f;
    private float circleAlpha = 0f;
    private float checkProgress = 0f;
    private boolean hasStarted = false;
    @Nullable
    private AnimatorSet activeAnimatorSet;

    public AnimatedCheckmarkView(Context context) {
        super(context);
        init(context);
    }

    public AnimatedCheckmarkView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public AnimatedCheckmarkView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(@NonNull Context context) {
        int containerColor = ContextCompat.getColor(context, R.color.pv_dark_success_container);
        int mintColor = ContextCompat.getColor(context, R.color.pv_dark_success);

        circlePaint.setStyle(Paint.Style.FILL);
        circlePaint.setColor(containerColor);

        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(dpToPx(2f));
        ringPaint.setColor(mintColor);
        ringPaint.setAlpha(90);

        checkPaint.setStyle(Paint.Style.STROKE);
        checkPaint.setStrokeWidth(dpToPx(4.5f));
        checkPaint.setStrokeCap(Paint.Cap.ROUND);
        checkPaint.setStrokeJoin(Paint.Join.ROUND);
        checkPaint.setColor(mintColor);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        fullCheckPath.reset();
        fullCheckPath.moveTo(w * 0.30f, h * 0.52f);
        fullCheckPath.lineTo(w * 0.44f, h * 0.66f);
        fullCheckPath.lineTo(w * 0.72f, h * 0.36f);
        pathMeasure.setPath(fullCheckPath, false);
    }

    public void startAnimation() {
        if (hasStarted) {
            return;
        }
        hasStarted = true;

        if (!ValueAnimator.areAnimatorsEnabled()) {
            circleScale = 1f;
            circleAlpha = 1f;
            checkProgress = 1f;
            invalidate();
            return;
        }

        ValueAnimator circleAnim = ValueAnimator.ofFloat(0f, 1f);
        circleAnim.setDuration(260);
        circleAnim.setInterpolator(new DecelerateInterpolator());
        circleAnim.addUpdateListener(anim -> {
            float f = (float) anim.getAnimatedValue();
            circleScale = 0.4f + (0.6f * f);
            circleAlpha = f;
            invalidate();
        });

        ValueAnimator checkAnim = ValueAnimator.ofFloat(0f, 1f);
        checkAnim.setDuration(320);
        checkAnim.setInterpolator(new DecelerateInterpolator());
        checkAnim.addUpdateListener(anim -> {
            checkProgress = (float) anim.getAnimatedValue();
            invalidate();
        });

        ValueAnimator settleAnim = ValueAnimator.ofFloat(1.0f, 1.04f, 1.0f);
        settleAnim.setDuration(140);
        settleAnim.addUpdateListener(anim -> {
            circleScale = (float) anim.getAnimatedValue();
            invalidate();
        });

        activeAnimatorSet = new AnimatorSet();
        activeAnimatorSet.playSequentially(circleAnim, checkAnim, settleAnim);
        activeAnimatorSet.start();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);

        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }

        float cx = w / 2f;
        float cy = h / 2f;
        float maxRadius = (Math.min(w, h) / 2f) - dpToPx(4f);

        canvas.save();
        canvas.scale(circleScale, circleScale, cx, cy);

        circlePaint.setAlpha(Math.round(255 * circleAlpha));
        canvas.drawCircle(cx, cy, maxRadius, circlePaint);

        ringPaint.setAlpha(Math.round(90 * circleAlpha));
        canvas.drawCircle(cx, cy, maxRadius, ringPaint);

        if (checkProgress > 0f) {
            partialCheckPath.reset();
            float length = pathMeasure.getLength();
            pathMeasure.getSegment(0f, length * checkProgress, partialCheckPath, true);
            canvas.drawPath(partialCheckPath, checkPaint);
        }

        canvas.restore();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (activeAnimatorSet != null) {
            activeAnimatorSet.cancel();
            activeAnimatorSet = null;
        }
    }

    private float dpToPx(float dp) {
        return dp * getResources().getDisplayMetrics().density;
    }
}
