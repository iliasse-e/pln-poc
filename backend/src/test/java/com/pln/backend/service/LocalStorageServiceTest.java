package com.pln.backend.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.pln.backend.config.StorageProperties;
import java.io.ByteArrayInputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalStorageServiceTest {
    @TempDir
    Path basePath;

    @Test
    void storesSha256AndDoesNotDeleteAnExistingVersionOnCollision() throws Exception {
        LocalStorageService storage = new LocalStorageService(new StorageProperties(basePath));
        UUID dossierId = UUID.randomUUID();
        UUID pieceId = UUID.randomUUID();
        byte[] original = "original".getBytes(StandardCharsets.UTF_8);
        byte[] replacement = "replacement".getBytes(StandardCharsets.UTF_8);

        DocumentStorageService.StoredDocument stored = storage.store(
                dossierId, pieceId, 1, new ByteArrayInputStream(original));

        String expectedHash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(original));
        assertEquals(expectedHash, stored.sha256());
        assertThrows(FileAlreadyExistsException.class, () -> storage.store(
                dossierId, pieceId, 1, new ByteArrayInputStream(replacement)));
        try (var input = storage.open(stored.storageKey())) {
            assertArrayEquals(original, input.readAllBytes());
        }
    }

    @Test
    void rejectsStorageKeysOutsideTheConfiguredDirectory() {
        LocalStorageService storage = new LocalStorageService(new StorageProperties(basePath));

        assertThrows(IllegalArgumentException.class, () -> storage.open("../outside.txt"));
    }
}
