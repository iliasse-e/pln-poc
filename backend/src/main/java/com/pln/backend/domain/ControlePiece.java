package com.pln.backend.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "controle_piece")
public class ControlePiece {
    @Id
    private UUID id;

    @Column(name = "piece_id", nullable = false)
    private UUID pieceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private DecisionControle decision;

    @Column(columnDefinition = "text")
    private String motif;

    @Column(name = "reviewed_by", nullable = false, length = 120)
    private String reviewedBy;

    @Column(name = "reviewed_at", nullable = false)
    private Instant reviewedAt;

    protected ControlePiece() {
    }

    public ControlePiece(UUID id, UUID pieceId, DecisionControle decision, String motif,
            String reviewedBy, Instant reviewedAt) {
        this.id = id;
        this.pieceId = pieceId;
        this.decision = decision;
        this.motif = motif;
        this.reviewedBy = reviewedBy;
        this.reviewedAt = reviewedAt;
    }

    public UUID getPieceId() {
        return pieceId;
    }

    public DecisionControle getDecision() {
        return decision;
    }

    public String getMotif() {
        return motif;
    }

    public String getReviewedBy() {
        return reviewedBy;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }
}
