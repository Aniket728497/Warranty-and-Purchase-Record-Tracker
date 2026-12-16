package com.purchasevault.app.fragments;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.text.TextUtils;
import android.transition.AutoTransition;
import android.transition.TransitionManager;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.ImageButton;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.snackbar.Snackbar;
import com.purchasevault.app.R;
import com.purchasevault.app.activities.PurchaseFlowActivity;
import com.purchasevault.app.databinding.FragmentEditPurchaseBinding;
import com.purchasevault.app.models.ChecklistItem;
import com.purchasevault.app.models.PurchaseDraft;
import com.purchasevault.app.repositories.PurchaseRepository;
import com.purchasevault.app.utils.DateCalcUtils;
import com.purchasevault.app.utils.HapticUtils;
import com.purchasevault.app.utils.PriceFormatUtils;
import com.purchasevault.app.utils.ReceiptImageUtils;
import com.purchasevault.app.viewmodels.PurchaseFlowViewModel;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Screen 5 — Edit Purchase screen allowing updates to an existing or in-progress
 * purchase without creating a duplicate record.
 */
public class EditPurchaseFragment extends Fragment {

    private FragmentEditPurchaseBinding binding;
    private PurchaseFlowViewModel viewModel;
    private final List<ChecklistItem> checklistItems = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentEditPurchaseBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        PurchaseFlowActivity activity = (PurchaseFlowActivity) requireActivity();
        if (!activity.isEditAuthorized()) {
            if (getParentFragmentManager().getBackStackEntryCount() > 0) {
                getParentFragmentManager().popBackStack();
            } else {
                activity.getSupportFragmentManager()
                        .beginTransaction()
                        .replace(R.id.purchase_flow_container, PurchaseSummaryFragment.newReadOnlyInstance())
                        .commit();
            }
            return;
        }

        viewModel = new ViewModelProvider(activity).get(PurchaseFlowViewModel.class);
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

        binding.switchEditWarranty.setChecked(draft.isHasWarranty());
        binding.tilEditWarrantyExpiry.setVisibility(draft.isHasWarranty() ? View.VISIBLE : View.GONE);
        binding.etEditWarrantyExpiry.setText(draft.getWarrantyExpirationDate());

        binding.switchEditReturn.setChecked(draft.isHasReturn());
        binding.tilEditReturnDeadline.setVisibility(draft.isHasReturn() ? View.VISIBLE : View.GONE);
        binding.etEditReturnDeadline.setText(draft.getReturnDeadline());

        String receiptPath = draft.getReceiptImagePath();
        if (receiptPath != null && !receiptPath.isEmpty()) {
            binding.ivEditReceiptThumb.setImageTintList(null);
            ViewGroup.LayoutParams lp = binding.ivEditReceiptThumb.getLayoutParams();
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
            binding.ivEditReceiptThumb.setLayoutParams(lp);
            binding.ivEditReceiptThumb.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            ReceiptImageUtils.loadThumbnailAsync(binding.ivEditReceiptThumb, receiptPath, 200);
        }

