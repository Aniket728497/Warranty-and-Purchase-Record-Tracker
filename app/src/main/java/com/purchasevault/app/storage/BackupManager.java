package com.purchasevault.app.storage;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.purchasevault.app.database.entities.PurchaseEntity;
import com.purchasevault.app.notifications.ReminderScheduler;
import com.purchasevault.app.preferences.AppPreferences;
import com.purchasevault.app.repositories.PurchaseRepository;
import com.purchasevault.app.utils.ReceiptImageUtils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Exports and restores PurchaseVault records (active & archived), attachments,
 * and application preferences as a versioned ZIP archive via Storage Access Framework.
 */
public final class BackupManager {

    private static final int BACKUP_VERSION = 2;
    private static final int MIN_SUPPORTED_VERSION = 1;
    private static final int MAX_MANIFEST_BYTES = 10 * 1024 * 1024;
    private static final String MANIFEST_ENTRY = "manifest.json";
    private static final String ATTACHMENTS_PREFIX = "attachments/";

    private BackupManager() {
    }

    public static class RestoredPreferences {
        public final boolean hasPreferences;
        public final boolean notificationsEnabled;
        public final int returnReminderDays;
        public final int warrantyReminderDays;
        public final int themeMode;

        public RestoredPreferences(
                boolean hasPreferences,
                boolean notificationsEnabled,
                int returnReminderDays,
                int warrantyReminderDays,
                int themeMode
        ) {
            this.hasPreferences = hasPreferences;
            this.notificationsEnabled = notificationsEnabled;
            this.returnReminderDays = returnReminderDays;
            this.warrantyReminderDays = warrantyReminderDays;
            this.themeMode = themeMode;
        }
    }

    public static class StagedBackup {
        public final List<PurchaseEntity> entities;
        public final Map<String, String> entryToStagedPath;
        public final RestoredPreferences preferences;
        public final File stagingDir;

        StagedBackup(
                @NonNull List<PurchaseEntity> entities,
                @NonNull Map<String, String> entryToStagedPath,
                @NonNull RestoredPreferences preferences,
                @NonNull File stagingDir
        ) {
            this.entities = entities;
            this.entryToStagedPath = entryToStagedPath;
            this.preferences = preferences;
            this.stagingDir = stagingDir;
        }

        public int getPurchaseCount() {
            return entities.size();
        }

        public void cleanup() {
            deleteDirectoryRecursively(stagingDir);
        }
    }

