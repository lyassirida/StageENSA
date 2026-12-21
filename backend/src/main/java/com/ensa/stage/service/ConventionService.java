package com.ensa.stage.service;

import com.ensa.stage.exception.BusinessException;
import com.ensa.stage.exception.ResourceNotFoundException;
import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.StatutConvention;
import com.ensa.stage.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class ConventionService {

    private final ConventionRepository conventionRepository;
    private final EnseignantRepository enseignantRepository;
    private final CoordinateurRepository coordinateurRepository;
    private final AvenantRepository avenantRepository;
    private final ParametreService parametreService;
    private final PdfGeneratorService pdfGeneratorService;
    private final HistoriqueService historiqueService;
    private final NotificationService notificationService;
    private final AnneeUniversitaireService anneeService;

    @Transactional
    public Convention creerDepuisCandidature(Candidature candidature) {
        return conventionRepository.findByCandidatureId(candidature.getId()).orElseGet(() -> {
            OffreStage offre = candidature.getOffre();
            Convention conv = Convention.builder()
                    .candidature(candidature)
                    .etudiant(candidature.getEtudiant())
                    .entreprise(offre.getEntreprise())
                    .anneeUniversitaire(offre.getAnneeUniversitaire())
                    .sujet(offre.getTitre())
                    .missions(offre.getDescription())
                    .dateDebut(offre.getDateDebut())
                    .dateFin(offre.getDateFin())
                    .statut(StatutConvention.BROUILLON)
                    .build();
            Convention saved = conventionRepository.save(conv);
            notificationService.notifier(offre.getEntreprise(), "Convention créée",
                    "La convention de " + candidature.getEtudiant().getPrenom() + " " + candidature.getEtudiant().getNom() + " est prête à être complétée.");
            return saved;
        });
    }

    @Transactional
    public Convention completer(Long conventionId, Long entrepriseId, String tuteurEntreprise, String tuteurEmail,
                                String tuteurTelephone, String sujet, String missions,
                                boolean gratificationPrevue, BigDecimal montantGratification) {
        Convention conv = conventionRepository.findById(conventionId)
                .orElseThrow(() -> new ResourceNotFoundException("Convention introuvable"));
        if (!conv.getEntreprise().getId().equals(entrepriseId)) {
            throw new BusinessException("Accès refusé (RG6).");
        }
        anneeService.assertNotClosed(conv.getAnneeUniversitaire());
        if (conv.getStatut() == StatutConvention.SIGNEE) {
            throw new BusinessException("Une convention SIGNEE n'est plus modifiable : passez par un avenant (RG29).");
        }
        if (conv.getStatut() == StatutConvention.VALIDEE || conv.getStatut() == StatutConvention.ANNULEE) {
            throw new BusinessException("Statut de convention incompatible avec une modification.");
        }
        // RG25
        if (gratificationPrevue && (montantGratification == null || montantGratification.compareTo(BigDecimal.ZERO) <= 0)) {
            throw new BusinessException("Le montant mensuel de gratification est obligatoire et strictement positif (RG25).");
        }

        conv.setTuteurEntreprise(tuteurEntreprise);
        conv.setTuteurEmail(tuteurEmail);
        conv.setTuteurTelephone(tuteurTelephone);
        conv.setSujet(sujet);
        conv.setMissions(missions);
        conv.setGratificationPrevue(gratificationPrevue);
        conv.setMontantGratification(gratificationPrevue ? montantGratification : null);
        conv.setStatut(StatutConvention.A_VALIDER);
        conv.setMotifRefus(null);
        return conventionRepository.save(conv);
    }

    @Transactional
    public Convention validerOuRefuser(Long conventionId, boolean approuver, String motif, Compte coordinateur) {
        Convention conv = conventionRepository.findById(conventionId)
                .orElseThrow(() -> new ResourceNotFoundException("Convention introuvable"));
        if (!(coordinateur instanceof Coordinateur coord) ||
                !conv.getEtudiant().getFiliere().getId().equals(coord.getFiliere().getId())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Vous ne pouvez valider ou refuser que les conventions de votre filière (RG6).");
        }
        anneeService.assertNotClosed(conv.getAnneeUniversitaire());
        if (conv.getStatut() != StatutConvention.A_VALIDER) {
            throw new BusinessException("La convention doit être au statut A_VALIDER (RG26).");
        }
        if (!approuver && (motif == null || motif.isBlank())) {
            throw new BusinessException("Le motif de refus est obligatoire (RG26).");
        }
        if (approuver && !LocalDate.now().isBefore(conv.getDateDebut())) {
            throw new BusinessException("La convention doit être validée avant la date de début du stage (RG27).");
        }

        if (approuver) {
            // RG30: Numéro unique CONV-ANNEE-NNNN
            if (conv.getNumeroUnique() == null) {
                int year = LocalDate.now().getYear();
                conv.setNumeroUnique(String.format("CONV-%d-%04d", year, conv.getId()));
            }
            conv.setStatut(StatutConvention.VALIDEE);
            conv.setDateValidation(LocalDateTime.now());
            conv.setMotifRefus(null);
            String pdfPath = pdfGeneratorService.genererConventionPdf(conv);
            conv.setPdfPath(pdfPath);
        } else {
            conv.setStatut(StatutConvention.REFUSEE);
            conv.setMotifRefus(motif);
        }

        Convention saved = conventionRepository.save(conv);
        historiqueService.enregistrer("CONVENTION", conventionId, approuver ? "VALIDEE" : "REFUSEE", motif, coordinateur);
        notificationService.notifier(conv.getEtudiant(),
                approuver ? "Convention validée" : "Convention refusée",
                approuver ? "Votre convention " + conv.getNumeroUnique() + " est validée. Téléchargez et déposez la version signée."
                          : "Votre convention a été refusée. Motif : " + motif);
        notificationService.notifier(conv.getEntreprise(),
                approuver ? "Convention validée" : "Convention refusée",
                approuver ? "La convention " + conv.getNumeroUnique() + " est validée."
                          : "La convention a été refusée. Motif : " + motif);
        return saved;
    }

    public void assertCanDeposerSignee(Long conventionId, Long etudiantId) {
        Convention conv = conventionRepository.findById(conventionId)
                .orElseThrow(() -> new ResourceNotFoundException("Convention introuvable"));
        validateDeposerSigneePreconditions(conv, etudiantId);
    }

    private void validateDeposerSigneePreconditions(Convention conv, Long etudiantId) {
        if (!conv.getEtudiant().getId().equals(etudiantId)) {
            throw new BusinessException("Accès refusé (RG6).");
        }
        anneeService.assertNotClosed(conv.getAnneeUniversitaire());
        if (conv.getStatut() != StatutConvention.VALIDEE) {
            throw new BusinessException("La convention doit être VALIDEE avant le dépôt de la version signée (RG26).");
        }
    }

    @Transactional
    public Convention deposerSignee(Long conventionId, Long etudiantId, String signedPdfPath) {
        Convention conv = conventionRepository.findById(conventionId)
                .orElseThrow(() -> new ResourceNotFoundException("Convention introuvable"));
        validateDeposerSigneePreconditions(conv, etudiantId);
        conv.setSignedPdfPath(signedPdfPath);
        conv.setStatut(StatutConvention.SIGNEE);
        conv.setDateSignature(LocalDateTime.now());
        return conventionRepository.save(conv);
    }

    @Transactional
    public Convention affecterEncadrant(Long conventionId, Long enseignantId, Compte coordinateur) {
        Convention conv = conventionRepository.findById(conventionId)
                .orElseThrow(() -> new ResourceNotFoundException("Convention introuvable"));
        if (!(coordinateur instanceof Coordinateur coord) ||
                !conv.getEtudiant().getFiliere().getId().equals(coord.getFiliere().getId())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Vous ne pouvez affecter un encadrant qu'aux conventions de votre filière (RG6).");
        }
        anneeService.assertNotClosed(conv.getAnneeUniversitaire());
        Enseignant ens = enseignantRepository.findById(enseignantId)
                .orElseThrow(() -> new ResourceNotFoundException("Enseignant introuvable"));

        // RG32
        int maxEncadrements = parametreService.getInt("MAX_ENCADREMENTS_PAR_ENSEIGNANT", 8);
        long charge = conventionRepository.countByEncadrantIdAndAnneeUniversitaireId(
                enseignantId, conv.getAnneeUniversitaire().getId());
        if (charge >= maxEncadrements) {
            throw new BusinessException("Cet enseignant a déjà atteint la limite de " + maxEncadrements + " étudiants encadrés (RG32).");
        }

        conv.setEncadrant(ens);
        Convention saved = conventionRepository.save(conv);
        notificationService.notifier(ens, "Nouvel encadrement affecté",
                "Vous avez été désigné encadrant pédagogique pour " + conv.getEtudiant().getPrenom() + " " + conv.getEtudiant().getNom());
        notificationService.notifier(conv.getEtudiant(), "Encadrant pédagogique affecté",
                "Votre encadrant pédagogique est " + ens.getPrenom() + " " + ens.getNom());
        return saved;
    }

    @Transactional
    public Avenant creerAvenant(Long conventionId, String objetModification) {
        Convention conv = conventionRepository.findById(conventionId)
                .orElseThrow(() -> new ResourceNotFoundException("Convention introuvable"));
        if (conv.getStatut() != StatutConvention.SIGNEE) {
            throw new BusinessException("Un avenant ne concerne qu'une convention SIGNEE (RG29).");
        }
        anneeService.assertNotClosed(conv.getAnneeUniversitaire());
        if (objetModification == null || objetModification.isBlank()) {
            throw new BusinessException("L'objet de la modification est obligatoire pour créer un avenant (RG29).");
        }
        Avenant avenant = Avenant.builder()
                .convention(conv)
                .objetModification(objetModification.trim())
                .statut("EN_ATTENTE")
                .build();
        Avenant saved = avenantRepository.save(avenant);

        // RG44: notifier les coordinateurs de la filière concernée
        Long filiereId = conv.getEtudiant().getFiliere().getId();
        String ref = conv.getNumeroUnique() != null ? conv.getNumeroUnique() : ("#" + conv.getId());
        String msg = conv.getEntreprise().getRaisonSociale() + " a soumis une demande d'avenant pour la convention "
                + ref + " (" + conv.getEtudiant().getPrenom() + " " + conv.getEtudiant().getNom() + ").";
        for (Coordinateur coord : coordinateurRepository.findByFiliereId(filiereId)) {
            notificationService.notifier(coord, "Nouvelle demande d'avenant", msg);
        }
        return saved;
    }

    @Transactional
    public Avenant traiterAvenant(Long avenantId, boolean approuver, String motif, Compte coordinateur) {
        Avenant avenant = avenantRepository.findById(avenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Avenant introuvable"));
        Convention conv = avenant.getConvention();
        if (!(coordinateur instanceof Coordinateur coord)
                || !conv.getEtudiant().getFiliere().getId().equals(coord.getFiliere().getId())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Vous ne pouvez traiter que les avenants de votre filière (RG6).");
        }
        anneeService.assertNotClosed(conv.getAnneeUniversitaire());
        if (!"EN_ATTENTE".equals(avenant.getStatut())) {
            throw new BusinessException("Cet avenant a déjà été traité (RG29).");
        }
        String motifClean = motif != null ? motif.trim() : "";
        if (!approuver && motifClean.isEmpty()) {
            throw new BusinessException("Le motif de refus est obligatoire (RG29, RG45).");
        }

        // RG29: Approbation formelle de la demande texte uniquement ; ne modifie pas la convention ni son PDF signé
        avenant.setStatut(approuver ? "VALIDEE" : "REFUSEE");
        avenant.setDateValidation(LocalDateTime.now());
        Avenant saved = avenantRepository.save(avenant);

        // RG45: Historisation de la validation ou du refus (le motif de refus est conservé dans l'historique)
        historiqueService.enregistrer(
                "AVENANT",
                saved.getId(),
                saved.getStatut(),
                approuver ? (motifClean.isEmpty() ? saved.getObjetModification() : motifClean) : motifClean,
                coordinateur);

        // RG44: Notification à l'entreprise et à l'étudiant
        String ref = conv.getNumeroUnique() != null ? conv.getNumeroUnique() : ("#" + conv.getId());
        String titre = approuver ? "Avenant validé" : "Avenant refusé";
        String corps = approuver
                ? "L'avenant demandé sur la convention " + ref + " a été validé et enregistré."
                : "L'avenant demandé sur la convention " + ref + " a été refusé. Motif : " + motifClean;
        notificationService.notifier(conv.getEntreprise(), titre, corps);
        notificationService.notifier(conv.getEtudiant(), titre, corps);
        return saved;
    }
}
