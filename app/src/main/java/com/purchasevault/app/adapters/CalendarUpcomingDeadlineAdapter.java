package com.purchasevault.app.adapters;

import android.annotation.SuppressLint;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;
import com.purchasevault.app.R;
import com.purchasevault.app.databinding.ItemCalendarUpcomingDeadlineBinding;
import com.purchasevault.app.models.DeadlineEvent;
import com.purchasevault.app.utils.DateCalcUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Compact glassmorphic color-coded rounded-rectangle list adapter for Upcoming Deadlines
 * on the Calendar screen, featuring a full-duration wave tap animation and persistent
 * selected-date highlighting.
 */
public class CalendarUpcomingDeadlineAdapter
        extends RecyclerView.Adapter<CalendarUpcomingDeadlineAdapter.ViewHolder> {

    private static final String PAYLOAD_SELECTION = "payload_selection";

    public interface OnDeadlineClickListener {
        void onDeadlineClicked(@NonNull DeadlineEvent event);
    }

    private final List<DeadlineEvent> items = new ArrayList<>();
    private final OnDeadlineClickListener listener;
    private String selectedStorageDate = "";

    public CalendarUpcomingDeadlineAdapter(@NonNull OnDeadlineClickListener listener) {
        this.listener = listener;
    }

    public void submitList(@NonNull List<DeadlineEvent> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    public void setSelectedStorageDate(@Nullable String storageDate) {
        String next = storageDate != null ? storageDate : "";
        if (next.equals(this.selectedStorageDate)) {
            return;
        }
        this.selectedStorageDate = next;
        if (!items.isEmpty()) {
            notifyItemRangeChanged(0, items.size(), PAYLOAD_SELECTION);
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemCalendarUpcomingDeadlineBinding binding = ItemCalendarUpcomingDeadlineBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(
            @NonNull ViewHolder holder,
            int position,
            @NonNull List<Object> payloads
    ) {
        if (!payloads.isEmpty() && payloads.contains(PAYLOAD_SELECTION)) {
            applySelectionBackground(holder.binding, items.get(position));
            return;
        }
        super.onBindViewHolder(holder, position, payloads);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        DeadlineEvent event = items.get(position);
        ItemCalendarUpcomingDeadlineBinding b = holder.binding;

        String itemKey = event.getPurchaseId() + "_" + event.getEventType();
        Object existingTag = b.glassWaveView.getTag();
        if (!itemKey.equals(existingTag)) {
            b.glassWaveView.setTag(itemKey);
            b.glassWaveView.resetWave();
            b.cardDeadlineRow.setScaleX(1f);
            b.cardDeadlineRow.setScaleY(1f);
        }

        String store = event.getSeller().trim();
        String storeDisplay = store.isEmpty() ? "Unknown" : store;
        b.tvDeadlineProduct.setText(event.getProductName() + ": " + storeDisplay);
        b.tvDeadlineDate.setText(DateCalcUtils.formatForDisplay(event.getStorageDate()));

        applySelectionBackground(b, event);

        boolean isWarranty = event.getEventType() == DeadlineEvent.TYPE_WARRANTY;
        int accentTextAttr = isWarranty
                ? com.google.android.material.R.attr.colorOnPrimaryContainer
                : R.attr.colorOnWarningContainer;
        int accentColor = MaterialColors.getColor(b.getRoot(), accentTextAttr);

        b.tvDeadlineProduct.setTextColor(accentColor);
        b.tvDeadlineDate.setTextColor(accentColor);
        b.tvDeadlineDate.setAlpha(0.85f);

        final float[] lastTouch = {Float.NaN, Float.NaN};
        b.cardDeadlineRow.setOnTouchListener((v, motionEvent) -> {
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

        b.cardDeadlineRow.setOnClickListener(v -> {
            float waveX = Float.isNaN(lastTouch[0]) ? v.getWidth() / 2f : lastTouch[0];
            float waveY = Float.isNaN(lastTouch[1]) ? v.getHeight() / 2f : lastTouch[1];
            lastTouch[0] = Float.NaN;
            lastTouch[1] = Float.NaN;
            b.glassWaveView.triggerWave(waveX, waveY, accentColor);
            listener.onDeadlineClicked(event);
        });
    }

    private void applySelectionBackground(
            @NonNull ItemCalendarUpcomingDeadlineBinding b,
            @NonNull DeadlineEvent event
    ) {
        boolean isWarranty = event.getEventType() == DeadlineEvent.TYPE_WARRANTY;
        boolean isSelected = !selectedStorageDate.isEmpty()
                && selectedStorageDate.equals(event.getStorageDate());

        int bgRes;
        if (isWarranty) {
            bgRes = isSelected
                    ? R.drawable.bg_glass_deadline_warranty_selected
                    : R.drawable.bg_glass_deadline_warranty;
        } else {
            bgRes = isSelected
                    ? R.drawable.bg_glass_deadline_return_selected
                    : R.drawable.bg_glass_deadline_return;
        }
        b.glassContainer.setBackgroundResource(bgRes);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemCalendarUpcomingDeadlineBinding binding;

        ViewHolder(@NonNull ItemCalendarUpcomingDeadlineBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