    public static boolean exportBackup(
            @NonNull Context context,
            @NonNull Uri destinationUri
    ) {
        Context appContext = context.getApplicationContext();
        PurchaseRepository repository = PurchaseRepository.getInstance(appContext);
        List<PurchaseEntity> purchases = repository.getAllEntitiesSync();
        AppPreferences prefs = new AppPreferences(appContext);

        ContentResolver resolver = appContext.getContentResolver();
        try (OutputStream os = resolver.openOutputStream(destinationUri);
             ZipOutputStream zos = os != null ? new ZipOutputStream(os) : null) {
            if (zos == null) {
                return false;
            }

            JSONArray array = new JSONArray();
            Map<String, String> exportedFiles = new HashMap<>();

            for (PurchaseEntity p : purchases) {
                JSONObject obj = new JSONObject();
                obj.put("id", p.id);
                obj.put("productName", p.productName);
                obj.put("category", p.category);
                obj.put("seller", p.seller);
                obj.put("purchaseDate", p.purchaseDate);
                obj.put("purchasePrice", p.purchasePrice);
                obj.put("invoiceNumber", p.invoiceNumber);
                obj.put("notes", p.notes);
                obj.put("hasWarranty", p.hasWarranty);
                obj.put("warrantyProvider", p.warrantyProvider);
                obj.put("warrantyDuration", p.warrantyDuration);
                obj.put("warrantyStartDate", p.warrantyStartDate);
                obj.put("warrantyExpirationDate", p.warrantyExpirationDate);
                obj.put("hasReturn", p.hasReturn);
                obj.put("returnCompleted", p.returnCompleted);
                obj.put("returnPeriod", p.returnPeriod);
                obj.put("returnStartDate", p.returnStartDate);
                obj.put("returnDeadline", p.returnDeadline);
                obj.put("isArchived", p.isArchived);
                obj.put("checklistJson", p.checklistJson);
                obj.put("createdAt", p.createdAt);
                obj.put("updatedAt", p.updatedAt);

                String receiptEntry = addAttachmentToZip(zos, p.receiptImagePath, exportedFiles);
                String productEntry = addAttachmentToZip(zos, p.productImagePath, exportedFiles);
                obj.put("receiptEntry", receiptEntry != null ? receiptEntry : "");
                obj.put("productEntry", productEntry != null ? productEntry : "");

                array.put(obj);
            }

            JSONObject prefsJson = new JSONObject();
            prefsJson.put("notificationsEnabled", prefs.isNotificationsEnabled());
            prefsJson.put("returnReminderDays", prefs.getReturnReminderDays());
            prefsJson.put("warrantyReminderDays", prefs.getWarrantyReminderDays());
            prefsJson.put("themeMode", prefs.getThemeMode());

            JSONObject root = new JSONObject();
            root.put("version", BACKUP_VERSION);
            root.put("createdAt", System.currentTimeMillis());
            root.put("preferences", prefsJson);
            root.put("purchases", array);

            zos.putNextEntry(new ZipEntry(MANIFEST_ENTRY));
            zos.write(root.toString().getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
            zos.finish();
            return true;
        } catch (IOException | JSONException | SecurityException e) {
            return false;
        }
    }

    @Nullable
    public static StagedBackup validateAndStageBackup(
            @NonNull Context context,
            @NonNull Uri sourceUri
    ) {
        Context appContext = context.getApplicationContext();
        File stagingDir = new File(appContext.getCacheDir(), "backup_staging_" + System.currentTimeMillis());
        if (!stagingDir.mkdirs()) {
            return null;
        }

        String manifestJson = null;
        Map<String, String> entryToStagedPath = new HashMap<>();

        try (InputStream is = appContext.getContentResolver().openInputStream(sourceUri);
             ZipInputStream zis = is != null ? new ZipInputStream(is) : null) {
            if (zis == null) {
                deleteDirectoryRecursively(stagingDir);
                return null;
            }

            String stagingCanonical = stagingDir.getCanonicalPath();
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    zis.closeEntry();
                    continue;
                }

                String name = entry.getName();
                if (isUnsafeZipEntryName(name)) {
                    deleteDirectoryRecursively(stagingDir);
                    return null;
                }

                if (MANIFEST_ENTRY.equals(name)) {
                    manifestJson = readBoundedString(zis, MAX_MANIFEST_BYTES);
                    if (manifestJson == null) {
                        deleteDirectoryRecursively(stagingDir);
                        return null;
                    }
                } else if (name.startsWith(ATTACHMENTS_PREFIX)) {
                    String safeFileName = new File(name).getName();
                    if (safeFileName.isEmpty() || safeFileName.contains("..")) {
                        deleteDirectoryRecursively(stagingDir);
                        return null;
                    }
                    File destFile = new File(stagingDir, safeFileName);
                    if (!destFile.getCanonicalPath().startsWith(stagingCanonical + File.separator)) {
                        deleteDirectoryRecursively(stagingDir);
                        return null;
                    }
                    streamToFile(zis, destFile);
                    entryToStagedPath.put(name, destFile.getAbsolutePath());
                }
                zis.closeEntry();
            }
        } catch (IOException | SecurityException e) {
            deleteDirectoryRecursively(stagingDir);
            return null;
        }

        if (manifestJson == null || manifestJson.trim().isEmpty()) {
            deleteDirectoryRecursively(stagingDir);
            return null;
        }

