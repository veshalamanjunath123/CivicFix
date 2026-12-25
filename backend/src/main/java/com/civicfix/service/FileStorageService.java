package com.civicfix.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final long MAX_FILE_SIZE = 5L * 1024 * 1024; // 5 MB
    private static final Set<String> ALLOWED_EXTENSIONS =
            Set.of("jpg", "jpeg", "png", "gif", "webp");

    /** Magic-byte signatures for allowed image types. We verify the actual
     *  file content, not just the filename or the client-sent Content-Type. */
    private static boolean hasValidImageSignature(byte[] bytes) {
        if (bytes == null || bytes.length < 12) return false;
        // JPEG: FF D8 FF
        if ((bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF) return true;
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if ((bytes[0] & 0xFF) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47) return true;
        // GIF: "GIF8"
        if (bytes[0] == 'G' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == '8') return true;
        // WEBP: "RIFF" .... "WEBP"
        if (bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') return true;
        return false;
    }

    private final Path root = Paths.get("uploads");

    public FileStorageService() {
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new RuntimeException("Could not initialize folder for uploads!");
        }
    }

    /**
     * Stores an uploaded image and returns only the generated file name.
     * The original file name is never used on disk (prevents path traversal).
     * Validates extension AND the real file signature (magic bytes).
     */
    public String save(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File is empty");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("File size must not exceed 5MB");
        }

        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String extension = original.contains(".")
                ? original.substring(original.lastIndexOf('.') + 1).toLowerCase()
                : "";
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException("Only image files (jpg, png, gif, webp) are allowed");
        }

        try {
            byte[] content = file.getBytes();
            if (!hasValidImageSignature(content)) {
                throw new IllegalArgumentException(
                        "File content is not a valid image (signature check failed)");
            }

            String filename = UUID.randomUUID() + "." + extension;
            Files.write(this.root.resolve(filename), content);
            return filename;
        } catch (IOException e) {
            throw new RuntimeException("Could not store the file: " + e.getMessage());
        }
    }

    /**
     * IMPORTANT — transaction safety:
     * Files.write() above is NOT part of the database transaction. If the
     * surrounding @Transactional method later rolls back, the DB rows vanish
     * but the file would remain on disk as an orphan. Call this right after
     * save(): it registers a callback that deletes the file ONLY if the
     * transaction rolls back. On commit the file is kept.
     */
    public void deleteOnRollback(String storedFileName) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return; // not inside a transaction — nothing to clean up against
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    try {
                        Files.deleteIfExists(root.resolve(storedFileName));
                    } catch (IOException ignored) {
                        // best-effort cleanup; never mask the original exception
                    }
                }
            }
        });
    }

    /**
     * Resolves a stored file name to a Path inside the upload directory.
     * Rejects anything that could escape the directory (path traversal).
     */
    public Path resolve(String storedFileName) {
        if (storedFileName == null || storedFileName.contains("..") ||
                storedFileName.contains("/") || storedFileName.contains("\\")) {
            throw new IllegalArgumentException("Invalid file name");
        }
        return this.root.resolve(storedFileName);
    }
}
