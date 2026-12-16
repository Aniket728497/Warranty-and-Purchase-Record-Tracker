package com.purchasevault.app.fragments;

import android.Manifest;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.biometric.BiometricManager;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.purchasevault.app.PurchaseVaultApplication;
import com.purchasevault.app.R;
import com.purchasevault.app.activities.ArchivedPurchasesActivity;
import com.purchasevault.app.databinding.FragmentSettingsBinding;
import com.purchasevault.app.notifications.ReminderScheduler;
import com.purchasevault.app.preferences.AppPreferences;
import com.purchasevault.app.repositories.PurchaseRepository;
import com.purchasevault.app.storage.BackupManager;
import com.purchasevault.app.utils.HapticUtils;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Settings screen managing notifications, reminder intervals, appearance,
 * local SAF backup/restore, data deletion, and about/privacy info.
 */
public class SettingsFragment extends Fragment {

    private static final long THEME_PILL_ANIM_DURATION_MS = 520L;

    private FragmentSettingsBinding binding;
    private AppPreferences preferences;
    private ExecutorService ioExecutor;
    @Nullable
    private ValueAnimator themePillAnimator;
    private int currentThemeMode = AppPreferences.THEME_DARK;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                ReminderScheduler.syncSchedule(requireContext());
            });

    private final ActivityResultLauncher<String> exportBackupLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.CreateDocument("application/zip"),
                    this::onExportDestinationSelected
            );

    private final ActivityResultLauncher<String[]> restoreBackupLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.OpenDocument(),
                    this::onRestoreSourceSelected
            );

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        preferences = new AppPreferences(requireContext());
        ioExecutor = Executors.newSingleThreadExecutor();

        bindInitialState();
        setupListeners();
    }

    private void bindInitialState() {
        binding.switchNotifications.setChecked(preferences.isNotificationsEnabled());
        binding.switchBiometricLock.setChecked(preferences.isBiometricLockEnabled());
        binding.switchScreenPrivacy.setChecked(preferences.isScreenPrivacyEnabled());
        updateReminderLabels();
        updateAppearanceSelector(preferences.getThemeMode());
    }

    private void updateReminderLabels() {
        binding.tvReturnReminderValue.setText(
                getString(R.string.settings_return_reminders_desc, preferences.getReturnReminderDays())
        );
        binding.tvWarrantyReminderValue.setText(
                getString(R.string.settings_warranty_reminders_desc, preferences.getWarrantyReminderDays())
        );
    }

    private void setupListeners() {
        binding.switchNotifications.setOnCheckedChangeListener((buttonView, isChecked) -> {
            preferences.setNotificationsEnabled(isChecked);
            if (isChecked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            } else {
                ReminderScheduler.syncSchedule(requireContext());
            }
        });

        binding.rowReturnReminders.setOnClickListener(v -> showReturnIntervalDialog());
        binding.rowWarrantyReminders.setOnClickListener(v -> showWarrantyIntervalDialog());

        binding.appearanceSelectorContainer.addOnLayoutChangeListener(
                (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                    if ((right - left) != (oldRight - oldLeft)
                            && (themePillAnimator == null || !themePillAnimator.isRunning())) {
                        animateThemePillTo(currentThemeMode, false, null);
                    }
                }
        );

        binding.btnThemeLight.setOnClickListener(v -> selectTheme(AppPreferences.THEME_LIGHT));
        binding.btnThemeDark.setOnClickListener(v -> selectTheme(AppPreferences.THEME_DARK));
        binding.btnThemeSystem.setOnClickListener(v -> selectTheme(AppPreferences.THEME_SYSTEM));

        binding.switchBiometricLock.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (!buttonView.isPressed()) {
                return;
            }
            if (isChecked) {
                int authenticators = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                        ? (BiometricManager.Authenticators.BIOMETRIC_STRONG
                                | BiometricManager.Authenticators.BIOMETRIC_WEAK
                                | BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                        : (BiometricManager.Authenticators.BIOMETRIC_WEAK
                                | BiometricManager.Authenticators.DEVICE_CREDENTIAL);
                if (BiometricManager.from(requireContext()).canAuthenticate(authenticators)
                        != BiometricManager.BIOMETRIC_SUCCESS) {
                    buttonView.setChecked(false);
                    preferences.setBiometricLockEnabled(false);
                    Snackbar.make(binding.getRoot(), R.string.settings_biometric_unavailable, Snackbar.LENGTH_SHORT)
                            .show();
                    return;
                }
                PurchaseVaultApplication.markVaultUnlocked();
            }
            preferences.setBiometricLockEnabled(isChecked);
        });

        binding.switchScreenPrivacy.setOnCheckedChangeListener((buttonView, isChecked) -> {
            preferences.setScreenPrivacyEnabled(isChecked);
            if (getActivity() != null) {
                PurchaseVaultApplication.applyScreenPrivacyFlag(getActivity());
            }
        });

        binding.rowExportBackup.setOnClickListener(
                v -> exportBackupLauncher.launch("purchasevault_backup.zip")
        );
        binding.rowRestoreBackup.setOnClickListener(
                v -> restoreBackupLauncher.launch(new String[]{"application/zip", "application/octet-stream"})
        );
        binding.rowArchivedPurchases.setOnClickListener(
                v -> startActivity(new Intent(requireContext(), ArchivedPurchasesActivity.class))
        );
        binding.rowDeleteAll.setOnClickListener(v -> confirmDeleteAllData());

        binding.rowAboutApp.setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.settings_about_app)
                .setMessage(R.string.dialog_about_message)
                .setPositiveButton(android.R.string.ok, null)
                .show());

        binding.rowPrivacyInfo.setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.settings_privacy_info)
                .setMessage(R.string.settings_privacy_desc)
                .setPositiveButton(android.R.string.ok, null)
                .show());
    }

    private void showReturnIntervalDialog() {
        final int[] values = new int[]{1, 2, 3, 5, 7};
        String[] labels = new String[]{"1 day before", "2 days before", "3 days before", "5 days before", "7 days before"};
        int current = preferences.getReturnReminderDays();
        int checkedIdx = 2;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                checkedIdx = i;
                break;
            }
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.settings_return_reminders)
                .setSingleChoiceItems(labels, checkedIdx, (dialog, which) -> {
                    preferences.setReturnReminderDays(values[which]);
                    updateReminderLabels();
                    ReminderScheduler.syncSchedule(requireContext());
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void showWarrantyIntervalDialog() {
        final int[] values = new int[]{7, 14, 30, 60};
        String[] labels = new String[]{"7 days before", "14 days before", "30 days before", "60 days before"};
        int current = preferences.getWarrantyReminderDays();
        int checkedIdx = 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                checkedIdx = i;
                break;
            }
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.settings_warranty_reminders)
                .setSingleChoiceItems(labels, checkedIdx, (dialog, which) -> {
                    preferences.setWarrantyReminderDays(values[which]);
                    updateReminderLabels();
                    ReminderScheduler.syncSchedule(requireContext());
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void selectTheme(int themeMode) {
        if (preferences.getThemeMode() == themeMode) {
            return;
        }
        HapticUtils.performLightTap(binding.appearanceSelectorContainer);
        preferences.setThemeMode(themeMode);
        currentThemeMode = themeMode;
        updateThemeOptionTextColors(themeMode);
        animateThemePillTo(themeMode, true, () -> {
            if (isAdded()) {
                PurchaseVaultApplication.applyThemeMode(themeMode);
            }
        });
    }

    private void updateAppearanceSelector(int selectedMode) {
        currentThemeMode = selectedMode;
        updateThemeOptionTextColors(selectedMode);
        animateThemePillTo(selectedMode, false, null);
    }

    private void updateThemeOptionTextColors(int selectedMode) {
        int activeText = MaterialColors.getColor(
                binding.getRoot(),
                com.google.android.material.R.attr.colorOnSurface
        );
        int inactiveText = MaterialColors.getColor(
                binding.getRoot(),
                com.google.android.material.R.attr.colorOnSurfaceVariant
        );
        binding.btnThemeLight.setTextColor(selectedMode == AppPreferences.THEME_LIGHT ? activeText : inactiveText);
        binding.btnThemeDark.setTextColor(selectedMode == AppPreferences.THEME_DARK ? activeText : inactiveText);
        binding.btnThemeSystem.setTextColor(selectedMode == AppPreferences.THEME_SYSTEM ? activeText : inactiveText);
    }

    private void animateThemePillTo(
            int targetMode,
            boolean animate,
            @Nullable Runnable onSettled
    ) {
        if (binding == null) {
            return;
        }
        TextView targetView = getThemeOptionView(targetMode);
        if (targetView.getWidth() == 0) {
            binding.appearanceSelectorContainer.post(
                    () -> animateThemePillTo(targetMode, false, onSettled)
            );
            return;
        }

        int targetWidth = Math.max(1, targetView.getWidth());
        int targetHeight = Math.max(1, targetView.getHeight());
        float targetX = targetView.getLeft();

        View pill = binding.themeSlidingPill;
        ViewGroup.LayoutParams lp = pill.getLayoutParams();
        if (lp.width != targetWidth || lp.height != targetHeight) {
            lp.width = targetWidth;
            lp.height = targetHeight;
            pill.setLayoutParams(lp);
        }

        int activeBg = MaterialColors.getColor(
                binding.getRoot(),
                com.google.android.material.R.attr.colorPrimaryContainer
        );
        pill.setBackgroundTintList(ColorStateList.valueOf(activeBg));

        if (themePillAnimator != null) {
            themePillAnimator.cancel();
            themePillAnimator = null;
        }

        if (!animate || pill.getVisibility() != View.VISIBLE || !ValueAnimator.areAnimatorsEnabled()) {
            pill.setVisibility(View.VISIBLE);
            pill.setPivotX(targetWidth / 2f);
            pill.setPivotY(targetHeight / 2f);
            pill.setScaleX(1f);
            pill.setScaleY(1f);
            pill.setTranslationX(targetX);
            if (onSettled != null) {
                onSettled.run();
            }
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

        themePillAnimator = ValueAnimator.ofFloat(0f, 1f);
        themePillAnimator.setDuration(THEME_PILL_ANIM_DURATION_MS);
        themePillAnimator.setInterpolator(new LinearInterpolator());
        themePillAnimator.addUpdateListener(anim -> {
            if (binding == null) {
                return;
            }
            float t = (float) anim.getAnimatedValue();
            View p = binding.themeSlidingPill;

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
        });
        themePillAnimator.addListener(new AnimatorListenerAdapter() {
            private boolean canceled = false;

            @Override
            public void onAnimationCancel(Animator animation) {
                canceled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (!canceled && binding != null) {
                    View p = binding.themeSlidingPill;
                    p.setScaleX(1f);
                    p.setScaleY(1f);
                    p.setTranslationX(targetX);
                    if (onSettled != null) {
                        onSettled.run();
                    }
                }
            }
        });
        themePillAnimator.start();
    }

    @NonNull
    private TextView getThemeOptionView(int mode) {
        if (mode == AppPreferences.THEME_LIGHT) {
            return binding.btnThemeLight;
        }
        if (mode == AppPreferences.THEME_SYSTEM) {
            return binding.btnThemeSystem;
        }
        return binding.btnThemeDark;
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    private void onExportDestinationSelected(@Nullable Uri uri) {
        if (uri == null) {
            return;
        }
        ioExecutor.execute(() -> {
            boolean success = BackupManager.exportBackup(requireContext(), uri);
            if (isAdded()) {
                requireActivity().runOnUiThread(() -> showFeedback(
                        getString(success ? R.string.feedback_backup_exported : R.string.feedback_backup_export_failed)
                ));
            }
        });
    }

    private void onRestoreSourceSelected(@Nullable Uri uri) {
        if (uri == null) {
            return;
        }
        ioExecutor.execute(() -> {
            BackupManager.StagedBackup staged = BackupManager.validateAndStageBackup(requireContext(), uri);
            if (!isAdded()) {
                if (staged != null) {
                    staged.cleanup();
                }
                return;
            }
            requireActivity().runOnUiThread(() -> {
                if (staged == null) {
                    showFeedback(getString(R.string.feedback_backup_invalid));
                    return;
                }
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.dialog_restore_confirm_title)
                        .setMessage(R.string.dialog_restore_confirm_message)
                        .setNegativeButton(R.string.action_cancel, (d, w) ->
                                ioExecutor.execute(staged::cleanup))
                        .setOnCancelListener(d -> ioExecutor.execute(staged::cleanup))
                        .setPositiveButton(R.string.settings_restore_backup, (d, w) ->
                                commitRestore(staged))
                        .show();
            });
        });
    }

    private void commitRestore(@NonNull BackupManager.StagedBackup staged) {
        int count = staged.getPurchaseCount();
        ioExecutor.execute(() -> {
            boolean success = BackupManager.commitStagedBackup(requireContext(), staged);
            if (!isAdded()) {
                return;
            }
            requireActivity().runOnUiThread(() -> {
                if (!success) {
                    showFeedback(getString(R.string.feedback_backup_invalid));
                    return;
                }
                bindInitialState();
                PurchaseVaultApplication.applyThemeMode(preferences.getThemeMode());
                showFeedback(getString(R.string.feedback_backup_restored, count));
            });
        });
    }

    private void confirmDeleteAllData() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_delete_all_title)
                .setMessage(R.string.dialog_delete_all_message)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_delete, (dialog, which) -> {
                    PurchaseRepository.getInstance().deleteAll();
                    showFeedback(getString(R.string.feedback_all_data_deleted));
                })
                .show();
    }

    private void showFeedback(@NonNull String message) {
        if (getView() != null) {
            Snackbar.make(getView(), message, Snackbar.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onDestroyView() {
        if (themePillAnimator != null) {
            themePillAnimator.cancel();
            themePillAnimator = null;
        }
        super.onDestroyView();
        if (ioExecutor != null) {
            ioExecutor.shutdownNow();
        }
        binding = null;
    }
}
