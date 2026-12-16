package com.purchasevault.app.activities;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.snackbar.Snackbar;
import com.purchasevault.app.R;
import com.purchasevault.app.adapters.RecentSearchAdapter;
import com.purchasevault.app.fragments.QuickPurchaseOverviewBottomSheet;
import com.purchasevault.app.adapters.SearchResultAdapter;
import com.purchasevault.app.databinding.ActivitySearchBinding;
import com.purchasevault.app.models.SearchPurchaseItem;
import com.purchasevault.app.viewmodels.SearchViewModel;

import java.util.List;

/**
 * Hosts the PurchaseVault Search (Recent Searches) and Search Results experience.
 */
public class SearchActivity extends AppCompatActivity {

    public static final String EXTRA_FROM_CAPSULE = "extra_from_capsule";

    private ActivitySearchBinding binding;
    private SearchViewModel viewModel;
    private RecentSearchAdapter recentSearchAdapter;
    private SearchResultAdapter searchResultAdapter;
    private boolean suppressTextWatcher = false;
    private boolean hasFocusedInitialSearch = false;
    private ValueAnimator revealAnimator;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        boolean fromCapsule = getIntent().getBooleanExtra(EXTRA_FROM_CAPSULE, false);
        if (fromCapsule) {
            getWindow().setWindowAnimations(0);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0);
            } else {
                overridePendingTransition(0, 0);
            }
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, R.anim.pv_fade_in, R.anim.pv_fade_out);
            } else {
                overridePendingTransition(R.anim.pv_fade_in, R.anim.pv_fade_out);
            }
        }
        EdgeToEdge.enable(this);

        binding = ActivitySearchBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(SearchViewModel.class);
        hasFocusedInitialSearch = savedInstanceState != null || fromCapsule;

        applyWindowInsets();
        setupRecyclerViews();
        setupSearchInput();
        setupClickListeners();
        setupBackNavigation();
        observeViewModel();

        if (savedInstanceState == null) {
            if (fromCapsule) {
                startSynchronizedCapsuleReveal();
            } else {
                startTopDownRevealAnimation();
            }
        }
    }

    private void startSynchronizedCapsuleReveal() {
        if (!ValueAnimator.areAnimatorsEnabled()) {
            focusSearchFieldAndShowKeyboard();
            return;
        }

        final float density = getResources().getDisplayMetrics().density;
        final int bgColor = MaterialColors.getColor(binding.searchRoot, android.R.attr.colorBackground);
        final ColorDrawable rootBg = new ColorDrawable(bgColor);
        rootBg.setAlpha(0);
        binding.searchRoot.setBackground(rootBg);

        final int fillColor = MaterialColors.getColor(
                binding.searchRoot, com.google.android.material.R.attr.colorSurface);
        final int strokeColor = MaterialColors.getColor(
                binding.searchRoot, com.google.android.material.R.attr.colorOutlineVariant);
        final int strokeWidth = Math.max(1, getResources().getDimensionPixelSize(R.dimen.stroke_width_card));
        final GradientDrawable capsuleDrawable = new GradientDrawable();
        capsuleDrawable.setShape(GradientDrawable.RECTANGLE);
        capsuleDrawable.setColor(fillColor);
        capsuleDrawable.setStroke(strokeWidth, strokeColor);
        capsuleDrawable.setCornerRadius(22f * density);

        final Drawable lockedWrapper = new Drawable() {
            @Override
            public void draw(@NonNull Canvas canvas) {
                capsuleDrawable.draw(canvas);
            }

            @Override
            public void setAlpha(int alpha) {
                capsuleDrawable.setAlpha(alpha);
            }

            @Override
            public void setColorFilter(@Nullable ColorFilter colorFilter) {
                capsuleDrawable.setColorFilter(colorFilter);
            }

            @Override
            public int getOpacity() {
                return PixelFormat.TRANSLUCENT;
            }
        };
        binding.searchInputContainer.setBackground(lockedWrapper);

        final float bodyOffsetY = 44f * density;
        final View[] bodyViews = new View[]{
                binding.layoutRecentSearches,
                binding.rvSearchResults,
                binding.layoutNoResults,
                binding.layoutEmptySearch
        };
        binding.btnBack.setAlpha(0f);
        binding.etSearchQuery.setAlpha(0f);
        for (View v : bodyViews) {
            v.setAlpha(0f);
            v.setTranslationY(bodyOffsetY);
        }

        binding.searchInputContainer.post(() -> {
            if (isFinishing() || isDestroyed() || binding == null) {
                return;
            }
            final int fullWidth = binding.searchInputContainer.getWidth();
            final int height = binding.searchInputContainer.getHeight();
            if (fullWidth <= 0 || height <= 0) {
                rootBg.setAlpha(255);
                binding.searchInputContainer.setBackgroundResource(R.drawable.bg_search_field);
                binding.btnBack.setAlpha(1f);
                binding.etSearchQuery.setAlpha(1f);
                for (View v : bodyViews) {
                    v.setAlpha(1f);
                    v.setTranslationY(0f);
                }
                focusSearchFieldAndShowKeyboard();
                return;
            }

            final int collapsedWidth = Math.min(fullWidth, Math.round(44f * density));
            final int collapsedLeft = fullWidth - collapsedWidth;
            final PathInterpolator ease = new PathInterpolator(0.20f, 0f, 0f, 1f);

            capsuleDrawable.setBounds(collapsedLeft, 0, fullWidth, height);
            binding.searchInputContainer.invalidate();

            revealAnimator = ValueAnimator.ofFloat(0f, 1f);
            revealAnimator.setDuration(240L);
            revealAnimator.setInterpolator(new LinearInterpolator());
            revealAnimator.addUpdateListener(anim -> {
                if (binding == null) {
                    return;
                }
                float t = (float) anim.getAnimatedValue();

                // Phase A (0.00 - 0.16): brief right-anchored compression
                float anticipation = t < 0.16f
                        ? (float) Math.sin((t / 0.16f) * Math.PI)
                        : 0f;

                // Phase B (0.16 - 1.00): right-to-left capsule expansion
                float travelU = Math.max(0f, Math.min(1f, (t - 0.16f) / 0.84f));
                float easeTravel = ease.getInterpolation(travelU);

                int currentLeft = Math.round(collapsedLeft * (1f - easeTravel));
                capsuleDrawable.setBounds(currentLeft, 0, fullWidth, height);
                binding.searchInputContainer.invalidate();

                binding.searchInputContainer.setPivotX(fullWidth);
                binding.searchInputContainer.setPivotY(height / 2f);
                binding.searchInputContainer.setScaleX(1f - 0.10f * anticipation);
                binding.searchInputContainer.setScaleY(
                        1f + 0.06f * anticipation - 0.04f * (float) Math.sin(travelU * Math.PI)
                );

                // Keep search icon inside the expanding capsule's left edge
                binding.ivSearchIcon.setTranslationX(currentLeft);

                // Simultaneously fade background + back button + hint + bottom-to-top body
                float revealP = Math.max(0f, Math.min(1f, (t - 0.08f) / 0.92f));
                float easeBody = ease.getInterpolation(revealP);
                rootBg.setAlpha(Math.round(255f * easeBody));

                float chromeAlpha = Math.max(0f, Math.min(1f, (travelU - 0.30f) / 0.55f));
                binding.btnBack.setAlpha(chromeAlpha);
                binding.etSearchQuery.setAlpha(chromeAlpha);

                for (View v : bodyViews) {
                    v.setAlpha(easeBody);
                    v.setTranslationY(bodyOffsetY * (1f - easeBody));
                }
            });
            revealAnimator.addListener(new AnimatorListenerAdapter() {
                private boolean canceled = false;

                @Override
                public void onAnimationCancel(Animator animation) {
                    canceled = true;
                }

                @Override
                public void onAnimationEnd(Animator animation) {
                    if (binding == null) {
                        return;
                    }
                    rootBg.setAlpha(255);
                    binding.searchInputContainer.setScaleX(1f);
                    binding.searchInputContainer.setScaleY(1f);
                    binding.searchInputContainer.setBackgroundResource(R.drawable.bg_search_field);
                    binding.ivSearchIcon.setTranslationX(0f);
                    binding.btnBack.setAlpha(1f);
                    binding.etSearchQuery.setAlpha(1f);
                    for (View v : bodyViews) {
                        v.setAlpha(1f);
                        v.setTranslationY(0f);
                    }
                    if (!canceled) {
                        focusSearchFieldAndShowKeyboard();
                    }
                }
            });
            revealAnimator.start();
        });
    }

    private void applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.searchRoot, (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime());
            int bottomInset = Math.max(systemBars.bottom, imeInsets.bottom);
            view.setPadding(
                    systemBars.left,
                    systemBars.top,
                    systemBars.right,
                    bottomInset
            );
            return insets;
        });
    }

    private void setupRecyclerViews() {
        recentSearchAdapter = new RecentSearchAdapter(this::onRecentSearchSelected);
        binding.rvRecentSearches.setLayoutManager(new LinearLayoutManager(this));
        binding.rvRecentSearches.setAdapter(recentSearchAdapter);

        searchResultAdapter = new SearchResultAdapter(this::onSearchResultSelected);
        binding.rvSearchResults.setLayoutManager(new LinearLayoutManager(this));
        binding.rvSearchResults.setAdapter(searchResultAdapter);
    }

    private void setupSearchInput() {
        binding.etSearchQuery.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String text = s == null ? "" : s.toString();
                binding.btnClearQuery.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
                if (!suppressTextWatcher) {
                    viewModel.updateQuery(text);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        binding.etSearchQuery.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                submitCurrentQuery();
                return true;
            }
            return false;
        });
    }

    private void setupClickListeners() {
        binding.btnBack.setOnClickListener(v -> handleBackNavigation());
        binding.btnClearRecent.setOnClickListener(v -> viewModel.clearRecentSearches());
        binding.btnClearQuery.setOnClickListener(v -> {
            setQueryTextProgrammatically("");
            viewModel.clearQueryAndReturn();
            focusSearchFieldAndShowKeyboard();
        });
    }

    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                handleBackNavigation();
            }
        });
    }

    private void handleBackNavigation() {
        if (Boolean.TRUE.equals(viewModel.hasSearchablePurchases().getValue())
                && Boolean.TRUE.equals(viewModel.isShowingResults().getValue())) {
            viewModel.returnToRecentSearches();
            focusSearchFieldAndShowKeyboard();
        } else {
            finish();
        }
    }

    private void observeViewModel() {
        viewModel.hasSearchablePurchases().observe(this, hasPurchases -> {
            boolean searchable = Boolean.TRUE.equals(hasPurchases);
            binding.searchInputContainer.setVisibility(searchable ? View.VISIBLE : View.GONE);
            binding.layoutEmptySearch.setVisibility(searchable ? View.GONE : View.VISIBLE);

            if (!searchable) {
                binding.layoutRecentSearches.setVisibility(View.GONE);
                binding.layoutSearchResults.setVisibility(View.GONE);
                hideKeyboard();
            } else {
                boolean showResults = Boolean.TRUE.equals(viewModel.isShowingResults().getValue());
                binding.layoutRecentSearches.setVisibility(showResults ? View.GONE : View.VISIBLE);
                binding.layoutSearchResults.setVisibility(showResults ? View.VISIBLE : View.GONE);
                if (!hasFocusedInitialSearch) {
                    hasFocusedInitialSearch = true;
                    focusSearchFieldAndShowKeyboard();
                }
            }
        });

        viewModel.getRecentSearches().observe(this, this::renderRecentSearches);
        viewModel.getSearchResults().observe(this, this::renderSearchResults);
        viewModel.isShowingResults().observe(this, showingResults -> {
            if (!Boolean.TRUE.equals(viewModel.hasSearchablePurchases().getValue())) {
                return;
            }
            boolean showResults = Boolean.TRUE.equals(showingResults);
            binding.layoutRecentSearches.setVisibility(showResults ? View.GONE : View.VISIBLE);
            binding.layoutSearchResults.setVisibility(showResults ? View.VISIBLE : View.GONE);
        });

        viewModel.getCurrentQuery().observe(this, query -> {
            String currentText = binding.etSearchQuery.getText() == null
                    ? ""
                    : binding.etSearchQuery.getText().toString();
            if (query != null && !query.equals(currentText)) {
                setQueryTextProgrammatically(query);
            }
        });
    }

    private void renderRecentSearches(@NonNull List<String> queries) {
        recentSearchAdapter.submitList(queries);
        boolean isEmpty = queries.isEmpty();
        binding.rvRecentSearches.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        binding.tvRecentEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        binding.btnClearRecent.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
    }

    private void renderSearchResults(@NonNull List<SearchPurchaseItem> results) {
        searchResultAdapter.submitList(results);
        int count = results.size();
        binding.tvResultsCount.setText(
                getResources().getQuantityString(R.plurals.search_results_count, count, count)
        );

        boolean isEmpty = results.isEmpty();
        binding.cardResultsContainer.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        binding.layoutNoResults.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
    }

    private void onRecentSearchSelected(@NonNull String query) {
        setQueryTextProgrammatically(query);
        hideKeyboard();
        viewModel.submitSearch(query);
    }

    private void submitCurrentQuery() {
        String query = binding.etSearchQuery.getText() == null
                ? ""
                : binding.etSearchQuery.getText().toString();
        if (!query.trim().isEmpty()) {
            hideKeyboard();
            viewModel.submitSearch(query);
        }
    }

    private void onSearchResultSelected(@NonNull SearchPurchaseItem item) {
        hideKeyboard();
        if (getSupportFragmentManager().findFragmentByTag(QuickPurchaseOverviewBottomSheet.TAG) != null) {
            return;
        }
        QuickPurchaseOverviewBottomSheet
                .newInstance(item.getPurchaseId(), -1)
                .show(getSupportFragmentManager(), QuickPurchaseOverviewBottomSheet.TAG);
    }

    private void setQueryTextProgrammatically(@NonNull String query) {
        suppressTextWatcher = true;
        binding.etSearchQuery.setText(query);
        binding.etSearchQuery.setSelection(query.length());
        suppressTextWatcher = false;
    }

    private void focusSearchFieldAndShowKeyboard() {
        binding.etSearchQuery.requestFocus();
        binding.etSearchQuery.post(() -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(binding.etSearchQuery, InputMethodManager.SHOW_IMPLICIT);
            }
        });
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(binding.etSearchQuery.getWindowToken(), 0);
        }
    }

    private void startTopDownRevealAnimation() {
        if (!ValueAnimator.areAnimatorsEnabled()) {
            return;
        }
        final View root = binding.searchRoot;
        final float initialOffsetY = 20f * getResources().getDisplayMetrics().density;
        root.setAlpha(0f);
        root.setTranslationY(initialOffsetY);
        root.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(240L)
                .setInterpolator(new PathInterpolator(0.20f, 0f, 0f, 1f))
                .start();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (revealAnimator != null) {
            revealAnimator.cancel();
            revealAnimator = null;
        }
    }
}
