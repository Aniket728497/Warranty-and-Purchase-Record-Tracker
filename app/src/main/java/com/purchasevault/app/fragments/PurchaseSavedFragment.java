package com.purchasevault.app.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.purchasevault.app.R;
import com.purchasevault.app.activities.PurchaseFlowActivity;
import com.purchasevault.app.databinding.FragmentPurchaseSavedBinding;
import com.purchasevault.app.models.PurchaseDraft;
import com.purchasevault.app.viewmodels.PurchaseFlowViewModel;

/**
 * Screen 4 — Purchase Saved success screen with progressive animated checkmark.
 */
public class PurchaseSavedFragment extends Fragment {

    private FragmentPurchaseSavedBinding binding;
    private PurchaseFlowViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentPurchaseSavedBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(requireActivity()).get(PurchaseFlowViewModel.class);
        PurchaseDraft draft = viewModel.getDraft();

        String productName = draft.getProductName().trim();
        if (productName.isEmpty()) {
            binding.tvSavedSubtitle.setText(R.string.saved_subtitle_generic);
        } else {
            binding.tvSavedSubtitle.setText(
                    getString(R.string.saved_subtitle_named, productName)
            );
        }

        binding.animatedCheckmark.post(() -> {
            if (binding != null) {
                binding.animatedCheckmark.startAnimation();
            }
        });

        PurchaseFlowActivity activity = (PurchaseFlowActivity) requireActivity();
        binding.btnViewPurchase.setOnClickListener(v -> activity.navigateToSummaryFromSaved());
        binding.btnGoToHome.setOnClickListener(v -> activity.finishToHome());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
