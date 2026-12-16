package com.purchasevault.app.activities;

import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.TaskStackBuilder;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.purchasevault.app.R;
import com.purchasevault.app.databinding.ActivityReceiptImportBinding;
import com.purchasevault.app.models.ImportedReceiptFile;
import com.purchasevault.app.models.OcrResult;
import com.purchasevault.app.utils.ReceiptImageUtils;
import com.purchasevault.app.viewmodels.ReceiptImportViewModel;

import java.io.File;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Hosts the Receipt Import via Image/PDF and On-Device OCR workflow
 * across four states: File Preview, OCR Reading, OCR Success, and OCR Error.
 * Uses {@link ReceiptImportViewModel} to survive configuration changes cleanly.
 */
public class ReceiptImportActivity extends AppCompatActivity {

    public static final String EXTRA_INPUT_IMAGE_PATH = "extra_input_image_path";
    public static final String EXTRA_RESULT_ACTION = "extra_result_action";
    public static final String EXTRA_OCR_EXTRACTED_TEXT = "extra_ocr_extracted_text";
    public static final String EXTRA_RECEIPT_FILE_PATH = "extra_receipt_file_path";

    public static final String ACTION_RESULT_OCR_SUCCESS = "ocr_success";
    public static final String ACTION_RESULT_ENTER_MANUALLY = "enter_manually";

    private ActivityReceiptImportBinding binding;
    private ReceiptImportViewModel viewModel;
    private ExecutorService ioExecutor;

    @Nullable
    private Bitmap currentPreviewBitmap;

