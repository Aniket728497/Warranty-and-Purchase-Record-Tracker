package com.purchasevault.app.preferences;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Lightweight SharedPreferences wrapper for application-level flags and recent searches.
 */
public class AppPreferences {

    private static final String PREFS_NAME = "purchasevault_prefs";
    private static final String KEY_ONBOARDING_COMPLETED = "onboarding_completed";
    private static final String KEY_RECENT_SEARCHES = "recent_searches";
    private static final String KEY_RECENT_SEARCHES_INITIALIZED = "recent_searches_initialized";
    private static final String KEY_NOTIFICATIONS_ENABLED = "notifications_enabled";
    private static final String KEY_RETURN_REMINDER_DAYS = "return_reminder_days";
    private static final String KEY_WARRANTY_REMINDER_DAYS = "warranty_reminder_days";
    private static final String KEY_THEME_MODE = "theme_mode";
    private static final String KEY_SAMPLE_DATA_SEEDED = "sample_data_seeded";
    private static final String KEY_DELIVERED_REMINDERS = "delivered_reminders";
    private static final String KEY_BIOMETRIC_LOCK_ENABLED = "biometric_lock_enabled";
    private static final String KEY_SCREEN_PRIVACY_ENABLED = "screen_privacy_enabled";

    public static final int THEME_LIGHT = 0;
    public static final int THEME_DARK = 1;
    public static final int THEME_SYSTEM = 2;

    private static final String DELIMITER = "\u001F";
    private static final int MAX_RECENT_SEARCHES = 8;

    private final SharedPreferences sharedPreferences;

    public AppPreferences(@NonNull Context context) {
        this.sharedPreferences = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public boolean isOnboardingCompleted() {
        return sharedPreferences.getBoolean(KEY_ONBOARDING_COMPLETED, false);
    }

    public void setOnboardingCompleted(boolean completed) {
        sharedPreferences.edit()
                .putBoolean(KEY_ONBOARDING_COMPLETED, completed)
                .apply();
    }

    @NonNull
    public List<String> getRecentSearches() {
        if (!sharedPreferences.getBoolean(KEY_RECENT_SEARCHES_INITIALIZED, false)) {
            List<String> defaults = Arrays.asList(
                    "Sony WH-1000XM5",
                    "Best Buy",
                    "BBY-2026-88412",
                    "Breville"
            );
            saveRecentSearches(defaults);
            sharedPreferences.edit().putBoolean(KEY_RECENT_SEARCHES_INITIALIZED, true).apply();
            return new ArrayList<>(defaults);
        }

        String raw = sharedPreferences.getString(KEY_RECENT_SEARCHES, "");
        if (TextUtils.isEmpty(raw)) {
            return new ArrayList<>();
        }
        String[] parts = raw.split(DELIMITER);
        List<String> result = new ArrayList<>();
        for (String part : parts) {
            if (!part.trim().isEmpty()) {
                result.add(part);
            }
        }
        return result;
    }

    public void addRecentSearch(@NonNull String query) {
        String trimmed = query.trim();
        if (trimmed.isEmpty()) {
            return;
        }
        List<String> current = getRecentSearches();
        for (int i = 0; i < current.size(); i++) {
            if (current.get(i).equalsIgnoreCase(trimmed)) {
                current.remove(i);
                break;
            }
        }
        current.add(0, trimmed);
        if (current.size() > MAX_RECENT_SEARCHES) {
            current = current.subList(0, MAX_RECENT_SEARCHES);
        }
        saveRecentSearches(current);
    }

    public void clearRecentSearches() {
        saveRecentSearches(Collections.emptyList());
        sharedPreferences.edit().putBoolean(KEY_RECENT_SEARCHES_INITIALIZED, true).apply();
    }

    private void saveRecentSearches(@NonNull List<String> queries) {
        String joined = TextUtils.join(DELIMITER, queries);
        sharedPreferences.edit()
                .putString(KEY_RECENT_SEARCHES, joined)
                .apply();
    }

    public boolean isNotificationsEnabled() {
        return sharedPreferences.getBoolean(KEY_NOTIFICATIONS_ENABLED, true);
    }

    public void setNotificationsEnabled(boolean enabled) {
        sharedPreferences.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled).apply();
    }

    public int getReturnReminderDays() {
        return sharedPreferences.getInt(KEY_RETURN_REMINDER_DAYS, 3);
    }

    public void setReturnReminderDays(int days) {
        sharedPreferences.edit().putInt(KEY_RETURN_REMINDER_DAYS, days).apply();
    }

    public int getWarrantyReminderDays() {
        return sharedPreferences.getInt(KEY_WARRANTY_REMINDER_DAYS, 14);
    }

    public void setWarrantyReminderDays(int days) {
        sharedPreferences.edit().putInt(KEY_WARRANTY_REMINDER_DAYS, days).apply();
    }

    public int getThemeMode() {
        return sharedPreferences.getInt(KEY_THEME_MODE, THEME_DARK);
    }

    public void setThemeMode(int themeMode) {
        sharedPreferences.edit().putInt(KEY_THEME_MODE, themeMode).apply();
    }

    public boolean isSampleDataSeeded() {
        return sharedPreferences.getBoolean(KEY_SAMPLE_DATA_SEEDED, false);
    }

    public void setSampleDataSeeded(boolean seeded) {
        sharedPreferences.edit().putBoolean(KEY_SAMPLE_DATA_SEEDED, seeded).apply();
    }

    public boolean isReminderDelivered(@NonNull String reminderKey) {
        Set<String> delivered = sharedPreferences.getStringSet(
                KEY_DELIVERED_REMINDERS,
                Collections.emptySet()
        );
        return delivered != null && delivered.contains(reminderKey);
    }

    public void markReminderDelivered(@NonNull String reminderKey) {
        Set<String> current = sharedPreferences.getStringSet(
                KEY_DELIVERED_REMINDERS,
                Collections.emptySet()
        );
        Set<String> updated = current != null ? new HashSet<>(current) : new HashSet<>();
        updated.add(reminderKey);
        sharedPreferences.edit().putStringSet(KEY_DELIVERED_REMINDERS, updated).apply();
    }

    public void pruneDeliveredReminders(@NonNull Set<String> activeValidKeys) {
        Set<String> current = sharedPreferences.getStringSet(
                KEY_DELIVERED_REMINDERS,
                Collections.emptySet()
        );
        if (current == null || current.isEmpty()) {
            return;
        }
        Set<String> pruned = new HashSet<>();
        for (String key : current) {
            if (activeValidKeys.contains(key)) {
                pruned.add(key);
            }
        }
        if (pruned.size() != current.size()) {
            sharedPreferences.edit().putStringSet(KEY_DELIVERED_REMINDERS, pruned).apply();
        }
    }

    public boolean isBiometricLockEnabled() {
        return sharedPreferences.getBoolean(KEY_BIOMETRIC_LOCK_ENABLED, false);
    }

    public void setBiometricLockEnabled(boolean enabled) {
        sharedPreferences.edit().putBoolean(KEY_BIOMETRIC_LOCK_ENABLED, enabled).apply();
    }

    public boolean isScreenPrivacyEnabled() {
        return sharedPreferences.getBoolean(KEY_SCREEN_PRIVACY_ENABLED, false);
    }

    public void setScreenPrivacyEnabled(boolean enabled) {
        sharedPreferences.edit().putBoolean(KEY_SCREEN_PRIVACY_ENABLED, enabled).apply();
    }
}
