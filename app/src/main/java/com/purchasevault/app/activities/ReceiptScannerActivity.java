package com.purchasevault.app.activities;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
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
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.snackbar.Snackbar;
import com.google.common.util.concurrent.ListenableFuture;
import com.purchasevault.app.R;
import com.purchasevault.app.databinding.ActivityReceiptScannerBinding;
import com.purchasevault.app.utils.ReceiptImageUtils;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Provides CameraX live receipt scanning, Android Photo Picker gallery import,
 * and a Captured Receipt Preview screen before proceeding to OCR/verification.
 */
public class ReceiptScannerActivity extends AppCompatActivity {

    public static final String EXTRA_RECEIPT_IMAGE_PATH = "extra_receipt_image_path";

    private static final String KEY_CURRENT_IMAGE_PATH = "key_current_image_path";
    private static final String KEY_SHOWING_PREVIEW = "key_showing_preview";

    private ActivityReceiptScannerBinding binding;
    private ExecutorService ioExecutor;

    @Nullable
    private ProcessCameraProvider cameraProvider;
    @Nullable
    private Camera camera;
    @Nullable
    private ImageCapture imageCapture;

    private boolean isFlashEnabled = false;
    private boolean isCapturing = false;
    private boolean isShowingPreview = false;
    private boolean isCompletedWithResult = false;
    @Nullable
    private String currentImagePath;

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    binding.layoutCameraPermission.setVisibility(View.GONE);
                    startCamera();
                } else {
                    showPermissionFallback(false);
                }
            });

    private final ActivityResultLauncher<PickVisualMediaRequest> photoPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), this::onGalleryImagePicked);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        binding = ActivityReceiptScannerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        ioExecutor = Executors.newSingleThreadExecutor();

        applyWindowInsets();
        setupClickListeners();
        setupBackNavigation();

        if (savedInstanceState != null) {
            currentImagePath = savedInstanceState.getString(KEY_CURRENT_IMAGE_PATH);
            isShowingPreview = savedInstanceState.getBoolean(KEY_SHOWING_PREVIEW, false);
        }

        if (isShowingPreview && currentImagePath != null) {
            loadAndShowCapturedPreview(currentImagePath);
        } else {
            checkCameraPermissionAndStart();
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(KEY_CURRENT_IMAGE_PATH, currentImagePath);
        outState.putBoolean(KEY_SHOWING_PREVIEW, isShowingPreview);
    }

    private void applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.scannerRoot, (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.cameraTopBar.setPadding(
                    binding.cameraTopBar.getPaddingLeft(),
                    systemBars.top + getResources().getDimensionPixelSize(R.dimen.spacing_card_padding),
                    binding.cameraTopBar.getPaddingRight(),
                    0
            );
            binding.cameraBottomBar.setPadding(
                    binding.cameraBottomBar.getPaddingLeft(),
                    binding.cameraBottomBar.getPaddingTop(),
                    binding.cameraBottomBar.getPaddingRight(),
                    systemBars.bottom + getResources().getDimensionPixelSize(R.dimen.spacing_section)
            );
            binding.layoutCapturedPreview.setPadding(
                    systemBars.left,
                    systemBars.top,
                    systemBars.right,
                    systemBars.bottom
            );
            return insets;
        });
    }

    private void setupClickListeners() {
        binding.btnCameraBack.setOnClickListener(v -> finish());
        binding.btnFlashToggle.setOnClickListener(v -> toggleFlash());
        binding.btnGalleryImport.setOnClickListener(v -> launchPhotoPicker());
        binding.btnCapture.setOnClickListener(v -> {
            v.animate()
                    .scaleX(0.92f)
                    .scaleY(0.92f)
                    .setDuration(80)
                    .withEndAction(() -> v.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(100)
                            .start())
                    .start();
            captureReceipt();
        });

        binding.btnGrantPermission.setOnClickListener(
                v -> cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        );
        binding.btnPermissionGallery.setOnClickListener(v -> launchPhotoPicker());

        binding.btnPreviewBack.setOnClickListener(v -> returnToCameraPreview());
        binding.btnRetake.setOnClickListener(v -> returnToCameraPreview());
        binding.btnContinue.setOnClickListener(v -> completeWithReceiptImage());
    }

    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (isShowingPreview) {
                    returnToCameraPreview();
                } else {
                    finish();
                }
            }
        });
    }

    private void checkCameraPermissionAndStart() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            binding.layoutCameraPermission.setVisibility(View.GONE);
            startCamera();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void showPermissionFallback(boolean cameraUnavailable) {
        binding.layoutCameraPermission.setVisibility(View.VISIBLE);
        binding.btnFlashToggle.setVisibility(View.INVISIBLE);
        if (cameraUnavailable) {
            binding.tvPermissionTitle.setText(R.string.scanner_permission_title);
            binding.tvPermissionDesc.setText(R.string.scanner_camera_unavailable);
            binding.btnGrantPermission.setVisibility(View.GONE);
        } else {
            binding.tvPermissionTitle.setText(R.string.scanner_permission_title);
            binding.tvPermissionDesc.setText(R.string.scanner_permission_desc);
            binding.btnGrantPermission.setVisibility(View.VISIBLE);
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture =
                ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            try {
                cameraProvider = cameraProviderFuture.get();
                bindCameraUseCases(cameraProvider);
            } catch (ExecutionException | InterruptedException e) {
                showPermissionFallback(true);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void bindCameraUseCases(@NonNull ProcessCameraProvider provider) {
        Preview preview = new Preview.Builder().build();
        preview.setSurfaceProvider(binding.cameraPreviewView.getSurfaceProvider());

        imageCapture = new ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build();

        CameraSelector cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA;

        try {
            provider.unbindAll();
            camera = provider.bindToLifecycle(this, cameraSelector, preview, imageCapture);
            boolean hasFlash = camera.getCameraInfo().hasFlashUnit();
            binding.btnFlashToggle.setVisibility(hasFlash ? View.VISIBLE : View.INVISIBLE);
            updateFlashUi();
        } catch (IllegalArgumentException | IllegalStateException e) {
            showPermissionFallback(true);
        }
    }

    private void toggleFlash() {
        if (camera == null || !camera.getCameraInfo().hasFlashUnit()) {
            return;
        }
        isFlashEnabled = !isFlashEnabled;
        camera.getCameraControl().enableTorch(isFlashEnabled);
        updateFlashUi();
    }

    private void updateFlashUi() {
        binding.btnFlashToggle.setImageResource(
                isFlashEnabled ? R.drawable.ic_flash_on : R.drawable.ic_flash_off
        );
        int tint = isFlashEnabled
                ? MaterialColors.getColor(
                        binding.btnFlashToggle,
                        com.google.android.material.R.attr.colorPrimary
                )
                : ContextCompat.getColor(this, R.color.pv_dark_text_primary);
        binding.btnFlashToggle.setColorFilter(tint);
    }

    private void captureReceipt() {
        if (isCapturing || imageCapture == null) {
            return;
        }
        File outputFile;
        try {
            outputFile = ReceiptImageUtils.createTempReceiptFile(this);
        } catch (IOException e) {
            showError(R.string.scanner_capture_failed);
            return;
        }

        isCapturing = true;
        ImageCapture.OutputFileOptions outputOptions =
                new ImageCapture.OutputFileOptions.Builder(outputFile).build();

        imageCapture.takePicture(
                outputOptions,
                ioExecutor,
                new ImageCapture.OnImageSavedCallback() {
                    @Override
                    public void onImageSaved(@NonNull ImageCapture.OutputFileResults results) {
                        runOnUiThread(() -> {
                            isCapturing = false;
                            if (isFlashEnabled && camera != null) {
                                isFlashEnabled = false;
                                camera.getCameraControl().enableTorch(false);
                                updateFlashUi();
                            }
                            replaceCurrentImagePath(outputFile.getAbsolutePath());
                            loadAndShowCapturedPreview(outputFile.getAbsolutePath());
                        });
                    }

                    @Override
                    public void onError(@NonNull ImageCaptureException exception) {
                        ReceiptImageUtils.deleteFileQuietly(outputFile.getAbsolutePath());
                        runOnUiThread(() -> {
                            isCapturing = false;
                            showError(R.string.scanner_capture_failed);
                        });
                    }
                }
        );
    }

    private void launchPhotoPicker() {
        photoPickerLauncher.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()
        );
    }

    private void onGalleryImagePicked(@Nullable Uri uri) {
        if (uri == null) {
            return;
        }
        ioExecutor.execute(() -> {
            File copiedFile = ReceiptImageUtils.copyUriToInternalStorage(this, uri);
            runOnUiThread(() -> {
                if (copiedFile == null) {
                    showError(R.string.scanner_image_load_failed);
                    return;
                }
                replaceCurrentImagePath(copiedFile.getAbsolutePath());
                loadAndShowCapturedPreview(copiedFile.getAbsolutePath());
            });
        });
    }

    private void loadAndShowCapturedPreview(@NonNull String filePath) {
        ioExecutor.execute(() -> {
            int maxDim = Math.max(getResources().getDisplayMetrics().heightPixels, 1280);
            Bitmap previewBitmap = ReceiptImageUtils.decodeSampledOrientedBitmap(
                    filePath,
                    maxDim,
                    maxDim
            );
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    if (previewBitmap != null) {
                        previewBitmap.recycle();
                    }
                    return;
                }
                if (previewBitmap == null) {
                    showError(R.string.scanner_image_load_failed);
                    return;
                }
                isShowingPreview = true;
                binding.ivCapturedReceipt.setImageBitmap(previewBitmap);
                binding.layoutCameraPreview.setVisibility(View.GONE);
                binding.layoutCapturedPreview.setVisibility(View.VISIBLE);
            });
        });
    }

    private void returnToCameraPreview() {
        isShowingPreview = false;
        binding.ivCapturedReceipt.setImageBitmap(null);
        replaceCurrentImagePath(null);
        binding.layoutCapturedPreview.setVisibility(View.GONE);
        binding.layoutCameraPreview.setVisibility(View.VISIBLE);
        if (cameraProvider == null) {
            checkCameraPermissionAndStart();
        }
    }

    private void completeWithReceiptImage() {
        if (currentImagePath == null) {
            return;
        }
        isCompletedWithResult = true;
        Intent result = new Intent();
        result.putExtra(EXTRA_RECEIPT_IMAGE_PATH, currentImagePath);
        setResult(RESULT_OK, result);
        finish();
    }

    private void replaceCurrentImagePath(@Nullable String newPath) {
        if (currentImagePath != null && !currentImagePath.equals(newPath)) {
            ReceiptImageUtils.deleteFileQuietly(currentImagePath);
        }
        currentImagePath = newPath;
    }

    private void showError(int messageRes) {
        Snackbar.make(binding.scannerRoot, messageRes, Snackbar.LENGTH_SHORT).show();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (isFlashEnabled && camera != null) {
            isFlashEnabled = false;
            camera.getCameraControl().enableTorch(false);
            updateFlashUi();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (cameraProvider != null) {
            cameraProvider.unbindAll();
        }
        if (!isCompletedWithResult && isFinishing()) {
            ReceiptImageUtils.deleteFileQuietly(currentImagePath);
        }
        if (ioExecutor != null) {
            ioExecutor.shutdown();
        }
        binding = null;
    }
}