        try {
            JSONObject root = new JSONObject(manifestJson);
            int version = root.optInt("version", -1);
            if (version < MIN_SUPPORTED_VERSION || version > BACKUP_VERSION || !root.has("purchases")) {
                deleteDirectoryRecursively(stagingDir);
                return null;
            }

            RestoredPreferences restoredPrefs = parsePreferences(root.optJSONObject("preferences"));
            JSONArray array = root.getJSONArray("purchases");
            List<PurchaseEntity> entities = new ArrayList<>();
            long now = System.currentTimeMillis();

            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                PurchaseEntity entity = new PurchaseEntity();
                String id = obj.optString("id", "").trim();
                entity.id = id.isEmpty() ? UUID.randomUUID().toString() : id;
                entity.productName = obj.optString("productName", "");
                entity.category = obj.optString("category", "Electronics");
                entity.seller = obj.optString("seller", "");
                entity.purchaseDate = obj.optString("purchaseDate", "");
                entity.purchasePrice = obj.optString("purchasePrice", "");
                entity.invoiceNumber = obj.optString("invoiceNumber", "");
                entity.notes = obj.optString("notes", "");
                entity.hasWarranty = obj.optBoolean("hasWarranty", false);
                entity.warrantyProvider = obj.optString("warrantyProvider", "");
                entity.warrantyDuration = obj.optString("warrantyDuration", "12 months (1 year)");
                entity.warrantyStartDate = obj.optString("warrantyStartDate", "");
                entity.warrantyExpirationDate = obj.optString("warrantyExpirationDate", "");
                entity.hasReturn = obj.optBoolean("hasReturn", false);
                entity.returnCompleted = obj.optBoolean("returnCompleted", false);
                entity.returnPeriod = obj.optString("returnPeriod", "30 days");
                entity.returnStartDate = obj.optString("returnStartDate", "");
                entity.returnDeadline = obj.optString("returnDeadline", "");
                entity.isArchived = obj.optBoolean("isArchived", false);
                entity.checklistJson = obj.optString("checklistJson", "");
                entity.createdAt = obj.optLong("createdAt", now);
                entity.updatedAt = obj.optLong("updatedAt", now);

                // Temporarily store ZIP entry keys in paths; commitStagedBackup resolves them
                String receiptEntry = obj.optString("receiptEntry", "");
                entity.receiptImagePath = entryToStagedPath.containsKey(receiptEntry) ? receiptEntry : null;
                String productEntry = obj.optString("productEntry", "");
                entity.productImagePath = entryToStagedPath.containsKey(productEntry) ? productEntry : null;

                entities.add(entity);
            }

