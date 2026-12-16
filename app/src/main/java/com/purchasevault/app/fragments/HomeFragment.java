package com.purchasevault.app.fragments;

import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;
import androidx.fragment.app.Fragment;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.color.MaterialColors;
import com.purchasevault.app.R;
import com.purchasevault.app.activities.MainActivity;
import com.purchasevault.app.activities.PurchaseFlowActivity;
import com.purchasevault.app.activities.SearchActivity;
import com.purchasevault.app.activities.UpcomingDeadlinesActivity;
import com.purchasevault.app.databinding.FragmentHomeBinding;
import com.purchasevault.app.databinding.ItemLedgerEntryBinding;
import com.purchasevault.app.models.DashboardPurchaseItem;
import com.purchasevault.app.models.DashboardSummary;
import com.purchasevault.app.models.DeadlineEvent;
import com.purchasevault.app.utils.DateCalcUtils;
import com.purchasevault.app.viewmodels.HomeViewModel;
import com.purchasevault.app.views.DeadlineRadarView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Home Dashboard destination featuring summary metrics, the interactive 20-day
 * Deadline Timeline & Selected Deadline Card, the chronological Vault Ledger,
 * contextual messaging, and custom empty states.
 */
public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;
    private HomeViewModel viewModel;

    private List<DeadlineEvent> currentDeadlines = Collections.emptyList();
    private int selectedDay = -1;
    private int sameDayIndex = 0;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(HomeViewModel.class);
        setupBottomFadeScrim();
        setupClickListeners();
        observeViewModel();
    }

    private void setupBottomFadeScrim() {
        int bgColor = MaterialColors.getColor(binding.getRoot(), android.R.attr.colorBackground);
        GradientDrawable scrim = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{
                        ColorUtils.setAlphaComponent(bgColor, 0),
                        ColorUtils.setAlphaComponent(bgColor, 165),
                        ColorUtils.setAlphaComponent(bgColor, 245)
                }
        );
        binding.homeBottomFade.setBackground(scrim);
    }

    private void setupClickListeners() {
        binding.btnHomeSearch.setOnClickListener(
                v -> startActivity(new Intent(requireContext(), SearchActivity.class))
        );
        binding.searchBarContainer.setOnClickListener(
                v -> startActivity(new Intent(requireContext(), SearchActivity.class))
        );
        binding.btnSeeAllDeadlines.setOnClickListener(
                v -> startActivity(new Intent(requireContext(), UpcomingDeadlinesActivity.class))
        );
        binding.btnViewAllPurchases.setOnClickListener(v -> {
            if (requireActivity() instanceof MainActivity) {
                ((MainActivity) requireActivity()).navigateToPurchasesTab();
            }
        });

        binding.deadlineRadarView.setOnDateSelectedListener(daysRemaining -> {
            if (selectedDay != daysRemaining) {
                int direction = daysRemaining > selectedDay ? 1 : -1;
                selectedDay = daysRemaining;
                sameDayIndex = 0;
                binding.deadlineRadarView.setSelectedDay(selectedDay);
                animateSelectedCardTransition(direction);
            }
        });

        binding.btnPrevSameDay.setOnClickListener(v -> cycleSameDay(-1));
        binding.btnNextSameDay.setOnClickListener(v -> cycleSameDay(1));
    }

    private void observeViewModel() {
        viewModel.isEmptyState().observe(getViewLifecycleOwner(), isEmpty -> {
            boolean showEmpty = Boolean.TRUE.equals(isEmpty);
            binding.btnHomeSearch.setVisibility(showEmpty ? View.VISIBLE : View.GONE);
            binding.dividerHeader.setVisibility(showEmpty ? View.VISIBLE : View.GONE);
            binding.layoutDashboardEmpty.setVisibility(showEmpty ? View.VISIBLE : View.GONE);
            binding.layoutDashboardPopulated.setVisibility(showEmpty ? View.GONE : View.VISIBLE);
            binding.homeBottomFade.setVisibility(showEmpty ? View.GONE : View.VISIBLE);
            if (showEmpty) {
                binding.viewEmptyArrow.post(() -> {
                    if (binding != null) {
                        binding.viewEmptyArrow.startBootAnimationIfNeeded();
                    }
                });
            }
        });

        viewModel.getContextualSubtitle().observe(getViewLifecycleOwner(), message -> {
            if (message != null && !message.equals(binding.tvHomeSubtitle.getText().toString())) {
                binding.tvHomeSubtitle.setText(message);
            }
        });

        viewModel.getSummary().observe(getViewLifecycleOwner(), this::bindSummary);
        viewModel.getRadarDeadlines().observe(getViewLifecycleOwner(), this::bindDeadlineTimeline);
        viewModel.getRecentPurchases().observe(getViewLifecycleOwner(), this::bindVaultLedger);
    }

    private void bindSummary(@Nullable DashboardSummary summary) {
        if (summary == null) {
            return;
        }
        binding.tvStatPurchases.setText(String.valueOf(summary.getTotalPurchases()));
        binding.tvStatWarranties.setText(String.valueOf(summary.getActiveWarranties()));
        binding.tvStatDeadlines.setText(String.valueOf(summary.getUpcomingDeadlines()));
    }

    private void bindDeadlineTimeline(@Nullable List<DeadlineEvent> deadlines) {
        currentDeadlines = deadlines != null ? deadlines : Collections.emptyList();
        boolean empty = currentDeadlines.isEmpty();

        binding.btnSeeAllDeadlines.setText(empty
                ? getString(R.string.action_see_all)
                : getString(R.string.action_see_all_count, currentDeadlines.size()));

        binding.deadlineRadarView.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.cardSelectedDeadline.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.layoutRadarEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);

        if (empty) {
            selectedDay = -1;
            sameDayIndex = 0;
            binding.deadlineRadarView.setDeadlines(null, -1);
            if (ValueAnimator.areAnimatorsEnabled()) {
                binding.layoutRadarEmpty.setAlpha(0f);
                binding.layoutRadarEmpty.animate().alpha(1f).setDuration(200).start();
            }
            return;
        }

        // Preserve selected day if still present; otherwise auto-select the nearest deadline
        boolean hasSelectedDay = false;
        for (DeadlineEvent e : currentDeadlines) {
            if (e.getDaysRemaining() == selectedDay) {
                hasSelectedDay = true;
                break;
            }
        }
        if (!hasSelectedDay) {
            selectedDay = currentDeadlines.get(0).getDaysRemaining();
            sameDayIndex = 0;
        }

        binding.deadlineRadarView.setDeadlines(currentDeadlines, selectedDay);
        bindSelectedDeadlineCard(false);
    }

    private void animateSelectedCardTransition(int direction) {
        if (!ValueAnimator.areAnimatorsEnabled() || binding == null) {
            bindSelectedDeadlineCard(false);
            return;
        }
        float slideOffset = 16f * getResources().getDisplayMetrics().density * direction;
        binding.cardSelectedDeadline.animate().cancel();
        binding.cardSelectedDeadline.animate()
                .alpha(0.25f)
                .translationX(-slideOffset * 0.5f)
                .setDuration(90L)
                .setInterpolator(new FastOutSlowInInterpolator())
                .withEndAction(() -> {
                    if (binding == null) {
                        return;
                    }
                    bindSelectedDeadlineCard(false);
                    binding.cardSelectedDeadline.setTranslationX(slideOffset);
                    binding.cardSelectedDeadline.animate()
                            .alpha(1f)
                            .translationX(0f)
                            .setDuration(220L)
                            .setInterpolator(new FastOutSlowInInterpolator())
                            .start();
                })
                .start();
    }

    private void cycleSameDay(int delta) {
        List<DeadlineEvent> sameDay = getEventsForDay(selectedDay);
        if (sameDay.size() <= 1) {
            return;
        }
        sameDayIndex = (sameDayIndex + delta + sameDay.size()) % sameDay.size();
        animateSelectedCardTransition(delta >= 0 ? 1 : -1);
    }

    @NonNull
    private List<DeadlineEvent> getEventsForDay(int day) {
        List<DeadlineEvent> result = new ArrayList<>();
        for (DeadlineEvent e : currentDeadlines) {
            if (e.getDaysRemaining() == day) {
                result.add(e);
            }
        }
        return result;
    }

    private void bindSelectedDeadlineCard(boolean animateTransition) {
        List<DeadlineEvent> sameDay = getEventsForDay(selectedDay);
        if (sameDay.isEmpty()) {
            return;
        }
        if (sameDayIndex >= sameDay.size()) {
            sameDayIndex = 0;
        }
        DeadlineEvent selected = sameDay.get(sameDayIndex);

        int days = selected.getDaysRemaining();
        int urgencyColor = DeadlineRadarView.resolveUrgencyColor(requireContext(), days);
        int bgAlpha = days == 0 ? 52 : 36;
        int strokeAlpha = days == 0 ? 140 : 95;
        int iconBgAlpha = days == 0 ? 64 : 46;

        int translucentBg = Color.argb(
                bgAlpha, Color.red(urgencyColor), Color.green(urgencyColor), Color.blue(urgencyColor)
        );
        int strokeColor = Color.argb(
                strokeAlpha, Color.red(urgencyColor), Color.green(urgencyColor), Color.blue(urgencyColor)
        );
        int iconBgColor = Color.argb(
                iconBgAlpha, Color.red(urgencyColor), Color.green(urgencyColor), Color.blue(urgencyColor)
        );

        binding.cardSelectedDeadline.setCardBackgroundColor(translucentBg);
        binding.cardSelectedDeadline.setStrokeColor(strokeColor);
        binding.iconSelectedDeadlineBg.setBackgroundTintList(ColorStateList.valueOf(iconBgColor));

        boolean isWarranty = selected.getEventType() == DeadlineEvent.TYPE_WARRANTY;
        binding.ivSelectedDeadlineIcon.setImageResource(
                isWarranty ? R.drawable.ic_shield_check : R.drawable.ic_return_box
        );
        binding.ivSelectedDeadlineIcon.setImageTintList(ColorStateList.valueOf(urgencyColor));

        binding.tvSelectedDeadlineProduct.setText(selected.getProductName());

        String seller = selected.getSeller().trim();
        String sellerDisplay = seller.isEmpty() ? "Unknown" : seller;
        String typeLabel = isWarranty
                ? getString(R.string.legend_warranty)
                : getString(R.string.legend_return_deadline);
        binding.tvSelectedDeadlineMeta.setText(sellerDisplay + " \u00b7 " + typeLabel);

        binding.tvSelectedDeadlineDate.setText(formatShortMonthDay(selected.getStorageDate()));

        String countdownText;
        if (days <= 0) {
            countdownText = getString(R.string.due_today);
        } else if (days == 1) {
            countdownText = getString(R.string.one_day_left);
        } else {
            countdownText = getString(R.string.days_left_format, days);
        }
        binding.tvSelectedDeadlineCountdown.setText(countdownText);
        binding.tvSelectedDeadlineCountdown.setTextColor(urgencyColor);

        if (sameDay.size() > 1) {
            binding.layoutSameDaySwitcher.setVisibility(View.VISIBLE);
            binding.tvSameDayIndex.setText(
                    getString(R.string.radar_same_day_index, sameDayIndex + 1, sameDay.size())
            );
        } else {
            binding.layoutSameDaySwitcher.setVisibility(View.GONE);
        }

        binding.cardSelectedDeadline.setOnClickListener(
                v -> openQuickOverview(selected.getPurchaseId(), selected.getEventType())
        );

        if (animateTransition && ValueAnimator.areAnimatorsEnabled()) {
            binding.cardSelectedDeadline.setAlpha(0.65f);
            binding.cardSelectedDeadline.animate().alpha(1f).setDuration(160L).start();
        }
    }

    private void bindVaultLedger(@Nullable List<DashboardPurchaseItem> items) {
        binding.containerRecentPurchases.removeAllViews();
        if (items == null || items.isEmpty()) {
            return;
        }

        Set<String> newIds = viewModel.consumeNewPurchaseIds();
        boolean animatorsEnabled = ValueAnimator.areAnimatorsEnabled();
        float density = getResources().getDisplayMetrics().density;
        LayoutInflater inflater = LayoutInflater.from(requireContext());

        for (int i = 0; i < items.size(); i++) {
            DashboardPurchaseItem item = items.get(i);
            ItemLedgerEntryBinding rowBinding = ItemLedgerEntryBinding.inflate(
                    inflater, binding.containerRecentPurchases, false
            );

            rowBinding.lineTop.setVisibility(i == 0 ? View.INVISIBLE : View.VISIBLE);
            rowBinding.lineBottom.setVisibility(i == items.size() - 1 ? View.INVISIBLE : View.VISIBLE);

            rowBinding.tvLedgerName.setText(item.getProductName());
            rowBinding.tvLedgerStoreDate.setText(item.getStoreAndDate());
            rowBinding.tvLedgerPrice.setText(item.getPriceText());

            View rowRoot = rowBinding.getRoot();
            rowRoot.setContentDescription(
                    item.getProductName() + ", " + item.getStoreAndDate() + ", " + item.getPriceText()
            );
            rowRoot.setOnClickListener(v -> openQuickOverview(item.getPurchaseId(), -1));

            binding.containerRecentPurchases.addView(rowRoot);

            if (animatorsEnabled && newIds.contains(item.getPurchaseId())) {
                rowRoot.setAlpha(0f);
                rowRoot.setTranslationY(12f * density);
                rowRoot.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setDuration(240L)
                        .setInterpolator(new FastOutSlowInInterpolator())
                        .start();
            }
        }
    }

    @NonNull
    private String formatShortMonthDay(@NonNull String storageDate) {
        Calendar cal = DateCalcUtils.parseStorageDate(storageDate);
        if (cal == null) {
            return storageDate;
        }
        return new SimpleDateFormat("MMM d", Locale.US).format(cal.getTime());
    }

    private void openQuickOverview(@NonNull String purchaseId, int focusedDeadlineType) {
        if (getParentFragmentManager().findFragmentByTag(QuickPurchaseOverviewBottomSheet.TAG) != null) {
            return;
        }
        QuickPurchaseOverviewBottomSheet
                .newInstance(purchaseId, focusedDeadlineType)
                .show(getParentFragmentManager(), QuickPurchaseOverviewBottomSheet.TAG);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
