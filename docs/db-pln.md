
## 1. Diagramme UML du modèle de données (V1 PLN)

```mermaid
classDiagram
    class Dossier {
        +UUID id
        +String reference
        +StatutDossier statut
        +String createdBy
        +Instant createdAt
        +String validatedBy
        +Instant validatedAt
    }

    class PieceJustificative {
        +UUID id
        +UUID dossierId
        +String typePiece
        +int version
        +String nomFichier
        +String mimeType
        +long tailleOctets
        +String sha256
        +String storageKey
        +StatutPiece statut
        +Instant uploadedAt
    }

    class ControlePiece {
        +UUID id
        +UUID pieceId
        +DecisionControle decision
        +String motif
        +String reviewedBy
        +Instant reviewedAt
    }

    class AuditEvent {
        +UUID id
        +String entityType
        +UUID entityId
        +String action
        +String actor
        +String role
        +String payloadJson
        +Instant occurredAt
    }

    Dossier "1" --> "0..*" PieceJustificative : contient
    PieceJustificative "1" --> "0..*" ControlePiece : historique_controles
    Dossier "1" ..> "0..*" AuditEvent : trace_par_entityId

```

Points de vigilance à garder sur ce modèle :

* **Contrainte d'unicité** sur `PieceJustificative` : `(dossier_id, type_piece, version)` pour garantir qu'une `v2` ne vient pas écraser une `v1`.
* **Append-only** sur `AuditEvent` et `ControlePiece` : pas d'`UPDATE`/suppression silencieuse en logique métier, on garde la trace complète.
* **Séparation des couches** : ces classes représentent le modèle persistant/domaine ; les payloads d'API restent des `record` DTOs.

---

## 2. Spring Boot : tout à la main ou IA ? (cadre pédagogique)

### Ce que tu fais toi-même (cœur d'apprentissage & valeur d'entretien)

* **La migration SQL `V1__init_pln.sql`** (clés, index, contraintes `UNIQUE`, `CHECK` sur statuts/versions) : c'est là que tu progresses vraiment en SQL.
* **Le moteur de transitions & gardes métier** (`validerDossier()`, règle des 100 % de pièces obligatoires `VALIDE`, rejet motivé, séparation des tâches) et les `record` DTOs.
* **La sécurité JWT / mapping `realm_access.roles`** + la gestion des erreurs (`@RestControllerAdvice` -> `400` / `403` / `409` / `422`).
* **Les UT et IT critiques** (notamment le scénario d'échec de validation quand une pièce manque ou est rejetée).

### Ce que tu délègues à l'IA (gain de temps sans sacrifier la maîtrise)

* Le squelette de projet Spring Initializr / `pom.xml` (Flyway, SpringDoc, Testcontainers, Security).
* Le boilerplate répétitif (mapping simple, stubs de controller, fixtures de test, JavaDoc).
* La relecture critique : *« trouve les failles de concurrence ou de transition d'état dans cette méthode »*.

### Garde-fou anti-piège

Si l'IA te génère un service de 250 lignes d'un coup, **refuse le bloc** et demande-lui uniquement une méthode ou un test à la fois, puis vérifie chaque `Optional`, chaque transaction (`@Transactional`) et chaque code HTTP.

---

## 3. Prochaine action concrète

Pose `backend/src/main/resources/db/migration/V1__init_pln.sql` avec les 4 tables du diagramme, puis attaque le service de validation + son test unitaire sur la règle des 100 % de pièces validées.