    private final ActivityResultLauncher<PickVisualMediaRequest> photoPickerLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.PickVisualMedia(),
                    this::onFileUriPicked
            );

    private final ActivityResultLauncher<String[]> pdfPickerLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.OpenDocument(),
                    this::onFileUriPicked
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        binding = ActivityReceiptImportBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(ReceiptImportViewModel.class);
        ioExecutor = Executors.newSingleThreadExecutor();

        applyWindowInsets();
        setupClickListeners();
        setupBackNavigation();
        observeViewModel();

        if (!viewModel.hasFile()) {
            String inputImagePath = getIntent().getStringExtra(EXTRA_INPUT_IMAGE_PATH);
            Uri sharedUri = resolveSharedUri(getIntent());
            if (inputImagePath != null && !inputImagePath.isEmpty()) {
                loadExistingImageFile(inputImagePath);
            } else if (sharedUri != null) {
                onFileUriPicked(sharedUri);
            } else if (savedInstanceState == null) {
                showFileSourceChooser();
            }
        }
    }

    @Nullable
    private Uri resolveSharedUri(@Nullable Intent intent) {
        if (intent == null || !Intent.ACTION_SEND.equals(intent.getAction())) {
            return null;
        }
        Uri streamUri;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            streamUri = intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri.class);
        } else {
            streamUri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
        }
        if (streamUri != null) {
            return streamUri;
        }
        ClipData clipData = intent.getClipData();
        if (clipData != null && clipData.getItemCount() > 0) {
            return clipData.getItemAt(0).getUri();
        }
        return null;
    }

    private void applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.importRoot, (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(
                    systemBars.left,
                    systemBars.top,
                    systemBars.right,
                    systemBars.bottom
            );
            return insets;
        });
    }

    private void setupClickListeners() {
        binding.btnImportBack.setOnClickListener(v -> handleBackNavigation());
        binding.btnImportContinue.setOnClickListener(v -> viewModel.startOcrProcessing());
        binding.btnChangeFile.setOnClickListener(v -> showFileSourceChooser());

        binding.btnOcrBack.setOnClickListener(v -> handleBackNavigation());
        binding.btnOcrContinue.setOnClickListener(v -> finishWithOcrSuccess());
        binding.btnOcrTryAgain.setOnClickListener(v -> viewModel.startOcrProcessing());
        binding.btnOcrEnterManually.setOnClickListener(v -> finishWithEnterManually());
    }

    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                handleBackNavigation();
            }
        });
    }

    private void handleBackNavigation() {
        int state = viewModel.getCurrentState();
        if (state == ReceiptImportViewModel.STATE_OCR_READING) {
            viewModel.cancelOcr();
        } else if (state == ReceiptImportViewModel.STATE_OCR_SUCCESS
                || state == ReceiptImportViewModel.STATE_OCR_ERROR) {
            viewModel.setState(ReceiptImportViewModel.STATE_FILE_PREVIEW);
        } else {
            finish();
        }
    }

    private void observeViewModel() {
        viewModel.getFileLiveData().observe(this, file -> {
            if (file != null) {
                bindFilePreviewMetadata(file);
                decodePreviewAsync(file);
            }
        });

        viewModel.getStateLiveData().observe(this, state -> {
            if (state != null) {
                renderState(state);
            }
        });
    }

    private void showFileSourceChooser() {
        String[] options = new String[]{
                getString(R.string.import_picker_photo),
                getString(R.string.import_picker_pdf)
        };
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.import_picker_title)
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        photoPickerLauncher.launch(
                                new PickVisualMediaRequest.Builder()
                                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                                        .build()
                        );
                    } else {
                        pdfPickerLauncher.launch(new String[]{"application/pdf"});
                    }
                })
                .setOnCancelListener(dialog -> {
                    if (!viewModel.hasFile()) {
                        finish();
                    }
                })
                .show();
    }

    private void onFileUriPicked(@Nullable Uri uri) {
        if (uri == null) {
            if (!viewModel.hasFile()) {
                finish();
            }
            return;
        }

        ioExecutor.execute(() -> {
            ImportedReceiptFile imported = ReceiptImageUtils.importUriToInternalStorage(this, uri);
            if (imported == null) {
                runOnUiThread(() -> {
                    showErrorSnackbar(R.string.import_unsupported_file);
                    if (!viewModel.hasFile()) {
                        showFileSourceChooser();
                    }
                });
                return;
            }

            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) {
                    viewModel.setCurrentFile(imported);
                }
            });
        });
    }

    private void loadExistingImageFile(@NonNull String filePath) {
        ioExecutor.execute(() -> {
            File file = new File(filePath);
            if (!file.exists()) {
                runOnUiThread(() -> {
                    showErrorSnackbar(R.string.import_load_failed);
                    finish();
                });
                return;
            }

            String lowerPath = filePath.toLowerCase(Locale.ROOT);
            boolean isPdf = lowerPath.endsWith(".pdf");
            String typeLabel;
            if (isPdf) {
                typeLabel = "PDF";
            } else if (lowerPath.endsWith(".png")) {
                typeLabel = "PNG Image";
            } else {
                typeLabel = "JPEG Image";
            }

            ImportedReceiptFile imported = new ImportedReceiptFile(
                    filePath,
                    file.getName(),
                    ReceiptImageUtils.formatFileSize(file.length()),
                    typeLabel,
                    isPdf
            );

            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) {
                    viewModel.setCurrentFile(imported);
                }
            });
        });
    }

    private void decodePreviewAsync(@NonNull ImportedReceiptFile file) {
        ioExecutor.execute(() -> {
            int maxDim = Math.max(getResources().getDisplayMetrics().heightPixels, 1280);
            Bitmap preview = ReceiptImageUtils.decodeReceiptPreviewBitmap(
                    file.getFilePath(),
                    file.isPdf(),
                    maxDim,
                    maxDim
            );

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    if (preview != null) {
                        preview.recycle();
                    }
                    return;
                }
                if (preview == null) {
                    showErrorSnackbar(R.string.import_load_failed);
                    return;
                }
                setPreviewBitmap(preview);
            });
        });
    }

    private void bindFilePreviewMetadata(@NonNull ImportedReceiptFile file) {
        binding.tvImportFileName.setText(file.getDisplayName());
        binding.tvImportFileType.setText(file.getFileTypeLabel());
        binding.tvImportFileStatus.setText(
                getString(R.string.import_ready_status, file.getFileSizeFormatted())
        );
    }

    private void setPreviewBitmap(@NonNull Bitmap bitmap) {
        binding.ivImportFilePreview.setImageBitmap(bitmap);
        binding.ivOcrPreview.setImageBitmap(bitmap);
        if (currentPreviewBitmap != null && currentPreviewBitmap != bitmap) {
            currentPreviewBitmap.recycle();
        }
        currentPreviewBitmap = bitmap;
    }

    private void renderState(int state) {
        boolean isFilePreview = (state == ReceiptImportViewModel.STATE_FILE_PREVIEW);
        binding.layoutFilePreview.setVisibility(isFilePreview ? View.VISIBLE : View.GONE);
        binding.layoutOcrStage.setVisibility(isFilePreview ? View.GONE : View.VISIBLE);

        if (!isFilePreview) {
            binding.btnOcrBack.setImageResource(
                    state == ReceiptImportViewModel.STATE_OCR_READING
                            ? R.drawable.ic_close
                            : R.drawable.ic_arrow_back
            );
            binding.groupOcrReading.setVisibility(
                    state == ReceiptImportViewModel.STATE_OCR_READING ? View.VISIBLE : View.GONE
            );
            binding.groupOcrSuccess.setVisibility(
                    state == ReceiptImportViewModel.STATE_OCR_SUCCESS ? View.VISIBLE : View.GONE
            );
            binding.groupOcrError.setVisibility(
                    state == ReceiptImportViewModel.STATE_OCR_ERROR ? View.VISIBLE : View.GONE
            );
        }
    }

    private void finishWithOcrSuccess() {
        OcrResult ocrResult = viewModel.getLastOcrResult();
        ImportedReceiptFile file = viewModel.getCurrentFile();
        if (ocrResult == null || file == null) {
            return;
        }
        viewModel.markCompletedWithResult();
        if (getCallingActivity() != null) {
            Intent result = new Intent();
            result.putExtra(EXTRA_RESULT_ACTION, ACTION_RESULT_OCR_SUCCESS);
            result.putExtra(EXTRA_OCR_EXTRACTED_TEXT, ocrResult.getExtractedText());
            result.putExtra(EXTRA_RECEIPT_FILE_PATH, file.getFilePath());
            setResult(RESULT_OK, result);
            finish();
        } else {
            launchPurchaseFlowFromExternalShare(ocrResult.getExtractedText(), file.getFilePath());
        }
    }

    private void finishWithEnterManually() {
        viewModel.markCompletedWithResult();
        ImportedReceiptFile file = viewModel.getCurrentFile();
        String filePath = file != null ? file.getFilePath() : null;
        if (getCallingActivity() != null) {
            Intent result = new Intent();
            result.putExtra(EXTRA_RESULT_ACTION, ACTION_RESULT_ENTER_MANUALLY);
            if (filePath != null) {
                result.putExtra(EXTRA_RECEIPT_FILE_PATH, filePath);
            }
            setResult(RESULT_OK, result);
            finish();
        } else {
            launchPurchaseFlowFromExternalShare(null, filePath);
        }
    }

    private void launchPurchaseFlowFromExternalShare(
            @Nullable String ocrText,
            @Nullable String receiptPath
    ) {
        Intent flowIntent = new Intent(this, PurchaseFlowActivity.class);
        if (ocrText != null) {
            flowIntent.putExtra(PurchaseFlowActivity.EXTRA_OCR_TEXT, ocrText);
        }
        if (receiptPath != null) {
            flowIntent.putExtra(PurchaseFlowActivity.EXTRA_RECEIPT_PATH, receiptPath);
        }
        TaskStackBuilder stackBuilder = TaskStackBuilder.create(this);
        stackBuilder.addNextIntent(new Intent(this, MainActivity.class));
        stackBuilder.addNextIntent(flowIntent);
        stackBuilder.startActivities();
        finish();
    }

    private void showErrorSnackbar(int messageRes) {
        Snackbar.make(binding.importRoot, messageRes, Snackbar.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (ioExecutor != null) {
            ioExecutor.shutdownNow();
        }
        binding = null;
    }
}
