package com.pln.backend.repository;

import com.pln.backend.domain.PieceJustificative;
import com.pln.backend.domain.StatutPiece;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PieceJustificativeRepository extends JpaRepository<PieceJustificative, UUID> {
    List<PieceJustificative> findByDossierId(UUID dossierId);

    List<PieceJustificative> findByDossierIdAndTypePieceOrderByVersionDesc(UUID dossierId, String typePiece);

    Optional<PieceJustificative> findFirstByDossierIdAndTypePieceOrderByVersionDesc(
            UUID dossierId, String typePiece);

    boolean existsByDossierIdAndTypePiece(UUID dossierId, String typePiece);

    boolean existsByDossierIdAndStatutIn(UUID dossierId, Collection<StatutPiece> statuts);
}
