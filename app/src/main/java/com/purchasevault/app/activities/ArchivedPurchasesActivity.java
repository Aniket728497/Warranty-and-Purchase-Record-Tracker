package com.purchasevault.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.snackbar.Snackbar;
import com.purchasevault.app.R;
import com.purchasevault.app.adapters.ArchivedPurchaseAdapter;
import com.purchasevault.app.databinding.ActivityArchivedPurchasesBinding;
import com.purchasevault.app.fragments.QuickPurchaseOverviewBottomSheet;
import com.purchasevault.app.models.PurchaseDraft;
import com.purchasevault.app.repositories.PurchaseRepository;

/**
 * Displays archived purchases stored in Room and allows unarchiving them back to active lists.
 */
public class ArchivedPurchasesActivity extends AppCompatActivity {

    private ActivityArchivedPurchasesBinding binding;
    private ArchivedPurchaseAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        binding = ActivityArchivedPurchasesBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.archivedRoot, (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        binding.btnBack.setOnClickListener(v -> finish());

        adapter = new ArchivedPurchaseAdapter(new ArchivedPurchaseAdapter.Listener() {
            @Override
            public void onPurchaseClicked(@NonNull PurchaseDraft purchase) {
                if (getSupportFragmentManager().findFragmentByTag(QuickPurchaseOverviewBottomSheet.TAG) != null) {
                    return;
                }
                QuickPurchaseOverviewBottomSheet
                        .newInstance(purchase.getId(), -1)
                        .show(getSupportFragmentManager(), QuickPurchaseOverviewBottomSheet.TAG);
            }

            @Override
            public void onUnarchiveClicked(@NonNull PurchaseDraft purchase) {
                PurchaseRepository.getInstance().setArchived(purchase.getId(), false);
                Snackbar.make(binding.archivedRoot, R.string.feedback_purchase_unarchived, Snackbar.LENGTH_SHORT)
                        .show();
            }
        });

        binding.rvArchivedPurchases.setLayoutManager(new LinearLayoutManager(this));
        binding.rvArchivedPurchases.setAdapter(adapter);

        PurchaseRepository.getInstance().getArchivedPurchasesLiveData().observe(this, archived -> {
            boolean isEmpty = archived == null || archived.isEmpty();
            binding.rvArchivedPurchases.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
            binding.layoutArchivedEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
            if (archived != null) {
                adapter.submitList(archived);
            }
        });
    }
}
