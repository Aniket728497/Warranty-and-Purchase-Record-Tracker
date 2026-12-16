package com.purchasevault.app.views;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;
import com.purchasevault.app.R;
import com.purchasevault.app.models.DeadlineEvent;
import com.purchasevault.app.repositories.PurchaseRepository;
import com.purchasevault.app.utils.DateCalcUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Compact horizontal 20-day timeline plotting distinct upcoming deadline dates
 * proportionally by calendar days remaining, with progressive urgency coloring
 * and interactive marker selection.
 */
public class DeadlineRadarView extends View {

    public interface OnDateSelectedListener {
        void onDateSelected(int daysRemaining);
    }

    private static final int WINDOW_DAYS = PurchaseRepository.UPCOMING_WINDOW_DAYS;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dateLabelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint countdownPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint todayLabelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint markerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint markerRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint selectedOuterRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint countBadgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint countTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final List<DeadlineEvent> events = new ArrayList<>();
    private final List<DateMarker> markers = new ArrayList<>();
    private final SimpleDateFormat shortDateFormat = new SimpleDateFormat("MMM d", Locale.US);

    @Nullable
    private OnDateSelectedListener dateSelectedListener;
    private int selectedDaysRemaining = -1;
    private float animatedRingX = -1f;
    private float startRingX = -1f;
    private float ringProgress = 1f;
    @Nullable
    private ValueAnimator ringAnimator;

    private int colorSuccess;
    private int colorWarning;
    private int colorError;
    private int colorSurface;
    private int colorOutline;
    private int colorPrimary;
    private int colorSecondaryText;

    private static class DateMarker {
        final int daysRemaining;
        final float x;
        final int count;
        final String dateLabel;
        final String countdownLabel;
        final int urgencyColor;

        DateMarker(
                int daysRemaining,
                float x,
                int count,
                @NonNull String dateLabel,
                @NonNull String countdownLabel,
                @ColorInt int urgencyColor
        ) {
            this.daysRemaining = daysRemaining;
            this.x = x;
            this.count = count;
            this.dateLabel = dateLabel;
            this.countdownLabel = countdownLabel;
            this.urgencyColor = urgencyColor;
        }
    }

    public DeadlineRadarView(@NonNull Context context) {
        super(context);
        init();
    }

    public DeadlineRadarView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public DeadlineRadarView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float density = getResources().getDisplayMetrics().density;
        float scaledDensity = getResources().getDisplayMetrics().scaledDensity;

