package com.pln.backend.web.dto;

import com.pln.backend.domain.Dossier;
import com.pln.backend.domain.StatutDossier;
import java.time.Instant;
import java.util.UUID;

public record DossierResponse(UUID id, String reference, StatutDossier statut, String createdBy,
        Instant createdAt, String validatedBy, Instant validatedAt) {
    public static DossierResponse from(Dossier dossier) {
        return new DossierResponse(dossier.getId(), dossier.getReference(), dossier.getStatut(),
                dossier.getCreatedBy(), dossier.getCreatedAt(), dossier.getValidatedBy(), dossier.getValidatedAt());
    }
}
