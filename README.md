# StageENSA — Complete Project Onboarding & Developer Guide

**ENSA Khouribga — Département Mathématiques & Informatique (Filière IID, 4ème année)**

StageENSA is a full-stack web application that manages the complete lifecycle of engineering internships (**Stage d'Initiation**, **Stage d'Été**, and **PFE** — Projet de Fin d'Études) in compliance with the project Cahier des Charges (`F1.1`–`F7.5`, `RG1`–`RG48`).

This single `README.md` is the primary onboarding guide for developers and AI assistants joining the project.

---

## Table of Contents

1. [Project Overview](#1-project-overview)
2. [Architecture](#2-architecture)
3. [Project Structure](#3-project-structure)
4. [Frontend](#4-frontend)
5. [Backend](#5-backend)
6. [Database](#6-database)
7. [UML Diagrams & Documentation](#7-uml-diagrams--documentation)
8. [Business Rules (RG1–RG48)](#8-business-rules-rg1rg48)
9. [REST API Reference](#9-rest-api-reference)
10. [Security & Privacy](#10-security--privacy)
11. [Installation & Running Locally](#11-installation--running-locally)
12. [Testing & Builds](#12-testing--builds)
13. [Developer Guide (Modifying Safely)](#13-developer-guide-modifying-safely)
14. [Known Limitations](#14-known-limitations)

---

## 1. Project Overview

### Purpose
Replace fragmented e-mail, Excel, and paper-based internship management with a unified platform covering offer publication, applications, interviews, PDF conventions, signed uploads, amendments (`Avenant`), supervision, progress/final reports, tutor evaluations, conflict-free defense scheduling, grading, PV locking, audit history, exports, and academic-year archiving.

### The Four User Roles (+ Technical Scheduler Actor)

| Role (`Role` enum) | Responsibilities |
|---|---|
| **`ETUDIANT`** | Registers (`EN_ATTENTE` until validated by filière coordinator), manages profile & PDF CV (`F1.5`), browses/filters published offers (`F2.4`), applies (`max 5` active, `RG17`), withdraws/confirms accepted offer (`7 days`, `RG22`), uploads signed convention (`RG27`), submits progress & final PDF reports (`<= 20 MB`, `RG33`/`RG34`/`RG38`), views dashboard deadlines (`F7.2`), views final grade/mention (`RG41`/`RG42`). |
| **`ENTREPRISE`** | Registers (`validee = false` until validated, `RG3`), manages profile (`F1.5`), creates/edits/submits/closes offers (`RG9`, `RG12`, `RG14`), views candidate details & CVs (`F3.1`), schedules interviews & accepts/refuses applications with mandatory reason (`RG19`–`RG21`), completes conventions (`RG25`), creates amendments (`RG29`), posts timestamped non-deletable report comments on behalf of the company tutor (`F5.3`, `RG35`), submits end-of-internship tutor evaluation (`RG36`). |
| **`ENSEIGNANT`** | Created by coordinator (`F1.3`), manages profile (`F1.5`), supervises up to `8` students/year (`RG32`), comments on supervised students' reports (`F5.3`, `RG35`), serves on PFE defense juries (3 distinct teachers incl. supervisor, `RG39`), enters jury grades, submits motivated grade modification requests after PV lock (`RG43`). |
| **`COORDINATEUR`** | One per filière (`IID`, `GI`, `GE`, `IRIC`, `GPEE`, `MGSI`). Validates/refuses **student** accounts of their filière (`RG6`, `RG45`), validates/refuses **company** accounts globally (`F1.6`), creates teachers (`F1.3`), enables/disables non-coordinator accounts (`RG5`), validates/refuses offers, conventions & amendments of their filière (`RG6`, `RG29`, `RG30`), assigns supervisors (`RG32`), schedules conflict-free defenses & validates PVs (`RG39`–`RG43`), processes grade modification requests (`RG43`), views filière/year dashboards & exports CSV/Excel (`F7.3`, `F7.4`, `RG47`), views filière-scoped audit log (`RG45`), manages `RG46` parameters, closes academic years (`RG48`). |
| **Système (`SchedulerService`)** | Runs scheduled jobs: closes expired offers (`RG13`), expires unconfirmed acceptances after 7 days (`RG22`), sends J-7 unsigned convention alerts (`RG28`) and overdue report alerts (`RG33`) with daily deduplication. |

### Main Workflows
1. **Account Onboarding**: Student/Company registers → pending coordinator validation (`validee = false`, login blocked with `403`, any pre-issued JWT blocked with `401`) → Coordinator approves (`validee = true`) or refuses with mandatory reason (`motifRefus`, RG45) → notification & audit history logged.
2. **Offer → Application → Convention**: Validated company creates & submits offer → Coordinator validates (`PUBLIEE`) → Student applies → Company interviews & accepts → Student confirms (within 7 days) → Convention auto-created (`BROUILLON`) → Company completes (`A_VALIDER`) → Coordinator validates & generates unique PDF (`CONV-ANNEE-NNNN`, `VALIDEE`) → Student uploads signed PDF (`SIGNEE`) → Amendments (`Avenant`, `RG29`) if needed.
3. **Follow-up → Defense → Grading**: Coordinator assigns supervisor (`Enseignant`) → Student uploads progress/final PDF reports → Supervisor & company comment (non-deletable) → Company submits tutor evaluation (`EvaluationTuteur`) → Coordinator schedules PFE defense (`3` distinct jury members incl. supervisor, no 45-min conflict) → Jury grades → Coordinator validates PV (`pvValide = true`, `notesVerrouillees = true`) → RG41 computes final grade (`60%` jury + `40%` tutor for PFE; tutor grade for non-PFE) → Post-lock changes go through `DemandeModificationNote` (`RG43`).

---

## 2. Architecture

```text
React 18 + TypeScript + Vite SPA (:5173)
  │  Axios (/api proxy in vite.config.ts, withCredentials: true)
  │  Auth cookie: STAGEENSA_TOKEN (HttpOnly, SameSite=Lax)
  ▼
Spring Boot 3.2.5 (:8080)
  ├── SecurityConfig + JwtAuthenticationFilter + CustomUserDetailsService (JWT + BCrypt + validee)
  ├── REST Controllers (11) + GlobalExceptionHandler (DTOs, safe error mapping)
  ├── Business Services (15) + AuthorizationService + SchedulerService
  ├── OpenPDF (conventions/PV) • Apache POI (.xlsx) • CSV UTF-8 • FileStorageService (./uploads)
  └── Spring Data JPA Repositories (21)
        │
        ├── MySQL 8.0: stage_ensa        (application database)
        └── MySQL 8.0: stage_ensa_test   (isolated test DB enforced by TestDatabaseGuard)
```

### How Frontend & Backend Communicate
- In development, Vite proxies `/api/*` from `http://localhost:5173` to `http://localhost:8080` ([frontend/vite.config.ts](frontend/vite.config.ts)).
- Authentication uses an `HttpOnly` cookie named `STAGEENSA_TOKEN` (also accepts `Authorization: Bearer <token>` header in API/test calls).
- [frontend/src/api/client.ts](frontend/src/api/client.ts) sends `withCredentials: true` and redirects to `/login` on `401` responses outside `/login` and `/register`.
- All backend endpoints return DTOs / safe JSON views (no password hashes, disk paths, or internal sync fields).

---

## 3. Project Structure

```text
stage-ensa/
├── backend/
│   ├── pom.xml                                 # Spring Boot 3.2.5, Java 17+, MySQL, JWT, OpenPDF, POI, Swagger
│   ├── src/main/java/com/ensa/stage/
│   │   ├── StageEnsaApplication.java
│   │   ├── config/                             # DataInitializer.java
│   │   ├── controller/                         # 11 REST controllers + CurrentUserHelper.java
│   │   ├── exception/                          # BusinessException, ResourceNotFoundException, GlobalExceptionHandler
│   │   ├── model/                              # 21 JPA entities + enums/ (6 enums)
│   │   ├── repository/                         # 21 Spring Data JPA repositories
│   │   ├── security/                           # SecurityConfig, JwtService, JwtAuthenticationFilter, CustomUserDetailsService
│   │   └── service/                            # 15 business/infra services + AuthorizationService
│   ├── src/main/resources/application.yml      # MySQL config, env-var secrets, upload & mail settings
│   ├── src/test/java/com/ensa/stage/           # 22 test classes + testconfig/TestDatabaseGuard.java
│   ├── src/test/resources/                     # application.properties (stage_ensa_test) + META-INF/spring.factories
│   └── uploads/                                # Runtime PDF storage (cv/, conventions/, conventions-signees/, rapports/)
├── frontend/
│   ├── package.json                            # React 18, TS 5.4, Vite 5.3, Axios, React Router 6, Recharts, Lucide
│   ├── vite.config.ts                          # Dev server (:5173) + /api proxy to :8080
│   ├── public/                                 # ensa-logo.png, hero-stage.jpg
│   └── src/
│       ├── App.tsx                             # Router, RoleGuard, HomeRedirect
│       ├── main.tsx, index.css
│       ├── api/client.ts                       # Axios instance + getErrorMessage()
│       ├── context/                            # AuthContext.tsx, ThemeContext.tsx
│       ├── components/                         # Layout, StatusBadge, AnimatedCounter, Skeleton + ui/*
│       ├── pages/                              # Auth/shared pages + etudiant/, entreprise/, enseignant/, coordinateur/
│       └── styles/                             # tokens.css, layout.css, components.css
├── database/
│   └── init_mysql.sql                          # MySQL initialization script
├── docs/
│   ├── conception/
│   │   ├── diagrammes_uml.md                   # Final UML documentation referencing PNG, SVG & .puml
│   │   ├── tracabilite_rg.md                   # RG1–RG48 traceability matrix
│   │   ├── puml/                               # 9 editable PlantUML source files
│   │   └── images/                             # 18 rendered final images (9 PNG + 9 SVG) + historical D1–D5 PNGs
│   └── rapport/
│       └── Rapport_Technique_StageENSA.md      # Technical report
├── .env.example                                # Secret-free environment variable template
├── start.ps1                                   # Windows PowerShell launcher (backend + frontend)
└── README.md                                   # This file
```

---

## 4. Frontend

### Technologies ([frontend/package.json](frontend/package.json))
- **React 18.3.1**, **TypeScript 5.4.5**, **Vite 5.3.1**
- **React Router DOM 6.24.0** (client-side routing & `RoleGuard`)
- **Axios 1.7.2** (`withCredentials: true`, `/api` base URL)
- **Recharts 2.12.7** (coordinator dashboard charts)
- **Lucide React 0.400.0** (icons)

### State Management, Auth & Theming
- **`AuthContext`** ([frontend/src/context/AuthContext.tsx](frontend/src/context/AuthContext.tsx)): Fetches `/api/auth/session` on mount, exposes `{ user, loading, login, logout }`. Defines the `AuthUser` TypeScript interface (`id`, `email`, `nom`, `prenom`, `role`, `validee`, `raisonSociale`, `filiereId`, `filiereCode`, `anneeEtude`).
- **`ThemeContext`** ([frontend/src/context/ThemeContext.tsx](frontend/src/context/ThemeContext.tsx)): Persists `'dark' | 'light'` mode in `localStorage` under key `stageensa-theme`, sets `document.documentElement.dataset.theme` and `<meta name="theme-color">`.
- **`ToastProvider`** ([frontend/src/components/ui/Toast.tsx](frontend/src/components/ui/Toast.tsx)): App-wide toast notifications.
- **Styling**: CSS custom properties and responsive layout in [frontend/src/styles/tokens.css](frontend/src/styles/tokens.css), [layout.css](frontend/src/styles/layout.css), and [components.css](frontend/src/styles/components.css).

### All Pages & Routes ([frontend/src/App.tsx](frontend/src/App.tsx))

| Route | Component | Guard |
|---|---|---|
| `/login` | `pages/LoginPage.tsx` | Public |
| `/register` | `pages/RegisterPage.tsx` | Public |
| `/` | `HomeRedirect` (redirects to role home) | Authenticated |
| `/notifications` | `pages/NotificationsPage.tsx` | Any authenticated role |
| `/etudiant` | `pages/etudiant/EtudiantDashboard.tsx` | `ETUDIANT` |
| `/etudiant/offres` | `pages/etudiant/OffresCatalogue.tsx` | `ETUDIANT` |
| `/etudiant/candidatures` | `pages/etudiant/MesCandidatures.tsx` | `ETUDIANT` |
| `/etudiant/convention` | `pages/etudiant/MaConvention.tsx` | `ETUDIANT` |
| `/etudiant/profil` | `pages/etudiant/MonProfil.tsx` | `ETUDIANT` |
| `/entreprise` | `pages/entreprise/EntrepriseDashboard.tsx` | `ENTREPRISE` |
| `/entreprise/candidatures` | `pages/entreprise/EntrepriseCandidatures.tsx` | `ENTREPRISE` |
| `/entreprise/conventions` | `pages/entreprise/EntrepriseConventions.tsx` | `ENTREPRISE` |
| `/entreprise/profil` | `pages/ProfilPage.tsx` | `ENTREPRISE` |
| `/enseignant` | `pages/enseignant/EnseignantDashboard.tsx` | `ENSEIGNANT` |
| `/enseignant/profil` | `pages/ProfilPage.tsx` | `ENSEIGNANT` |
| `/coordinateur` | `pages/coordinateur/CoordinateurDashboard.tsx` | `COORDINATEUR` |
| `/coordinateur/gestion` | `pages/coordinateur/CoordinateurGestion.tsx` | `COORDINATEUR` |
| `/coordinateur/soutenances` | `pages/coordinateur/CoordinateurSoutenances.tsx` | `COORDINATEUR` |
| `/coordinateur/admin` | `pages/coordinateur/CoordinateurAdmin.tsx` | `COORDINATEUR` |
| `/coordinateur/profil` | `pages/ProfilPage.tsx` | `COORDINATEUR` |

### Shared Components (`frontend/src/components/`)
- Core: `Layout.tsx`, `StatusBadge.tsx`, `AnimatedCounter.tsx`, `Skeleton.tsx`.
- UI primitives (`components/ui/`): `ChartTooltip.tsx`, `ConfirmDialog.tsx`, `EmptyState.tsx`, `Modal.tsx`, `PdfPreviewModal.tsx`, `ThemeToggle.tsx`, `Toast.tsx`.

---

## 5. Backend

### Technologies ([backend/pom.xml](backend/pom.xml))
- **Java 17** target (tested with **JDK 21**) & **Spring Boot 3.2.5**
- `spring-boot-starter-web`, `data-jpa`, `security`, `validation`, `mail`
- **JWT**: `io.jsonwebtoken:jjwt-*` `0.12.5`
- **Database**: `com.mysql:mysql-connector-j` (MySQL **only**)
- **PDF & Excel**: `openpdf` `1.3.39`, `poi-ooxml` `5.2.5`
- **OpenAPI / Swagger**: `springdoc-openapi-starter-webmvc-ui` `2.5.0`
- **Boilerplate**: `lombok`

### Packages (`backend/src/main/java/com/ensa/stage/`)
- **`config/`**: `DataInitializer` (seeds 6 filières, active academic year `2026-2027`, 4 defense rooms, 15 `ParametreConfig` entries, and missing coordinators only when `APP_BOOTSTRAP_COORDINATOR_PASSWORD` is provided).
- **`controller/`**: `AuthController`, `PublicController`, `OffreController`, `CandidatureController`, `ConventionController`, `SuiviController`, `SoutenanceController`, `CoordinateurController`, `EtudiantDashboardController`, `NotificationController`, plus `CurrentUserHelper`.
- **`service/`**: `AuthService`, `AuthorizationService`, `AnneeUniversitaireService`, `OffreService`, `CandidatureService`, `ConventionService`, `SuiviService`, `SoutenanceService`, `DashboardService`, `ParametreService`, `HistoriqueService`, `NotificationService`, `FileStorageService`, `PdfGeneratorService`, `ExportService`, `SchedulerService`.
- **`model/`**: `Compte` (JOINED inheritance root), `Etudiant`, `Entreprise`, `Enseignant`, `Coordinateur`, `Filiere`, `AnneeUniversitaire`, `OffreStage`, `Candidature`, `Entretien`, `Convention`, `Avenant`, `RapportAvancement`, `CommentaireRapport`, `EvaluationTuteur`, `Soutenance`, `JuryMembre`, `DemandeModificationNote`, `Salle`, `Notification`, `HistoriqueValidation`, `ParametreConfig`.
- **`model/enums/`**: `Role`, `RoleJury`, `StatutCandidature`, `StatutConvention`, `StatutOffre`, `TypeOffre`.
- **`repository/`**: 21 Spring Data JPA repositories (one per entity except `Compte` subclasses sharing hierarchy where applicable).
- **`security/`**: `SecurityConfig`, `JwtService`, `JwtAuthenticationFilter`, `CustomUserDetailsService`.
- **`exception/`**: `BusinessException`, `ResourceNotFoundException`, `GlobalExceptionHandler`.

### DTO Hygiene
Controllers return typed records/DTOs (e.g., `ProfileView`, `RegisterEtudiantResponse`, `EtudiantCoordView`, `EntrepriseCoordView`, `EnseignantView`, `CompteSummaryView`, `HistoriqueView`, and catalogue/convention/report views). Raw JPA entities with `motDePasseHash`, disk paths (`cvPath`, `pdfPath`, `signedPdfPath`, `fichierPath`), or internal `*Nom`/`*Prenom` sync columns are never serialized in API responses.

---

## 6. Database

### Engine & Tables
MySQL 8.0 **exclusively** (`spring.jpa.hibernate.ddl-auto: update` in `application.yml`). Main tables mirror the JPA entities:
- **Accounts (JOINED inheritance)**: `comptes` (`email` unique, `mot_de_passe_hash`, `role`, `actif`) → `etudiants` (`numero_etudiant` unique, `filiere_id`, `annee_universitaire_id`, `validee`, `motif_refus`, `cv_path`), `entreprises` (`validee`, `motif_refus`, `raison_sociale`, `secteur`, `ville`, `responsable`, `adresse`, `site_web`), `enseignants`, `coordinateurs` (`filiere_id`).
- **Referentials & Config**: `filieres`, `annees_universitaires` (`active`, `cloturee`, `date_cloture`), `salles`, `parametres_config` (`cle` PK).
- **Internship Workflow**: `offres_stage` (+ filière join table), `candidatures` (unique student/offer constraint), `entretiens`, `conventions` (`numero_unique`, 1-to-1 `candidature_id`), `avenants`.
- **Follow-up & Defense**: `rapports_avancement`, `commentaires_rapport`, `evaluations_tuteur`, `soutenances` (1-to-1 `convention_id`), `jury_membres`, `demandes_modification_note`.
- **Transversal**: `notifications`, `historique_validations`.

### Production vs Test Separation
- **Application DB**: `stage_ensa` (configured via `DB_URL`, `DB_USER`, `DB_PASS` in [application.yml](backend/src/main/resources/application.yml)).
- **Automated Test DB**: **`stage_ensa_test`** (configured in `backend/src/test/resources/application.properties`).
- **`TestDatabaseGuard`**: Registered via `backend/src/test/resources/META-INF/spring.factories` as an `EnvironmentPostProcessor`. It **aborts test startup** before `HikariPool` or Hibernate initializes if the JDBC URL does not target `stage_ensa_test` or if `app.storage.upload-dir` is not isolated under `target/test-uploads`.

---

## 7. UML Diagrams & Documentation

- **Full visual UML guide**: [docs/conception/diagrammes_uml.md](docs/conception/diagrammes_uml.md)
- **Business rules traceability matrix (`RG1`–`RG48`)**: [docs/conception/tracabilite_rg.md](docs/conception/tracabilite_rg.md)
- **Technical report**: [docs/rapport/Rapport_Technique_StageENSA.md](docs/rapport/Rapport_Technique_StageENSA.md)

### Final Synchronized Diagrams (`.puml` → `.png` + `.svg`)
Editable sources are in `docs/conception/puml/`; rendered PNG and SVG images are in `docs/conception/images/`:
- `diagramme_cas_utilisation` — 5-actor use-case diagram (incl. student validation, avenants, F5.3, RG43, RG46, RG48)
- `diagramme_classes` — Full class model aligned with `com.ensa.stage.model`
- `diagramme_sequence_authentification` — Student registration, pending/refused login block, JWT check & approval
- `diagramme_sequence_convention_avenant` — Convention completion, PDF generation, signed upload & `Avenant`
- `diagramme_sequence_soutenance_rg43` — Conflict-free defense, decoupled PV validation, RG41 & RG43
- `diagramme_activite_validation_etudiant` — Student validation decision workflow
- `diagramme_etats_offre` — Offer lifecycle (`RG9`, `RG12`–`RG14`)
- `diagramme_etats_compte_etudiant` — `EN_ATTENTE`, `VALIDEE`, `REFUSEE` (distinct from `Compte.actif`)
- `diagramme_architecture` — Frontend/Backend/Security/DB/Storage architecture

Historical D1–D5 PNG exports (`d1_*.png` through `d5_*.png`) remain preserved in `docs/conception/images/` as reference archives.

---

## 8. Business Rules (RG1–RG48)

See [docs/conception/tracabilite_rg.md](docs/conception/tracabilite_rg.md) for the complete table. Key rules and locations:
- **Accounts & Validation (`RG1`–`RG6`)**: `AuthService`, `CustomUserDetailsService`, `JwtAuthenticationFilter`, `AuthorizationService`, `HistoriqueService`. Unique email/BCrypt (`RG1`), single role (`RG2`), company pending validation (`RG3`), student pending validation + unique student number (`RG4` / `Etudiant.validee`), non-deletable deactivation excluding coordinators (`RG5`), strict owner/filière isolation (`RG6`).
- **Offers (`RG7`–`RG14`)**: `OffreService`, `OffreRepository`, `SchedulerService`. Dynamic durations (`RG8`), lifecycle (`RG9`), date checks (`RG10`), restricted edit on published offers with applicant notifications (`RG12`), auto-closure (`RG13`, `RG14`).
- **Applications (`RG15`–`RG23`)**: `CandidatureService`, `SchedulerService`. Max `5` active (`RG17`), mandatory refusal reason (`RG19`), 7-day confirmation/expiration (`RG22`), 1 confirmed internship/type/year (`RG23`).
- **Conventions & Amendments (`RG24`–`RG30`)**: `ConventionService`, `PdfGeneratorService`, `SchedulerService`. Auto-creation (`RG24`), unique PDF `CONV-ANNEE-NNNN` (`RG30`), immutable once signed → `Avenant` (`RG29`), J-7 daily-deduplicated alert (`RG28`).
- **Follow-up (`RG31`–`RG36`)**: `SuiviService`, `ConventionService`, `SchedulerService`. Max `8` students/teacher (`RG32`), 15-day reports with daily-deduplicated overdue alerts (`RG33`), non-deletable timestamped comments by supervisor & owning company (`F5.3`, `RG35`), tutor evaluation (`RG36`).
- **Defenses & Grading (`RG37`–`RG43`)**: `SoutenanceService`, `SuiviService`. PFE-only (`RG37`), final PDF <= 20 MB (`RG38`), 3 distinct jury members incl. supervisor (`RG39`), 45-min conflict check (`RG40`), weighted final grade `0.60 * jury + 0.40 * tutor` locked via `ParametreService` (`RG41`), mention thresholds (`RG42`), PV lock & `DemandeModificationNote` (`RG43`).
- **Transversal (`RG44`–`RG48`)**: `NotificationService` (`RG44`), `HistoriqueService` (`RG45`), `ParametreService` strict validation (`RG46`), `DashboardService` placement rate (`RG47`), `AnneeUniversitaireService` read-only closed-year enforcement (`RG48`).

---

## 9. REST API Reference

Swagger UI is available when the backend is running at `http://localhost:8080/swagger-ui.html`.

| Controller | Base Path | Key Endpoints |
|---|---|---|
| `PublicController` | `/api/public` | `GET /referentiels` |
| `AuthController` | `/api/auth` | `POST /login`, `POST /logout`, `GET /session`, `POST /register/etudiant`, `POST /register/entreprise`, `GET /me`, `PUT /profil/{etudiant,entreprise,enseignant,coordinateur}`, `POST /profil/etudiant/cv`, `GET /profil/etudiant/cv/{preview,download}` |
| `EtudiantDashboardController` | `/api/etudiant` | `GET /echeances` |
| `OffreController` | `/api/offres` | `GET /catalogue`, `GET /entreprise`, `GET /en-attente`, `GET /toutes`, `POST /`, `PUT /{id}`, `POST /{id}/soumettre`, `POST /{id}/validation`, `DELETE /{id}` |
| `CandidatureController` | `/api/candidatures` | `GET /etudiant`, `GET /entreprise`, `GET /{id}/details`, `GET /{id}/cv`, `POST /postuler`, `POST /{id}/{examiner,entretien,accepter,refuser,retirer,confirmer}` |
| `ConventionController` | `/api/conventions` | `GET /{etudiant,entreprise,enseignant,coordinateur}`, `PUT /{id}/completer`, `POST /{id}/validation`, `GET /{id}/pdf`, `GET /{id}/pdf-signe`, `POST /{id}/signer`, `POST /{id}/encadrant/{enseignantId}`, `POST/GET /{id}/avenants`, `GET /avenants`, `POST /avenants/{avenantId}/validation` |
| `SuiviController` | `/api/suivi` | `GET/POST /conventions/{conventionId}/rapports`, `GET /rapports/{rapportId}/pdf`, `POST /rapports/{rapportId}/commentaires`, `GET/POST /conventions/{conventionId}/evaluation` |
| `SoutenanceController` | `/api/soutenances` | `GET /`, `GET /enseignant`, `GET /convention/{conventionId}`, `POST /`, `POST /{id}/note`, `POST /{id}/valider-pv`, `GET /{id}/pv-pdf`, `POST /{id}/demande-modification`, `GET /mes-demandes-modification`, `GET /demandes-modification`, `POST /demandes-modification/{demandeId}/traiter` |
| `CoordinateurController` | `/api/coordinateur` | `GET /dashboard`, `GET /entreprises`, `POST /entreprises/{id}/validation`, `GET /etudiants`, `POST /etudiants/{id}/validation`, `GET/POST /enseignants`, `GET /comptes`, `PATCH /comptes/{id}/actif`, `GET /parametres`, `PUT /parametres/{cle}`, `GET /historique`, `GET /exports/{etudiants-sans-stage.csv,conventions.xlsx,soutenances.xlsx}`, `POST /annees/{id}/cloturer` |
| `NotificationController` | `/api/notifications` | `GET /`, `GET /non-lues`, `POST /{id}/lire`, `POST /lire-tout` |

---

## 10. Security & Privacy

- **Authentication**: Stateless HMAC-SHA256 JWT stored in `HttpOnly` cookie `STAGEENSA_TOKEN` (`SameSite=Lax`, 24h expiry); passwords hashed with `BCryptPasswordEncoder`. Startup fails if `JWT_SECRET` is missing or weak (< 32 bytes).
- **Account Validation Gate**: `AuthService.login` throws `LockedException` (`403`) for pending or refused students (including `motifRefus`); `JwtAuthenticationFilter` checks `CustomUserDetailsService.isAccountAuthorizedForSession(email)` so any existing JWT is rejected (`401`) if the account is inactive or unvalidated.
- **Authorization & RG6**: Role checks via `@PreAuthorize` plus object-level ownership and filière checks in `AuthorizationService` / services (students see only their data; companies see only their offers/conventions/CVs; teachers see supervised students & assigned juries; coordinators are strictly scoped to their filière for students, offers, conventions, amendments, defenses, PV validation, grade modification requests, dashboards, exports, and audit history).
- **Error Handling**: `GlobalExceptionHandler` maps `400`, `401`, `403`, `404`, `405`, `409`, `413`, and `500` cleanly without leaking SQL, disk paths, class names, or stack traces.
- **File Security**: `FileStorageService` enforces `.pdf` extension, `%PDF-` magic bytes, `toRealPath()` / path-traversal & symlink checks, pre-write authorization checks, and safe cleanup of newly created files on DB failure without deleting previous profile CVs referenced by applications.

---

## 11. Installation & Running Locally

### Prerequisites
- **Java JDK 17+** (JDK 21 verified)
- **Apache Maven 3.9+**
- **Node.js 18+ & npm**
- **MySQL 8.0** running on `localhost:3306`

### Environment Configuration
1. Copy `.env.example` to `.env` at the project root (never commit real secrets).
2. Set `DB_PASS` and a strong random `JWT_SECRET` (e.g., `openssl rand -base64 48`, min. 32 bytes).
3. Optional on a fresh DB: set `APP_BOOTSTRAP_COORDINATOR_PASSWORD` (min. 12 chars) once so `DataInitializer` creates the 6 coordinator accounts (`coord.<filiere>@ensa.ma`), then remove it.
4. Optional SMTP: `APP_MAIL_ENABLED`, `MAIL_HOST`, `MAIL_PORT`, `MAIL_USER`, `MAIL_PASS`.

### Database Setup
```sql
CREATE DATABASE IF NOT EXISTS stage_ensa CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS stage_ensa_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

### Start the Application
- **Quick start (Windows PowerShell)**: `.\start.ps1` (launches backend on `:8080` and frontend on `:5173`).
- **Manual backend**: `cd backend && mvn spring-boot:run`
- **Manual frontend**: `cd frontend && npm install && npm run dev`

---

## 12. Testing & Builds

### Backend Regression Suite (21 Autonomous Classes on `stage_ensa_test`)
`TestDatabaseGuard` guarantees tests never touch `stage_ensa` or `backend/uploads/` (test uploads go to `backend/target/test-uploads`).

```bash
cd backend
mvn test -Dtest=StudentAccountValidationTest,Phase4ENotificationAndTestDbTest,Phase4D3UploadIntegrityTest,Phase4D2Part2DownloadsTest,Phase4D2DtoHygieneTest,Phase4D1ExceptionHandlingTest,Phase4CRg46ValidationTest,Phase4BSecurityHardeningTest,Phase4ASecretsHardeningTest,Phase3IStudentDeadlinesTest,Phase3HOfferCatalogueFilterTest,Phase3GProfileManagementTest,Phase3FAvenantWorkflowTest,Phase3ERg41FinalGradeTest,Phase3DOfferEditingTest,Phase3CCandidateDetailsAndCvTest,Phase3BReportCommentsTest,Phase3ASecurityAndRg43Test,AcademicYearLifecycleTest,CoordinatorFiliereIsolationTest,AuthorizationSecurityTest
```

Latest verified result: **`95/95` tests passed (`0` failures, `0` errors, `0` skipped)**.
*(Note: `BusinessRulesTest` expects a pre-populated dataset and is excluded from the autonomous suite.)*

### Frontend TypeScript & Production Build
```bash
cd frontend
npm run build
```
Runs `tsc && vite build` (latest verified result: `2195` modules transformed, clean build).

---

## 13. Developer Guide (Modifying Safely)

1. **Preserve the 4 roles & `TuteurEntreprise` decision**: Do not add a 5th account role or give `TuteurEntreprise` a login. Company accounts post tutor comments (`F5.3`) and evaluations (`F5.4`).
2. **Always enforce security on the backend**: Add ownership/filière (`RG6`) and closed-year (`RG48`) checks in services/controllers, never rely only on hiding UI buttons.
3. **Never expose raw JPA entities**: Add/update DTO records instead of returning entities directly from controllers. Never expose `motDePasseHash`, disk paths, or `*Nom`/`*Prenom` sync fields.
4. **Separate `actif` from `validee`**: Keep `Compte.actif` (`RG5`) strictly separate from `Etudiant.validee` / `Entreprise.validee` registration approval.
5. **Respect `GlobalExceptionHandler`**: Return safe French messages; never leak `ex.getMessage()` from IO, SQL, or generic handlers.
6. **File uploads**: Validate authorization and business rules **before** writing bytes to disk; clean up only the newly created file on DB rollback.
7. **After backend changes**: Restart Spring Boot if testing live, and run the 21-class test suite against `stage_ensa_test`.
8. **After frontend changes**: Reuse existing components/tokens (`styles/tokens.css`), keep `withCredentials: true`, and run `npm run build` to verify TypeScript.
9. **After UML/model changes**: Update the `.puml` file in `docs/conception/puml/` first and re-render both PNG and SVG into `docs/conception/images/`.

---

## 14. Known Limitations

- **Global scopes**: Company account validation (`F1.6`), academic-year closure (`RG48`), and `ParametreConfig` (`RG46`) are currently global rather than per-filière.
- **Pre-existing student rows**: Adding `Etudiant.validee` via `ddl-auto: update` defaults existing rows to `false` (`EN_ATTENTE`) until validated by their filière coordinator.
- **`BusinessRulesTest`**: Requires a pre-populated dataset and is not part of the 21-class autonomous suite.
- **`RG28` deduplication key**: Daily deduplication uses `(recipient, title, exact message, calendar day)`; two identically named students starting on the exact same date could share the same alert message.
- **Local `start.ps1` paths**: Hardcodes JDK 21 and Maven tool paths from the original Windows development environment; adjust if running on another machine.
