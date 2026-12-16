package com.purchasevault.app.adapters;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;
import com.purchasevault.app.R;
import com.purchasevault.app.databinding.ItemPurchaseLibraryBinding;
import com.purchasevault.app.models.PurchaseDraft;
import com.purchasevault.app.utils.DateCalcUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView adapter for active purchases in the Purchases Library tab.
 */
public class PurchaseLibraryAdapter extends RecyclerView.Adapter<PurchaseLibraryAdapter.ViewHolder> {

    public interface OnPurchaseClickListener {
        void onPurchaseClicked(@NonNull PurchaseDraft purchase);
    }

    private final List<PurchaseDraft> items = new ArrayList<>();
    private final OnPurchaseClickListener listener;

    public PurchaseLibraryAdapter(@NonNull OnPurchaseClickListener listener) {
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
        ItemPurchaseLibraryBinding binding = ItemPurchaseLibraryBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        PurchaseDraft item = items.get(position);
        ItemPurchaseLibraryBinding b = holder.binding;

        b.tvLibraryName.setText(item.getProductName());
        b.tvLibrarySellerDate.setText(
                item.getSeller() + " \u00b7 " + DateCalcUtils.formatForDisplay(item.getPurchaseDate())
        );
        b.tvLibraryPrice.setText(item.getPurchasePrice());
        b.ivLibraryIcon.setImageResource(
                resolveCategoryIcon(item.getCategory(), item.getProductName())
        );

        int primaryContainer = MaterialColors.getColor(
                b.getRoot(),
                com.google.android.material.R.attr.colorPrimaryContainer
        );
        int primaryColor = MaterialColors.getColor(
                b.getRoot(),
                com.google.android.material.R.attr.colorPrimary
        );
        b.iconContainer.setBackgroundTintList(ColorStateList.valueOf(primaryContainer));
        b.ivLibraryIcon.setImageTintList(ColorStateList.valueOf(primaryColor));

        b.getRoot().setOnClickListener(v -> listener.onPurchaseClicked(item));
    }

    @DrawableRes
    private int resolveCategoryIcon(@NonNull String category, @NonNull String productName) {
        String cat = category.toLowerCase(Locale.ROOT);
        String name = productName.toLowerCase(Locale.ROOT);

        // Specific product-type hints first so items within broad categories get accurate icons
        if (name.contains("headphone") || name.contains("earbud") || name.contains("airpod")) {
            return R.drawable.ic_headphones;
        }
        if (name.contains("speaker") || name.contains("soundbar")) {
            return R.drawable.ic_speaker;
        }
        if (name.contains("tv") || name.contains("oled") || name.contains("monitor")) {
            return R.drawable.ic_tv;
        }
        if (name.contains("mouse") || name.contains("keyboard") || name.contains("trackpad")) {
            return R.drawable.ic_mouse;
        }
        if (name.contains(" ac ") || name.endsWith(" ac") || name.startsWith("ac ")
                || name.contains("air conditioner") || name.contains("cooler")
                || name.contains("fan") || name.contains("fridge") || name.contains("refrigerator")) {
            return R.drawable.ic_ac_unit;
        }
        if (name.contains("chair") || name.contains("desk") || name.contains("sofa")
                || name.contains("table")) {
            return R.drawable.ic_chair;
        }
        if (name.contains("iphone") || name.contains("phone") || name.contains("pixel")
                || name.contains("galaxy")) {
            return R.drawable.ic_smartphone;
        }

        // Category fallbacks covering all PurchaseFlowActivity.CATEGORIES
        if (cat.contains("mobile") || cat.contains("phone")) {
            return R.drawable.ic_smartphone;
        }
        if (cat.contains("computer") || cat.contains("laptop")) {
            return R.drawable.ic_laptop;
        }
        if (cat.contains("appliance")) {
            return R.drawable.ic_coffee_maker;
        }
        if (cat.contains("electronic")) {
            return R.drawable.ic_tv;
        }
        if (cat.contains("accessor")) {
            return R.drawable.ic_mouse;
        }
        if (cat.contains("furniture")) {
            return R.drawable.ic_chair;
        }
        if (cat.contains("cloth") || cat.contains("apparel")) {
            return R.drawable.ic_checkroom;
        }
        return R.drawable.ic_shopping_bag;
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemPurchaseLibraryBinding binding;

        ViewHolder(@NonNull ItemPurchaseLibraryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
