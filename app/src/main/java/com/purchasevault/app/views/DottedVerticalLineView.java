package com.purchasevault.app.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;

/**
 * Lightweight vertical dotted connector line for the Vault Ledger timeline.
 */
public class DottedVerticalLineView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    public DottedVerticalLineView(@NonNull Context context) {
        super(context);
        init();
    }

    public DottedVerticalLineView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public DottedVerticalLineView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float density = getResources().getDisplayMetrics().density;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.5f * density);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOutline));
        paint.setPathEffect(new DashPathEffect(new float[]{2f * density, 4f * density}, 0f));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (getWidth() <= 0 || getHeight() <= 0) {
            return;
        }
        float centerX = getWidth() / 2f;
        path.reset();
        path.moveTo(centerX, 0f);
        path.lineTo(centerX, getHeight());
        canvas.drawPath(path, paint);
    }
}