        colorSuccess = MaterialColors.getColor(this, R.attr.colorSuccess);
        colorWarning = MaterialColors.getColor(this, R.attr.colorWarning);
        colorError = MaterialColors.getColor(this, com.google.android.material.R.attr.colorError);
        colorPrimary = MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimary);
        colorSurface = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurface);
        colorOutline = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOutlineVariant);
        colorSecondaryText = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant);

        trackPaint.setColor(colorOutline);
        trackPaint.setStrokeWidth(1.5f * density);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);

        tickPaint.setColor(colorOutline);
        tickPaint.setStrokeWidth(1f * density);

        dateLabelPaint.setColor(colorSecondaryText);
        dateLabelPaint.setTextSize(8.5f * scaledDensity);
        dateLabelPaint.setTextAlign(Paint.Align.CENTER);

        countdownPaint.setTextSize(9.5f * scaledDensity);
        countdownPaint.setFakeBoldText(true);
        countdownPaint.setTextAlign(Paint.Align.CENTER);

        todayLabelPaint.setColor(colorSecondaryText);
        todayLabelPaint.setTextSize(8.5f * scaledDensity);
        todayLabelPaint.setFakeBoldText(true);
        todayLabelPaint.setTextAlign(Paint.Align.LEFT);

        markerRingPaint.setColor(colorSurface);
        markerRingPaint.setStyle(Paint.Style.STROKE);
        markerRingPaint.setStrokeWidth(2f * density);

        selectedOuterRingPaint.setStyle(Paint.Style.STROKE);
        selectedOuterRingPaint.setStrokeWidth(2f * density);

        countBadgePaint.setColor(colorSurface);
        countBadgePaint.setStyle(Paint.Style.FILL);

        countTextPaint.setTextSize(8.5f * scaledDensity);
        countTextPaint.setFakeBoldText(true);
        countTextPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setOnDateSelectedListener(@Nullable OnDateSelectedListener listener) {
        this.dateSelectedListener = listener;
    }

    public void setDeadlines(@Nullable List<DeadlineEvent> newEvents, int selectedDay) {
        events.clear();
        if (newEvents != null) {
            events.addAll(newEvents);
        }
        this.selectedDaysRemaining = selectedDay;
        updateAccessibilityDescription();
        invalidate();
    }

    public void setSelectedDay(int selectedDay) {
        if (this.selectedDaysRemaining != selectedDay) {
            float prevX = findMarkerX(this.selectedDaysRemaining);
            this.selectedDaysRemaining = selectedDay;
            float nextX = findMarkerX(selectedDay);
            if (prevX >= 0f && nextX >= 0f && ValueAnimator.areAnimatorsEnabled()) {
                startRingSlide(prevX, nextX);
            } else {
                animatedRingX = nextX;
                ringProgress = 1f;
                invalidate();
            }
        }
    }

    private float findMarkerX(int day) {
        for (DateMarker m : markers) {
            if (m.daysRemaining == day) {
                return m.x;
            }
        }
        return -1f;
    }

    private void startRingSlide(float fromX, float toX) {
        if (ringAnimator != null) {
            ringAnimator.cancel();
        }
        startRingX = fromX;
        ringProgress = 0f;
        ringAnimator = ValueAnimator.ofFloat(0f, 1f);
        ringAnimator.setDuration(260L);
        ringAnimator.setInterpolator(new FastOutSlowInInterpolator());
        ringAnimator.addUpdateListener(anim -> {
            ringProgress = (float) anim.getAnimatedValue();
            animatedRingX = fromX + (toX - fromX) * ringProgress;
            invalidate();
        });
        ringAnimator.start();
    }

    @ColorInt
    public static int resolveUrgencyColor(@NonNull Context context, int daysRemaining) {
        if (daysRemaining <= 7) {
            return MaterialColors.getColor(
                    context, com.google.android.material.R.attr.colorError, Color.parseColor("#D98E98")
            );
        } else if (daysRemaining <= 14) {
            return MaterialColors.getColor(context, R.attr.colorWarning, Color.parseColor("#E8BB78"));
        } else {
            return MaterialColors.getColor(context, R.attr.colorSuccess, Color.parseColor("#83BFA5"));
        }
    }

    private void updateAccessibilityDescription() {
        if (events.isEmpty()) {
            setContentDescription(getContext().getString(R.string.radar_empty_title));
            return;
        }
        DeadlineEvent nearest = events.get(0);
        setContentDescription(getContext().getString(
                R.string.cd_deadline_radar_summary,
                events.size(),
                nearest.getProductName(),
                nearest.getDaysRemaining()
        ));
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        float density = getResources().getDisplayMetrics().density;
        int desiredHeight = Math.round(72f * density);
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = resolveSize(desiredHeight, heightMeasureSpec);
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        float padHorizontal = 24f * density;
        float trackStart = padHorizontal;
        float trackEnd = Math.max(trackStart + 1f, width - padHorizontal);
        float trackWidth = trackEnd - trackStart;

        float countdownY = 18f * density;
        float trackY = 38f * density;
        float dateLabelY = 60f * density;

        // Base 20-day horizontal track
        canvas.drawLine(trackStart, trackY, trackEnd, trackY, trackPaint);

        // Today anchor dot + label
        boolean hasDueTodayMarker = false;
        for (DeadlineEvent e : events) {
            if (e.getDaysRemaining() <= 0) {
                hasDueTodayMarker = true;
                break;
            }
        }
        float todayRightEdge = -Float.MAX_VALUE;
        if (!hasDueTodayMarker) {
            markerPaint.setColor(colorSecondaryText);
            canvas.drawCircle(trackStart, trackY, 3.5f * density, markerPaint);
            todayLabelPaint.setTextAlign(Paint.Align.LEFT);
            String todayText = getContext().getString(R.string.radar_today);
            float todayX = Math.max(8f * density, trackStart - 10f * density);
            canvas.drawText(todayText, todayX, dateLabelY, todayLabelPaint);
            todayRightEdge = todayX + todayLabelPaint.measureText(todayText);
        }

        // Group deadlines by distinct daysRemaining [0..20]
        Map<Integer, List<DeadlineEvent>> byDay = new LinkedHashMap<>();
        for (DeadlineEvent event : events) {
            int day = Math.max(0, Math.min(WINDOW_DAYS, event.getDaysRemaining()));
            byDay.computeIfAbsent(day, k -> new ArrayList<>()).add(event);
        }

        markers.clear();
        float minMarkerSpacing = 28f * density;
        float lastMarkerX = -Float.MAX_VALUE;

        for (Map.Entry<Integer, List<DeadlineEvent>> entry : byDay.entrySet()) {
            int day = entry.getKey();
            List<DeadlineEvent> dayEvents = entry.getValue();
            float rawX = trackStart + trackWidth * (day / (float) WINDOW_DAYS);
            float x = Math.min(trackEnd, Math.max(rawX, lastMarkerX + minMarkerSpacing));
            lastMarkerX = x;

            DeadlineEvent first = dayEvents.get(0);
            Calendar cal = DateCalcUtils.parseStorageDate(first.getStorageDate());
            String dateLabel = day == 0
                    ? getContext().getString(R.string.radar_today)
                    : (cal != null ? shortDateFormat.format(cal.getTime()).toUpperCase(Locale.US) : "");
            String countdownLabel = day == 0 ? "0d" : (day + "d");

            int urgencyColor;
            if (day <= 7) {
                urgencyColor = colorError;
            } else if (day <= 14) {
                urgencyColor = colorWarning;
            } else {
                urgencyColor = colorSuccess;
            }

            markers.add(new DateMarker(day, x, dayEvents.size(), dateLabel, countdownLabel, urgencyColor));
        }

        float lastDateLabelRight = todayRightEdge;

        for (int i = 0; i < markers.size(); i++) {
            DateMarker m = markers.get(i);
            boolean isSelected = m.daysRemaining == selectedDaysRemaining;
            float dotRadius = isSelected ? 7f * density : 5.5f * density;

            // Selected marker outer ring (slides smoothly between markers)
            if (isSelected) {
                float ringX = (ringAnimator != null && ringAnimator.isRunning() && animatedRingX >= 0f)
                        ? animatedRingX
                        : m.x;
                selectedOuterRingPaint.setColor(Color.argb(
                        120, Color.red(m.urgencyColor), Color.green(m.urgencyColor), Color.blue(m.urgencyColor)
                ));
                canvas.drawCircle(ringX, trackY, dotRadius + 3.5f * density, selectedOuterRingPaint);
            } else if (m.daysRemaining == 0) {
                selectedOuterRingPaint.setColor(Color.argb(
                        75, Color.red(m.urgencyColor), Color.green(m.urgencyColor), Color.blue(m.urgencyColor)
                ));
                canvas.drawCircle(m.x, trackY, dotRadius + 2.5f * density, selectedOuterRingPaint);
            }

            // Marker circle
            markerPaint.setColor(m.urgencyColor);
            canvas.drawCircle(m.x, trackY, dotRadius, markerPaint);
            canvas.drawCircle(m.x, trackY, dotRadius, markerRingPaint);

            // Countdown label above marker
            countdownPaint.setColor(isSelected ? m.urgencyColor : colorSecondaryText);
            canvas.drawText(m.countdownLabel, m.x, countdownY, countdownPaint);

            // Date label below marker (with de-overlap check, nudging selected if near TODAY)
            dateLabelPaint.setFakeBoldText(isSelected);
            float textWidth = dateLabelPaint.measureText(m.dateLabel);
            float minGap = 6f * density;
            float leftEdge = m.x - textWidth / 2f;
            if (isSelected || leftEdge >= lastDateLabelRight + minGap) {
                dateLabelPaint.setColor(isSelected ? m.urgencyColor : colorSecondaryText);
                float minCenterX = Math.max(textWidth / 2f + 4f * density, lastDateLabelRight + minGap + textWidth / 2f);
                float clampedX = Math.max(minCenterX, Math.min(width - textWidth / 2f - 4f * density, m.x));
                canvas.drawText(m.dateLabel, clampedX, dateLabelY, dateLabelPaint);
                lastDateLabelRight = clampedX + textWidth / 2f;
            }

            // Small count badge if multiple deadlines share this date
            if (m.count > 1) {
                float badgeX = m.x + dotRadius + 2f * density;
                float badgeY = trackY - dotRadius;
                canvas.drawCircle(badgeX, badgeY, 6f * density, countBadgePaint);
                countTextPaint.setColor(m.urgencyColor);
                canvas.drawText(String.valueOf(m.count), badgeX, badgeY + 3f * density, countTextPaint);
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(@NonNull MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            DateMarker hit = findClosestMarker(event.getX());
            return hit != null;
        }
        if (action == MotionEvent.ACTION_UP && dateSelectedListener != null) {
            DateMarker closest = findClosestMarker(event.getX());
            if (closest != null) {
                com.purchasevault.app.utils.HapticUtils.performLightTap(this);
                performClick();
                dateSelectedListener.onDateSelected(closest.daysRemaining);
                return true;
            }
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Nullable
    private DateMarker findClosestMarker(float touchX) {
        float hitRadius = 26f * getResources().getDisplayMetrics().density;
        DateMarker closest = null;
        float bestDist = Float.MAX_VALUE;
        for (DateMarker m : markers) {
            float dist = Math.abs(touchX - m.x);
            if (dist <= hitRadius && dist < bestDist) {
                bestDist = dist;
                closest = m;
            }
        }
        return closest;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (ringAnimator != null) {
            ringAnimator.cancel();
        }
    }
}
