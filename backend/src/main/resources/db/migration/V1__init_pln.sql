CREATE TABLE dossier (
    id            UUID PRIMARY KEY,
    reference     VARCHAR(64) NOT NULL UNIQUE,
    statut        VARCHAR(32) NOT NULL
        CHECK (statut IN ('BROUILLON', 'NUMERISE', 'EN_CONTROLE', 'COMPLEMENT_REQUIS', 'VALIDE', 'REJETE')),
    created_by    VARCHAR(120) NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    validated_by  VARCHAR(120),
    validated_at  TIMESTAMPTZ
);

CREATE TABLE piece_justificative (
    id            UUID PRIMARY KEY,
    dossier_id    UUID NOT NULL REFERENCES dossier(id) ON DELETE CASCADE,
    type_piece    VARCHAR(64) NOT NULL,
    version       INT NOT NULL CHECK (version >= 1),
    nom_fichier   VARCHAR(255) NOT NULL,
    mime_type     VARCHAR(100) NOT NULL,
    taille_octets BIGINT NOT NULL CHECK (taille_octets > 0),
    sha256        VARCHAR(64) NOT NULL,
    storage_key   VARCHAR(512) NOT NULL,
    statut        VARCHAR(32) NOT NULL
        CHECK (statut IN ('EN_ATTENTE', 'VALIDE', 'REJETE')),
    uploaded_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_piece_dossier_type_version UNIQUE (dossier_id, type_piece, version)
);

CREATE TABLE controle_piece (
    id          UUID PRIMARY KEY,
    piece_id    UUID NOT NULL REFERENCES piece_justificative(id) ON DELETE CASCADE,
    decision    VARCHAR(32) NOT NULL
        CHECK (decision IN ('VALIDE', 'REJETE', 'A_CORRIGER')),
    motif       TEXT,
    reviewed_by VARCHAR(120) NOT NULL,
    reviewed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE audit_event (
    id           UUID PRIMARY KEY,
    entity_type  VARCHAR(64) NOT NULL,
    entity_id    UUID NOT NULL,
    action       VARCHAR(64) NOT NULL,
    actor        VARCHAR(120) NOT NULL,
    role         VARCHAR(64) NOT NULL,
    payload_json TEXT,
    occurred_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_piece_dossier_id ON piece_justificative(dossier_id);
CREATE INDEX idx_controle_piece_id ON controle_piece(piece_id, reviewed_at DESC);
CREATE INDEX idx_audit_entity ON audit_event(entity_type, entity_id, occurred_at DESC);