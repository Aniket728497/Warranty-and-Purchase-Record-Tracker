package com.purchasevault.app.adapters;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;

import com.purchasevault.app.fragments.OnboardingFragment;
import com.purchasevault.app.models.OnboardingPage;

import java.util.List;

/**
 * ViewPager2 adapter providing reusable {@link OnboardingFragment} pages.
 */
public class OnboardingPagerAdapter extends FragmentStateAdapter {

    private final List<OnboardingPage> pages;

    public OnboardingPagerAdapter(
            @NonNull FragmentActivity fragmentActivity,
            @NonNull List<OnboardingPage> pages
    ) {
        super(fragmentActivity);
        this.pages = pages;
    }

    @NonNull
    @Override
    public Fragment createFragment(int position) {
        return OnboardingFragment.newInstance(pages.get(position));
    }

    @Override
    public int getItemCount() {
        return pages.size();
    }
}
