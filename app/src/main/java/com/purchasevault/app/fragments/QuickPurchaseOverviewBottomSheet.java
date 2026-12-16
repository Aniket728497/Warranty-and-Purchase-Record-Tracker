package com.purchasevault.app.fragments;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.purchasevault.app.R;
import com.purchasevault.app.activities.PurchaseFlowActivity;
import com.purchasevault.app.databinding.BottomSheetQuickOverviewBinding;
import com.purchasevault.app.models.ChecklistItem;
import com.purchasevault.app.models.DeadlineEvent;
import com.purchasevault.app.models.PurchaseDraft;
import com.purchasevault.app.repositories.PurchaseRepository;
import com.purchasevault.app.utils.DateCalcUtils;
import com.purchasevault.app.utils.HapticUtils;
import com.purchasevault.app.utils.PriceFormatUtils;
import com.purchasevault.app.utils.ReceiptImageUtils;

import java.lang.ref.WeakReference;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Reusable Quick Purchase Overview modal displaying live Room-backed purchase,
 * warranty, return, notes, and attachment details before navigating to full details.
 */
public class QuickPurchaseOverviewBottomSheet extends BottomSheetDialogFragment {

    public static final String TAG = "QuickPurchaseOverviewBottomSheet";

    private static final String ARG_PURCHASE_ID = "arg_purchase_id";
    private static final String ARG_FOCUSED_DEADLINE_TYPE = "arg_focused_deadline_type";
    private static final String ARG_LIBRARY_AUTH_TOKEN = "arg_library_auth_token";
    private static final String KEY_ALLOW_EDIT = "key_allow_edit";

    private static final float MAX_BLUR_DP = 12f;
    private static final long BLUR_IN_DURATION_MS = 260L;
    private static final long BLUR_OUT_DURATION_MS = 220L;

    @Nullable
    private static String pendingLibraryPurchaseId;
    @Nullable
    private static String pendingLibraryToken;

    private BottomSheetQuickOverviewBinding binding;
    private final ExecutorService previewExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    @Nullable
    private ValueAnimator blurAnimator;
    @Nullable
    private WeakReference<View> hostContentRef;
    private float currentBlurPx = 0f;

    private String purchaseId = "";
    private int focusedDeadlineType = -1;
    private boolean allowEdit = false;

    @NonNull
    public static QuickPurchaseOverviewBottomSheet newInstance(
            @NonNull String purchaseId,
            int focusedDeadlineType
    ) {
        QuickPurchaseOverviewBottomSheet sheet = new QuickPurchaseOverviewBottomSheet();
        Bundle args = new Bundle();
        args.putString(ARG_PURCHASE_ID, purchaseId);
        args.putInt(ARG_FOCUSED_DEADLINE_TYPE, focusedDeadlineType);
        sheet.setArguments(args);
        return sheet;
    }

