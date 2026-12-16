package com.purchasevault.app.adapters;

import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;
import com.purchasevault.app.R;
import com.purchasevault.app.databinding.ItemCalendarDayBinding;
import com.purchasevault.app.viewmodels.CalendarViewModel.CalendarDayCell;

import java.util.ArrayList;
import java.util.List;

/**
 * 7-column grid adapter rendering days of the month and their deadline indicator dots.
 */
public class CalendarDayAdapter extends RecyclerView.Adapter<CalendarDayAdapter.ViewHolder> {

    public interface OnDayClickListener {
        void onDayClicked(@NonNull String storageDate);
    }

    private final List<CalendarDayCell> cells = new ArrayList<>();
    private final OnDayClickListener listener;

    public CalendarDayAdapter(@NonNull OnDayClickListener listener) {
        this.listener = listener;
    }

    public void submitList(@NonNull List<CalendarDayCell> newCells) {
        cells.clear();
        cells.addAll(newCells);
        notifyDataSetChanged();
    }

    public int getSelectedPosition() {
        for (int i = 0; i < cells.size(); i++) {
            if (cells.get(i).selected) {
                return i;
            }
        }
        return RecyclerView.NO_POSITION;
    }

    @NonNull
    public String getMonthKey() {
        for (CalendarDayCell cell : cells) {
            if (cell.dayOfMonth > 0 && cell.storageDate != null && cell.storageDate.length() >= 7) {
                return cell.storageDate.substring(0, 7);
            }
        }
        return "";
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemCalendarDayBinding binding = ItemCalendarDayBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        CalendarDayCell cell = cells.get(position);
        ItemCalendarDayBinding b = holder.binding;

        if (cell.dayOfMonth <= 0) {
            b.tvDayNumber.setText("");
            b.dayHighlightCircle.setBackground(null);
            b.dotWarranty.setVisibility(View.GONE);
            b.dotReturn.setVisibility(View.GONE);
            b.dotCompleted.setVisibility(View.GONE);
            b.dotHoliday.setVisibility(View.GONE);
            b.getRoot().setClickable(false);
            return;
        }

        b.getRoot().setClickable(true);
        b.getRoot().setSelected(cell.selected);
        b.tvDayNumber.setText(String.valueOf(cell.dayOfMonth));
        b.getRoot().setOnClickListener(v -> listener.onDayClicked(cell.storageDate));

        b.dayHighlightCircle.setBackground(null);
        b.dayHighlightCircle.setBackgroundTintList(null);

        if (cell.selected) {
            b.tvDayNumber.setTypeface(Typeface.DEFAULT_BOLD);
            int primaryText = MaterialColors.getColor(
                    b.getRoot(),
                    com.google.android.material.R.attr.colorOnSurface
            );
            b.tvDayNumber.setTextColor(primaryText);
        } else {
            b.tvDayNumber.setTypeface(Typeface.DEFAULT);
            int normalText = MaterialColors.getColor(
                    b.getRoot(),
                    com.google.android.material.R.attr.colorOnSurfaceVariant
            );
            b.tvDayNumber.setTextColor(normalText);
        }

        b.dotWarranty.setVisibility(cell.hasWarranty ? View.VISIBLE : View.GONE);
        b.dotReturn.setVisibility(cell.hasReturn ? View.VISIBLE : View.GONE);
        b.dotCompleted.setVisibility(cell.hasCompleted ? View.VISIBLE : View.GONE);
        b.dotHoliday.setVisibility(cell.hasHoliday ? View.VISIBLE : View.GONE);
    }

    @Override
    public int getItemCount() {
        return cells.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemCalendarDayBinding binding;

        ViewHolder(@NonNull ItemCalendarDayBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
