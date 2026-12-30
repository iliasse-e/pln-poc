package com.pln.backend.web.dto;

import com.pln.backend.domain.ControlePiece;
import com.pln.backend.domain.DecisionControle;
import java.time.Instant;
import java.util.UUID;

public record ControlePieceResponse(UUID pieceId, DecisionControle decision, String motif,
        String reviewedBy, Instant reviewedAt) {
    public static ControlePieceResponse from(ControlePiece controle) {
        return new ControlePieceResponse(controle.getPieceId(), controle.getDecision(), controle.getMotif(),
                controle.getReviewedBy(), controle.getReviewedAt());
    }
}
