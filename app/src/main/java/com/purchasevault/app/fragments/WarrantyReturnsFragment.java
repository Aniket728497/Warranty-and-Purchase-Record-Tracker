package com.purchasevault.app.fragments;

import android.os.Bundle;
import android.transition.AutoTransition;
import android.transition.TransitionManager;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.purchasevault.app.R;
import com.purchasevault.app.activities.PurchaseFlowActivity;
import com.purchasevault.app.databinding.FragmentWarrantyReturnsBinding;
import com.purchasevault.app.models.PurchaseDraft;
import com.purchasevault.app.utils.DateCalcUtils;
import com.purchasevault.app.viewmodels.PurchaseFlowViewModel;

/**
 * Screen 2 — Warranty & Returns configuration with smooth animated MaterialSwitch
 * controls and expand/collapse transitions that preserve entered field values.
 */
public class WarrantyReturnsFragment extends Fragment {

    private static final String[] WARRANTY_DURATIONS = new String[]{
            "3 months",
            "6 months",
            "12 months (1 year)",
            "24 months (2 years)",
            "36 months (3 years)"
    };

    private static final String[] RETURN_PERIODS = new String[]{
            "7 days",
            "14 days",
            "15 days",
            "30 days",
            "60 days",
            "90 days"
    };

    private FragmentWarrantyReturnsBinding binding;
    private PurchaseFlowViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentWarrantyReturnsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(requireActivity()).get(PurchaseFlowViewModel.class);
        PurchaseDraft draft = viewModel.getDraft();

