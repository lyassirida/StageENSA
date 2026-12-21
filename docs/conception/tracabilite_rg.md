# Tableau de traçabilité des règles de gestion (RG1 à RG48)

| Réf. | Règle de gestion | Module / Entité | Implémentation Backend | Contrôle UI / Frontend |
|------|------------------|-----------------|------------------------|------------------------|
| RG1 | Email unique + mot de passe haché BCrypt | `Compte`, `AuthService` | `@Column(unique=true)` + `PasswordEncoder` | Validation email à l'inscription |
| RG2 | Un seul rôle par compte | `Compte.role` (`Role`) | Enum `ETUDIANT`, `ENTREPRISE`, `ENSEIGNANT`, `COORDINATEUR` | Routing & menus dédiés |
| RG3 | Entreprise connectée dès inscription mais publication bloquée avant validation | `Entreprise.validee` | `OffreService.creerOffre` vérifie `validee == true` | Bannière d'attente sur dashboard Entreprise |
| RG4 | Étudiant rattaché à filière + année, numéro unique ; compte validé par le coordinateur de filière avant connexion | `Etudiant`, `AuthService` | `@Column(unique=true) numeroEtudiant` + FK `Filiere` + `validee` / `motifRefus` | Formulaire d'inscription étudiant & validation coordinateur |
| RG5 | Compte désactivé bloqué ; pas de suppression si lié | `Compte.actif`, `AdminService` | `UserDetails.isEnabled()`, désactivation uniquement | Bouton Activer/Désactiver |
| RG6 | Isolation des données par utilisateur/rôle | Tous les Services | Filtrage par utilisateur connecté & sa filière | Vues filtrées côté client |
| RG7 | Offre publiée par 1 entreprise pour 1..N filières | `OffreStage` | `@ManyToOne Entreprise`, `@ManyToMany Filiere` | Multi-select filières |
| RG8 | Durées : Initiation 1-2m, Été 2-3m, PFE 4-6m | `OffreService`, `ParametreConfig` | Validation dynamique selon `TypeOffre` | Contrôle min/max formulaire offre |
| RG9 | Cycle offre : `BROUILLON -> EN_ATTENTE -> PUBLIEE -> CLOTUREE` / `REFUSEE` | `OffreService` | Machine à états + motif obligatoire si refus | Actions selon statut |
| RG10 | `dateLimite > aujourd'hui` et `< dateDebut` | `OffreService` | Validation dates avant sauvegarde/soumission | Validation datepicker |
| RG11 | Visible étudiant si `PUBLIEE` et `dateLimite >= aujourd'hui` | `OffreRepository` | Requête JPQL filtrée | Catalogue étudiant |
| RG12 | Offre `PUBLIEE` : type, durée, dates non modifiables | `OffreService.modifierOffre` | Blocage champs essentiels si `PUBLIEE` | Champs désactivés en édition |
| RG13 | Clôture auto si `dateLimite` dépassée ou places atteintes | `SchedulerService`, `CandidatureService` | `@Scheduled` + vérification à confirmation | Badge `CLOTUREE` |
| RG14 | Offre avec >= 1 candidature non supprimable -> clôturée | `OffreService.supprimerOuCloturer` | Si `candidatures.size() > 0` -> `CLOTUREE` | Message explicatif |
| RG15 | 1 seule candidature par étudiant et par offre | `CandidatureService` | `existsByEtudiantAndOffre` | Bouton "Déjà postulé" |
| RG16 | Offre destinée à sa filière ; PFE réservé dernière année | `CandidatureService` | Vérif `filieres.contains()` et `anneeEtude == anneeFinEtude` | Filtrage & alerte |
| RG17 | Max 5 candidatures actives (`SOUMISE`, `EN_EXAMEN`, `ENTRETIEN`) | `CandidatureService`, `ParametreConfig` | `countActivesByEtudiant < MAX_CANDIDATURES_ACTIVES` | Compteur affiché |
| RG18 | Cycle candidature strict + retrait tant que non `ACCEPTEE` | `CandidatureService` | Matrice de transitions autorisées | Boutons conditionnels |
| RG19 | Refus candidature exige un motif visible étudiant | `CandidatureService.refuser` | Motif `@NotBlank` stocké et affiché | Modal motif refus |
| RG20 | Acceptations <= nombre de places | `CandidatureService.accepter` | Comptage `ACCEPTEE + CONFIRMEE < nombrePlaces` | Alerte places atteintes |
| RG21 | Date entretien future + notification étudiant | `CandidatureService.planifierEntretien` | Vérif `dateHeure.isAfter(now)` + `NotificationService` | Datepicker futur |
| RG22 | Confirmation sous 7 jours -> annule autres `ACCEPTEE` ; expiration auto | `CandidatureService`, `SchedulerService` | Annulation en masse + tâche planifiée J+7 | Compte à rebours / bouton Confirmer |
| RG23 | 1 seul stage confirmé par type et par année universitaire | `CandidatureService.confirmer` | Vérif `existsConfirmedByEtudiantAndTypeAndAnnee` | Blocage confirmation |
| RG24 | Convention créée automatiquement à la confirmation (1-to-1) | `ConventionService` | Appelée par `confirmer()` | Accès direct "Ma Convention" |
| RG25 | Tuteur, sujet, missions, gratification > 0 si prévue | `ConventionService.completer` | Validation stricte si `gratificationPrevue == true` | Formulaire entreprise |
| RG26 | Cycle convention : `BROUILLON -> A_VALIDER -> VALIDEE -> SIGNEE` / `REFUSEE` / `ANNULEE` | `ConventionService` | Machine à états stricte | Stepper statut convention |
| RG27 | Validée avant début stage ; pas de début sans `SIGNEE` | `ConventionService` | Contrôle date + statut | Alertes visuelles |
| RG28 | Alerte coordinateur J-7 si non signée (déduplication quotidienne) | `SchedulerService`, `NotificationService` | `@Scheduled` quotidien + `notifierSiNonDupliqueDepuis` | Notifications coordinateur |
| RG29 | Convention `SIGNEE` non modifiable -> Avenant | `ConventionService`, `Avenant` | Exception si `SIGNEE`, route dédiée `/avenants` | Bouton "Créer un avenant" |
| RG30 | PDF convention avec numéro unique `CONV-ANNEE-NNNN` | `PdfGeneratorService` | Génération OpenPDF + séquence unique | Bouton Télécharger PDF |
| RG31 | Stage `SIGNEE` a 1 encadrant pédagogique et 1 tuteur | `Convention` | `tuteurEntreprise` + `encadrant` (Enseignant) | Fiche stage |
| RG32 | Max 8 étudiants encadrés par enseignant et par année | `ConventionService.affecterEncadrant` | `countByEncadrantAndAnnee < MAX_ENCADREMENTS` | Jauge charge enseignants |
| RG33 | Rapport d'avancement tous les 15j ; alerte si retard (déduplication quotidienne) | `SchedulerService`, `NotificationService` | `@Scheduled` + `notifierSiNonDupliqueDepuis` | Badge retard |
| RG34 | Dépôt rapport entre `dateDebut` et `dateFin + 15j` | `RapportService` | Contrôle fenêtre de dates | Bouton dépôt conditionnel |
| RG35 | Commentaire encadrant/tuteur horodaté et non supprimable | `CommentaireRapport` | Pas d'endpoint DELETE, `@CreationTimestamp` | Liste lecture seule |
| RG36 | Évaluation tuteur après `dateFin`, unique par stage, critères 0..20 | `EvaluationService` | Vérif `today >= dateFin` et unicité | Grille 0-20 |
| RG37 | Soutenance uniquement pour `PFE` | `SoutenanceService` | Vérif `type == PFE` | Onglet Soutenance PFE |
| RG38 | Rapport final (PDF <= 20 Mo) requis avant planification, après fin stage | `RapportService`, `SoutenanceService` | `max-file-size=20MB`, vérif `estFinal` & `dateSoutenance > dateFin` | Upload PDF 20Mo max |
| RG39 | Jury = 3 enseignants distincts dont l'encadrant | `SoutenanceService.planifier` | Set de 3 IDs distincts contenant `encadrant.id` | Sélecteur 3 jurys |
| RG40 | Pas de conflit salle ni enseignant sur créneau de 45 min | `SoutenanceService`, `SoutenanceRepository` | Contrôle chevauchement `[heureDebut, heureDebut + 45m]` | Message conflit détaillé |
| RG41 | Note PFE = 60% moyenne jury + 40% tuteur ; autre stage = tuteur | `SoutenanceService.calculerNote` | Formule paramétrée via `ParametreConfig` | Affichage calcul détaillé |
| RG42 | Admis >= 10 ; mentions Passable, AB, Bien, Très Bien | `SoutenanceService` | Calcul mention automatique | Badge mention |
| RG43 | Notes verrouillées après validation PV ; modif sur demande motivée | `SoutenanceService`, `DemandeModificationNote` | Flag `notesVerrouillees` + workflow demande | Verrouillage champs notes |
| RG44 | Notifications in-app et e-mail sur événements importants | `NotificationService` | Sauvegarde DB + `JavaMailSender` (async/safe) | Cloche notifications |
| RG45 | Historisation de toute validation ou refus | `HistoriqueService` | `HistoriqueValidation` (qui, quand, motif) | Page Journal d'audit |
| RG46 | Valeurs numériques stockées dans `ParametreConfig` | `ParametreConfig`, `ParametreService` | Lecture dynamique dans les services | Page Paramètres Coordinateur |
| RG47 | Taux de placement = conventions `SIGNEE` / nb étudiants filière | `DashboardService` | Requête SQL d'agrégation par filière & année | Graphiques Recharts |
| RG48 | Clôture année universitaire -> archivage lecture seule | `AnneeService` | Vérif `annee.cloturee == false` avant toute écriture | Bouton Clôturer année |
