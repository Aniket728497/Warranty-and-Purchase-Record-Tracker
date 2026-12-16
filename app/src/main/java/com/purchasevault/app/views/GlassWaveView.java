package com.purchasevault.app.views;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;

/**
 * Lightweight overlay view that renders a smooth, translucent glassmorphic wave
 * expanding outward from the tap point.
 */
public class GlassWaveView extends View {

    private static final long WAVE_DURATION_MS = 460L;

    private final Paint wavePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private ValueAnimator animator;
    private float progress = 0f;
    private boolean animating = false;
    private float originX = 0f;
    private float originY = 0f;
    private int waveColor = Color.WHITE;

    public GlassWaveView(@NonNull Context context) {
        super(context);
    }

    public GlassWaveView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public GlassWaveView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public void triggerWave(float x, float y, @ColorInt int tintColor) {
        if (animator != null) {
            animator.cancel();
        }
        this.originX = x;
        this.originY = y;
        this.waveColor = tintColor;
        this.progress = 0f;
        this.animating = true;

        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(WAVE_DURATION_MS);
        animator.setInterpolator(new FastOutSlowInInterpolator());
        animator.addUpdateListener(anim -> {
            progress = (float) anim.getAnimatedValue();
            invalidate();
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                animating = false;
                invalidate();
            }

            @Override
            public void onAnimationCancel(android.animation.Animator animation) {
                animating = false;
                invalidate();
            }
        });
        animator.start();
    }

    public void resetWave() {
        if (animator != null) {
            animator.cancel();
        }
        animating = false;
        progress = 0f;
        invalidate();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (!animating || getWidth() == 0 || getHeight() == 0) {
            return;
        }

        float maxDx = Math.max(originX, getWidth() - originX);
        float maxDy = Math.max(originY, getHeight() - originY);
        float maxRadius = (float) Math.hypot(maxDx, maxDy) * 1.15f;
        float currentRadius = Math.max(12f, maxRadius * progress);

        float fade = (float) Math.pow(1f - progress, 1.35);
        int crestAlpha = Math.round(95 * fade);
        int innerAlpha = Math.round(28 * fade);

        if (crestAlpha <= 1 && innerAlpha <= 1) {
            return;
        }

        int r = Color.red(waveColor);
        int g = Color.green(waveColor);
        int b = Color.blue(waveColor);

        int[] colors = new int[]{
                Color.argb(innerAlpha, r, g, b),
                Color.argb(crestAlpha, r, g, b),
                Color.argb(0, r, g, b)
        };
        float[] stops = new float[]{0.35f, 0.78f, 1f};

        wavePaint.setShader(new RadialGradient(
                originX,
                originY,
                currentRadius,
                colors,
                stops,
                Shader.TileMode.CLAMP
        ));
        canvas.drawCircle(originX, originY, currentRadius, wavePaint);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (animator != null) {
            animator.cancel();
        }
    }
}