        checklistItems.clear();
        checklistItems.addAll(draft.getChecklistItems());
        renderChecklist();
    }

    private void setupListeners(@NonNull PurchaseDraft draft) {
        PurchaseFlowActivity activity = (PurchaseFlowActivity) requireActivity();

        binding.btnBack.setOnClickListener(v -> discardAndReturn());
        binding.btnCancel.setOnClickListener(v -> discardAndReturn());

        binding.btnArchivePurchase.setVisibility(draft.isSaved() ? View.VISIBLE : View.GONE);
        binding.btnArchivePurchase.setOnClickListener(v -> {
            boolean nextArchived = !draft.isArchived();
            PurchaseRepository.getInstance().setArchived(draft.getId(), nextArchived);
            activity.finishToHome();
        });

        binding.btnDeletePurchase.setVisibility(draft.isSaved() ? View.VISIBLE : View.GONE);
        binding.btnDeletePurchase.setOnClickListener(v -> {
            HapticUtils.performLightTap(v);
            if (getParentFragmentManager().findFragmentByTag(DeletePurchaseDialogFragment.TAG) == null) {
                DeletePurchaseDialogFragment.newInstance(draft.getId())
                        .show(getParentFragmentManager(), DeletePurchaseDialogFragment.TAG);
            }
        });

        getParentFragmentManager().setFragmentResultListener(
                DeletePurchaseDialogFragment.REQUEST_KEY,
                getViewLifecycleOwner(),
                (requestKey, result) -> {
                    if (result.getBoolean(DeletePurchaseDialogFragment.EXTRA_DELETED, false)) {
                        activity.finishToHome();
                    }
                }
        );

        binding.cardViewProductPhoto.setOnClickListener(
                v -> activity.showAttachmentPreview(draft.getProductImagePath())
        );
        binding.cardViewReceiptPhoto.setOnClickListener(
                v -> activity.showAttachmentPreview(draft.getReceiptImagePath())
        );

        binding.etPurchaseDate.setOnClickListener(v -> activity.showDatePicker(
                textOf(binding.etPurchaseDate),
                formattedDate -> binding.etPurchaseDate.setText(formattedDate)
        ));

        binding.switchEditWarranty.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (buttonView.isPressed()) {
                HapticUtils.performLightTap(buttonView);
            }
            AutoTransition transition = new AutoTransition();
            transition.setDuration(220);
            TransitionManager.beginDelayedTransition(binding.editFormContainer, transition);
            binding.tilEditWarrantyExpiry.setVisibility(isChecked ? View.VISIBLE : View.GONE);
            if (!isChecked) {
                binding.tilEditWarrantyExpiry.setError(null);
            } else if (textOf(binding.etEditWarrantyExpiry).isEmpty()) {
                String baseDate = textOf(binding.etPurchaseDate);
                if (!baseDate.isEmpty()) {
                    int months = DateCalcUtils.parseWarrantyMonths(draft.getWarrantyDuration());
                    binding.etEditWarrantyExpiry.setText(DateCalcUtils.addMonths(baseDate, months));
                }
            }
        });

        binding.switchEditReturn.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (buttonView.isPressed()) {
                HapticUtils.performLightTap(buttonView);
            }
            AutoTransition transition = new AutoTransition();
            transition.setDuration(220);
            TransitionManager.beginDelayedTransition(binding.editFormContainer, transition);
            binding.tilEditReturnDeadline.setVisibility(isChecked ? View.VISIBLE : View.GONE);
            if (!isChecked) {
                binding.tilEditReturnDeadline.setError(null);
            } else if (textOf(binding.etEditReturnDeadline).isEmpty()) {
                String baseDate = textOf(binding.etPurchaseDate);
                if (!baseDate.isEmpty()) {
                    int days = DateCalcUtils.parseReturnDays(draft.getReturnPeriod());
                    binding.etEditReturnDeadline.setText(DateCalcUtils.addDays(baseDate, days));
                }
            }
        });

        View.OnClickListener warrantyPickerClick = v -> activity.showDatePicker(
                textOf(binding.etEditWarrantyExpiry),
                formattedDate -> {
                    binding.etEditWarrantyExpiry.setText(formattedDate);
                    binding.tilEditWarrantyExpiry.setError(null);
                }
        );
        binding.etEditWarrantyExpiry.setOnClickListener(warrantyPickerClick);
        binding.tilEditWarrantyExpiry.setEndIconOnClickListener(warrantyPickerClick);

        View.OnClickListener returnPickerClick = v -> activity.showDatePicker(
                textOf(binding.etEditReturnDeadline),
                formattedDate -> {
                    binding.etEditReturnDeadline.setText(formattedDate);
                    binding.tilEditReturnDeadline.setError(null);
                }
        );
        binding.etEditReturnDeadline.setOnClickListener(returnPickerClick);
        binding.tilEditReturnDeadline.setEndIconOnClickListener(returnPickerClick);

        binding.chipPresetBox.setOnClickListener(v -> {
            HapticUtils.performLightTap(v);
            addChecklistItem(getString(R.string.checklist_preset_box));
        });
        binding.chipPresetAccessories.setOnClickListener(v -> {
            HapticUtils.performLightTap(v);
            addChecklistItem(getString(R.string.checklist_preset_accessories));
        });
        binding.chipPresetSerial.setOnClickListener(v -> {
            HapticUtils.performLightTap(v);
            addChecklistItem(getString(R.string.checklist_preset_serial));
        });
        binding.chipPresetReceipt.setOnClickListener(v -> {
            HapticUtils.performLightTap(v);
            addChecklistItem(getString(R.string.checklist_preset_receipt));
        });
        binding.btnAddChecklistItem.setOnClickListener(v -> addCustomChecklistItem());
        binding.etNewChecklistItem.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                addCustomChecklistItem();
                return true;
            }
            return false;
        });

        binding.btnSaveChanges.setOnClickListener(v -> {
            if (validateAndCommitChanges()) {
                HapticUtils.performConfirm(v);
                Snackbar.make(binding.getRoot(), R.string.feedback_changes_saved, Snackbar.LENGTH_SHORT)
                        .show();
                if (getParentFragmentManager().getBackStackEntryCount() > 0) {
                    getParentFragmentManager().popBackStack();
                } else {
                    activity.finishToHome();
                }
            }
        });
    }

    private void addCustomChecklistItem() {
        String label = textOf(binding.etNewChecklistItem);
        if (label.isEmpty()) {
            return;
        }
        HapticUtils.performLightTap(binding.btnAddChecklistItem);
        addChecklistItem(label);
        binding.etNewChecklistItem.setText("");
    }

    private void addChecklistItem(@NonNull String label) {
        String trimmed = label.trim();
        if (trimmed.isEmpty()) {
            return;
        }
        for (ChecklistItem existing : checklistItems) {
            if (existing.getLabel().equalsIgnoreCase(trimmed)) {
                return;
            }
        }
        checklistItems.add(new ChecklistItem(trimmed, false));
        renderChecklist();
    }

    private void renderChecklist() {
        if (binding == null) {
            return;
        }
        binding.containerEditChecklist.removeAllViews();
        int tintColor = MaterialColors.getColor(
                binding.getRoot(), com.google.android.material.R.attr.colorOnSurfaceVariant);
        int rowPad = Math.round(4f * getResources().getDisplayMetrics().density);
        int iconSize = Math.round(36f * getResources().getDisplayMetrics().density);

        for (int i = 0; i < checklistItems.size(); i++) {
            final int index = i;
            ChecklistItem item = checklistItems.get(i);

            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            MaterialCheckBox checkBox = new MaterialCheckBox(requireContext());
            checkBox.setText(item.getLabel());
            checkBox.setChecked(item.isChecked());
            checkBox.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (buttonView.isPressed()) {
                    HapticUtils.performLightTap(buttonView);
                }
                item.setChecked(isChecked);
            });
            LinearLayout.LayoutParams cbParams = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            row.addView(checkBox, cbParams);

            ImageButton btnRemove = new ImageButton(requireContext());
            btnRemove.setImageResource(R.drawable.ic_close);
            btnRemove.setColorFilter(tintColor);
            btnRemove.setBackgroundResource(android.R.color.transparent);
            btnRemove.setContentDescription(getString(R.string.cd_remove_checklist_item));
            btnRemove.setPadding(rowPad, rowPad, rowPad, rowPad);
            btnRemove.setOnClickListener(v -> {
                HapticUtils.performLightTap(v);
                if (index >= 0 && index < checklistItems.size()) {
                    checklistItems.remove(index);
                    renderChecklist();
                }
            });
            row.addView(btnRemove, new LinearLayout.LayoutParams(iconSize, iconSize));

            binding.containerEditChecklist.addView(row);
        }
    }

    private void discardAndReturn() {
        if (getParentFragmentManager().getBackStackEntryCount() > 0) {
            getParentFragmentManager().popBackStack();
        } else {
            requireActivity().finish();
        }
    }

    private boolean validateAndCommitChanges() {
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

        boolean warrantyEnabled = binding.switchEditWarranty.isChecked();
        String warrantyExpiry = textOf(binding.etEditWarrantyExpiry);
        if (warrantyEnabled && (TextUtils.isEmpty(warrantyExpiry)
                || DateCalcUtils.parseStorageDate(warrantyExpiry) == null)) {
            binding.tilEditWarrantyExpiry.setError(getString(R.string.error_required_field));
            valid = false;
        } else {
            binding.tilEditWarrantyExpiry.setError(null);
        }

        boolean returnEnabled = binding.switchEditReturn.isChecked();
        String returnDeadline = textOf(binding.etEditReturnDeadline);
        if (returnEnabled && (TextUtils.isEmpty(returnDeadline)
                || DateCalcUtils.parseStorageDate(returnDeadline) == null)) {
            binding.tilEditReturnDeadline.setError(getString(R.string.error_required_field));
            valid = false;
        } else {
            binding.tilEditReturnDeadline.setError(null);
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

        draft.setHasWarranty(warrantyEnabled);
        if (!warrantyExpiry.isEmpty()) {
            draft.setWarrantyExpirationDate(warrantyExpiry);
        }
        draft.setHasReturn(returnEnabled);
        if (!returnDeadline.isEmpty()) {
            draft.setReturnDeadline(returnDeadline);
        }
        draft.setChecklistItems(checklistItems);

        if (draft.isSaved()) {
            viewModel.savePurchase();
        } else {
            viewModel.notifyDraftUpdated();
        }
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
