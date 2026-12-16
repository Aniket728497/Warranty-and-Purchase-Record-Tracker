package com.purchasevault.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.purchasevault.app.databinding.ItemRecentSearchBinding;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView adapter displaying recent search queries.
 */
public class RecentSearchAdapter extends RecyclerView.Adapter<RecentSearchAdapter.ViewHolder> {

    public interface OnRecentSearchClickListener {
        void onRecentSearchClicked(@NonNull String query);
    }

    private final List<String> items = new ArrayList<>();
    private final OnRecentSearchClickListener listener;

    public RecentSearchAdapter(@NonNull OnRecentSearchClickListener listener) {
        this.listener = listener;
    }

    public void submitList(@NonNull List<String> queries) {
        items.clear();
        items.addAll(queries);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemRecentSearchBinding binding = ItemRecentSearchBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        String query = items.get(position);
        holder.binding.tvRecentQuery.setText(query);
        holder.binding.dividerRecent.setVisibility(
                position == items.size() - 1 ? View.GONE : View.VISIBLE
        );
        holder.binding.getRoot().setOnClickListener(v -> listener.onRecentSearchClicked(query));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemRecentSearchBinding binding;

        ViewHolder(@NonNull ItemRecentSearchBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
