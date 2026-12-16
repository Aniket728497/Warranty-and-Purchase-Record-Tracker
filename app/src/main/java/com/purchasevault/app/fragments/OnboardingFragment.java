package com.purchasevault.app.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.AttrRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;

import com.google.android.material.color.MaterialColors;
import com.purchasevault.app.databinding.FragmentOnboardingPageBinding;
import com.purchasevault.app.models.OnboardingPage;

/**
 * Reusable fragment rendering a single onboarding page from its {@link OnboardingPage} configuration.
 */
public class OnboardingFragment extends Fragment {

    private static final String ARG_ILLUSTRATION_RES = "arg_illustration_res";
    private static final String ARG_CONTAINER_COLOR_ATTR = "arg_container_color_attr";
    private static final String ARG_TITLE_RES = "arg_title_res";
    private static final String ARG_DESC_RES = "arg_desc_res";

    private FragmentOnboardingPageBinding binding;

    @NonNull
    public static OnboardingFragment newInstance(@NonNull OnboardingPage page) {
        OnboardingFragment fragment = new OnboardingFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_ILLUSTRATION_RES, page.getIllustrationRes());
        args.putInt(ARG_CONTAINER_COLOR_ATTR, page.getContainerColorAttr());
        args.putInt(ARG_TITLE_RES, page.getTitleRes());
        args.putInt(ARG_DESC_RES, page.getDescriptionRes());
        fragment.setArguments(args);
        return fragment;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentOnboardingPageBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        Bundle args = getArguments();
        if (args == null) {
            return;
        }

        @DrawableRes int illustrationRes = args.getInt(ARG_ILLUSTRATION_RES);
        @AttrRes int containerColorAttr = args.getInt(ARG_CONTAINER_COLOR_ATTR);
        @StringRes int titleRes = args.getInt(ARG_TITLE_RES);
        @StringRes int descRes = args.getInt(ARG_DESC_RES);

        int containerColor = MaterialColors.getColor(binding.getRoot(), containerColorAttr);
        binding.cardIllustration.setCardBackgroundColor(containerColor);
        binding.ivOnboardingIllustration.setImageResource(illustrationRes);
        binding.tvOnboardingTitle.setText(titleRes);
        binding.tvOnboardingDescription.setText(descRes);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
