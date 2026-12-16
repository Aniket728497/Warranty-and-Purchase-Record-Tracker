package com.purchasevault.app.fragments;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.ActivityOptions;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.PopupMenu;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.color.MaterialColors;
import com.purchasevault.app.R;
import com.purchasevault.app.activities.PurchaseFlowActivity;
import com.purchasevault.app.activities.SearchActivity;
import com.purchasevault.app.adapters.PurchaseLibraryAdapter;
import com.purchasevault.app.databinding.FragmentPurchasesBinding;
import com.purchasevault.app.models.PurchaseDraft;
import com.purchasevault.app.repositories.PurchaseRepository;
import com.purchasevault.app.utils.DateCalcUtils;
import com.purchasevault.app.utils.HapticUtils;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Purchase Library tab displaying all active saved purchases from {@link PurchaseRepository}.
 */
public class PurchasesFragment extends Fragment {

    private static final int SORT_RECENT = 0;
    private static final int SORT_PRICE_DESC = 1;
    private static final int SORT_PRICE_ASC = 2;
    private static final int SORT_NEAREST_EXPIRY = 3;

    private static final long SEARCH_EXPAND_DURATION_MS = 200L;

    private FragmentPurchasesBinding binding;
    private PurchaseLibraryAdapter adapter;
    private List<PurchaseDraft> allActivePurchases = new ArrayList<>();
    private boolean filterActiveWarranty = false;
    private boolean filterExpiringSoon = false;
    @Nullable
    private String selectedCategory = null;
    private int sortMode = SORT_RECENT;

    private boolean isExpandingToSearch = false;
    private float currentSearchProgress = 0f;
    @Nullable
    private GradientDrawable capsuleDrawable;
    @Nullable
    private ValueAnimator searchAnimator;
    private final PathInterpolator expandInterpolator = new PathInterpolator(0.20f, 0f, 0f, 1f);

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentPurchasesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        adapter = new PurchaseLibraryAdapter(this::openPurchase);
        binding.rvPurchasesLibrary.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvPurchasesLibrary.setAdapter(adapter);

        setupExpandingSearch();
        setupFilterAndSortChips();

