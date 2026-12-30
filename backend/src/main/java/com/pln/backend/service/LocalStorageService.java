package com.pln.backend.service;

import com.pln.backend.config.StorageProperties;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class LocalStorageService implements DocumentStorageService {
    private final Path basePath;

    public LocalStorageService(StorageProperties properties) {
        this.basePath = properties.basePath().toAbsolutePath().normalize();
    }

    @Override
    public StoredDocument store(UUID dossierId, UUID pieceId, int version, InputStream content) throws IOException {
        String storageKey = dossierId + "/" + pieceId + "-v" + version;
        Path target = resolve(storageKey);
        Files.createDirectories(target.getParent());

        MessageDigest digest = sha256Digest();
        boolean created = false;
        try {
            OutputStream output = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.WRITE);
            created = true;
            try (DigestOutputStream digestOutput = new DigestOutputStream(output, digest)) {
                content.transferTo(digestOutput);
            }
        } catch (IOException exception) {
            if (created) {
                try {
                    Files.deleteIfExists(target);
                } catch (IOException cleanupException) {
                    exception.addSuppressed(cleanupException);
                }
            }
            throw exception;
        }
        return new StoredDocument(storageKey, HexFormat.of().formatHex(digest.digest()));
    }

    @Override
    public InputStream open(String storageKey) throws IOException {
        return Files.newInputStream(resolve(storageKey), StandardOpenOption.READ);
    }

    private Path resolve(String storageKey) {
        try {
            Path resolved = basePath.resolve(Path.of(storageKey)).normalize();
            if (!resolved.startsWith(basePath)) {
                throw new IllegalArgumentException("Clé de stockage hors du répertoire autorisé");
            }
            return resolved;
        } catch (InvalidPathException exception) {
            throw new IllegalArgumentException("Clé de stockage invalide", exception);
        }
    }

    private MessageDigest sha256Digest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 n'est pas disponible", exception);
        }
    }
}
