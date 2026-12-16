package com.purchasevault.app.activities;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.color.MaterialColors;
import com.purchasevault.app.R;
import com.purchasevault.app.adapters.UpcomingDeadlineAdapter;
import com.purchasevault.app.databinding.ActivityUpcomingDeadlinesBinding;
import com.purchasevault.app.fragments.QuickPurchaseOverviewBottomSheet;
import com.purchasevault.app.models.DeadlineEvent;
import com.purchasevault.app.viewmodels.UpcomingDeadlinesViewModel;

/**
 * Displays all upcoming return and warranty deadlines sorted chronologically,
 * with All / Returns / Warranties category filtering.
 */
public class UpcomingDeadlinesActivity extends AppCompatActivity {

    private ActivityUpcomingDeadlinesBinding binding;
    private UpcomingDeadlinesViewModel viewModel;
    private UpcomingDeadlineAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        binding = ActivityUpcomingDeadlinesBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(UpcomingDeadlinesViewModel.class);

        applyWindowInsets();
        setupRecyclerView();
        setupListeners();
        observeViewModel();
    }

    private void applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.upcomingDeadlinesRoot, (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(
                    systemBars.left,
                    systemBars.top,
                    systemBars.right,
                    systemBars.bottom
            );
            return insets;
        });
    }

    private void setupRecyclerView() {
        adapter = new UpcomingDeadlineAdapter(this::openPurchaseDetails);
        binding.rvUpcomingDeadlines.setLayoutManager(new LinearLayoutManager(this));
        binding.rvUpcomingDeadlines.setAdapter(adapter);
    }

    private void setupListeners() {
        binding.btnBack.setOnClickListener(v -> finish());
        binding.chipAll.setOnClickListener(v -> viewModel.setFilter(UpcomingDeadlinesViewModel.FILTER_ALL));
        binding.chipReturns.setOnClickListener(v -> viewModel.setFilter(UpcomingDeadlinesViewModel.FILTER_RETURNS));
        binding.chipWarranties.setOnClickListener(v -> viewModel.setFilter(UpcomingDeadlinesViewModel.FILTER_WARRANTIES));
    }

    private void observeViewModel() {
        viewModel.getSelectedFilter().observe(this, this::updateChipStyles);

        viewModel.getFilteredDeadlines().observe(this, deadlines -> {
            adapter.submitList(deadlines);
            boolean isEmpty = deadlines == null || deadlines.isEmpty();
            binding.cardDeadlinesContainer.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
            binding.layoutDeadlinesEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        });
    }

    private void updateChipStyles(int selectedFilter) {
        int activeBg = MaterialColors.getColor(
                binding.upcomingDeadlinesRoot,
                com.google.android.material.R.attr.colorPrimary
        );
        int activeText = ContextCompat.getColor(this, R.color.pv_dark_text_primary);
        int inactiveBg = MaterialColors.getColor(
                binding.upcomingDeadlinesRoot,
                com.google.android.material.R.attr.colorSurface
        );
        int inactiveText = MaterialColors.getColor(
                binding.upcomingDeadlinesRoot,
                com.google.android.material.R.attr.colorOnSurfaceVariant
        );

        styleChip(binding.chipAll, selectedFilter == UpcomingDeadlinesViewModel.FILTER_ALL, activeBg, activeText, inactiveBg, inactiveText);
        styleChip(binding.chipReturns, selectedFilter == UpcomingDeadlinesViewModel.FILTER_RETURNS, activeBg, activeText, inactiveBg, inactiveText);
        styleChip(binding.chipWarranties, selectedFilter == UpcomingDeadlinesViewModel.FILTER_WARRANTIES, activeBg, activeText, inactiveBg, inactiveText);
    }

    private void styleChip(
            @NonNull TextView chip,
            boolean selected,
            int activeBg,
            int activeText,
            int inactiveBg,
            int inactiveText
    ) {
        chip.setBackgroundTintList(ColorStateList.valueOf(selected ? activeBg : inactiveBg));
        chip.setTextColor(selected ? activeText : inactiveText);
    }

    private void openPurchaseDetails(@NonNull DeadlineEvent event) {
        if (getSupportFragmentManager().findFragmentByTag(QuickPurchaseOverviewBottomSheet.TAG) != null) {
            return;
        }
        QuickPurchaseOverviewBottomSheet
                .newInstance(event.getPurchaseId(), event.getEventType())
                .show(getSupportFragmentManager(), QuickPurchaseOverviewBottomSheet.TAG);
    }
}
