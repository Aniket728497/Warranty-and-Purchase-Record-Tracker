package com.purchasevault.app.activities;

import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ImageView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.purchasevault.app.R;
import com.purchasevault.app.databinding.ActivityPurchaseFlowBinding;
import com.purchasevault.app.fragments.EditPurchaseFragment;
import com.purchasevault.app.fragments.PurchaseDetailsFragment;
import com.purchasevault.app.fragments.PurchaseSavedFragment;
import com.purchasevault.app.fragments.PurchaseSummaryFragment;
import com.purchasevault.app.fragments.PurchasesFragment;
import com.purchasevault.app.fragments.WarrantyReturnsFragment;
import com.purchasevault.app.utils.DateCalcUtils;
import com.purchasevault.app.utils.ReceiptImageUtils;
import com.purchasevault.app.viewmodels.PurchaseFlowViewModel;

import java.util.Calendar;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Single-activity host for the 5-screen Purchase Details, Warranty & Returns,
 * Summary, Saved Success, and Edit Purchase workflow.
 */
public class PurchaseFlowActivity extends AppCompatActivity {

    public static final String EXTRA_OCR_TEXT = "extra_ocr_text";
    public static final String EXTRA_RECEIPT_PATH = "extra_receipt_path";
    public static final String EXTRA_EDIT_PURCHASE_ID = "extra_edit_purchase_id";
    public static final String EXTRA_VIEW_PURCHASE_ID = "extra_view_purchase_id";
    private static final String EXTRA_EDIT_AUTH_TOKEN = "extra_edit_auth_token";
    private static final String KEY_EDIT_AUTHORIZED = "key_edit_authorized";

    public static final String EXTRA_SAVED_PRODUCT_NAME = "extra_saved_product_name";

    @Nullable
    private static String pendingAuthorizedPurchaseId;
    @Nullable
    private static String pendingAuthorizedToken;

    @NonNull
    public static Intent createLibraryEditIntent(
            @NonNull PurchasesFragment caller,
            @NonNull Context context,
            @NonNull String purchaseId
    ) {
        if (caller == null) {
            throw new SecurityException("Edit Purchase requires PurchasesFragment origin.");
        }
        String token = UUID.randomUUID().toString();
        pendingAuthorizedPurchaseId = purchaseId;
        pendingAuthorizedToken = token;
        Intent intent = new Intent(context, PurchaseFlowActivity.class);
        intent.putExtra(EXTRA_EDIT_PURCHASE_ID, purchaseId);
        intent.putExtra(EXTRA_EDIT_AUTH_TOKEN, token);
        return intent;
    }

    @NonNull
    public static Intent createViewIntent(@NonNull Context context, @NonNull String purchaseId) {
        Intent intent = new Intent(context, PurchaseFlowActivity.class);
        intent.putExtra(EXTRA_VIEW_PURCHASE_ID, purchaseId);
        return intent;
    }

    public static final String[] CATEGORIES = new String[]{
            "Electronics",
            "Mobile Phones",
            "Computers & Laptops",
            "Home Appliances",
            "Accessories",
            "Furniture",
            "Clothing",
            "Other"
    };

    private ActivityPurchaseFlowBinding binding;
    private PurchaseFlowViewModel viewModel;
    private final ExecutorService previewExecutor = Executors.newSingleThreadExecutor();
    private boolean editAuthorized = false;

    public interface OnDatePickedListener {
        void onDatePicked(@NonNull String formattedDate);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        binding = ActivityPurchaseFlowBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(PurchaseFlowViewModel.class);

        applyWindowInsets();

        String editId = getIntent().getStringExtra(EXTRA_EDIT_PURCHASE_ID);
        String viewId = getIntent().getStringExtra(EXTRA_VIEW_PURCHASE_ID);

        if (savedInstanceState != null) {
            editAuthorized = savedInstanceState.getBoolean(KEY_EDIT_AUTHORIZED, false);
        } else if (editId != null && !editId.isEmpty()) {
            String token = getIntent().getStringExtra(EXTRA_EDIT_AUTH_TOKEN);
            editAuthorized = isValidPendingAuthorization(editId, token);
            clearPendingAuthorization();
        }

        String existingPurchaseId = (editId != null && !editId.isEmpty()) ? editId : viewId;
        if (existingPurchaseId != null && !existingPurchaseId.isEmpty()) {
            viewModel.initForEdit(existingPurchaseId);
        } else {
            String ocrText = getIntent().getStringExtra(EXTRA_OCR_TEXT);
            String receiptPath = getIntent().getStringExtra(EXTRA_RECEIPT_PATH);
            viewModel.initNewDraft(ocrText, receiptPath);
        }

