package com.purchasevault.app.models;

import androidx.annotation.AttrRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;

/**
 * Immutable configuration model for a single onboarding page.
 */
public class OnboardingPage {

    @DrawableRes
    private final int illustrationRes;
    @AttrRes
    private final int containerColorAttr;
    @StringRes
    private final int titleRes;
    @StringRes
    private final int descriptionRes;
    private final boolean lastPage;

    public OnboardingPage(
            @DrawableRes int illustrationRes,
            @AttrRes int containerColorAttr,
            @StringRes int titleRes,
            @StringRes int descriptionRes,
            boolean lastPage
    ) {
        this.illustrationRes = illustrationRes;
        this.containerColorAttr = containerColorAttr;
        this.titleRes = titleRes;
        this.descriptionRes = descriptionRes;
        this.lastPage = lastPage;
    }

    @DrawableRes
    public int getIllustrationRes() {
        return illustrationRes;
    }

    @AttrRes
    public int getContainerColorAttr() {
        return containerColorAttr;
    }

    @StringRes
    public int getTitleRes() {
        return titleRes;
    }

    @StringRes
    public int getDescriptionRes() {
        return descriptionRes;
    }

    public boolean isLastPage() {
        return lastPage;
    }
}
