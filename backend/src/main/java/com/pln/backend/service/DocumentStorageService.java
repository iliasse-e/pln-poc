package com.pln.backend.service;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

public interface DocumentStorageService {
    StoredDocument store(UUID dossierId, UUID pieceId, int version, InputStream content) throws IOException;

    InputStream open(String storageKey) throws IOException;

    record StoredDocument(String storageKey, String sha256) {
    }
}
