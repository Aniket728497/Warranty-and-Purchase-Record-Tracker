package com.purchasevault.app.fragments;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

import com.purchasevault.app.databinding.DialogDeletePurchaseBinding;
import com.purchasevault.app.repositories.PurchaseRepository;

/**
 * Reusable confirmation dialog for permanently deleting a selected purchase
 * and cleaning up unreferenced attachment files.
 */
public class DeletePurchaseDialogFragment extends DialogFragment {

    public static final String TAG = "DeletePurchaseDialog";
    public static final String REQUEST_KEY = "delete_purchase_request";
    public static final String EXTRA_DELETED = "extra_deleted";

    private static final String ARG_PURCHASE_ID = "arg_purchase_id";

    private DialogDeletePurchaseBinding binding;

    @NonNull
    public static DeletePurchaseDialogFragment newInstance(@NonNull String purchaseId) {
        DeletePurchaseDialogFragment fragment = new DeletePurchaseDialogFragment();
        Bundle args = new Bundle();
        args.putString(ARG_PURCHASE_ID, purchaseId);
        fragment.setArguments(args);
        return fragment;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        Dialog dialog = super.onCreateDialog(savedInstanceState);
        if (dialog.getWindow() != null) {
            dialog.getWindow().requestFeature(Window.FEATURE_NO_TITLE);
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        return dialog;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = DialogDeletePurchaseBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onStart() {
        super.onStart();
        if (getDialog() != null && getDialog().getWindow() != null) {
            int horizontalMargin = (int) (48 * getResources().getDisplayMetrics().density);
            int maxWidth = getResources().getDisplayMetrics().widthPixels - horizontalMargin;
            getDialog().getWindow().setLayout(
                    Math.min(maxWidth, (int) (360 * getResources().getDisplayMetrics().density)),
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        String purchaseId = getArguments() != null ? getArguments().getString(ARG_PURCHASE_ID, "") : "";

        binding.btnDialogCancel.setOnClickListener(v -> dismiss());

        binding.btnDialogDelete.setOnClickListener(v -> {
            binding.btnDialogDelete.setEnabled(false);
            boolean deleted = !purchaseId.isEmpty()
                    && PurchaseRepository.getInstance().deleteById(purchaseId);

            Bundle result = new Bundle();
            result.putBoolean(EXTRA_DELETED, deleted);
            getParentFragmentManager().setFragmentResult(REQUEST_KEY, result);
            dismiss();
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
