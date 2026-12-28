# Conception UML — StageENSA

Ce document regroupe les **9 diagrammes UML finaux** de la plateforme **StageENSA**, livrés au format **PNG** haute résolution dans `docs/conception/images/` et générés directement depuis leurs **sources éditables PlantUML (`.puml`)** dans `docs/conception/puml/`.

> **Synchronisation** : chaque image `.png` est générée directement à partir de son fichier source `.puml` correspondant (notation UML standard, sans noms de frameworks techniques).

---

## 1. Diagramme global de cas d'utilisation

<p align="center">
  <img src="./images/diagramme_cas_utilisation.png" alt="Diagramme global de cas d'utilisation StageENSA" width="760" />
</p>
<p align="center">
  <em>Figure 1 — Acteurs principaux à gauche (Étudiant, Entreprise, Enseignant, Coordinateur par filière) et acteur secondaire à droite (Système). Inclut la validation des comptes étudiants et entreprises, les offres, candidatures, conventions, avenants, suivi, soutenances, notation, audit, messagerie interne et traitements automatiques.</em><br />
  <a href="./puml/diagramme_cas_utilisation.puml">Source PlantUML (.puml)</a>
</p>

---

## 2. Diagramme de classes du domaine

<p align="center">
  <img src="./images/diagramme_classes.png" alt="Diagramme de classes du domaine StageENSA" width="760" />
</p>
<p align="center">
  <em>Figure 2 — Modèle de classes du domaine : héritage depuis <code>Compte</code>, validation d'inscription (<code>validee</code>, <code>motifRefus</code>) sur <code>Etudiant</code> et <code>Entreprise</code>, entités <code>Message</code> (messagerie interne avec pièces jointes et suivi de lecture), <code>Avenant</code> et <code>DemandeModificationNote</code>, attributs et cardinalités.</em><br />
  <a href="./puml/diagramme_classes.puml">Source PlantUML (.puml)</a>
</p>

---

## 3. Diagrammes de séquence

### 3.1 Inscription et validation d'un compte étudiant

<p align="center">
  <img src="./images/diagramme_sequence_authentification.png" alt="Diagramme de séquence : inscription et validation étudiant" width="840" />
</p>
<p align="center">
  <em>Figure 3 — Inscription étudiante en attente, blocage de la connexion et des accès protégés, revue par le coordinateur de filière, refus motivé ou approbation ouvrant l'accès.</em><br />
  <a href="./puml/diagramme_sequence_authentification.puml">Source PlantUML (.puml)</a>
</p>

### 3.2 Convention, signature et avenant

<p align="center">
  <img src="./images/diagramme_sequence_convention_avenant.png" alt="Diagramme de séquence : convention, signature et avenant" width="820" />
</p>
<p align="center">
  <em>Figure 4 — Complément entreprise, validation coordinateur avec génération PDF numérotée, dépôt de la convention signée et gestion des avenants sur convention signée.</em><br />
  <a href="./puml/diagramme_sequence_convention_avenant.puml">Source PlantUML (.puml)</a>
</p>

### 3.3 Soutenance PFE, notation et modification

<p align="center">
  <img src="./images/diagramme_sequence_soutenance_rg43.png" alt="Diagramme de séquence : soutenance PFE, notation et modification" width="820" />
</p>
<p align="center">
  <em>Figure 5 — Planification sans conflit salle/jury (45 min), validation du procès-verbal avec verrouillage des notes, calcul automatique de la note finale (60 % jury + 40 % tuteur) et demande motivée de modification après verrouillage.</em><br />
  <a href="./puml/diagramme_sequence_soutenance_rg43.puml">Source PlantUML (.puml)</a>
</p>

---

## 4. Diagramme d'activité — Inscription et validation d'un compte étudiant

<p align="center">
  <img src="./images/diagramme_activite_validation_etudiant.png" alt="Diagramme d'activité : validation d'un compte étudiant" width="760" />
</p>
<p align="center">
  <em>Figure 6 — Parcours décisionnel complet de l'inscription étudiante jusqu'à l'approbation ou au refus motivé par le coordinateur de la filière.</em><br />
  <a href="./puml/diagramme_activite_validation_etudiant.puml">Source PlantUML (.puml)</a>
</p>

---

## 5. Diagrammes d'états-transitions

### 5.1 Cycle de vie d'une offre

<p align="center">
  <img src="./images/diagramme_etats_offre.png" alt="Diagramme d'états-transitions : cycle de vie d'une offre" width="760" />
</p>
<p align="center">
  <em>Figure 7 — États et transitions d'une offre de stage (<code>BROUILLON</code>, <code>EN_ATTENTE</code>, <code>PUBLIEE</code>, <code>REFUSEE</code>, <code>CLOTUREE</code>).</em><br />
  <a href="./puml/diagramme_etats_offre.puml">Source PlantUML (.puml)</a>
</p>

### 5.2 Validation d'un compte étudiant

<p align="center">
  <img src="./images/diagramme_etats_compte_etudiant.png" alt="Diagramme d'états-transitions : validation d'un compte étudiant" width="640" />
</p>
<p align="center">
  <em>Figure 8 — Transitions <code>EN_ATTENTE</code>, <code>VALIDEE</code> et <code>REFUSEE</code> pour la validation d'inscription étudiante, distinctes de l'état administratif <code>actif</code> du compte.</em><br />
  <a href="./puml/diagramme_etats_compte_etudiant.puml">Source PlantUML (.puml)</a>
</p>

---

## 6. Diagramme d'architecture logicielle en couches

<p align="center">
  <img src="./images/diagramme_architecture.png" alt="Diagramme d'architecture logicielle en couches" width="880" />
</p>
<p align="center">
  <em>Figure 9 — Organisation logique en trois couches : Présentation (interface web multilingue FR/EN/AR RTL, thèmes clair/sombre), Application (contrôle d'accès, contrôleurs, services métier RG1–RG48 & messagerie interne, planificateur, génération documentaire, accès aux données) et Persistance (base unique <code>stage_ensa</code>, stockage sécurisé des PDF et pièces jointes).</em><br />
  <a href="./puml/diagramme_architecture.puml">Source PlantUML (.puml)</a>
</p>
