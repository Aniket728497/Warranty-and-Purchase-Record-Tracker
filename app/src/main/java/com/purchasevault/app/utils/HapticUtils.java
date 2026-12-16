package com.purchasevault.app.utils;

import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.View;

import androidx.annotation.Nullable;

/**
 * Lightweight, permission-free tactile feedback helper using Android's
 * {@link HapticFeedbackConstants} so taps and confirmations respect the
 * user's system haptic preferences.
 */
public final class HapticUtils {

    private HapticUtils() {
    }

    /**
     * Subtle tick for interactive selection (timeline dots, checklist toggles, switches).
     */
    public static void performLightTap(@Nullable View view) {
        if (view == null) {
            return;
        }
        int constant = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1
                ? HapticFeedbackConstants.KEYBOARD_PRESS
                : HapticFeedbackConstants.CLOCK_TICK;
        view.performHapticFeedback(constant);
    }

    /**
     * Crisp confirmation haptic for saving or completing an action.
     */
    public static void performConfirm(@Nullable View view) {
        if (view == null) {
            return;
        }
        int constant = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                ? HapticFeedbackConstants.CONFIRM
                : HapticFeedbackConstants.CONTEXT_CLICK;
        view.performHapticFeedback(constant);
    }
}
