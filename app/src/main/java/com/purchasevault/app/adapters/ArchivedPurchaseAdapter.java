package com.purchasevault.app.adapters;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.purchasevault.app.databinding.ItemArchivedPurchaseBinding;
import com.purchasevault.app.models.PurchaseDraft;
import com.purchasevault.app.utils.DateCalcUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView adapter for archived purchases with a one-tap unarchive action.
 */
public class ArchivedPurchaseAdapter extends RecyclerView.Adapter<ArchivedPurchaseAdapter.ViewHolder> {

    public interface Listener {
        void onPurchaseClicked(@NonNull PurchaseDraft purchase);
        void onUnarchiveClicked(@NonNull PurchaseDraft purchase);
    }

    private final List<PurchaseDraft> items = new ArrayList<>();
    private final Listener listener;

    public ArchivedPurchaseAdapter(@NonNull Listener listener) {
        this.listener = listener;
    }

    public void submitList(@NonNull List<PurchaseDraft> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemArchivedPurchaseBinding binding = ItemArchivedPurchaseBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        PurchaseDraft item = items.get(position);
        holder.binding.tvArchivedName.setText(item.getProductName());
        holder.binding.tvArchivedSellerDate.setText(
                item.getSeller() + " \u00b7 " + DateCalcUtils.formatForDisplay(item.getPurchaseDate())
        );
        holder.binding.getRoot().setOnClickListener(v -> listener.onPurchaseClicked(item));
        holder.binding.btnUnarchive.setOnClickListener(v -> listener.onUnarchiveClicked(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemArchivedPurchaseBinding binding;

        ViewHolder(@NonNull ItemArchivedPurchaseBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
