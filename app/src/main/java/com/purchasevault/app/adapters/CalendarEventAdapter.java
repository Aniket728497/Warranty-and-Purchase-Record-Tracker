package com.purchasevault.app.adapters;

import android.annotation.SuppressLint;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;
import com.purchasevault.app.R;
import com.purchasevault.app.database.entities.PublicHolidayEntity;
import com.purchasevault.app.databinding.ItemCalendarEventBinding;
import com.purchasevault.app.models.DeadlineEvent;
import com.purchasevault.app.viewmodels.CalendarViewModel.CalendarDayEventItem;

import java.util.ArrayList;
import java.util.List;

/**
 * Compact glassmorphic color-coded bar adapter for Events on this day,
 * displaying "<Name>: <Event Type>" and preserving purchase click navigation
 * and tap wave feedback.
 */
public class CalendarEventAdapter extends RecyclerView.Adapter<CalendarEventAdapter.ViewHolder> {

    public interface OnEventClickListener {
        void onEventClicked(@NonNull DeadlineEvent event);
    }

    private final List<CalendarDayEventItem> items = new ArrayList<>();
    private final OnEventClickListener listener;

    public CalendarEventAdapter(@NonNull OnEventClickListener listener) {
        this.listener = listener;
    }

    public void submitList(@NonNull List<CalendarDayEventItem> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemCalendarEventBinding binding = ItemCalendarEventBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        CalendarDayEventItem item = items.get(position);
        ItemCalendarEventBinding b = holder.binding;

        b.glassWaveView.resetWave();
        b.cardEventRow.setScaleX(1f);
        b.cardEventRow.setScaleY(1f);

        if (item.isHoliday && item.holidayEntity != null) {
            bindHoliday(b, item.holidayEntity);
        } else if (item.deadlineEvent != null) {
            bindDeadline(b, item.deadlineEvent);
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private void bindHoliday(@NonNull ItemCalendarEventBinding b, @NonNull PublicHolidayEntity holiday) {
        b.tvEventName.setText(holiday.title);
        b.tvEventType.setText("");
        b.tvEventType.setVisibility(View.GONE);
        b.glassContainer.setBackgroundResource(R.drawable.bg_glass_event_holiday);

        int textColor = MaterialColors.getColor(
                b.getRoot(), com.google.android.material.R.attr.colorOnErrorContainer
        );
        b.tvEventName.setTextColor(textColor);
        b.tvEventType.setTextColor(textColor);

        b.cardEventRow.setClickable(false);
        b.cardEventRow.setFocusable(false);
        b.cardEventRow.setOnTouchListener(null);
        b.cardEventRow.setOnClickListener(null);
    }

    @SuppressLint("ClickableViewAccessibility")
    private void bindDeadline(@NonNull ItemCalendarEventBinding b, @NonNull DeadlineEvent event) {
        b.tvEventName.setText(event.getProductName());

        int bgRes;
        int textAttr;

        if (event.isCompleted()) {
            bgRes = R.drawable.bg_glass_event_completed;
            textAttr = R.attr.colorOnSuccessContainer;
        } else if (event.getEventType() == DeadlineEvent.TYPE_WARRANTY) {
            bgRes = R.drawable.bg_glass_deadline_warranty;
            textAttr = com.google.android.material.R.attr.colorOnPrimaryContainer;
        } else {
            bgRes = R.drawable.bg_glass_deadline_return;
            textAttr = R.attr.colorOnWarningContainer;
        }

        String store = event.getSeller().trim();
        String storeDisplay = store.isEmpty() ? "Unknown" : store;
        b.tvEventType.setVisibility(View.VISIBLE);
        b.tvEventType.setText(": " + storeDisplay);
        b.glassContainer.setBackgroundResource(bgRes);

        int textColor = MaterialColors.getColor(b.getRoot(), textAttr);
        b.tvEventName.setTextColor(textColor);
        b.tvEventType.setTextColor(textColor);

        final float[] lastTouch = {Float.NaN, Float.NaN};
        b.cardEventRow.setClickable(true);
        b.cardEventRow.setFocusable(true);
        b.cardEventRow.setOnTouchListener((v, motionEvent) -> {
            int action = motionEvent.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                lastTouch[0] = motionEvent.getX();
                lastTouch[1] = motionEvent.getY();
                v.animate().scaleX(0.985f).scaleY(0.985f).setDuration(100).start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f).setDuration(180).start();
            }
            return false;
        });

        b.cardEventRow.setOnClickListener(v -> {
            float waveX = Float.isNaN(lastTouch[0]) ? v.getWidth() / 2f : lastTouch[0];
            float waveY = Float.isNaN(lastTouch[1]) ? v.getHeight() / 2f : lastTouch[1];
            lastTouch[0] = Float.NaN;
            lastTouch[1] = Float.NaN;
            b.glassWaveView.triggerWave(waveX, waveY, textColor);
            listener.onEventClicked(event);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemCalendarEventBinding binding;

        ViewHolder(@NonNull ItemCalendarEventBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