    @NonNull
    public static QuickPurchaseOverviewBottomSheet newLibraryInstance(
            @NonNull PurchasesFragment caller,
            @NonNull String purchaseId
    ) {
        if (caller == null) {
            throw new SecurityException("Library overview requires PurchasesFragment origin.");
        }
        String token = UUID.randomUUID().toString();
        pendingLibraryPurchaseId = purchaseId;
        pendingLibraryToken = token;

        QuickPurchaseOverviewBottomSheet sheet = new QuickPurchaseOverviewBottomSheet();
        Bundle args = new Bundle();
        args.putString(ARG_PURCHASE_ID, purchaseId);
        args.putInt(ARG_FOCUSED_DEADLINE_TYPE, -1);
        args.putString(ARG_LIBRARY_AUTH_TOKEN, token);
        sheet.setArguments(args);
        return sheet;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Bundle args = getArguments();
        if (args != null) {
            purchaseId = args.getString(ARG_PURCHASE_ID, "");
            focusedDeadlineType = args.getInt(ARG_FOCUSED_DEADLINE_TYPE, -1);
            if (savedInstanceState != null) {
                allowEdit = savedInstanceState.getBoolean(KEY_ALLOW_EDIT, false);
            } else {
                String token = args.getString(ARG_LIBRARY_AUTH_TOKEN);
                allowEdit = token != null
                        && !token.isEmpty()
                        && token.equals(pendingLibraryToken)
                        && purchaseId.equals(pendingLibraryPurchaseId);
                pendingLibraryToken = null;
                pendingLibraryPurchaseId = null;
            }
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(KEY_ALLOW_EDIT, allowEdit);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = BottomSheetQuickOverviewBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (purchaseId.isEmpty()) {
            dismissAllowingStateLoss();
            return;
        }

        PurchaseRepository repository = PurchaseRepository.getInstance();
        PurchaseDraft initial = repository.findById(purchaseId);
        if (initial == null) {
            dismissAllowingStateLoss();
            return;
        }
        bindPurchase(initial);

        repository.getPurchasesLiveData().observe(getViewLifecycleOwner(), purchases -> {
            PurchaseDraft latest = repository.findById(purchaseId);
            if (latest == null) {
                dismissAllowingStateLoss();
                return;
            }
            bindPurchase(latest);
        });

        binding.btnOverviewEdit.setOnClickListener(v -> {
            Fragment parent = getParentFragment();
            if (!allowEdit || !(parent instanceof PurchasesFragment)) {
                return;
            }
            HapticUtils.performLightTap(v);
            String targetId = purchaseId;
            dismiss();
            parent.startActivity(PurchaseFlowActivity.createLibraryEditIntent(
                    (PurchasesFragment) parent,
                    parent.requireContext(),
                    targetId
            ));
        });

        binding.btnViewFullDetails.setOnClickListener(v -> {
            String targetId = purchaseId;
            dismiss();
            if (getActivity() != null) {
                getActivity().startActivity(
                        PurchaseFlowActivity.createViewIntent(getActivity(), targetId)
                );
            }
        });

        binding.btnOverviewDelete.setOnClickListener(v -> {
            HapticUtils.performLightTap(v);
            if (getChildFragmentManager().findFragmentByTag(DeletePurchaseDialogFragment.TAG) == null) {
                DeletePurchaseDialogFragment.newInstance(purchaseId)
                        .show(getChildFragmentManager(), DeletePurchaseDialogFragment.TAG);
            }
        });

        getChildFragmentManager().setFragmentResultListener(
                DeletePurchaseDialogFragment.REQUEST_KEY,
                getViewLifecycleOwner(),
                (requestKey, result) -> {
                    if (result.getBoolean(DeletePurchaseDialogFragment.EXTRA_DELETED, false)) {
                        dismissAllowingStateLoss();
                    }
                }
        );
    }

    private void bindPurchase(@NonNull PurchaseDraft draft) {
        boolean showEdit = allowEdit
                && !draft.isArchived()
                && getParentFragment() instanceof PurchasesFragment;
        binding.btnOverviewEdit.setVisibility(showEdit ? View.VISIBLE : View.GONE);

        binding.tvOverviewProductName.setText(draft.getProductName());
        binding.tvOverviewCategory.setText(draft.getCategory());

        String productImg = draft.getProductImagePath();
        if (productImg != null && !productImg.isEmpty()) {
            binding.ivOverviewProductImage.setVisibility(View.VISIBLE);
            ReceiptImageUtils.loadThumbnailAsync(binding.ivOverviewProductImage, productImg, 200);
        } else {
            binding.ivOverviewProductImage.setVisibility(View.GONE);
        }

        String seller = draft.getSeller().trim();
        binding.tvOverviewSeller.setText(seller.isEmpty() ? "Unknown" : seller);
        binding.tvOverviewPurchaseDate.setText(DateCalcUtils.formatForDisplay(draft.getPurchaseDate()));

        String formattedPrice = PriceFormatUtils.formatInr(draft.getPurchasePrice());
        binding.tvOverviewPrice.setText(
                formattedPrice.isEmpty() ? draft.getPurchasePrice() : formattedPrice
        );

        String invoice = draft.getInvoiceNumber().trim();
        if (invoice.isEmpty()) {
            binding.rowOverviewInvoice.setVisibility(View.GONE);
        } else {
            binding.rowOverviewInvoice.setVisibility(View.VISIBLE);
            binding.tvOverviewInvoice.setText(invoice);
        }

        bindWarrantySection(draft);
        bindReturnSection(draft);
        bindChecklistSection(draft);

        String notes = draft.getNotes().trim();
        if (notes.isEmpty()) {
            binding.layoutOverviewNotes.setVisibility(View.GONE);
        } else {
            binding.layoutOverviewNotes.setVisibility(View.VISIBLE);
            binding.tvOverviewNotes.setText(notes);
        }

        bindAttachments(draft);
    }

    private void bindWarrantySection(@NonNull PurchaseDraft draft) {
        if (focusedDeadlineType == DeadlineEvent.TYPE_WARRANTY) {
            binding.tvOverviewWarrantyEyebrow.setTextColor(
                    MaterialColors.getColor(binding.getRoot(), com.google.android.material.R.attr.colorPrimary)
            );
        }

        if (!draft.isHasWarranty() || draft.getWarrantyExpirationDate().trim().isEmpty()) {
            binding.tvOverviewWarrantyStatus.setText(R.string.overview_status_not_configured);
            binding.tvOverviewWarrantyStatus.setTextColor(
                    MaterialColors.getColor(binding.getRoot(), com.google.android.material.R.attr.colorOnSurfaceVariant)
            );
            binding.rowOverviewWarrantyDuration.setVisibility(View.GONE);
            binding.rowOverviewWarrantyExpiry.setVisibility(View.GONE);
            return;
        }

        Calendar today = getTodayCal();
        int days = DateCalcUtils.daysBetweenCalendarDates(today, draft.getWarrantyExpirationDate());
        int statusTextRes;
        int statusColorAttr;
        if (days < 0) {
            statusTextRes = R.string.overview_status_expired;
            statusColorAttr = com.google.android.material.R.attr.colorError;
        } else if (days <= 14) {
            statusTextRes = R.string.overview_status_expires_soon;
            statusColorAttr = R.attr.colorWarning;
        } else {
            statusTextRes = R.string.overview_status_active;
            statusColorAttr = R.attr.colorSuccess;
        }

        binding.tvOverviewWarrantyStatus.setText(statusTextRes);
        binding.tvOverviewWarrantyStatus.setTextColor(
                MaterialColors.getColor(binding.getRoot(), statusColorAttr)
        );

        String duration = draft.getWarrantyDuration().trim();
        if (duration.isEmpty()) {
            binding.rowOverviewWarrantyDuration.setVisibility(View.GONE);
        } else {
            binding.rowOverviewWarrantyDuration.setVisibility(View.VISIBLE);
            binding.tvOverviewWarrantyDuration.setText(duration);
        }

        binding.rowOverviewWarrantyExpiry.setVisibility(View.VISIBLE);
        binding.tvOverviewWarrantyExpiry.setText(
                DateCalcUtils.formatForDisplay(draft.getWarrantyExpirationDate())
        );
    }

    private void bindReturnSection(@NonNull PurchaseDraft draft) {
        if (focusedDeadlineType == DeadlineEvent.TYPE_RETURN) {
            binding.tvOverviewReturnEyebrow.setTextColor(
                    MaterialColors.getColor(binding.getRoot(), com.google.android.material.R.attr.colorPrimary)
            );
        }

        if (!draft.isHasReturn() || draft.getReturnDeadline().trim().isEmpty()) {
            binding.tvOverviewReturnStatus.setText(R.string.overview_status_not_configured);
            binding.tvOverviewReturnStatus.setTextColor(
                    MaterialColors.getColor(binding.getRoot(), com.google.android.material.R.attr.colorOnSurfaceVariant)
            );
            binding.rowOverviewReturnDeadline.setVisibility(View.GONE);
            return;
        }

        Calendar today = getTodayCal();
        int days = DateCalcUtils.daysBetweenCalendarDates(today, draft.getReturnDeadline());
        int statusTextRes;
        int statusColorAttr;
        if (draft.isReturnCompleted()) {
            statusTextRes = R.string.overview_status_completed;
            statusColorAttr = R.attr.colorSuccess;
        } else if (days < 0) {
            statusTextRes = R.string.overview_status_expired;
            statusColorAttr = com.google.android.material.R.attr.colorError;
        } else if (days == 0) {
            statusTextRes = R.string.due_today;
            statusColorAttr = com.google.android.material.R.attr.colorError;
        } else {
            statusTextRes = R.string.overview_status_upcoming;
            statusColorAttr = R.attr.colorWarning;
        }

        binding.tvOverviewReturnStatus.setText(statusTextRes);
        binding.tvOverviewReturnStatus.setTextColor(
                MaterialColors.getColor(binding.getRoot(), statusColorAttr)
        );

        binding.rowOverviewReturnDeadline.setVisibility(View.VISIBLE);
        binding.tvOverviewReturnDeadline.setText(
                DateCalcUtils.formatForDisplay(draft.getReturnDeadline())
        );
    }

    private void bindChecklistSection(@NonNull PurchaseDraft draft) {
        List<ChecklistItem> items = draft.getChecklistItems();
        if (items.isEmpty()) {
            binding.layoutOverviewChecklist.setVisibility(View.GONE);
            return;
        }
        binding.layoutOverviewChecklist.setVisibility(View.VISIBLE);
        binding.containerOverviewChecklist.removeAllViews();

        for (ChecklistItem item : items) {
            MaterialCheckBox checkBox = new MaterialCheckBox(requireContext());
            checkBox.setText(item.getLabel());
            checkBox.setChecked(item.isChecked());
            checkBox.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (buttonView.isPressed()) {
                    HapticUtils.performLightTap(buttonView);
                }
                item.setChecked(isChecked);
                PurchaseRepository.getInstance().saveOrUpdate(draft);
            });
            binding.containerOverviewChecklist.addView(checkBox);
        }
    }

    private void bindAttachments(@NonNull PurchaseDraft draft) {
        String receiptPath = draft.getReceiptImagePath();
        String productPath = draft.getProductImagePath();
        boolean hasReceipt = receiptPath != null && !receiptPath.isEmpty();
        boolean hasProduct = productPath != null && !productPath.isEmpty();

        if (!hasReceipt && !hasProduct) {
            binding.layoutOverviewAttachments.setVisibility(View.GONE);
            return;
        }

        binding.layoutOverviewAttachments.setVisibility(View.VISIBLE);
        binding.btnViewReceipt.setVisibility(hasReceipt ? View.VISIBLE : View.GONE);
        binding.btnViewProductPhoto.setVisibility(hasProduct ? View.VISIBLE : View.GONE);

        if (hasReceipt) {
            binding.btnViewReceipt.setOnClickListener(
                    v -> openAttachmentPreview(receiptPath, R.string.attached_receipt_label)
            );
        }
        if (hasProduct) {
            binding.btnViewProductPhoto.setOnClickListener(
                    v -> openAttachmentPreview(productPath, R.string.overview_action_view_photo)
            );
        }
    }

    private void openAttachmentPreview(@NonNull String filePath, int titleRes) {
        previewExecutor.execute(() -> {
            boolean isPdf = filePath.toLowerCase(Locale.ROOT).endsWith(".pdf");
            Bitmap bitmap = ReceiptImageUtils.decodeReceiptPreviewBitmap(filePath, isPdf, 1280, 1280);
            mainHandler.post(() -> {
                if (!isAdded() || getContext() == null) {
                    if (bitmap != null) {
                        bitmap.recycle();
                    }
                    return;
                }
                if (bitmap == null) {
                    if (binding != null) {
                        Snackbar.make(binding.getRoot(), R.string.import_load_failed, Snackbar.LENGTH_SHORT).show();
                    }
                    return;
                }
                ImageView imageView = new ImageView(requireContext());
                imageView.setAdjustViewBounds(true);
                imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
                int pad = getResources().getDimensionPixelSize(R.dimen.spacing_card_padding);
                imageView.setPadding(pad, pad, pad, pad);
                imageView.setImageBitmap(bitmap);

                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(titleRes)
                        .setView(imageView)
                        .setPositiveButton(android.R.string.ok, (d, w) -> bitmap.recycle())
                        .setOnDismissListener(d -> {
                            if (!bitmap.isRecycled()) {
                                bitmap.recycle();
                            }
                        })
                        .show();
            });
        });
    }

    @NonNull
    private Calendar getTodayCal() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal;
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

    @Override
    public void onDismiss(@NonNull DialogInterface dialog) {
        super.onDismiss(dialog);
        animateBackgroundBlur(currentBlurPx, 0f, BLUR_OUT_DURATION_MS, true);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        previewExecutor.shutdownNow();
    }
}
