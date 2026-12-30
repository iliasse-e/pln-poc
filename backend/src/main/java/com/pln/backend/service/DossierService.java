package com.pln.backend.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pln.backend.config.DossierProperties;
import com.pln.backend.domain.Dossier;
import com.pln.backend.domain.PieceJustificative;
import com.pln.backend.domain.StatutDossier;
import com.pln.backend.domain.StatutPiece;
import com.pln.backend.repository.DossierRepository;
import com.pln.backend.repository.PieceJustificativeRepository;
import com.pln.backend.web.exception.BadRequestException;
import com.pln.backend.web.exception.PiecesIncompletesException;
import com.pln.backend.web.exception.ResourceNotFoundException;
import com.pln.backend.web.exception.SeparationDesTachesException;
import com.pln.backend.web.exception.TransitionInterditeException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BinaryOperator;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DossierService {
    private final DossierRepository dossierRepository;
    private final PieceJustificativeRepository pieceRepository;
    private final AuditService auditService;
    private final DossierProperties dossierProperties;
    private final ObjectMapper objectMapper;

    public DossierService(DossierRepository dossierRepository, PieceJustificativeRepository pieceRepository,
            AuditService auditService, DossierProperties dossierProperties, ObjectMapper objectMapper) {
        this.dossierRepository = dossierRepository;
        this.pieceRepository = pieceRepository;
        this.auditService = auditService;
        this.dossierProperties = dossierProperties;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Dossier create(String reference, String actor, String role) {
        String dossierReference = reference == null || reference.isBlank()
                ? "PLN-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase()
                : reference.trim();
        if (dossierReference.length() > 64 || dossierRepository.existsByReference(dossierReference)) {
            throw new BadRequestException("La référence du dossier est invalide ou déjà utilisée");
        }
        Dossier dossier = dossierRepository.save(new Dossier(UUID.randomUUID(), dossierReference,
                StatutDossier.BROUILLON, actor, Instant.now()));
        auditService.append("DOSSIER", dossier.getId(), "DOSSIER_CREE", actor, role, null);
        return dossier;
    }

    @Transactional
    public Dossier submit(UUID dossierId, String actor, String role) {
        Dossier dossier = getDossier(dossierId);
        requireStatus(dossier, StatutDossier.BROUILLON, StatutDossier.COMPLEMENT_REQUIS);
        List<String> missing = missingRequiredTypes(dossierId, false);
        if (!missing.isEmpty()) {
            throw new PiecesIncompletesException(missing);
        }
        dossier.setStatut(StatutDossier.NUMERISE);
        auditService.append("DOSSIER", dossierId, "DOSSIER_SOUMIS", actor, role, null);
        return dossier;
    }

    @Transactional
    public Dossier requestComplement(UUID dossierId, String actor, String role) {
        Dossier dossier = getDossier(dossierId);
        requireStatus(dossier, StatutDossier.NUMERISE, StatutDossier.EN_CONTROLE);
        Map<String, PieceJustificative> latestPieces = pieceRepository.findByDossierId(dossierId).stream()
                .collect(Collectors.toMap(PieceJustificative::getTypePiece, piece -> piece,
                        BinaryOperator.maxBy((left, right) -> Integer.compare(
                                left.getVersion(), right.getVersion()))));
        boolean hasRejectedPiece = latestPieces.values().stream()
                .anyMatch(piece -> piece.getStatut() == StatutPiece.REJETE);
        if (!hasRejectedPiece) {
            throw new TransitionInterditeException(
                    "Une pièce rejetée ou à corriger est nécessaire pour demander un complément");
        }
        dossier.setStatut(StatutDossier.COMPLEMENT_REQUIS);
        auditService.append("DOSSIER", dossierId, "COMPLEMENT_DEMANDE", actor, role, null);
        return dossier;
    }

    @Transactional
    public Dossier validate(UUID dossierId, String actor, String role) {
        Dossier dossier = getDossier(dossierId);
        List<String> missing = missingRequiredTypes(dossierId, true);
        if (!missing.isEmpty()) {
            throw new PiecesIncompletesException(missing);
        }
        if (dossier.getCreatedBy().equals(actor)) {
            throw new SeparationDesTachesException(
                    "Le notaire validateur doit être différent du guichetier créateur");
        }
        requireStatus(dossier, StatutDossier.EN_CONTROLE);
        dossier.validate(actor, Instant.now());
        auditService.append("DOSSIER", dossierId, "DOSSIER_VALIDE", actor, role, null);
        return dossier;
    }

    @Transactional
    public Dossier reject(UUID dossierId, String motif, String actor, String role) {
        Dossier dossier = getDossier(dossierId);
        if (motif == null || motif.isBlank()) {
            throw new BadRequestException("Le motif de rejet est obligatoire");
        }
        requireStatus(dossier, StatutDossier.EN_CONTROLE);
        if (dossier.getCreatedBy().equals(actor)) {
            throw new SeparationDesTachesException(
                    "Le notaire ne peut pas rejeter un dossier qu'il a créé");
        }
        dossier.setStatut(StatutDossier.REJETE);
        auditService.append("DOSSIER", dossierId, "DOSSIER_REJETE", actor, role,
                rejectionPayload(motif.trim()));
        return dossier;
    }

    public Dossier getDossier(UUID dossierId) {
        return dossierRepository.findById(dossierId)
                .orElseThrow(() -> new ResourceNotFoundException("Dossier introuvable : " + dossierId));
    }

    private List<String> missingRequiredTypes(UUID dossierId, boolean requireValidated) {
        List<String> missing = new ArrayList<>();
        for (String type : dossierProperties.requiredPieceTypes()) {
            var latest = pieceRepository.findFirstByDossierIdAndTypePieceOrderByVersionDesc(dossierId, type);
            if (latest.isEmpty() || (requireValidated && latest.get().getStatut() != StatutPiece.VALIDE)) {
                missing.add(type);
            }
        }
        return missing;
    }

    private void requireStatus(Dossier dossier, StatutDossier... allowedStatuses) {
        for (StatutDossier status : allowedStatuses) {
            if (dossier.getStatut() == status) {
                return;
            }
        }
        throw new TransitionInterditeException(
                "Transition interdite depuis le statut " + dossier.getStatut());
    }

    private String rejectionPayload(String motif) {
        try {
            return objectMapper.writeValueAsString(Map.of("motif", motif));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Impossible de sérialiser le motif de rejet", exception);
        }
    }
}
