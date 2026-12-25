package com.civicfix.service;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for FileStorageService validation rules.
 * This test uses the REAL service (not a mock) because the point is to
 * verify actual file validation — it writes into ./uploads which is
 * git-ignored, and cleans up after itself.
 */
class FileStorageServiceTest {

    private final FileStorageService service = new FileStorageService();

    // A real PNG signature: 89 50 4E 47 0D 0A 1A 0A + padding to 12+ bytes
    private static final byte[] PNG_BYTES = new byte[] {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52
    };

    private MockMultipartFile file(String name, String filename, byte[] bytes) {
        return new MockMultipartFile(name, filename, "application/octet-stream", bytes);
    }

    @Test
    void rejectsDisallowedExtension() {
        MockMultipartFile exe = file("image", "virus.exe", PNG_BYTES);
        assertThrows(IllegalArgumentException.class, () -> service.save(exe));
    }

    @Test
    void rejectsFakeImageContent() {
        // Named .jpg but contains plain text — signature check must catch it.
        MockMultipartFile fake = file("image", "fake.jpg", "this is not an image".getBytes());
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.save(fake));
        assertTrue(ex.getMessage().contains("signature"));
    }

    @Test
    void rejectsEmptyFile() {
        MockMultipartFile empty = file("image", "empty.jpg", new byte[0]);
        assertThrows(IllegalArgumentException.class, () -> service.save(empty));
    }

    @Test
    void acceptsValidPngAndStoresWithUuidName() throws Exception {
        MockMultipartFile png = file("image", "photo.png", PNG_BYTES);
        String stored = service.save(png);

        try {
            // Stored name must be a UUID + extension, NOT the original name.
            assertNotEquals("photo.png", stored);
            assertTrue(stored.endsWith(".png"));
            assertFalse(stored.contains("photo"));
            // File must actually exist on disk.
            assertTrue(Files.exists(Paths.get("uploads").resolve(stored)));
        } finally {
            Files.deleteIfExists(Paths.get("uploads").resolve(stored)); // cleanup
        }
    }

    @Test
    void resolveBlocksPathTraversal() {
        assertThrows(IllegalArgumentException.class, () -> service.resolve("../secret.txt"));
        assertThrows(IllegalArgumentException.class, () -> service.resolve("a/b.jpg"));
        assertDoesNotThrow(() -> service.resolve("abc-123.jpg"));
    }
}
