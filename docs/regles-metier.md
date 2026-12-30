
# PLN POC — Architecture technique & flux documentaire (V1)

## 1. Principes validés pour la V1

* **Monorepo** (`pln-poc`) : un seul `docker-compose.yml` avec chemins relatifs, sans dépendance à la Base des signatures externe.
* **Frontend unique Angular** : deux espaces lazy-loadés (`/guichet` et `/notaire`), un guard de rôle aligné sur Keycloak (`GUICHETIER` / `NOTAIRE`), intercepteur JWT, et migration progressive vers les **Signal Forms**.
* **Stockage des pièces** : volume disque monté (`./infra/storage:/var/pln/files`) piloté par une interface `DocumentStorageService` (`LocalStorageService` en V1, extensible vers S3/MinIO plus tard). PostgreSQL ne stocke que les métadonnées (`sha256`, `version`, `storage_key`, `statut`).
* **Socle backend** : Java 17/21, Spring Boot, `record` pour les DTOs, **Flyway** (migrations SQL), **SpringDoc / OpenAPI** (contrat d'API), **Testcontainers** (tests d'intégration PostgreSQL + sécurité).
* **Découpage du dépôt** : création d'un dossier `BROUILLON` -> upload unitaire des pièces (`v1`) -> soumission explicite (`NUMERISE`).

---

## Parcours d’états (State diagram)

```mermaid
stateDiagram-v2
    [*] --> BROUILLON : POST /api/dossiers (GUICHETIER)

    BROUILLON --> NUMERISE : POST /api/dossiers/{id}/soumettre\n(pièces obligatoires présentes)

    NUMERISE --> EN_CONTROLE : Prise en charge (NOTAIRE)

    EN_CONTROLE --> EN_CONTROLE : POST /api/pieces/{pieceId}/verifier\n(VALIDE ou REJETE + motif)
    EN_CONTROLE --> COMPLEMENT_REQUIS : POST /api/dossiers/{id}/demander-complement\n(>= 1 pièce rejetée / à revoir)
    EN_CONTROLE --> REJETE : Refus motivé du dossier (NOTAIRE)
    EN_CONTROLE --> VALIDE : POST /api/dossiers/{id}/valider\n(100 % pièces obligatoires VALIDÉES\n+ séparation des tâches)

    COMPLEMENT_REQUIS --> COMPLEMENT_REQUIS : POST /api/pieces/{pieceId}/versions\n(ajout v2, historique v1 conservé)
    COMPLEMENT_REQUIS --> EN_CONTROLE : Re-soumission / reprise contrôle

    VALIDE --> [*] : Dossier verrouillé + audit_event
    REJETE --> [*] : Dossier clos + audit_event

```

### Info complémentaires

* **Garantie de complétude** : la flèche vers `VALIDE` ne doit exister qu'une fois toutes les pièces obligatoires à l'état `VALIDE` (et sans version `v2` non contrôlée).
* **Contrôle unitaire (`EN_CONTROLE` -> `EN_CONTROLE`)** : valider ou rejeter une pièce ne ferme pas le dossier ; ça met à jour son statut et alimente `controle_piece` + `audit_event`.
* **Boucle de correction (`COMPLEMENT_REQUIS`)** : l'upload d'une `v2` crée une nouvelle entrée versionnée sans écraser la `v1`, puis le dossier repasse en contrôle.

---

## 2. Diagramme de séquence (création, pièces v1, contrôle, v2, validation)

```mermaid
sequenceDiagram
    actor G as Guichetier
    actor N as Notaire
    participant Front as Angular (Guichet / Notaire)
    participant API as Backend PLN (Spring Boot)
    participant FS as Volume disque (/var/pln/files)
    participant DB as PostgreSQL + Flyway + Audit

    G->>Front: Saisit métadonnées + clique "Créer brouillon"
    Front->>API: POST /api/dossiers
    API->>DB: Crée dossier (BROUILLON) + audit_event
    API-->>Front: 201 Created (dossierId, statut=BROUILLON)

    loop Pour chaque pièce (v1)
        G->>Front: Sélectionne un fichier
        Front->>API: POST /api/dossiers/{id}/pieces (multipart)
        API->>FS: Écrit fichier (clé unique) + calcule SHA-256
        API->>DB: Enregistre piece_justificative (v1, EN_ATTENTE) + audit_event
        API-->>Front: 201 Created (pieceId, version=1)
    end

    G->>Front: Clique "Soumettre le dossier"
    Front->>API: POST /api/dossiers/{id}/soumettre
    API->>DB: Vérifie pièces obligatoires -> statut NUMERISE + audit_event

    N->>Front: Ouvre le dossier et consulte une pièce
    Front->>API: GET /api/dossiers/{id}/pieces/{pieceId}/contenu
    API->>FS: Lit le flux binaire (vérif accès/rôle)
    API-->>Front: 200 OK (stream fichier)

    N->>Front: Valide ou rejette chaque pièce (motif obligatoire si rejet)
    Front->>API: POST /api/pieces/{pieceId}/verifier
    API->>DB: Enregistre controle_piece + audit_event

    alt Au moins une pièce rejetée
        N->>Front: Demande un complément
        Front->>API: POST /api/dossiers/{id}/demander-complement
        API->>DB: Statut COMPLEMENT_REQUIS + audit_event

        G->>Front: Dépose la pièce corrigée (v2)
        Front->>API: POST /api/pieces/{pieceId}/versions (multipart)
        API->>FS: Écrit nouveau fichier (v2) + SHA-256
        API->>DB: Crée version 2 (sans écraser v1) + audit_event

        G->>Front: Re-soumet le dossier
        Front->>API: POST /api/dossiers/{id}/soumettre
        API->>DB: Statut EN_CONTROLE / NUMERISE + audit_event
    else 100 % des pièces obligatoires VALIDÉES
        N->>Front: Valide le dossier
        Front->>API: POST /api/dossiers/{id}/valider
        API->>DB: Statut VALIDE + verrouillage + audit_event
    end

```

