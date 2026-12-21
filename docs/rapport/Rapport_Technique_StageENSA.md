# Rapport Technique — StageENSA
**Plateforme web de gestion des stages et des projets de fin d'études (PFE)**

- **Établissement** : École Nationale des Sciences Appliquées de Khouribga (Université Sultan Moulay Slimane)
- **Département** : Mathématiques & Informatique — Filière IID (4ème année)
- **Module** : JEE — Professeur : Noreddine Gherabi

---

## 1. Introduction et objectifs

Chaque année, l'ENSA Khouribga accompagne des centaines d'étudiants dans la recherche, la signature de convention, le suivi pédagogique et la soutenance de leurs stages (initiation, été, PFE). Le processus traditionnel basé sur les e-mails, fichiers Excel et documents papier engendre une dispersion des offres, un manque de visibilité sur l'encadrement et des retards de signature.

**StageENSA** centralise l'ensemble du cycle de vie d'un stage autour de 4 profils utilisateurs (**Étudiant, Entreprise, Enseignant, Coordinateur**) et d'un acteur technique (**Système / Spring Scheduler**), en appliquant strictement **48 règles de gestion (`RG1` à `RG48`)**.

---

## 2. Analyse des besoins

### 2.1 Acteurs
- **Étudiant** : consulte le catalogue filtré, postule (max 5 candidatures actives), suit ses candidatures, confirme une offre sous 7 jours, dépose sa convention signée, ses rapports d'avancement (tous les 15 jours) et son rapport final (PDF &le; 20 Mo).
- **Entreprise** : crée et soumet des offres (après validation du compte), examine les candidatures, planifie des entretiens, accepte/refuse avec motif, complète la convention, commente les rapports et évalue le stagiaire en fin de stage.
- **Enseignant** : encadre jusqu'à 8 étudiants par année universitaire, commente les rapports, participe aux jurys (3 enseignants distincts) et saisit ses notes.
- **Coordinateur** : valide les comptes étudiants de sa filière (`RG6`, `RG45`), les comptes entreprises (`F1.6`), les offres, les conventions et les avenants (`RG29`), crée les comptes enseignants, affecte les encadrants, planifie les soutenances sans conflit de salle ou de jury, valide les PV, traite les demandes de modification de note (`RG43`), consulte les tableaux de bord analytiques, exporte en CSV/Excel et administre les paramètres (`RG46`).
- **Système** : exécute les tâches planifiées (clôture des offres, expiration des acceptations, alertes J-7 et retards de rapports).

### 2.2 Fonctionnalités réalisées
Toutes les fonctionnalités **F1.1 à F7.5** des 7 modules du cahier des charges sont implémentées dans le backend Spring Boot et exposées dans l'interface React.

---

## 3. Conception

- Les diagrammes UML **D1 à D5** sont disponibles dans [diagrammes_uml.md](../conception/diagrammes_uml.md).
- Le tableau de traçabilité complet **RG1 à RG48** est disponible dans [tracabilite_rg.md](../conception/tracabilite_rg.md).

### Justification des choix clés
1. **Héritage `JOINED` (`Compte`)** : factorise l'authentification (`email`, `motDePasseHash` BCrypt, `role`, `actif`) tout en conservant des tables normalisées pour `Etudiant`, `Entreprise`, `Enseignant` et `Coordinateur`.
2. **Paramétrage dynamique (`ParametreConfig`)** : toutes les constantes métier (`RG46`) sont stockées en base et modifiables par le coordinateur sans redéploiement.
3. **Traçabilité (`HistoriqueValidation`)** : chaque validation ou refus d'entreprise, d'offre ou de convention enregistre l'acteur, la date et le motif (`RG45`).

---

## 4. Architecture et technologies utilisées

| Couche | Technologies |
|---|---|
| **Frontend** | React 18, TypeScript, Vite, React Router 6, Axios, Recharts, Lucide Icons |
| **Backend** | Java 17/21, Spring Boot 3.2.5, Spring Web, Spring Security (JWT + BCrypt), Spring Data JPA, Bean Validation, Spring Scheduler, Spring Mail |
| **Base de données** | **MySQL 8.0 exclusivement** (`stage_ensa` applicative ; `stage_ensa_test` dédiée aux tests automatisés avec garde-fou `TestDatabaseGuard`) |
| **Documents & Exports** | OpenPDF (conventions `CONV-ANNEE-NNNN` & procès-verbaux), Apache POI (`.xlsx`), CSV UTF-8 |
| **Documentation API & Tests** | Swagger / OpenAPI (`springdoc`), JUnit 5, Mockito |

---

## 5. Réalisation

Les règles de gestion critiques sont implémentées dans la couche service :
- **Cycles de vie** : `OffreService`, `CandidatureService` et `ConventionService` contrôlent chaque transition d'état (`RG9`, `RG18`, `RG26`).
- **Détection de conflits de soutenance (`RG39`, `RG40`)** : `SoutenanceService.planifier` vérifie que le jury comporte 3 enseignants distincts dont l'encadrant, et qu'aucun chevauchement de créneau de 45 minutes n'existe sur la salle ou les enseignants.
- **Calcul automatique de la note (`RG41`, `RG42`)** : `60% moyenne jury + 40% note tuteur` (pondérations `POIDS_JURY_PFE` / `POIDS_TUTEUR_PFE` verrouillées selon `RG41`), attribution automatique de la mention et verrouillage après validation du PV (`RG43`). Pour les stages non-PFE, la note finale repose sur l'évaluation du tuteur.
- **Sécurité & fiabilité** : secrets externalisés par variables d'environnement (`.env.example`), isolation `RG6` par filière et par propriétaire, hygiène DTO (aucune fuite de hash, chemins disque ou champs internes), validation stricte `RG46`, gestion d'erreurs HTTP sûre (`GlobalExceptionHandler`), contrôle path traversal / symlink / `%PDF-` et déduplication quotidienne des alertes planifiées (`RG28`, `RG33`).

---

## 6. Tests réalisés et résultats

- **Frontend React** : compilation TypeScript (`tsc`) et bundle de production Vite (`vite build`) validés sans erreur (`2195` modules transformés).
- **Backend Spring Boot** : compilation des **85** classes Java principales validée avec JDK 21 ; suite automatisée de **21** classes de tests d'intégration et de sécurité exécutée sur la base isolée `stage_ensa_test` (et dossier d'upload isolé `backend/target/test-uploads`), incluant `StudentAccountValidationTest` (95/95 tests réussis après consolidation). *(La classe historique `BusinessRulesTest` suppose un jeu de données pré-existant non fourni par défaut.)*

---

## 7. Conclusion et perspectives

StageENSA répond à l'ensemble des exigences fonctionnelles et non fonctionnelles du cahier des charges. Comme perspectives d'évolution, on peut envisager l'intégration d'une signature électronique certifiée (DocuSign/eIDAS) et le déploiement conteneurisé via Docker Compose.
