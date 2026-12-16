package com.purchasevault.app.activities;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.snackbar.Snackbar;
import com.purchasevault.app.PurchaseVaultApplication;
import com.purchasevault.app.R;
import com.purchasevault.app.databinding.ActivityMainBinding;
import com.purchasevault.app.databinding.LayoutBottomNavBinding;
import com.purchasevault.app.fragments.AddPurchaseBottomSheet;
import com.purchasevault.app.fragments.CalendarFragment;
import com.purchasevault.app.fragments.HomeFragment;
import com.purchasevault.app.fragments.PurchasesFragment;
import com.purchasevault.app.fragments.SettingsFragment;
import com.purchasevault.app.preferences.AppPreferences;
import com.purchasevault.app.utils.HapticUtils;
import com.purchasevault.app.viewmodels.CalendarViewModel;

/**
 * Single-activity shell hosting the primary destinations and custom bottom navigation.
 */
public class MainActivity extends AppCompatActivity {

    private static final String KEY_SELECTED_TAB = "selected_tab";

    private static final int TAB_HOME = 0;
    private static final int TAB_CALENDAR = 1;
    private static final int TAB_PURCHASES = 2;
    private static final int TAB_SETTINGS = 3;

    private static final int POS_HOME = 0;
    private static final int POS_CALENDAR = 1;
    private static final int POS_ADD = 2;
    private static final int POS_PURCHASES = 3;
    private static final int POS_SETTINGS = 4;

    private static final long PILL_ANIM_DURATION_MS = 520L;
    private static final int PILL_ALPHA_TAB = 42;
    private static final int PILL_ALPHA_ADD = 72;

    private ActivityMainBinding binding;
    private LayoutBottomNavBinding navBinding;
    private int currentTab = TAB_HOME;
    private int highlightedPos = POS_HOME;
    private int preAddTab = TAB_HOME;
    @Nullable
    private ValueAnimator pillAnimator;
    private int currentPillAlpha = PILL_ALPHA_TAB;
    private OnBackPressedCallback backPressedCallback;
    private boolean biometricPromptShowing = false;

