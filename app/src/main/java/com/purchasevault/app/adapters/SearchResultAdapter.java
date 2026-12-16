package com.purchasevault.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;
import com.purchasevault.app.R;
import com.purchasevault.app.databinding.ItemSearchResultBinding;
import com.purchasevault.app.models.SearchPurchaseItem;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView adapter displaying matching purchase search results.
 */
public class SearchResultAdapter extends RecyclerView.Adapter<SearchResultAdapter.ViewHolder> {

    public interface OnSearchResultClickListener {
        void onSearchResultClicked(@NonNull SearchPurchaseItem item);
    }

    private final List<SearchPurchaseItem> items = new ArrayList<>();
    private final OnSearchResultClickListener listener;

    public SearchResultAdapter(@NonNull OnSearchResultClickListener listener) {
        this.listener = listener;
    }

    public void submitList(@NonNull List<SearchPurchaseItem> results) {
        items.clear();
        items.addAll(results);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemSearchResultBinding binding = ItemSearchResultBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        SearchPurchaseItem item = items.get(position);
        ItemSearchResultBinding b = holder.binding;

        b.tvResultName.setText(item.getProductName());
        b.tvResultSellerDate.setText(item.getSeller() + " \u00b7 " + item.getPurchaseDate());
        b.tvResultPrice.setText(item.getPriceText());
        b.tvResultWarranty.setText(item.getWarrantyStatusText());
        b.ivResultThumb.setImageResource(item.getIconRes());

        int warrantyColor = MaterialColors.getColor(
                b.getRoot(),
                item.isWarrantyActive()
                        ? R.attr.colorSuccess
                        : com.google.android.material.R.attr.colorError
        );
        b.tvResultWarranty.setTextColor(warrantyColor);

        b.dividerResult.setVisibility(
                position == items.size() - 1 ? View.GONE : View.VISIBLE
        );
        b.getRoot().setOnClickListener(v -> listener.onSearchResultClicked(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemSearchResultBinding binding;

        ViewHolder(@NonNull ItemSearchResultBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
