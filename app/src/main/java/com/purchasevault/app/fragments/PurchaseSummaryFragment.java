package com.purchasevault.app.fragments;

import android.graphics.Bitmap;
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
import com.purchasevault.app.databinding.FragmentPurchaseSummaryBinding;
import com.purchasevault.app.models.PurchaseDraft;
import com.purchasevault.app.utils.DateCalcUtils;
import com.purchasevault.app.utils.PriceFormatUtils;
import com.purchasevault.app.utils.ReceiptImageUtils;
import com.purchasevault.app.viewmodels.PurchaseFlowViewModel;

import java.util.Locale;

/**
 * Screen 3 — Purchase Summary / Review before saving.
 */
public class PurchaseSummaryFragment extends Fragment {

    private static final String ARG_READ_ONLY = "arg_read_only";

    private FragmentPurchaseSummaryBinding binding;
    private PurchaseFlowViewModel viewModel;
    private boolean readOnly = false;

    @NonNull
    public static PurchaseSummaryFragment newReadOnlyInstance() {
        PurchaseSummaryFragment fragment = new PurchaseSummaryFragment();
        Bundle args = new Bundle();
        args.putBoolean(ARG_READ_ONLY, true);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle args = getArguments();
        readOnly = args != null && args.getBoolean(ARG_READ_ONLY, false);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentPurchaseSummaryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(requireActivity()).get(PurchaseFlowViewModel.class);
        viewModel.getDraftLiveData().observe(getViewLifecycleOwner(), this::bindSummary);

        setupListeners();
    }

    private void bindSummary(@Nullable PurchaseDraft draft) {
        if (draft == null) {
            return;
        }
        binding.tvSummaryCategory.setText(draft.getCategory());
        binding.tvSummaryProductName.setText(draft.getProductName());
        binding.tvSummarySeller.setText(draft.getSeller());
        binding.tvSummaryDate.setText(DateCalcUtils.formatForDisplay(draft.getPurchaseDate()));
        String formattedPrice = PriceFormatUtils.formatInr(draft.getPurchasePrice());
        binding.tvSummaryPrice.setText(
                formattedPrice.isEmpty() ? draft.getPurchasePrice() : formattedPrice
        );

        if (draft.isHasWarranty()) {
            binding.groupSummaryWarrantyDetails.setVisibility(View.VISIBLE);
            binding.tvSummaryNoWarranty.setVisibility(View.GONE);
            binding.tvSummaryWarrantyProvider.setText(
                    draft.getWarrantyProvider().isEmpty() ? "\u2014" : draft.getWarrantyProvider()
            );
            binding.tvSummaryWarrantyDuration.setText(draft.getWarrantyDuration());
            binding.tvSummaryWarrantyExpiry.setText(
                    DateCalcUtils.formatForDisplay(draft.getWarrantyExpirationDate())
            );
        } else {
            binding.groupSummaryWarrantyDetails.setVisibility(View.GONE);
            binding.tvSummaryNoWarranty.setVisibility(View.VISIBLE);
        }

        if (draft.isHasReturn()) {
            binding.groupSummaryReturnsDetails.setVisibility(View.VISIBLE);
            binding.tvSummaryNoReturn.setVisibility(View.GONE);
            binding.tvSummaryReturnPeriod.setText(
                    getString(R.string.summary_eligible_format, draft.getReturnPeriod())
            );
            binding.tvSummaryReturnDeadline.setText(
                    DateCalcUtils.formatForDisplay(draft.getReturnDeadline())
            );
        } else {
            binding.groupSummaryReturnsDetails.setVisibility(View.GONE);
            binding.tvSummaryNoReturn.setVisibility(View.VISIBLE);
        }

        String receiptPath = draft.getReceiptImagePath();
        if (receiptPath != null && !receiptPath.isEmpty()) {
            binding.tvSummaryReceiptLabel.setText(R.string.summary_receipt);
            binding.ivSummaryReceiptThumb.setPadding(0, 0, 0, 0);
            binding.ivSummaryReceiptThumb.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            ReceiptImageUtils.loadThumbnailAsync(binding.ivSummaryReceiptThumb, receiptPath, 200);
        } else {
            binding.tvSummaryReceiptLabel.setText(R.string.summary_no_receipt);
            int pad = Math.round(4 * getResources().getDisplayMetrics().density);
            binding.ivSummaryReceiptThumb.setPadding(pad, pad, pad, pad);
            binding.ivSummaryReceiptThumb.setScaleType(android.widget.ImageView.ScaleType.CENTER_INSIDE);
            binding.ivSummaryReceiptThumb.setImageResource(R.drawable.ill_receipt_doodle);
        }

        binding.tvSummaryInvoiceNumber.setText(
                draft.getInvoiceNumber().isEmpty() ? "\u2014" : draft.getInvoiceNumber()
        );

        binding.btnSavePurchase.setText(
                draft.isSaved() ? R.string.action_save_changes : R.string.action_save_purchase
        );

        if (readOnly) {
            binding.tvSummaryTitle.setText(R.string.purchase_details_title);
            binding.tvSummarySubtitle.setVisibility(View.GONE);
            binding.btnEditProduct.setVisibility(View.GONE);
            binding.btnEditWarranty.setVisibility(View.GONE);
            binding.btnEditReturns.setVisibility(View.GONE);
            binding.btnEditAttachments.setVisibility(View.GONE);
            binding.btnSavePurchase.setVisibility(View.GONE);
        }
    }

    private void setupListeners() {
        PurchaseFlowActivity activity = (PurchaseFlowActivity) requireActivity();

        binding.btnBack.setOnClickListener(v -> activity.getOnBackPressedDispatcher().onBackPressed());

        binding.btnEditProduct.setOnClickListener(
                v -> activity.navigateForward(new EditPurchaseFragment())
        );
        binding.btnEditAttachments.setOnClickListener(
                v -> activity.navigateForward(new EditPurchaseFragment())
        );
        binding.btnEditWarranty.setOnClickListener(v -> {
            if (viewModel.getDraft().isSaved()) {
                activity.navigateForward(new WarrantyReturnsFragment());
            } else {
                getParentFragmentManager().popBackStack();
            }
        });
        binding.btnEditReturns.setOnClickListener(v -> {
            if (viewModel.getDraft().isSaved()) {
                activity.navigateForward(new WarrantyReturnsFragment());
            } else {
                getParentFragmentManager().popBackStack();
            }
        });

        binding.btnSavePurchase.setOnClickListener(v -> {
            binding.btnSavePurchase.setEnabled(false);
            if (viewModel.savePurchase()) {
                com.purchasevault.app.utils.HapticUtils.performConfirm(v);
                activity.navigateToSavedScreen();
            } else {
                binding.btnSavePurchase.setEnabled(true);
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