    private final ActivityResultLauncher<Intent> receiptScannerLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                            String imagePath = result.getData().getStringExtra(
                                    ReceiptScannerActivity.EXTRA_RECEIPT_IMAGE_PATH
                            );
                            if (imagePath != null && !imagePath.isEmpty()) {
                                Intent ocrIntent = new Intent(this, ReceiptImportActivity.class);
                                ocrIntent.putExtra(
                                        ReceiptImportActivity.EXTRA_INPUT_IMAGE_PATH,
                                        imagePath
                                );
                                launchReceiptImport(ocrIntent);
                            }
                        }
                    }
            );

    private final ActivityResultLauncher<Intent> receiptImportLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                            String action = result.getData().getStringExtra(
                                    ReceiptImportActivity.EXTRA_RESULT_ACTION
                            );
                            if (ReceiptImportActivity.ACTION_RESULT_OCR_SUCCESS.equals(action)) {
                                String text = result.getData().getStringExtra(
                                        ReceiptImportActivity.EXTRA_OCR_EXTRACTED_TEXT
                                );
                                String filePath = result.getData().getStringExtra(
                                        ReceiptImportActivity.EXTRA_RECEIPT_FILE_PATH
                                );
                                launchPurchaseFlow(text, filePath);
                            } else if (ReceiptImportActivity.ACTION_RESULT_ENTER_MANUALLY.equals(action)) {
                                String filePath = result.getData().getStringExtra(
                                        ReceiptImportActivity.EXTRA_RECEIPT_FILE_PATH
                                );
                                launchPurchaseFlow(null, filePath);
                            }
                        }
                    }
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        AppPreferences appPreferences = new AppPreferences(this);
        if (!appPreferences.isOnboardingCompleted()) {
            startActivity(new Intent(this, OnboardingActivity.class));
            finish();
            return;
        }

        EdgeToEdge.enable(this);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        navBinding = binding.bottomNavInclude;

        applyWindowInsets();
        setupBackNavigation();
        setupBottomNavigation();
        setupBottomSheetResultListener();

        if (savedInstanceState != null) {
            currentTab = savedInstanceState.getInt(KEY_SELECTED_TAB, TAB_HOME);
            boolean addSheetOpen = getSupportFragmentManager()
                    .findFragmentByTag(AddPurchaseBottomSheet.TAG) != null;
            preAddTab = currentTab;
            highlightedPos = addSheetOpen ? POS_ADD : tabToVisualPos(currentTab);
            updateNavSelectionUi(highlightedPos, false);
            updateBackCallbackState();
        } else {
            navigateToTab(TAB_HOME, false);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding == null) {
            return;
        }
        AppPreferences prefs = new AppPreferences(this);
        if (prefs.isBiometricLockEnabled() && !PurchaseVaultApplication.isVaultUnlocked()) {
            binding.mainRoot.setVisibility(View.INVISIBLE);
            showBiometricUnlockPrompt();
        } else {
            binding.mainRoot.setVisibility(View.VISIBLE);
        }
    }

    private void showBiometricUnlockPrompt() {
        if (biometricPromptShowing) {
            return;
        }
        int authenticators = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                ? (BiometricManager.Authenticators.BIOMETRIC_STRONG
                        | BiometricManager.Authenticators.BIOMETRIC_WEAK
                        | BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                : (BiometricManager.Authenticators.BIOMETRIC_WEAK
                        | BiometricManager.Authenticators.DEVICE_CREDENTIAL);

        BiometricManager biometricManager = BiometricManager.from(this);
        if (biometricManager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            PurchaseVaultApplication.markVaultUnlocked();
            binding.mainRoot.setVisibility(View.VISIBLE);
            return;
        }

        biometricPromptShowing = true;
        BiometricPrompt prompt = new BiometricPrompt(
                this,
                ContextCompat.getMainExecutor(this),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                        biometricPromptShowing = false;
                        PurchaseVaultApplication.markVaultUnlocked();
                        if (binding != null) {
                            binding.mainRoot.setVisibility(View.VISIBLE);
                        }
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, @NonNull CharSequence errString) {
                        biometricPromptShowing = false;
                        finish();
                    }
                }
        );

        BiometricPrompt.PromptInfo.Builder info = new BiometricPrompt.PromptInfo.Builder()
                .setTitle(getString(R.string.biometric_prompt_title))
                .setSubtitle(getString(R.string.biometric_prompt_subtitle))
                .setAllowedAuthenticators(authenticators);
        prompt.authenticate(info.build());
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_SELECTED_TAB, currentTab);
    }

    private void applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.mainRoot, (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.fragmentContainer.setPadding(
                    systemBars.left,
                    systemBars.top,
                    systemBars.right,
                    0
            );
            navBinding.bottomNavRoot.setPadding(
                    systemBars.left,
                    0,
                    systemBars.right,
                    systemBars.bottom
            );
            return insets;
        });
    }

    private void setupBackNavigation() {
        backPressedCallback = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                if (currentTab != TAB_HOME) {
                    navigateToTab(TAB_HOME, true);
                }
            }
        };
        getOnBackPressedDispatcher().addCallback(this, backPressedCallback);
    }

    private void setupBottomNavigation() {
        navBinding.navHome.setOnClickListener(v -> onTabClicked(TAB_HOME));
        navBinding.navCalendar.setOnClickListener(v -> onTabClicked(TAB_CALENDAR));
        navBinding.navAdd.setOnClickListener(v -> onAddActionClicked());
        navBinding.navPurchases.setOnClickListener(v -> onTabClicked(TAB_PURCHASES));
        navBinding.navSettings.setOnClickListener(v -> onTabClicked(TAB_SETTINGS));

        navBinding.navBarContainer.addOnLayoutChangeListener(
                (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                    if ((right - left) != (oldRight - oldLeft)
                            && (pillAnimator == null || !pillAnimator.isRunning())) {
                        animatePillToPosition(highlightedPos, false);
                    }
                }
        );
    }

    private void onAddActionClicked() {
        HapticUtils.performLightTap(navBinding.navAdd);
        preAddTab = currentTab;
        highlightedPos = POS_ADD;
        updateNavSelectionUi(POS_ADD, true);
        openAddPurchaseSheet();
    }

    private void setupBottomSheetResultListener() {
        getSupportFragmentManager().setFragmentResultListener(
                AddPurchaseBottomSheet.REQUEST_KEY,
                this,
                (requestKey, result) -> {
                    String action = result.getString(AddPurchaseBottomSheet.EXTRA_ACTION, "");
                    if (AddPurchaseBottomSheet.ACTION_DISMISSED.equals(action)) {
                        highlightedPos = tabToVisualPos(preAddTab);
                        updateNavSelectionUi(highlightedPos, true);
                        return;
                    }
                    highlightedPos = tabToVisualPos(currentTab);
                    updateNavSelectionUi(highlightedPos, false);
                    if (AddPurchaseBottomSheet.ACTION_SCAN_CAMERA.equals(action)) {
                        receiptScannerLauncher.launch(
                                new Intent(this, ReceiptScannerActivity.class)
                        );
                    } else if (AddPurchaseBottomSheet.ACTION_IMPORT_FILE.equals(action)) {
                        launchReceiptImport(new Intent(this, ReceiptImportActivity.class));
                    } else if (AddPurchaseBottomSheet.ACTION_MANUAL_ENTRY.equals(action)) {
                        launchPurchaseFlow(null, null);
                    }
                }
        );
    }

    private void onTabClicked(int tab) {
        HapticUtils.performLightTap(navBinding.bottomNavRoot);
        if (tab == currentTab) {
            if (highlightedPos != tabToVisualPos(tab)) {
                highlightedPos = tabToVisualPos(tab);
                updateNavSelectionUi(highlightedPos, true);
            }
            return;
        }
        navigateToTab(tab, true);
    }

    private void navigateToTab(int tab, boolean animate) {
        currentTab = tab;
        highlightedPos = tabToVisualPos(tab);
        String tag = "tab_" + tab;

        FragmentTransaction transaction = getSupportFragmentManager().beginTransaction();
        if (animate) {
            transaction.setCustomAnimations(R.anim.pv_fade_in, R.anim.pv_fade_out);
        }

        for (int i = 0; i <= 3; i++) {
            Fragment existing = getSupportFragmentManager().findFragmentByTag("tab_" + i);
            if (existing != null && i != tab && !existing.isHidden()) {
                transaction.hide(existing);
            }
        }

        Fragment target = getSupportFragmentManager().findFragmentByTag(tag);
        if (target == null) {
            target = createFragmentForTab(tab);
            transaction.add(R.id.fragment_container, target, tag);
        } else {
            transaction.show(target);
        }
        transaction.commit();

        updateNavSelectionUi(highlightedPos, animate);
        updateBackCallbackState();
    }

    private static int tabToVisualPos(int tab) {
        switch (tab) {
            case TAB_CALENDAR:
                return POS_CALENDAR;
            case TAB_PURCHASES:
                return POS_PURCHASES;
            case TAB_SETTINGS:
                return POS_SETTINGS;
            case TAB_HOME:
            default:
                return POS_HOME;
        }
    }

    public void navigateToPurchasesTab() {
        onTabClicked(TAB_PURCHASES);
    }

    public void navigateToCalendarDate(@NonNull String storageDate) {
        onTabClicked(TAB_CALENDAR);
        CalendarViewModel calendarViewModel =
                new androidx.lifecycle.ViewModelProvider(this).get(CalendarViewModel.class);
        calendarViewModel.jumpToDate(storageDate);
    }

    @NonNull
    private Fragment createFragmentForTab(int tab) {
        switch (tab) {
            case TAB_CALENDAR:
                return new CalendarFragment();
            case TAB_PURCHASES:
                return new PurchasesFragment();
            case TAB_SETTINGS:
                return new SettingsFragment();
            case TAB_HOME:
            default:
                return new HomeFragment();
        }
    }

    private void updateNavSelectionUi(int selectedPos, boolean animate) {
        int activeColor = MaterialColors.getColor(
                navBinding.bottomNavRoot,
                com.google.android.material.R.attr.colorPrimary
        );
        int inactiveColor = MaterialColors.getColor(
                navBinding.bottomNavRoot,
                com.google.android.material.R.attr.colorOnSurfaceVariant
        );

        applyItemVisualState(
                navBinding.iconHome,
                navBinding.labelHome,
                selectedPos == POS_HOME,
                R.drawable.ic_home_filled,
                R.drawable.ic_home_outlined,
                activeColor,
                inactiveColor
        );
        applyItemVisualState(
                navBinding.iconCalendar,
                navBinding.labelCalendar,
                selectedPos == POS_CALENDAR,
                R.drawable.ic_calendar_filled,
                R.drawable.ic_calendar_outlined,
                activeColor,
                inactiveColor
        );
        applyAddVisualState(selectedPos == POS_ADD, activeColor);
        applyItemVisualState(
                navBinding.iconPurchases,
                navBinding.labelPurchases,
                selectedPos == POS_PURCHASES,
                R.drawable.ic_purchases_filled,
                R.drawable.ic_purchases_outlined,
                activeColor,
                inactiveColor
        );
        applyItemVisualState(
                navBinding.iconSettings,
                navBinding.labelSettings,
                selectedPos == POS_SETTINGS,
                R.drawable.ic_settings_filled,
                R.drawable.ic_settings_outlined,
                activeColor,
                inactiveColor
        );

        animatePillToPosition(selectedPos, animate);
    }

    private void applyItemVisualState(
            @NonNull ImageView icon,
            @NonNull TextView label,
            boolean isSelected,
            @DrawableRes int selectedIconRes,
            @DrawableRes int unselectedIconRes,
            int activeColor,
            int inactiveColor
    ) {
        icon.setImageDrawable(ContextCompat.getDrawable(
                this,
                isSelected ? selectedIconRes : unselectedIconRes
        ));
        icon.setColorFilter(isSelected ? activeColor : inactiveColor);
        label.setTextColor(isSelected ? activeColor : inactiveColor);
    }

    private void applyAddVisualState(boolean isSelected, int activeColor) {
        int subtleLavender = ColorUtils.setAlphaComponent(activeColor, 200);
        navBinding.iconAdd.setColorFilter(isSelected ? activeColor : subtleLavender);
        navBinding.labelAdd.setTextColor(isSelected ? activeColor : subtleLavender);
        navBinding.iconAdd.animate()
                .scaleX(isSelected ? 1.12f : 1f)
                .scaleY(isSelected ? 1.12f : 1f)
                .setDuration(200L)
                .start();
    }

    private void animatePillToPosition(int targetPos, boolean animate) {
        View targetView = getNavItemForPos(targetPos);
        if (targetView.getWidth() == 0) {
            navBinding.navBarContainer.post(() -> animatePillToPosition(targetPos, false));
            return;
        }

        int horizontalInset = Math.round(8f * getResources().getDisplayMetrics().density);
        int targetWidth = Math.max(1, targetView.getWidth() - horizontalInset);
        int targetHeight = Math.max(1, targetView.getHeight());
        float targetX = targetView.getLeft() + (targetView.getWidth() - targetWidth) / 2f;

        View pill = navBinding.navSlidingPill;
        ViewGroup.LayoutParams lp = pill.getLayoutParams();
        if (lp.width != targetWidth || lp.height != targetHeight) {
            lp.width = targetWidth;
            lp.height = targetHeight;
            pill.setLayoutParams(lp);
        }

        int targetAlpha = targetPos == POS_ADD ? PILL_ALPHA_ADD : PILL_ALPHA_TAB;

        if (pillAnimator != null) {
            pillAnimator.cancel();
            pillAnimator = null;
        }

        if (!animate || pill.getVisibility() != View.VISIBLE || !ValueAnimator.areAnimatorsEnabled()) {
            pill.setVisibility(View.VISIBLE);
            pill.setPivotX(targetWidth / 2f);
            pill.setPivotY(targetHeight / 2f);
            pill.setScaleX(1f);
            pill.setScaleY(1f);
            pill.setTranslationX(targetX);
            applyPillTint(targetAlpha);
            return;
        }

        pill.setPivotX(targetWidth / 2f);
        pill.setPivotY(targetHeight / 2f);

        float curCenter = pill.getTranslationX() + targetWidth / 2f;
        float curWidth = targetWidth * pill.getScaleX();
        float startLeft = curCenter - curWidth / 2f;
        float startRight = curCenter + curWidth / 2f;
        float targetLeft = targetX;
        float targetRight = targetX + targetWidth;
        boolean movingRight = targetX >= (curCenter - targetWidth / 2f);
        float direction = movingRight ? 1f : -1f;
        float maxStretchWidth = targetWidth * 1.22f;
        int startAlpha = currentPillAlpha;

        pillAnimator = ValueAnimator.ofFloat(0f, 1f);
        pillAnimator.setDuration(PILL_ANIM_DURATION_MS);
        pillAnimator.setInterpolator(new LinearInterpolator());
        pillAnimator.addUpdateListener(anim -> {
            if (navBinding == null) {
                return;
            }
            float t = (float) anim.getAnimatedValue();
            View p = navBinding.navSlidingPill;

            // Phase A (0.00 - 0.12): brief anticipation squash before launch
            float anticipation = t < 0.12f
                    ? (float) Math.sin((t / 0.12f) * Math.PI)
                    : 0f;

            // Phase B (0.12 - 0.84): direction-aware leading/trailing edge travel
            float travelU = clamp01((t - 0.12f) / 0.72f);
            float leadEase = 1f - (float) Math.pow(1f - travelU, 3.0);
            float trailEase = travelU < 0.5f
                    ? 2f * travelU * travelU
                    : 1f - (float) Math.pow(-2f * travelU + 2f, 2f) / 2f;

            float leftEdge;
            float rightEdge;
            if (movingRight) {
                rightEdge = startRight + (targetRight - startRight) * leadEase;
                leftEdge = startLeft + (targetLeft - startLeft) * trailEase;
            } else {
                leftEdge = startLeft + (targetLeft - startLeft) * leadEase;
                rightEdge = startRight + (targetRight - startRight) * trailEase;
            }

            float center = (leftEdge + rightEdge) / 2f;
            float width = Math.min(Math.max(1f, rightEdge - leftEdge), maxStretchWidth);

            // Apply brief anticipation pullback + horizontal compression
            center -= targetWidth * 0.03f * direction * anticipation;
            width -= targetWidth * 0.09f * anticipation;

            // Phase C & D (0.72 - 1.00): arrival compression -> smooth settle to 1.0
            if (t > 0.72f) {
                float settleU = (t - 0.72f) / 0.28f;
                float arrivalCompress = (float) Math.sin(settleU * Math.PI);
                width -= targetWidth * 0.10f * arrivalCompress;
            }

            float scaleX = clamp(width / targetWidth, 0.86f, 1.24f);
            float scaleY = clamp(1f - (scaleX - 1f) * 0.45f, 0.88f, 1.08f);

            p.setTranslationX(center - targetWidth / 2f);
            p.setScaleX(scaleX);
            p.setScaleY(scaleY);

            int alpha = Math.round(startAlpha + (targetAlpha - startAlpha) * t);
            applyPillTint(alpha);
        });
        pillAnimator.addListener(new AnimatorListenerAdapter() {
            private boolean canceled = false;

            @Override
            public void onAnimationCancel(Animator animation) {
                canceled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (!canceled && navBinding != null) {
                    View p = navBinding.navSlidingPill;
                    p.setScaleX(1f);
                    p.setScaleY(1f);
                    p.setTranslationX(targetX);
                    applyPillTint(targetAlpha);
                }
            }
        });
        pillAnimator.start();
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    private void applyPillTint(int alpha) {
        currentPillAlpha = alpha;
        int primary = MaterialColors.getColor(
                navBinding.bottomNavRoot,
                com.google.android.material.R.attr.colorPrimary
        );
        navBinding.navSlidingPill.setBackgroundTintList(
                ColorStateList.valueOf(ColorUtils.setAlphaComponent(primary, alpha))
        );
    }

    @NonNull
    private View getNavItemForPos(int pos) {
        switch (pos) {
            case POS_CALENDAR:
                return navBinding.navCalendar;
            case POS_ADD:
                return navBinding.navAdd;
            case POS_PURCHASES:
                return navBinding.navPurchases;
            case POS_SETTINGS:
                return navBinding.navSettings;
            case POS_HOME:
            default:
                return navBinding.navHome;
        }
    }

    private void updateBackCallbackState() {
        if (backPressedCallback != null) {
            backPressedCallback.setEnabled(currentTab != TAB_HOME);
        }
    }

    private void openAddPurchaseSheet() {
        if (getSupportFragmentManager().findFragmentByTag(AddPurchaseBottomSheet.TAG) != null) {
            return;
        }
        AddPurchaseBottomSheet.newInstance()
                .show(getSupportFragmentManager(), AddPurchaseBottomSheet.TAG);
    }

    private void launchReceiptImport(@NonNull Intent intent) {
        receiptImportLauncher.launch(intent);
    }

    private void launchPurchaseFlow(@Nullable String ocrText, @Nullable String receiptPath) {
        Intent intent = new Intent(this, PurchaseFlowActivity.class);
        if (ocrText != null) {
            intent.putExtra(PurchaseFlowActivity.EXTRA_OCR_TEXT, ocrText);
        }
        if (receiptPath != null) {
            intent.putExtra(PurchaseFlowActivity.EXTRA_RECEIPT_PATH, receiptPath);
        }
        startActivity(intent);
    }

    private void showTemporaryFeedback(@StringRes int messageRes) {
        Snackbar.make(binding.mainRoot, messageRes, Snackbar.LENGTH_SHORT)
                .setAnchorView(navBinding.bottomNavRoot)
                .show();
    }
}
