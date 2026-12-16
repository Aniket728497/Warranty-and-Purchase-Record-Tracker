package com.purchasevault.app;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.view.WindowManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;

import com.purchasevault.app.holidays.PublicHolidayScheduler;
import com.purchasevault.app.notifications.ReminderScheduler;
import com.purchasevault.app.preferences.AppPreferences;
import com.purchasevault.app.repositories.PublicHolidayRepository;
import com.purchasevault.app.repositories.PurchaseRepository;

/**
 * Application entry point for PurchaseVault.
 * Applies the user's persisted theme preference (defaulting to Dark),
 * initializes the Room-backed PurchaseRepository, syncs reminders/holidays,
 * and enforces optional screen-privacy (FLAG_SECURE) and session lock state.
 */
public class PurchaseVaultApplication extends Application {

    private static volatile boolean vaultUnlocked = false;
    private int startedActivities = 0;

    @Override
    public void onCreate() {
        super.onCreate();
        AppPreferences prefs = new AppPreferences(this);
        applyThemeMode(prefs.getThemeMode());
        PurchaseRepository.init(this);
        ReminderScheduler.syncSchedule(this);
        PublicHolidayScheduler.ensureScheduled(this);
        PublicHolidayRepository.getInstance(this).triggerSyncIfCacheEmpty();
        registerSecurityLifecycleCallbacks();
    }

    private void registerSecurityLifecycleCallbacks() {
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle savedInstanceState) {
                applyScreenPrivacyFlag(activity);
            }

            @Override
            public void onActivityStarted(@NonNull Activity activity) {
                startedActivities++;
            }

            @Override
            public void onActivityResumed(@NonNull Activity activity) {
                applyScreenPrivacyFlag(activity);
            }

            @Override
            public void onActivityPaused(@NonNull Activity activity) {
            }

            @Override
            public void onActivityStopped(@NonNull Activity activity) {
                startedActivities = Math.max(0, startedActivities - 1);
                if (startedActivities == 0 && !activity.isChangingConfigurations()) {
                    vaultUnlocked = false;
                }
            }

            @Override
            public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle outState) {
            }

            @Override
            public void onActivityDestroyed(@NonNull Activity activity) {
            }
        });
    }

    public static void applyScreenPrivacyFlag(@NonNull Activity activity) {
        AppPreferences prefs = new AppPreferences(activity);
        if (prefs.isScreenPrivacyEnabled()) {
            activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        } else {
            activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
    }

    public static boolean isVaultUnlocked() {
        return vaultUnlocked;
    }

    public static void markVaultUnlocked() {
        vaultUnlocked = true;
    }

    public static void applyThemeMode(int themeMode) {
        if (themeMode == AppPreferences.THEME_LIGHT) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        } else if (themeMode == AppPreferences.THEME_SYSTEM) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        }
    }
}