        PurchaseRepository.getInstance().getPurchasesLiveData().observe(
                getViewLifecycleOwner(),
                purchases -> {
                    allActivePurchases = purchases != null
                            ? new ArrayList<>(purchases)
                            : new ArrayList<>();
                    applyFiltersAndSort();
                }
        );
    }

    private void setupFilterAndSortChips() {
        binding.chipFilterAll.setOnClickListener(v -> {
            HapticUtils.performLightTap(v);
            filterActiveWarranty = false;
            filterExpiringSoon = false;
            selectedCategory = null;
            syncChipStates();
            applyFiltersAndSort();
        });

        binding.chipFilterActiveWarranty.setOnClickListener(v -> {
            HapticUtils.performLightTap(v);
            filterActiveWarranty = binding.chipFilterActiveWarranty.isChecked();
            syncChipStates();
            applyFiltersAndSort();
        });

        binding.chipFilterExpiringSoon.setOnClickListener(v -> {
            HapticUtils.performLightTap(v);
            filterExpiringSoon = binding.chipFilterExpiringSoon.isChecked();
            syncChipStates();
            applyFiltersAndSort();
        });

        binding.chipFilterCategory.setOnClickListener(v -> {
            HapticUtils.performLightTap(v);
            showCategoryMenu(v);
        });

        binding.chipSortMode.setOnClickListener(v -> {
            HapticUtils.performLightTap(v);
            showSortMenu(v);
        });

        syncChipStates();
    }

    private void syncChipStates() {
        boolean anyFilter = filterActiveWarranty || filterExpiringSoon || selectedCategory != null;
        binding.chipFilterAll.setChecked(!anyFilter);
        binding.chipFilterActiveWarranty.setChecked(filterActiveWarranty);
        binding.chipFilterExpiringSoon.setChecked(filterExpiringSoon);
        binding.chipFilterCategory.setChecked(selectedCategory != null);
        binding.chipFilterCategory.setText(
                selectedCategory != null ? selectedCategory : getString(R.string.filter_category_all)
        );
    }

    private void showCategoryMenu(@NonNull View anchor) {
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        menu.getMenu().add(Menu.NONE, 0, 0, getString(R.string.filter_all));
        Set<String> categories = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (PurchaseDraft draft : allActivePurchases) {
            String cat = draft.getCategory().trim();
            if (!cat.isEmpty()) {
                categories.add(cat);
            }
        }
        int id = 1;
        List<String> categoryList = new ArrayList<>(categories);
        for (String cat : categoryList) {
            menu.getMenu().add(Menu.NONE, id++, id, cat);
        }
        menu.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 0) {
                selectedCategory = null;
            } else {
                selectedCategory = categoryList.get(item.getItemId() - 1);
            }
            syncChipStates();
            applyFiltersAndSort();
            return true;
        });
        menu.show();
    }

    private void showSortMenu(@NonNull View anchor) {
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        menu.getMenu().add(Menu.NONE, SORT_RECENT, 0, getString(R.string.sort_recent));
        menu.getMenu().add(Menu.NONE, SORT_PRICE_DESC, 1, getString(R.string.sort_price_high));
        menu.getMenu().add(Menu.NONE, SORT_PRICE_ASC, 2, getString(R.string.sort_price_low));
        menu.getMenu().add(Menu.NONE, SORT_NEAREST_EXPIRY, 3, getString(R.string.sort_nearest_expiry));
        menu.setOnMenuItemClickListener(item -> {
            sortMode = item.getItemId();
            binding.chipSortMode.setText(item.getTitle());
            applyFiltersAndSort();
            return true;
        });
        menu.show();
    }

    private void applyFiltersAndSort() {
        if (binding == null) {
            return;
        }
        int totalCount = allActivePurchases.size();
        binding.hsvPurchasesFilters.setVisibility(totalCount == 0 ? View.GONE : View.VISIBLE);

        Calendar today = Calendar.getInstance();
        List<PurchaseDraft> filtered = new ArrayList<>();
        for (PurchaseDraft draft : allActivePurchases) {
            if (filterActiveWarranty && !hasActiveWarranty(draft, today)) {
                continue;
            }
            if (filterExpiringSoon && !isExpiringSoon(draft, today)) {
                continue;
            }
            if (selectedCategory != null
                    && !selectedCategory.equalsIgnoreCase(draft.getCategory().trim())) {
                continue;
            }
            filtered.add(draft);
        }

        if (sortMode == SORT_PRICE_DESC) {
            Collections.sort(filtered, (a, b) -> Double.compare(parsePrice(b), parsePrice(a)));
        } else if (sortMode == SORT_PRICE_ASC) {
            Collections.sort(filtered, (a, b) -> Double.compare(parsePrice(a), parsePrice(b)));
        } else if (sortMode == SORT_NEAREST_EXPIRY) {
            Collections.sort(filtered, Comparator.comparingInt(d -> nearestExpiryDays(d, today)));
        }

        int shownCount = filtered.size();
        if (totalCount == 0) {
            binding.tvPurchasesCount.setText("0 active purchases");
            binding.tvEmptyLibraryTitle.setText(R.string.empty_library_title);
            binding.tvEmptyLibrarySubtitle.setText(R.string.empty_library_subtitle);
        } else if (shownCount == totalCount) {
            binding.tvPurchasesCount.setText(totalCount == 1
                    ? "1 active purchase"
                    : totalCount + " active purchases");
        } else {
            binding.tvPurchasesCount.setText(shownCount + " of " + totalCount + " purchases");
            binding.tvEmptyLibraryTitle.setText(R.string.empty_filtered_title);
            binding.tvEmptyLibrarySubtitle.setText(R.string.empty_filtered_subtitle);
        }

        boolean isEmpty = shownCount == 0;
        binding.rvPurchasesLibrary.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        binding.layoutPurchasesEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        adapter.submitList(filtered);
    }

    private static boolean hasActiveWarranty(@NonNull PurchaseDraft draft, @NonNull Calendar today) {
        if (!draft.isHasWarranty() || draft.getWarrantyExpirationDate().trim().isEmpty()) {
            return false;
        }
        return DateCalcUtils.daysBetweenCalendarDates(today, draft.getWarrantyExpirationDate()) >= 0;
    }

    private static boolean isExpiringSoon(@NonNull PurchaseDraft draft, @NonNull Calendar today) {
        if (draft.isHasWarranty() && !draft.getWarrantyExpirationDate().trim().isEmpty()) {
            int days = DateCalcUtils.daysBetweenCalendarDates(today, draft.getWarrantyExpirationDate());
            if (days >= 0 && days <= 20) {
                return true;
            }
        }
        if (draft.isHasReturn() && !draft.isReturnCompleted()
                && !draft.getReturnDeadline().trim().isEmpty()) {
            int days = DateCalcUtils.daysBetweenCalendarDates(today, draft.getReturnDeadline());
            return days >= 0 && days <= 20;
        }
        return false;
    }

    private static int nearestExpiryDays(@NonNull PurchaseDraft draft, @NonNull Calendar today) {
        int best = Integer.MAX_VALUE;
        if (draft.isHasWarranty() && !draft.getWarrantyExpirationDate().trim().isEmpty()) {
            int days = DateCalcUtils.daysBetweenCalendarDates(today, draft.getWarrantyExpirationDate());
            if (days >= 0) {
                best = Math.min(best, days);
            }
        }
        if (draft.isHasReturn() && !draft.isReturnCompleted()
                && !draft.getReturnDeadline().trim().isEmpty()) {
            int days = DateCalcUtils.daysBetweenCalendarDates(today, draft.getReturnDeadline());
            if (days >= 0) {
                best = Math.min(best, days);
            }
        }
        return best;
    }

    private static double parsePrice(@NonNull PurchaseDraft draft) {
        String raw = draft.getPurchasePrice();
        if (raw == null || raw.trim().isEmpty()) {
            return 0.0;
        }
        String cleaned = raw.replaceAll("[^0-9.]", "");
        if (cleaned.isEmpty()) {
            return 0.0;
        }
        try {
            return Double.parseDouble(cleaned);
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    private void openPurchase(@NonNull PurchaseDraft purchase) {
        if (getChildFragmentManager().findFragmentByTag(QuickPurchaseOverviewBottomSheet.TAG) != null) {
            return;
        }
        QuickPurchaseOverviewBottomSheet
                .newLibraryInstance(this, purchase.getId())
                .show(getChildFragmentManager(), QuickPurchaseOverviewBottomSheet.TAG);
    }

    private void setupExpandingSearch() {
        float density = getResources().getDisplayMetrics().density;
        int fillColor = MaterialColors.getColor(
                binding.getRoot(), com.google.android.material.R.attr.colorSurface);
        int strokeColor = MaterialColors.getColor(
                binding.getRoot(), com.google.android.material.R.attr.colorOutlineVariant);
        int strokeWidth = Math.max(1, getResources().getDimensionPixelSize(R.dimen.stroke_width_card));
        float cornerRadius = 22f * density;

        capsuleDrawable = new GradientDrawable();
        capsuleDrawable.setShape(GradientDrawable.RECTANGLE);
        capsuleDrawable.setColor(fillColor);
        capsuleDrawable.setStroke(strokeWidth, strokeColor);
        capsuleDrawable.setCornerRadius(cornerRadius);
        Drawable lockedWrapper = new Drawable() {
            @Override
            public void draw(@NonNull Canvas canvas) {
                if (capsuleDrawable != null) {
                    capsuleDrawable.draw(canvas);
                }
            }

            @Override
            public void setAlpha(int alpha) {
                if (capsuleDrawable != null) {
                    capsuleDrawable.setAlpha(alpha);
                }
            }

            @Override
            public void setColorFilter(@Nullable ColorFilter colorFilter) {
                if (capsuleDrawable != null) {
                    capsuleDrawable.setColorFilter(colorFilter);
                }
            }

            @Override
            public int getOpacity() {
                return PixelFormat.TRANSLUCENT;
            }
        };
        binding.searchCapsuleBg.setBackground(lockedWrapper);

        binding.searchCapsuleBg.addOnLayoutChangeListener(
                (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) ->
                        applySearchProgress(currentSearchProgress)
        );

        binding.btnSearchHit.setOnClickListener(v -> {
            if (isExpandingToSearch) {
                return;
            }
            isExpandingToSearch = true;
            HapticUtils.performLightTap(v);
            launchDedicatedSearch();
        });
    }

    private void startSearchTransition() {
        if (binding == null) {
            return;
        }
        if (searchAnimator != null) {
            searchAnimator.cancel();
            searchAnimator = null;
        }

        if (!ValueAnimator.areAnimatorsEnabled() || binding.searchCapsuleBg.getWidth() == 0) {
            launchDedicatedSearch();
            return;
        }

        searchAnimator = ValueAnimator.ofFloat(currentSearchProgress, 1f);
        searchAnimator.setDuration(SEARCH_EXPAND_DURATION_MS);
        searchAnimator.setInterpolator(new LinearInterpolator());
        searchAnimator.addUpdateListener(anim -> {
            if (binding == null) {
                return;
            }
            applySearchProgress((float) anim.getAnimatedValue());
        });
        searchAnimator.addListener(new AnimatorListenerAdapter() {
            private boolean canceled = false;

            @Override
            public void onAnimationCancel(Animator animation) {
                canceled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (!canceled && isAdded() && binding != null) {
                    applySearchProgress(1f);
                    launchDedicatedSearch();
                }
            }
        });
        searchAnimator.start();
    }

    private void applySearchProgress(float progress) {
        if (binding == null || capsuleDrawable == null) {
            return;
        }
        currentSearchProgress = clamp01(progress);

        int fullWidth = binding.searchCapsuleBg.getWidth();
        int height = binding.searchCapsuleBg.getHeight();
        if (fullWidth == 0 || height == 0) {
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        int collapsedWidth = Math.min(fullWidth, Math.round(44f * density));
        // Leave 44dp for the back button + 10dp gap so final bar matches SearchActivity
        int expandedLeft = Math.min(fullWidth - collapsedWidth, Math.round(54f * density));

        // Phase A (0.00 - 0.16): brief right-anchored compression anticipation
        float anticipation = currentSearchProgress < 0.16f
                ? (float) Math.sin((currentSearchProgress / 0.16f) * Math.PI)
                : 0f;

        // Phase B (0.16 - 1.00): strictly monotonic right-to-left expansion (no overshoot/rebound)
        float travelU = clamp01((currentSearchProgress - 0.16f) / 0.84f);
        float easeTravel = expandInterpolator.getInterpolation(travelU);

        int collapsedLeft = fullWidth - collapsedWidth;
        int currentLeft = Math.round(collapsedLeft + (expandedLeft - collapsedLeft) * easeTravel);

        capsuleDrawable.setBounds(currentLeft, 0, fullWidth, height);
        binding.searchCapsuleBg.invalidate();

        // Anchor scale transforms to the right edge so the right border never drifts
        binding.searchCapsuleBg.setPivotX(fullWidth);
        binding.searchCapsuleBg.setPivotY(height / 2f);
        float scaleX = 1f - 0.10f * anticipation;
        float scaleY = 1f + 0.06f * anticipation - 0.04f * (float) Math.sin(travelU * Math.PI);
        binding.searchCapsuleBg.setScaleX(scaleX);
        binding.searchCapsuleBg.setScaleY(scaleY);

        // Glide search icon smoothly from right circle center to SearchActivity icon position (68dp)
        float startIconX = fullWidth - (32f * density);
        float endIconX = expandedLeft + (14f * density);
        float maxIconShift = Math.max(0f, startIconX - endIconX);
        binding.ivSearchIcon.setTranslationX(-maxIconShift * easeTravel);

        // Fade title out cleanly before the capsule reaches it; fade ghost back + hint in
        binding.tvPurchasesTitle.setAlpha(1f - clamp01(travelU * 2.4f));
        float revealAlpha = clamp01((travelU - 0.40f) / 0.50f);
        binding.btnBackGhost.setVisibility(revealAlpha > 0.01f ? View.VISIBLE : View.INVISIBLE);
        binding.btnBackGhost.setAlpha(revealAlpha);
        binding.tvSearchPlaceholder.setVisibility(revealAlpha > 0.01f ? View.VISIBLE : View.INVISIBLE);
        binding.tvSearchPlaceholder.setAlpha(revealAlpha);
    }

    private void launchDedicatedSearch() {
        if (!isAdded()) {
            return;
        }
        Intent intent = new Intent(requireContext(), SearchActivity.class);
        intent.putExtra(SearchActivity.EXTRA_FROM_CAPSULE, true);
        Bundle opts = ActivityOptions.makeCustomAnimation(requireContext(), 0, 0).toBundle();
        startActivity(intent, opts);
    }

    private void resetSearchCapsule() {
        if (searchAnimator != null) {
            searchAnimator.cancel();
            searchAnimator = null;
        }
        isExpandingToSearch = false;
        currentSearchProgress = 0f;
        if (binding != null) {
            applySearchProgress(0f);
        }
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    @Override
    public void onResume() {
        super.onResume();
        resetSearchCapsule();
    }

    @Override
    public void onDestroyView() {
        if (searchAnimator != null) {
            searchAnimator.cancel();
            searchAnimator = null;
        }
        super.onDestroyView();
        binding = null;
        capsuleDrawable = null;
    }
}
