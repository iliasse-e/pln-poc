package com.pln.backend.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pln.backend.domain.ControlePiece;
import com.pln.backend.domain.DecisionControle;
import com.pln.backend.domain.Dossier;
import com.pln.backend.domain.PieceJustificative;
import com.pln.backend.domain.StatutDossier;
import com.pln.backend.domain.StatutPiece;
import com.pln.backend.repository.ControlePieceRepository;
import com.pln.backend.repository.PieceJustificativeRepository;
import com.pln.backend.web.exception.BadRequestException;
import com.pln.backend.web.exception.ResourceNotFoundException;
import com.pln.backend.web.exception.TransitionInterditeException;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.http.MediaType;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.web.multipart.MultipartFile;

@Service
public class PieceService {
    private final DossierService dossierService;
    private final PieceJustificativeRepository pieceRepository;
    private final ControlePieceRepository controleRepository;
    private final DocumentStorageService storageService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public PieceService(DossierService dossierService, PieceJustificativeRepository pieceRepository,
            ControlePieceRepository controleRepository, DocumentStorageService storageService,
            AuditService auditService, ObjectMapper objectMapper) {
        this.dossierService = dossierService;
        this.pieceRepository = pieceRepository;
        this.controleRepository = controleRepository;
        this.storageService = storageService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public PieceJustificative uploadFirstVersion(UUID dossierId, String typePiece, MultipartFile file,
            String actor, String role) {
        Dossier dossier = dossierService.getDossier(dossierId);
        requireStatus(dossier, StatutDossier.BROUILLON);
        String normalizedType = normalizeType(typePiece);
        if (pieceRepository.existsByDossierIdAndTypePiece(dossierId, normalizedType)) {
            throw new BadRequestException("La première version de cette pièce existe déjà");
        }
        return storeVersion(dossier, normalizedType, 1, file, actor, role);
    }

    @Transactional
    public PieceJustificative uploadNextVersion(UUID previousPieceId, MultipartFile file, String actor, String role) {
        PieceJustificative previousPiece = getPiece(previousPieceId);
        Dossier dossier = dossierService.getDossier(previousPiece.getDossierId());
        requireStatus(dossier, StatutDossier.BROUILLON, StatutDossier.COMPLEMENT_REQUIS);
        int nextVersion = pieceRepository
                .findFirstByDossierIdAndTypePieceOrderByVersionDesc(dossier.getId(), previousPiece.getTypePiece())
                .orElseThrow(() -> new ResourceNotFoundException("Pièce introuvable : " + previousPieceId))
                .getVersion() + 1;
        return storeVersion(dossier, previousPiece.getTypePiece(), nextVersion, file, actor, role);
    }

    @Transactional
    public ControlePiece verify(UUID pieceId, DecisionControle decision, String motif, String actor, String role) {
        if (decision == null) {
            throw new BadRequestException("La décision de contrôle est obligatoire");
        }
        if ((decision == DecisionControle.REJETE || decision == DecisionControle.A_CORRIGER)
                && !StringUtils.hasText(motif)) {
            throw new BadRequestException("Un motif est obligatoire pour rejeter ou demander une correction");
        }
        PieceJustificative piece = getPiece(pieceId);
        Dossier dossier = dossierService.getDossier(piece.getDossierId());
        requireStatus(dossier, StatutDossier.NUMERISE, StatutDossier.EN_CONTROLE,
                StatutDossier.COMPLEMENT_REQUIS);

        Instant now = Instant.now();
        String cleanMotif = StringUtils.hasText(motif) ? motif.trim() : null;
        ControlePiece controle = controleRepository.save(new ControlePiece(UUID.randomUUID(), pieceId,
                decision, cleanMotif, actor, now));
        piece.setStatut(decision == DecisionControle.VALIDE ? StatutPiece.VALIDE : StatutPiece.REJETE);
        if (dossier.getStatut() == StatutDossier.NUMERISE
                || dossier.getStatut() == StatutDossier.COMPLEMENT_REQUIS) {
            dossier.setStatut(StatutDossier.EN_CONTROLE);
        }
        auditService.append("PIECE", pieceId, "PIECE_CONTROLEE_" + decision.name(), actor, role, null);
        return controle;
    }

    @Transactional
    public DocumentDownload openForDownload(UUID dossierId, UUID pieceId, String actor, String role) {
        PieceJustificative piece = getPiece(pieceId);
        if (!piece.getDossierId().equals(dossierId)) {
            throw new ResourceNotFoundException("Pièce introuvable dans ce dossier : " + pieceId);
        }
        try {
            InputStream content = storageService.open(piece.getStorageKey());
            auditService.append("PIECE", pieceId, "PIECE_TELECHARGEE", actor, role, null);
            return new DocumentDownload(content, piece.getNomFichier(), piece.getMimeType());
        } catch (IOException exception) {
            throw new StorageException("Impossible de lire le document " + pieceId, exception);
        }
    }

    public PieceJustificative getPiece(UUID pieceId) {
        return pieceRepository.findById(pieceId)
                .orElseThrow(() -> new ResourceNotFoundException("Pièce introuvable : " + pieceId));
    }

    private PieceJustificative storeVersion(Dossier dossier, String typePiece, int version, MultipartFile file,
            String actor, String role) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Le fichier est obligatoire et ne peut pas être vide");
        }
        String filename = safeFilename(file.getOriginalFilename());
        String mimeType = StringUtils.hasText(file.getContentType())
                ? file.getContentType()
                : "application/octet-stream";
        if (mimeType.length() > 100) {
            throw new BadRequestException("Le type MIME du fichier est trop long");
        }
        try {
            MediaType.parseMediaType(mimeType);
        } catch (InvalidMediaTypeException exception) {
            throw new BadRequestException("Le type MIME du fichier est invalide");
        }

