package com.purchasevault.app.adapters;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;
import com.purchasevault.app.R;
import com.purchasevault.app.databinding.ItemUpcomingDeadlineBinding;
import com.purchasevault.app.models.DeadlineEvent;
import com.purchasevault.app.utils.DateCalcUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView adapter displaying chronological upcoming return and warranty deadlines.
 */
public class UpcomingDeadlineAdapter extends RecyclerView.Adapter<UpcomingDeadlineAdapter.ViewHolder> {

    public interface OnDeadlineClickListener {
        void onDeadlineClicked(@NonNull DeadlineEvent event);
    }

    private final List<DeadlineEvent> items = new ArrayList<>();
    private final OnDeadlineClickListener listener;

    public UpcomingDeadlineAdapter(@NonNull OnDeadlineClickListener listener) {
        this.listener = listener;
    }

    public void submitList(@NonNull List<DeadlineEvent> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemUpcomingDeadlineBinding binding = ItemUpcomingDeadlineBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        DeadlineEvent event = items.get(position);
        ItemUpcomingDeadlineBinding b = holder.binding;
        Context ctx = b.getRoot().getContext();

        b.tvDeadlineProduct.setText(event.getProductName());

        String shortDate = formatShortMonthDay(event.getStorageDate());
        boolean isReturn = event.getEventType() == DeadlineEvent.TYPE_RETURN;
        String subtitle = isReturn
                ? ctx.getString(R.string.event_return_deadline, shortDate)
                : ctx.getString(R.string.event_warranty_expiration, shortDate);
        b.tvDeadlineSubtitle.setText(subtitle);

        int daysLeft = event.getDaysRemaining();
        String remainingText = daysLeft == 1
                ? ctx.getString(R.string.one_day_left)
                : ctx.getString(R.string.days_left_format, daysLeft);
        b.tvDeadlineRemaining.setText(remainingText);

        b.ivDeadlineIcon.setImageResource(isReturn ? R.drawable.ic_return_box : R.drawable.ic_shield_check);
        int iconColor = MaterialColors.getColor(
                b.getRoot(),
                isReturn ? R.attr.colorWarning : R.attr.colorSuccess
        );
        int containerColor = MaterialColors.getColor(
                b.getRoot(),
                isReturn ? R.attr.colorWarningContainer : R.attr.colorSuccessContainer
        );
        b.iconContainer.setBackgroundTintList(ColorStateList.valueOf(containerColor));
        b.ivDeadlineIcon.setImageTintList(ColorStateList.valueOf(iconColor));

        if (daysLeft <= 7) {
            int warnBg = MaterialColors.getColor(b.getRoot(), R.attr.colorWarningContainer);
            int warnText = MaterialColors.getColor(b.getRoot(), R.attr.colorWarning);
            b.tvDeadlineRemaining.setBackgroundTintList(ColorStateList.valueOf(warnBg));
            b.tvDeadlineRemaining.setTextColor(warnText);
        } else {
            b.tvDeadlineRemaining.setBackgroundTintList(ColorStateList.valueOf(Color.TRANSPARENT));
            int mutedText = MaterialColors.getColor(
                    b.getRoot(),
                    com.google.android.material.R.attr.colorOnSurfaceVariant
            );
            b.tvDeadlineRemaining.setTextColor(mutedText);
        }

        b.dividerDeadline.setVisibility(position == items.size() - 1 ? View.GONE : View.VISIBLE);
        b.getRoot().setOnClickListener(v -> listener.onDeadlineClicked(event));
    }

    @NonNull
    private String formatShortMonthDay(@NonNull String storageDate) {
        Calendar cal = DateCalcUtils.parseStorageDate(storageDate);
        if (cal == null) {
            return storageDate;
        }
        return new SimpleDateFormat("MMM d", Locale.US).format(cal.getTime());
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemUpcomingDeadlineBinding binding;

        ViewHolder(@NonNull ItemUpcomingDeadlineBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