        if (savedInstanceState == null) {
            Fragment initial;
            if (existingPurchaseId != null && !existingPurchaseId.isEmpty()) {
                initial = editAuthorized
                        ? new EditPurchaseFragment()
                        : PurchaseSummaryFragment.newReadOnlyInstance();
            } else {
                initial = new PurchaseDetailsFragment();
            }
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.purchase_flow_container, initial)
                    .commit();
        }
    }

    public boolean isEditAuthorized() {
        return editAuthorized || !viewModel.getDraft().isSaved();
    }

    private static boolean isValidPendingAuthorization(
            @NonNull String purchaseId,
            @Nullable String token
    ) {
        return token != null
                && !token.isEmpty()
                && purchaseId.equals(pendingAuthorizedPurchaseId)
                && token.equals(pendingAuthorizedToken);
    }

    private static void clearPendingAuthorization() {
        pendingAuthorizedPurchaseId = null;
        pendingAuthorizedToken = null;
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(KEY_EDIT_AUTHORIZED, editAuthorized);
    }

    private void applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.purchaseFlowContainer, (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime());
            int bottomInset = Math.max(systemBars.bottom, imeInsets.bottom);
            view.setPadding(
                    systemBars.left,
                    systemBars.top,
                    systemBars.right,
                    bottomInset
            );
            return insets;
        });
    }

    public void navigateForward(@NonNull Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .setCustomAnimations(
                        R.anim.pv_slide_in_right,
                        R.anim.pv_slide_out_left,
                        R.anim.pv_fade_in,
                        R.anim.pv_fade_out
                )
                .replace(R.id.purchase_flow_container, fragment)
                .addToBackStack(fragment.getClass().getSimpleName())
                .commit();
    }

    public void navigateToSavedScreen() {
        getSupportFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        getSupportFragmentManager()
                .beginTransaction()
                .setCustomAnimations(R.anim.pv_fade_in, R.anim.pv_fade_out)
                .replace(R.id.purchase_flow_container, new PurchaseSavedFragment())
                .commit();
    }

    public void navigateToSummaryFromSaved() {
        getSupportFragmentManager()
                .beginTransaction()
                .setCustomAnimations(R.anim.pv_fade_in, R.anim.pv_fade_out)
                .replace(R.id.purchase_flow_container, new PurchaseSummaryFragment())
                .addToBackStack("SummaryFromSaved")
                .commit();
    }

    public void finishToHome() {
        setResult(RESULT_OK);
        finish();
    }

    public void bindCategoryDropdown(@NonNull AutoCompleteTextView dropdown, @NonNull String selected) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_dropdown_item_1line,
                CATEGORIES
        );
        dropdown.setAdapter(adapter);
        dropdown.setText(selected.isEmpty() ? CATEGORIES[0] : selected, false);
    }

    public void showDatePicker(@Nullable String currentDate, @NonNull OnDatePickedListener listener) {
        Calendar cal = DateCalcUtils.parseStorageDate(currentDate);
        if (cal == null) {
            cal = Calendar.getInstance();
        }
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) ->
                        listener.onDatePicked(DateCalcUtils.formatStorageDate(year, month, dayOfMonth)),
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        );
        dialog.show();
    }

    public void showAttachmentPreview(@Nullable String filePath) {
        if (filePath == null || filePath.isEmpty()) {
            Snackbar.make(binding.purchaseFlowContainer, R.string.feedback_no_attachment, Snackbar.LENGTH_SHORT)
                    .show();
            return;
        }
        previewExecutor.execute(() -> {
            boolean isPdf = filePath.toLowerCase(Locale.ROOT).endsWith(".pdf");
            Bitmap bitmap = ReceiptImageUtils.decodeReceiptPreviewBitmap(filePath, isPdf, 1280, 1280);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    if (bitmap != null) {
                        bitmap.recycle();
                    }
                    return;
                }
                if (bitmap == null) {
                    Snackbar.make(binding.purchaseFlowContainer, R.string.import_load_failed, Snackbar.LENGTH_SHORT)
                            .show();
                    return;
                }

                ImageView imageView = new ImageView(this);
                imageView.setAdjustViewBounds(true);
                imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
                int pad = getResources().getDimensionPixelSize(R.dimen.spacing_card_padding);
                imageView.setPadding(pad, pad, pad, pad);
                imageView.setImageBitmap(bitmap);

                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.attached_receipt_label)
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

    @Override
    protected void onDestroy() {
        super.onDestroy();
        previewExecutor.shutdownNow();
    }
}
