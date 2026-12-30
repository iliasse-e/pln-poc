package com.pln.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pln.backend.config.DossierProperties;
import com.pln.backend.domain.Dossier;
import com.pln.backend.domain.PieceJustificative;
import com.pln.backend.domain.StatutDossier;
import com.pln.backend.domain.StatutPiece;
import com.pln.backend.repository.DossierRepository;
import com.pln.backend.repository.PieceJustificativeRepository;
import com.pln.backend.web.exception.PiecesIncompletesException;
import com.pln.backend.web.exception.SeparationDesTachesException;
import com.pln.backend.web.exception.TransitionInterditeException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DossierServiceTest {
    @Mock
    private DossierRepository dossierRepository;
    @Mock
    private PieceJustificativeRepository pieceRepository;
    @Mock
    private AuditService auditService;
    private DossierService dossierService;

    @BeforeEach
    void setUp() {
        dossierService = new DossierService(dossierRepository, pieceRepository, auditService,
                new DossierProperties(List.of("IDENTITE")), new ObjectMapper());
    }

    @Test
    void submitRejectsDossierWithoutMandatoryPiece() {
        UUID dossierId = UUID.randomUUID();
        Dossier dossier = dossier(dossierId, StatutDossier.BROUILLON, "guichet1");
        when(dossierRepository.findById(dossierId)).thenReturn(Optional.of(dossier));
        when(pieceRepository.findFirstByDossierIdAndTypePieceOrderByVersionDesc(dossierId, "IDENTITE"))
                .thenReturn(Optional.empty());

        assertThrows(PiecesIncompletesException.class,
                () -> dossierService.submit(dossierId, "guichet1", "GUICHETIER"));
        assertEquals(StatutDossier.BROUILLON, dossier.getStatut());
        verifyNoInteractions(auditService);
    }

    @Test
    void validationRequiresANotaryDifferentFromTheCreator() {
        UUID dossierId = UUID.randomUUID();
        Dossier dossier = dossier(dossierId, StatutDossier.EN_CONTROLE, "notaire1");
        PieceJustificative validPiece = new PieceJustificative(UUID.randomUUID(), dossierId,
                "IDENTITE", 1, "id.pdf", "application/pdf", 10, "hash", "key",
                StatutPiece.VALIDE, Instant.now());
        when(dossierRepository.findById(dossierId)).thenReturn(Optional.of(dossier));
        when(pieceRepository.findFirstByDossierIdAndTypePieceOrderByVersionDesc(dossierId, "IDENTITE"))
                .thenReturn(Optional.of(validPiece));

        assertThrows(SeparationDesTachesException.class,
                () -> dossierService.validate(dossierId, "notaire1", "NOTAIRE"));
        assertEquals(StatutDossier.EN_CONTROLE, dossier.getStatut());
        verifyNoInteractions(auditService);
    }

    @Test
    void submitRejectsAnInvalidStateTransition() {
        UUID dossierId = UUID.randomUUID();
        Dossier dossier = dossier(dossierId, StatutDossier.EN_CONTROLE, "guichet1");
        when(dossierRepository.findById(dossierId)).thenReturn(Optional.of(dossier));

        assertThrows(TransitionInterditeException.class,
                () -> dossierService.submit(dossierId, "guichet1", "GUICHETIER"));
        verify(pieceRepository, never())
                .findFirstByDossierIdAndTypePieceOrderByVersionDesc(dossierId, "IDENTITE");
    }

    private Dossier dossier(UUID id, StatutDossier status, String creator) {
        return new Dossier(id, "PLN-TEST", status, creator, Instant.now());
    }
}