---

## 3. Contrats REST minimaux (V1)

| Méthode | Endpoint | Rôle | Objet |
| --- | --- | --- | --- |
| `POST` | `/api/dossiers` | `GUICHETIER` | Crée un dossier vide en `BROUILLON` (métadonnées : référence, type d'acte, office, créateur). |
| `POST` | `/api/dossiers/{id}/pieces` | `GUICHETIER` | Ajoute une pièce `v1` (`multipart/form-data` + `typePiece`). |
| `POST` | `/api/dossiers/{id}/soumettre` | `GUICHETIER` | Vérifie les pièces obligatoires et passe le dossier en `NUMERISE`. |
| `GET` | `/api/dossiers/{id}/pieces/{pieceId}/contenu` | `NOTAIRE`, `ADMIN` | Télécharge/streame le fichier pour contrôle visuel. |
| `POST` | `/api/pieces/{pieceId}/verifier` | `NOTAIRE` | Enregistre `VALIDE` ou `REJETE` (avec `motif` obligatoire si rejet). |
| `POST` | `/api/dossiers/{id}/demander-complement` | `NOTAIRE` | Bascule le dossier en `COMPLEMENT_REQUIS`. |
| `POST` | `/api/pieces/{pieceId}/versions` | `GUICHETIER` | Dépose une `v2` (conserve la `v1` et l'historique de contrôle). |
| `POST` | `/api/dossiers/{id}/valider` | `NOTAIRE` | Valide le dossier si 100 % des pièces obligatoires sont `VALIDE` (et séparation des tâches respectée). |

---

## 4. Stockage & schéma SQL (socle Flyway `V1`)

* **Volume Compose** : `./infra/storage:/var/pln/files` monté sur le service `backend`.
* **Tables cœur** :
* `dossier` (`id`, `reference`, `statut`, `created_by`, `created_at`, `validated_by`, `validated_at`).
* `piece_justificative` (`id`, `dossier_id`, `type_piece`, `version`, `nom_fichier`, `mime_type`, `taille_octets`, `sha256`, `storage_key`, `statut`, unique sur `(dossier_id, type_piece, version)`).
* `controle_piece` (`id`, `piece_id`, `decision`, `motif`, `reviewed_by`, `reviewed_at`).
* `audit_event` (journal *append-only* : `id`, `entity_type`, `entity_id`, `action`, `actor`, `role`, `payload_json`, `occurred_at`).



---

## 5. Règles métier & erreurs HTTP attendues

* **`409 Conflict` / `422 Unprocessable Entity`** : soumission sans pièce obligatoire, validation d'un dossier avec pièce non validée, conflit de version.
* **`403 Forbidden`** : rôle insuffisant (`GUICHETIER` appelant `/valider`) ou violation de la séparation des tâches (si activée).
* **`400 Bad Request`** : rejet sans motif, fichier vide ou type MIME interdit.

---

## 6. Checklist qualité (UT / IT / Front)

* **UT** : machine à états du dossier, calcul de complétude des pièces, validation du motif de rejet, règles de versioning (`v1` -> `v2`).
* **IT (Testcontainers)** : parcours complet avec PostgreSQL réel + sécurité JWT, vérification du `409/422` sur validation incomplète, contrôle de l'écriture dans `audit_event`.
* **Front Angular** : guards par rôle, upload pièce par pièce avec progression/erreurs, désactivation du bouton « Valider le dossier » tant que la règle métier n'est pas satisfaite, migration progressive des formulaires vers les **Signal Forms**.