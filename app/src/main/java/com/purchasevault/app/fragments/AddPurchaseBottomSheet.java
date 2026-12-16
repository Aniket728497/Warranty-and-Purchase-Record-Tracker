package com.purchasevault.app.fragments;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.DialogInterface;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.purchasevault.app.databinding.BottomSheetAddPurchaseBinding;

import java.lang.ref.WeakReference;

/**
 * Reusable modal bottom sheet presenting the three purchase registration entry points:
 * camera receipt scan, PDF/photo import, or manual entry, with an animated soft
 * background blur on supported Android versions.
 */
public class AddPurchaseBottomSheet extends BottomSheetDialogFragment {

    public static final String TAG = "AddPurchaseBottomSheet";
    public static final String REQUEST_KEY = "add_purchase_action_request";
    public static final String EXTRA_ACTION = "extra_action";

    public static final String ACTION_SCAN_CAMERA = "scan_camera";
    public static final String ACTION_IMPORT_FILE = "import_file";
    public static final String ACTION_MANUAL_ENTRY = "manual_entry";
    public static final String ACTION_DISMISSED = "dismissed";

    private static final float MAX_BLUR_DP = 12f;
    private static final long BLUR_IN_DURATION_MS = 260L;
    private static final long BLUR_OUT_DURATION_MS = 220L;

    private BottomSheetAddPurchaseBinding binding;
    @Nullable
    private ValueAnimator blurAnimator;
    @Nullable
    private WeakReference<View> hostContentRef;
    private float currentBlurPx = 0f;
    private boolean actionDispatched = false;

    public static AddPurchaseBottomSheet newInstance() {
        return new AddPurchaseBottomSheet();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = BottomSheetAddPurchaseBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.btnCloseSheet.setOnClickListener(v -> dismiss());

        binding.cardScanReceipt.setOnClickListener(v -> dispatchAction(ACTION_SCAN_CAMERA));
        binding.cardImportReceipt.setOnClickListener(v -> dispatchAction(ACTION_IMPORT_FILE));
        binding.cardManualEntry.setOnClickListener(v -> dispatchAction(ACTION_MANUAL_ENTRY));
    }

    @Override
    public void onStart() {
        super.onStart();
        if (getActivity() != null) {
            View hostContent = getActivity().findViewById(android.R.id.content);
            if (hostContent != null) {
                hostContentRef = new WeakReference<>(hostContent);
                float maxBlurPx = MAX_BLUR_DP * getResources().getDisplayMetrics().density;
                animateBackgroundBlur(currentBlurPx, maxBlurPx, BLUR_IN_DURATION_MS, false);
            }
        }
    }

    private void animateBackgroundBlur(
            float fromPx,
            float toPx,
            long durationMs,
            boolean clearOnEnd
    ) {
        if (blurAnimator != null) {
            blurAnimator.cancel();
            blurAnimator = null;
        }

        View host = hostContentRef != null ? hostContentRef.get() : null;
        if (host == null) {
            return;
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            animateFallbackDim(clearOnEnd ? 0.2f : 0.6f, durationMs);
            return;
        }

        if (!ValueAnimator.areAnimatorsEnabled()) {
            applyBlurRadius(host, toPx);
            if (clearOnEnd) {
                host.setRenderEffect(null);
            }
            return;
        }

        blurAnimator = ValueAnimator.ofFloat(fromPx, toPx);
        blurAnimator.setDuration(durationMs);
        blurAnimator.setInterpolator(new FastOutSlowInInterpolator());
        blurAnimator.addUpdateListener(anim -> {
            View target = hostContentRef != null ? hostContentRef.get() : null;
            if (target == null) {
                return;
            }
            float radius = (float) anim.getAnimatedValue();
            applyBlurRadius(target, radius);
        });
        blurAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (clearOnEnd && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    View target = hostContentRef != null ? hostContentRef.get() : null;
                    if (target != null) {
                        target.setRenderEffect(null);
                    }
                    currentBlurPx = 0f;
                }
            }
        });
        blurAnimator.start();
    }

    private void applyBlurRadius(@NonNull View target, float radiusPx) {
        currentBlurPx = radiusPx;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (radiusPx <= 0.5f) {
                target.setRenderEffect(null);
            } else {
                target.setRenderEffect(
                        RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
                );
            }
        }
    }

    private void animateFallbackDim(float targetDim, long durationMs) {
        if (getDialog() == null || getDialog().getWindow() == null) {
            return;
        }
        Window window = getDialog().getWindow();
        if (!ValueAnimator.areAnimatorsEnabled()) {
            window.setDimAmount(targetDim);
            return;
        }
        ValueAnimator dimAnim = ValueAnimator.ofFloat(window.getAttributes().dimAmount, targetDim);
        dimAnim.setDuration(durationMs);
        dimAnim.setInterpolator(new FastOutSlowInInterpolator());
        dimAnim.addUpdateListener(a -> window.setDimAmount((float) a.getAnimatedValue()));
        dimAnim.start();
    }

    private void dispatchAction(@NonNull String action) {
        actionDispatched = true;
        Bundle result = new Bundle();
        result.putString(EXTRA_ACTION, action);
        getParentFragmentManager().setFragmentResult(REQUEST_KEY, result);
        dismiss();
    }

    @Override
    public void onDismiss(@NonNull DialogInterface dialog) {
        super.onDismiss(dialog);
        animateBackgroundBlur(currentBlurPx, 0f, BLUR_OUT_DURATION_MS, true);
        if (!actionDispatched && isAdded()) {
            Bundle result = new Bundle();
            result.putString(EXTRA_ACTION, ACTION_DISMISSED);
            getParentFragmentManager().setFragmentResult(REQUEST_KEY, result);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