            return new StagedBackup(entities, entryToStagedPath, restoredPrefs, stagingDir);
        } catch (JSONException e) {
            deleteDirectoryRecursively(stagingDir);
            return null;
        }
    }

    public static boolean commitStagedBackup(
            @NonNull Context context,
            @NonNull StagedBackup staged
    ) {
        Context appContext = context.getApplicationContext();
        File receiptsDir = new File(appContext.getFilesDir(), "receipts");
        if (!receiptsDir.exists() && !receiptsDir.mkdirs()) {
            staged.cleanup();
            return false;
        }

        List<String> newlyCreatedFiles = new ArrayList<>();
        Map<String, String> entryToFinalPath = new HashMap<>();

        try {
            for (Map.Entry<String, String> entry : staged.entryToStagedPath.entrySet()) {
                File stagedFile = new File(entry.getValue());
                if (!stagedFile.exists()) {
                    continue;
                }
                File destFile = new File(
                        receiptsDir,
                        "restored_" + System.currentTimeMillis() + "_" + stagedFile.getName()
                );
                try (FileInputStream fis = new FileInputStream(stagedFile)) {
                    streamToFile(fis, destFile);
                }
                newlyCreatedFiles.add(destFile.getAbsolutePath());
                entryToFinalPath.put(entry.getKey(), destFile.getAbsolutePath());
            }

            for (PurchaseEntity entity : staged.entities) {
                if (entity.receiptImagePath != null) {
                    entity.receiptImagePath = entryToFinalPath.get(entity.receiptImagePath);
                }
                if (entity.productImagePath != null) {
                    entity.productImagePath = entryToFinalPath.get(entity.productImagePath);
                }
            }

            List<String> previousAttachments =
                    PurchaseRepository.getInstance(appContext).replaceAllAtomicallySync(staged.entities);

            // Clean up old attachments that are no longer referenced
            Set<String> newPaths = new HashSet<>(entryToFinalPath.values());
            for (String oldPath : previousAttachments) {
                if (!newPaths.contains(oldPath)) {
                    ReceiptImageUtils.deleteFileQuietly(oldPath);
                }
            }

            if (staged.preferences.hasPreferences) {
                AppPreferences prefs = new AppPreferences(appContext);
                prefs.setNotificationsEnabled(staged.preferences.notificationsEnabled);
                prefs.setReturnReminderDays(staged.preferences.returnReminderDays);
                prefs.setWarrantyReminderDays(staged.preferences.warrantyReminderDays);
                prefs.setThemeMode(staged.preferences.themeMode);
            }

            ReminderScheduler.syncSchedule(appContext);
            staged.cleanup();
            return true;
        } catch (Exception e) {
            for (String createdPath : newlyCreatedFiles) {
                ReceiptImageUtils.deleteFileQuietly(createdPath);
            }
            staged.cleanup();
            return false;
        }
    }

    @NonNull
    private static RestoredPreferences parsePreferences(@Nullable JSONObject prefsJson) {
        if (prefsJson == null) {
            return new RestoredPreferences(false, true, 3, 14, AppPreferences.THEME_DARK);
        }
        return new RestoredPreferences(
                true,
                prefsJson.optBoolean("notificationsEnabled", true),
                prefsJson.optInt("returnReminderDays", 3),
                prefsJson.optInt("warrantyReminderDays", 14),
                prefsJson.optInt("themeMode", AppPreferences.THEME_DARK)
        );
    }

    private static boolean isUnsafeZipEntryName(@Nullable String name) {
        if (name == null || name.isEmpty()) {
            return true;
        }
        return name.contains("..") || name.startsWith("/") || name.startsWith("\\");
    }

    @Nullable
    private static String addAttachmentToZip(
            @NonNull ZipOutputStream zos,
            @Nullable String filePath,
            @NonNull Map<String, String> exportedFiles
    ) throws IOException {
        if (filePath == null || filePath.isEmpty()) {
            return null;
        }
        if (exportedFiles.containsKey(filePath)) {
            return exportedFiles.get(filePath);
        }
        File file = new File(filePath);
        if (!file.exists() || !file.isFile()) {
            return null;
        }
        String entryName = ATTACHMENTS_PREFIX + file.getName();
        zos.putNextEntry(new ZipEntry(entryName));
        try (FileInputStream fis = new FileInputStream(file)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = fis.read(buffer)) != -1) {
                zos.write(buffer, 0, read);
            }
        }
        zos.closeEntry();
        exportedFiles.put(filePath, entryName);
        return entryName;
    }

    @Nullable
    private static String readBoundedString(@NonNull InputStream is, int maxBytes) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = is.read(buffer)) != -1) {
            total += read;
            if (total > maxBytes) {
                return null;
            }
            baos.write(buffer, 0, read);
        }
        return new String(baos.toByteArray(), StandardCharsets.UTF_8);
    }

    private static void streamToFile(@NonNull InputStream is, @NonNull File dest) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(dest)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = is.read(buffer)) != -1) {
                fos.write(buffer, 0, read);
            }
            fos.flush();
        }
    }

    private static void deleteDirectoryRecursively(@Nullable File dir) {
        if (dir == null || !dir.exists()) {
            return;
        }
        File[] children = dir.listFiles();
        if (children != null) {
            for (File child : children) {
                if (child.isDirectory()) {
                    deleteDirectoryRecursively(child);
                } else {
                    //noinspection ResultOfMethodCallIgnored
                    child.delete();
                }
            }
        }
        //noinspection ResultOfMethodCallIgnored
        dir.delete();
    }
}
