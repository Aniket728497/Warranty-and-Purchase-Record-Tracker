package com.purchasevault.app.fragments;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.purchasevault.app.R;
import com.purchasevault.app.activities.PurchaseFlowActivity;
import com.purchasevault.app.databinding.FragmentPurchaseDetailsBinding;
import com.purchasevault.app.models.PurchaseDraft;
import com.purchasevault.app.utils.PriceFormatUtils;
import com.purchasevault.app.utils.ReceiptImageUtils;
import com.purchasevault.app.viewmodels.PurchaseFlowViewModel;

import java.util.Locale;

/**
 * Screen 1 — Purchase Details review and editing form.
 */
public class PurchaseDetailsFragment extends Fragment {

    private FragmentPurchaseDetailsBinding binding;
    private PurchaseFlowViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentPurchaseDetailsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(requireActivity()).get(PurchaseFlowViewModel.class);
        PurchaseDraft draft = viewModel.getDraft();

        populateFields(draft);
        setupListeners(draft);
    }

    private void populateFields(@NonNull PurchaseDraft draft) {
        PurchaseFlowActivity activity = (PurchaseFlowActivity) requireActivity();
        activity.bindCategoryDropdown(binding.actvCategory, draft.getCategory());

        binding.etProductName.setText(draft.getProductName());
        binding.etSeller.setText(draft.getSeller());
        binding.etPurchaseDate.setText(draft.getPurchaseDate());
        PriceFormatUtils.attachInrFormatter(binding.etPurchasePrice);
        binding.etPurchasePrice.setText(PriceFormatUtils.formatInr(draft.getPurchasePrice()));
        binding.etInvoiceNumber.setText(draft.getInvoiceNumber());
        binding.etNotes.setText(draft.getNotes());

        String receiptPath = draft.getReceiptImagePath();
        boolean hasReceipt = receiptPath != null && !receiptPath.isEmpty();
        binding.cardOcrNotice.setVisibility(hasReceipt ? View.VISIBLE : View.GONE);
        binding.cardAttachedReceipt.setVisibility(hasReceipt ? View.VISIBLE : View.GONE);

        if (hasReceipt) {
            ReceiptImageUtils.loadThumbnailAsync(binding.ivReceiptThumb, receiptPath, 200);
        }
    }

    private void setupListeners(@NonNull PurchaseDraft draft) {
        PurchaseFlowActivity activity = (PurchaseFlowActivity) requireActivity();

        binding.btnBack.setOnClickListener(v -> activity.getOnBackPressedDispatcher().onBackPressed());

        binding.btnViewReceipt.setOnClickListener(
                v -> activity.showAttachmentPreview(draft.getReceiptImagePath())
        );

        binding.etPurchaseDate.setOnClickListener(v -> activity.showDatePicker(
                textOf(binding.etPurchaseDate),
                formattedDate -> binding.etPurchaseDate.setText(formattedDate)
        ));

        binding.btnContinue.setOnClickListener(v -> {
            if (validateAndSaveToDraft()) {
                activity.navigateForward(new WarrantyReturnsFragment());
            }
        });
    }

    private boolean validateAndSaveToDraft() {
        String productName = textOf(binding.etProductName);
        String seller = textOf(binding.etSeller);
        String date = textOf(binding.etPurchaseDate);
        String price = PriceFormatUtils.formatInr(textOf(binding.etPurchasePrice));

        boolean valid = true;

        if (TextUtils.isEmpty(productName)) {
            binding.tilProductName.setError(getString(R.string.error_required_field));
            valid = false;
        } else {
            binding.tilProductName.setError(null);
        }

        if (TextUtils.isEmpty(seller)) {
            binding.tilSeller.setError(getString(R.string.error_required_field));
            valid = false;
        } else {
            binding.tilSeller.setError(null);
        }

        if (TextUtils.isEmpty(date)) {
            binding.tilPurchaseDate.setError(getString(R.string.error_required_field));
            valid = false;
        } else {
            binding.tilPurchaseDate.setError(null);
        }

        if (TextUtils.isEmpty(price)) {
            binding.tilPurchasePrice.setError(getString(R.string.error_required_field));
            valid = false;
        } else {
            binding.tilPurchasePrice.setError(null);
        }

        if (!valid) {
            return false;
        }

        PurchaseDraft draft = viewModel.getDraft();
        draft.setProductName(productName);
        draft.setCategory(binding.actvCategory.getText().toString().trim());
        draft.setSeller(seller);
        draft.setPurchaseDate(date);
        draft.setPurchasePrice(price);
        draft.setInvoiceNumber(textOf(binding.etInvoiceNumber));
        draft.setNotes(textOf(binding.etNotes));
        viewModel.syncDefaultCoverageDates(draft);
        viewModel.notifyDraftUpdated();
        return true;
    }

    @NonNull
    private String textOf(@NonNull com.google.android.material.textfield.TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString().trim();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
