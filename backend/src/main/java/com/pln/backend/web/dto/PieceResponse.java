package com.pln.backend.web.dto;

import com.pln.backend.domain.PieceJustificative;
import com.pln.backend.domain.StatutPiece;
import java.time.Instant;
import java.util.UUID;

public record PieceResponse(UUID id, UUID dossierId, String typePiece, int version, String nomFichier,
        String mimeType, long tailleOctets, String sha256, StatutPiece statut, Instant uploadedAt) {
    public static PieceResponse from(PieceJustificative piece) {
        return new PieceResponse(piece.getId(), piece.getDossierId(), piece.getTypePiece(), piece.getVersion(),
                piece.getNomFichier(), piece.getMimeType(), piece.getTailleOctets(), piece.getSha256(),
                piece.getStatut(), piece.getUploadedAt());
    }
}
