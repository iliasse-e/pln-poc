Tu es un développeur senior Java / Spring Boot. Tu dois générer le socle backend de l'application POC **PLN (Plateforme Notariale)** dans le dossier `backend/` de ce monorepo.

### 1. Stack et contraintes techniques
- Java 21, Spring Boot 3.x (Maven).
- Base de données : **PostgreSQL** avec **Flyway** (`spring.jpa.hibernate.ddl-auto=validate`). Ne configure pas H2 ni MySQL.
- Utilise le fichier existant `backend/src/main/resources/db/migration/V1__init_pln.sql` comme **source de vérité** du schéma (tables : `dossier`, `piece_justificative`, `controle_piece`, `audit_event`). Ne modifie pas cette migration.
- Sécurité : **Spring Security OAuth2 Resource Server (JWT Keycloak)**, avec un convertisseur qui mappe les rôles Keycloak (`realm_access.roles`) en authorities Spring `ROLE_GUICHETIER`, `ROLE_NOTAIRE`, `ROLE_ADMIN`.
- Documentation d'API : **SpringDoc / OpenAPI** (Swagger UI accessible en dev).
- Tests : JUnit 5 + Mockito + **Testcontainers** (PostgreSQL) pour les tests d'intégration.
- DTOs : utilise exclusivement des **`record` Java** pour les requêtes et réponses REST. Ne renvoie jamais d'entités JPA dans les contrôleurs.

### 2. Architecture des packages demandée
Structure le code sous `com.pln.backend` :
- `config/` : `SecurityConfig`, `OpenApiConfig`, `StorageProperties`
- `domain/` : entités JPA (`Dossier`, `PieceJustificative`, `ControlePiece`, `AuditEvent`) + enums (`StatutDossier`, `StatutPiece`, `DecisionControle`)
- `repository/` : repositories Spring Data JPA
- `service/` :
  - `DocumentStorageService` (interface) + `LocalStorageService` (écrit dans le répertoire configuré via `pln.storage.base-path`, valeur par défaut `/var/pln/files`, et calcule le hash SHA-256)
  - `AuditService` (append-only dans `audit_event`)
  - `DossierService` (création, soumission, demande de complément, validation, rejet)
  - `PieceService` (upload v1, téléchargement/stream, upload v2 sans écraser v1, contrôle unitaire)
- `web/` : contrôleurs REST, DTOs (`record`), et `GlobalExceptionHandler` (`@RestControllerAdvice`) avec des exceptions métier typées :
  - `TransitionInterditeException` -> HTTP `409`
  - `PiecesIncompletesException` -> HTTP `422`
  - `SeparationDesTachesException` -> HTTP `403`
  - `ResourceNotFoundException` -> HTTP `404`
  - `BadRequestException` / motif manquant -> HTTP `400`

### 3. Contrats REST à implémenter
- `POST /api/dossiers` (`ROLE_GUICHETIER`) : crée un dossier en `BROUILLON`.
- `POST /api/dossiers/{id}/pieces` (`ROLE_GUICHETIER`) : upload unitaire `multipart/form-data` (`file`, `typePiece`) en `version = 1`.
- `POST /api/dossiers/{id}/soumettre` (`ROLE_GUICHETIER`) : vérifie les pièces obligatoires et passe en `NUMERISE`.
- `GET /api/dossiers/{id}/pieces/{pieceId}/contenu` (`ROLE_NOTAIRE`, `ROLE_ADMIN`) : streame le fichier pour contrôle visuel.
- `POST /api/pieces/{pieceId}/verifier` (`ROLE_NOTAIRE`) : insère une ligne dans `controle_piece` (append-only) et met à jour `piece_justificative.statut` dans la même transaction `@Transactional`. Exige un `motif` non vide si `decision` est `REJETE` ou `A_CORRIGER`.
- `POST /api/dossiers/{id}/demander-complement` (`ROLE_NOTAIRE`) : passe le dossier en `COMPLEMENT_REQUIS` s'il existe au moins une pièce rejetée / à corriger.
- `POST /api/pieces/{pieceId}/versions` (`ROLE_GUICHETIER`) : crée une nouvelle version (`v2`, `v3`...) sans écraser l'historique ni les anciens contrôles.
- `POST /api/dossiers/{id}/valider` (`ROLE_NOTAIRE`) : passe en `VALIDE` uniquement si 100 % des pièces obligatoires sont `VALIDE` et si le notaire validateur est différent du guichetier créateur.

### 4. Configuration & livrables
- Génère `pom.xml`, `application.properties` (avec variables d'environnement compatibles avec le `docker-compose.yml` existant), toutes les classes Java, et **au moins** :
  - 2 tests unitaires sur les règles de transition / validation (`DossierServiceTest`).
  - 1 test d'intégration Testcontainers couvrant : création -> upload v1 -> rejet pièce -> échec validation dossier (`422`/`409`) -> upload v2 -> validation pièce -> validation dossier -> vérification de `audit_event`.
- **Règle de qualité** : code clair, pas de logique métier dans les contrôleurs, pas de `@OneToMany` en `EAGER`, commentaires brefs uniquement sur les invariants métier.
- Ne génère pas tout en un seul bloc illisible : commence par me proposer le `pom.xml` + `application.properties` + la liste des fichiers à créer, puis implémente couche par couche.