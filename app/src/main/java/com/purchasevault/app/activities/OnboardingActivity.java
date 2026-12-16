package com.purchasevault.app.activities;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.color.MaterialColors;
import com.purchasevault.app.R;
import com.purchasevault.app.adapters.OnboardingPagerAdapter;
import com.purchasevault.app.databinding.ActivityOnboardingBinding;
import com.purchasevault.app.models.OnboardingPage;
import com.purchasevault.app.preferences.AppPreferences;

import java.util.Arrays;
import java.util.List;

/**
 * Hosts the 3-screen PurchaseVault onboarding flow using a reusable ViewPager2 architecture.
 */
public class OnboardingActivity extends AppCompatActivity {

    private ActivityOnboardingBinding binding;
    private AppPreferences appPreferences;
    private List<OnboardingPage> pages;
    private OnBackPressedCallback backPressedCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        appPreferences = new AppPreferences(this);
        binding = ActivityOnboardingBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        applyWindowInsets();
        setupPages();
        setupViewPager();
        setupButtons();
        setupBackNavigation();

        updateControlsForPage(binding.viewPager.getCurrentItem());
    }

    private void applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.onboardingRoot, (view, insets) -> {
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

    private void setupPages() {
        pages = Arrays.asList(
                new OnboardingPage(
                        R.drawable.ill_onboarding_organize,
                        com.google.android.material.R.attr.colorPrimaryContainer,
                        R.string.onboarding_title_1,
                        R.string.onboarding_desc_1,
                        false
                ),
                new OnboardingPage(
                        R.drawable.ill_onboarding_scan,
                        R.attr.colorSuccessContainer,
                        R.string.onboarding_title_2,
                        R.string.onboarding_desc_2,
                        false
                ),
                new OnboardingPage(
                        R.drawable.ill_onboarding_calendar,
                        R.attr.colorWarningContainer,
                        R.string.onboarding_title_3,
                        R.string.onboarding_desc_3,
                        true
                )
        );
    }

    private void setupViewPager() {
        OnboardingPagerAdapter adapter = new OnboardingPagerAdapter(this, pages);
        binding.viewPager.setAdapter(adapter);
        binding.viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                super.onPageSelected(position);
                updateControlsForPage(position);
            }
        });
    }

    private void setupButtons() {
        binding.btnSkip.setOnClickListener(v -> completeOnboarding());

        binding.btnNext.setOnClickListener(v -> {
            int current = binding.viewPager.getCurrentItem();
            if (current < pages.size() - 1) {
                binding.viewPager.setCurrentItem(current + 1, true);
            } else {
                completeOnboarding();
            }
        });
    }

    private void setupBackNavigation() {
        backPressedCallback = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                int current = binding.viewPager.getCurrentItem();
                if (current > 0) {
                    binding.viewPager.setCurrentItem(current - 1, true);
                }
            }
        };
        getOnBackPressedDispatcher().addCallback(this, backPressedCallback);
    }

    private void updateControlsForPage(int position) {
        OnboardingPage page = pages.get(position);
        boolean isLast = page.isLastPage();

        binding.btnSkip.setVisibility(isLast ? View.INVISIBLE : View.VISIBLE);
        if (isLast) {
            binding.btnNext.setText(R.string.onboarding_action_get_started);
            binding.btnNext.setIconResource(R.drawable.ic_check_circle);
        } else {
            binding.btnNext.setText(R.string.onboarding_action_next);
            binding.btnNext.setIconResource(R.drawable.ic_arrow_forward);
        }

        updateIndicators(position);

        if (backPressedCallback != null) {
            backPressedCallback.setEnabled(position > 0);
        }
    }

    private void updateIndicators(int selectedPosition) {
        int activeColor = MaterialColors.getColor(
                binding.indicatorContainer,
                com.google.android.material.R.attr.colorPrimary
        );
        int inactiveColor = MaterialColors.getColor(
                binding.indicatorContainer,
                com.google.android.material.R.attr.colorOutline
        );

        View[] indicators = new View[]{
                binding.indicator0,
                binding.indicator1,
                binding.indicator2
        };

        float density = getResources().getDisplayMetrics().density;
        int activeWidthPx = Math.round(18 * density);
        int inactiveWidthPx = Math.round(6 * density);

        for (int i = 0; i < indicators.length; i++) {
            View dot = indicators[i];
            boolean isSelected = (i == selectedPosition);

            ViewGroup.LayoutParams params = dot.getLayoutParams();
            params.width = isSelected ? activeWidthPx : inactiveWidthPx;
            dot.setLayoutParams(params);
            dot.setBackgroundTintList(ColorStateList.valueOf(isSelected ? activeColor : inactiveColor));
        }
    }

    private void completeOnboarding() {
        appPreferences.setOnboardingCompleted(true);
        Intent intent = new Intent(this, MainActivity.class);
        startActivity(intent);
        finish();
    }
}