        setupHeader(draft);
        setupDropdowns(draft);
        populateFields(draft);
        setupToggles(draft);
        setupListeners();
    }

    private void setupHeader(@NonNull PurchaseDraft draft) {
        String name = draft.getProductName();
        if (name.isEmpty()) {
            binding.tvWarrantyReturnsSubtitle.setText(R.string.warranty_returns_subtitle_generic);
        } else {
            binding.tvWarrantyReturnsSubtitle.setText(
                    getString(R.string.warranty_returns_subtitle_named, name)
            );
        }
    }

    private void setupDropdowns(@NonNull PurchaseDraft draft) {
        ArrayAdapter<String> warrantyAdapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_dropdown_item_1line,
                WARRANTY_DURATIONS
        );
        binding.actvWarrantyDuration.setAdapter(warrantyAdapter);
        binding.actvWarrantyDuration.setText(draft.getWarrantyDuration(), false);
        binding.actvWarrantyDuration.setOnItemClickListener((parent, view, position, id) -> {
            String duration = WARRANTY_DURATIONS[position];
            String start = textOf(binding.etWarrantyStart);
            if (!start.isEmpty()) {
                int months = DateCalcUtils.parseWarrantyMonths(duration);
                binding.etWarrantyExpiration.setText(DateCalcUtils.addMonths(start, months));
            }
        });

        ArrayAdapter<String> returnAdapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_dropdown_item_1line,
                RETURN_PERIODS
        );
        binding.actvReturnPeriod.setAdapter(returnAdapter);
        binding.actvReturnPeriod.setText(draft.getReturnPeriod(), false);
        binding.actvReturnPeriod.setOnItemClickListener((parent, view, position, id) -> {
            String period = RETURN_PERIODS[position];
            String start = textOf(binding.etReturnStart);
            if (!start.isEmpty()) {
                int days = DateCalcUtils.parseReturnDays(period);
                binding.etReturnDeadline.setText(DateCalcUtils.addDays(start, days));
            }
        });
    }

    private void populateFields(@NonNull PurchaseDraft draft) {
        binding.switchWarranty.setChecked(draft.isHasWarranty());
        binding.layoutWarrantyFields.setVisibility(draft.isHasWarranty() ? View.VISIBLE : View.GONE);
        binding.etWarrantyProvider.setText(draft.getWarrantyProvider());
        binding.etWarrantyStart.setText(draft.getWarrantyStartDate());
        binding.etWarrantyExpiration.setText(draft.getWarrantyExpirationDate());

        binding.switchReturns.setChecked(draft.isHasReturn());
        binding.layoutReturnsFields.setVisibility(draft.isHasReturn() ? View.VISIBLE : View.GONE);
        binding.etReturnStart.setText(draft.getReturnStartDate());
        binding.etReturnDeadline.setText(draft.getReturnDeadline());
    }

    private void setupToggles(@NonNull PurchaseDraft draft) {
        binding.switchWarranty.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (buttonView.isPressed()) {
                com.purchasevault.app.utils.HapticUtils.performLightTap(buttonView);
            }
            saveFieldsToDraft(draft);
            AutoTransition transition = new AutoTransition();
            transition.setDuration(220);
            TransitionManager.beginDelayedTransition(binding.contentContainer, transition);
            binding.layoutWarrantyFields.setVisibility(isChecked ? View.VISIBLE : View.GONE);
        });

        binding.switchReturns.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (buttonView.isPressed()) {
                com.purchasevault.app.utils.HapticUtils.performLightTap(buttonView);
            }
            saveFieldsToDraft(draft);
            AutoTransition transition = new AutoTransition();
            transition.setDuration(220);
            TransitionManager.beginDelayedTransition(binding.contentContainer, transition);
            binding.layoutReturnsFields.setVisibility(isChecked ? View.VISIBLE : View.GONE);
        });
    }

    private void setupListeners() {
        PurchaseFlowActivity activity = (PurchaseFlowActivity) requireActivity();

        binding.btnBack.setOnClickListener(v -> {
            saveFieldsToDraft(viewModel.getDraft());
            activity.getOnBackPressedDispatcher().onBackPressed();
        });

        binding.etWarrantyStart.setOnClickListener(v -> activity.showDatePicker(
                textOf(binding.etWarrantyStart),
                formattedDate -> {
                    binding.etWarrantyStart.setText(formattedDate);
                    int months = DateCalcUtils.parseWarrantyMonths(
                            binding.actvWarrantyDuration.getText().toString()
                    );
                    binding.etWarrantyExpiration.setText(
                            DateCalcUtils.addMonths(formattedDate, months)
                    );
                }
        ));

        binding.etWarrantyExpiration.setOnClickListener(v -> activity.showDatePicker(
                textOf(binding.etWarrantyExpiration),
                formattedDate -> binding.etWarrantyExpiration.setText(formattedDate)
        ));

        binding.etReturnStart.setOnClickListener(v -> activity.showDatePicker(
                textOf(binding.etReturnStart),
                formattedDate -> {
                    binding.etReturnStart.setText(formattedDate);
                    int days = DateCalcUtils.parseReturnDays(
                            binding.actvReturnPeriod.getText().toString()
                    );
                    binding.etReturnDeadline.setText(
                            DateCalcUtils.addDays(formattedDate, days)
                    );
                }
        ));

        binding.etReturnDeadline.setOnClickListener(v -> activity.showDatePicker(
                textOf(binding.etReturnDeadline),
                formattedDate -> binding.etReturnDeadline.setText(formattedDate)
        ));

        binding.btnContinue.setOnClickListener(v -> {
            saveFieldsToDraft(viewModel.getDraft());
            activity.navigateForward(new PurchaseSummaryFragment());
        });
    }

    private void saveFieldsToDraft(@NonNull PurchaseDraft draft) {
        draft.setHasWarranty(binding.switchWarranty.isChecked());
        draft.setWarrantyProvider(textOf(binding.etWarrantyProvider));
        draft.setWarrantyDuration(binding.actvWarrantyDuration.getText().toString().trim());
        draft.setWarrantyStartDate(textOf(binding.etWarrantyStart));
        draft.setWarrantyExpirationDate(textOf(binding.etWarrantyExpiration));

        draft.setHasReturn(binding.switchReturns.isChecked());
        draft.setReturnPeriod(binding.actvReturnPeriod.getText().toString().trim());
        draft.setReturnStartDate(textOf(binding.etReturnStart));
        draft.setReturnDeadline(textOf(binding.etReturnDeadline));

        viewModel.notifyDraftUpdated();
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