        UUID pieceId = UUID.randomUUID();
        DocumentStorageService.StoredDocument stored;
        try (InputStream content = file.getInputStream()) {
            stored = storageService.store(dossier.getId(), pieceId, version, content);
        } catch (IOException exception) {
            throw new StorageException("Impossible d'enregistrer le document " + filename, exception);
        }
        PieceJustificative piece = pieceRepository.save(new PieceJustificative(pieceId, dossier.getId(),
                typePiece, version, filename, mimeType, file.getSize(), stored.sha256(), stored.storageKey(),
                StatutPiece.EN_ATTENTE, Instant.now()));
        auditService.append("PIECE", pieceId, "PIECE_VERSION_" + version + "_AJOUTEE", actor, role,
                uploadPayload(dossier.getId(), typePiece));
        return piece;
    }

    private String uploadPayload(UUID dossierId, String typePiece) {
        try {
            return objectMapper.writeValueAsString(Map.of("dossierId", dossierId, "typePiece", typePiece));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Impossible de sérialiser les métadonnées de la pièce", exception);
        }
    }

    private String normalizeType(String typePiece) {
        if (!StringUtils.hasText(typePiece)) {
            throw new BadRequestException("Le type de pièce est obligatoire");
        }
        String normalized = typePiece.trim().toUpperCase(Locale.ROOT);
        if (normalized.length() > 64) {
            throw new BadRequestException("Le type de pièce ne peut pas dépasser 64 caractères");
        }
        return normalized;
    }

    private String safeFilename(String originalFilename) {
        if (!StringUtils.hasText(originalFilename)) {
            throw new BadRequestException("Le nom du fichier est obligatoire");
        }
        String filename = originalFilename.replace('\\', '/');
        filename = filename.substring(filename.lastIndexOf('/') + 1).trim();
        if (filename.isEmpty() || filename.length() > 255 || filename.chars().anyMatch(Character::isISOControl)) {
            throw new BadRequestException("Le nom du fichier est invalide");
        }
        return filename;
    }

    private void requireStatus(Dossier dossier, StatutDossier... allowedStatuses) {
        for (StatutDossier status : allowedStatuses) {
            if (dossier.getStatut() == status) {
                return;
            }
        }
        throw new TransitionInterditeException(
                "Opération interdite pour le dossier au statut " + dossier.getStatut());
    }
}
