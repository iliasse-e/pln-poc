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
@Table(name = "piece_justificative")
public class PieceJustificative {
    @Id
    private UUID id;

    @Column(name = "dossier_id", nullable = false)
    private UUID dossierId;

    @Column(name = "type_piece", nullable = false, length = 64)
    private String typePiece;

    @Column(nullable = false)
    private int version;

    @Column(name = "nom_fichier", nullable = false, length = 255)
    private String nomFichier;

    @Column(name = "mime_type", nullable = false, length = 100)
    private String mimeType;

    @Column(name = "taille_octets", nullable = false)
    private long tailleOctets;

    @Column(nullable = false, length = 64)
    private String sha256;

    @Column(name = "storage_key", nullable = false, length = 512)
    private String storageKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private StatutPiece statut;

    @Column(name = "uploaded_at", nullable = false)
    private Instant uploadedAt;

    protected PieceJustificative() {
    }

    public PieceJustificative(UUID id, UUID dossierId, String typePiece, int version, String nomFichier,
            String mimeType, long tailleOctets, String sha256, String storageKey, StatutPiece statut,
            Instant uploadedAt) {
        this.id = id;
        this.dossierId = dossierId;
        this.typePiece = typePiece;
        this.version = version;
        this.nomFichier = nomFichier;
        this.mimeType = mimeType;
        this.tailleOctets = tailleOctets;
        this.sha256 = sha256;
        this.storageKey = storageKey;
        this.statut = statut;
        this.uploadedAt = uploadedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getDossierId() {
        return dossierId;
    }

    public String getTypePiece() {
        return typePiece;
    }

    public int getVersion() {
        return version;
    }

    public String getNomFichier() {
        return nomFichier;
    }

    public String getMimeType() {
        return mimeType;
    }

    public long getTailleOctets() {
        return tailleOctets;
    }

    public String getSha256() {
        return sha256;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public StatutPiece getStatut() {
        return statut;
    }

    public void setStatut(StatutPiece statut) {
        this.statut = statut;
    }

    public Instant getUploadedAt() {
        return uploadedAt;
    }
}
