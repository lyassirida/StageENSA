package com.ensa.stage.service;

import com.ensa.stage.exception.BusinessException;
import com.ensa.stage.exception.ResourceNotFoundException;
import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.StatutCandidature;
import com.ensa.stage.model.enums.StatutOffre;
import com.ensa.stage.model.enums.TypeOffre;
import com.ensa.stage.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CandidatureService {

    private final CandidatureRepository candidatureRepository;
    private final OffreStageRepository offreRepository;
    private final EtudiantRepository etudiantRepository;
    private final EntretienRepository entretienRepository;
    private final ConventionService conventionService;
    private final ParametreService parametreService;
    private final NotificationService notificationService;
    private final AnneeUniversitaireService anneeService;

    private static final List<StatutCandidature> STATUTS_ACTIFS = List.of(
            StatutCandidature.SOUMISE, StatutCandidature.EN_EXAMEN, StatutCandidature.ENTRETIEN
    );

    public void assertCanPostuler(Long etudiantId, Long offreId) {
        Etudiant etudiant = etudiantRepository.findById(etudiantId)
                .orElseThrow(() -> new ResourceNotFoundException("Étudiant introuvable"));
        OffreStage offre = offreRepository.findById(offreId)
                .orElseThrow(() -> new ResourceNotFoundException("Offre introuvable"));
        validatePostulerPreconditions(etudiant, offre);
    }

    private void validatePostulerPreconditions(Etudiant etudiant, OffreStage offre) {
        if (offre.getAnneeUniversitaire().isCloturee()) {
            throw new BusinessException("L'année universitaire est clôturée (RG48).");
        }
        if (offre.getStatut() != StatutOffre.PUBLIEE || offre.getDateLimite().isBefore(LocalDate.now())) {
            throw new BusinessException("Cette offre n'est plus ouverte aux candidatures (RG11).");
        }
        // RG15
        if (candidatureRepository.existsByEtudiantIdAndOffreId(etudiant.getId(), offre.getId())) {
            throw new BusinessException("Vous avez déjà postulé à cette offre (RG15).");
        }
        // RG16
        boolean filiereMatch = offre.getFilieresConcernees().stream()
                .anyMatch(f -> f.getId().equals(etudiant.getFiliere().getId()));
        if (!filiereMatch) {
            throw new BusinessException("Cette offre n'est pas destinée à votre filière (RG16).");
        }
        if (offre.getType() == TypeOffre.PFE && !etudiant.getAnneeEtude().equals(etudiant.getFiliere().getAnneeFinEtude())) {
            throw new BusinessException("Les offres de type PFE sont réservées aux étudiants de dernière année (RG16).");
        }
        // RG17
        int maxActives = parametreService.getInt("MAX_CANDIDATURES_ACTIVES", 5);
        long nbActives = candidatureRepository.countByEtudiantIdAndStatutIn(etudiant.getId(), STATUTS_ACTIFS);
        if (nbActives >= maxActives) {
            throw new BusinessException("Vous ne pouvez pas avoir plus de " + maxActives + " candidatures actives (RG17).");
        }
    }

    @Transactional
    public Candidature postuler(Long etudiantId, Long offreId, String cvPath, String lettreMotivation, String message) {
        Etudiant etudiant = etudiantRepository.findById(etudiantId)
                .orElseThrow(() -> new ResourceNotFoundException("Étudiant introuvable"));
        OffreStage offre = offreRepository.findById(offreId)
                .orElseThrow(() -> new ResourceNotFoundException("Offre introuvable"));

        validatePostulerPreconditions(etudiant, offre);

        String finalCv = (cvPath != null && !cvPath.isBlank()) ? cvPath : etudiant.getCvPath();
        Candidature c = Candidature.builder()
                .etudiant(etudiant)
                .offre(offre)
                .cvPath(finalCv)
                .lettreMotivation(lettreMotivation)
                .message(message)
                .statut(StatutCandidature.SOUMISE)
                .build();

        Candidature saved = candidatureRepository.save(c);
        notificationService.notifier(offre.getEntreprise(), "Nouvelle candidature",
                etudiant.getPrenom() + " " + etudiant.getNom() + " a postulé à l'offre : " + offre.getTitre());
        return saved;
    }

    @Transactional
    public Candidature examiner(Long candidatureId, Long entrepriseId) {
        Candidature c = getOwnedByEntreprise(candidatureId, entrepriseId);
        if (c.getStatut() != StatutCandidature.SOUMISE) {
            throw new BusinessException("Transition invalide : la candidature doit être SOUMISE (RG18).");
        }
        c.setStatut(StatutCandidature.EN_EXAMEN);
        return candidatureRepository.save(c);
    }

    @Transactional
    public Candidature planifierEntretien(Long candidatureId, Long entrepriseId, LocalDateTime dateHeure, String lieuOuLien, String notes) {
        Candidature c = getOwnedByEntreprise(candidatureId, entrepriseId);
        if (c.getStatut() != StatutCandidature.SOUMISE && c.getStatut() != StatutCandidature.EN_EXAMEN) {
            throw new BusinessException("Transition invalide vers ENTRETIEN (RG18).");
        }
        if (dateHeure == null || !dateHeure.isAfter(LocalDateTime.now())) {
            throw new BusinessException("La date de l'entretien doit être dans le futur (RG21).");
        }

        Entretien entretien = c.getEntretien() != null ? c.getEntretien() : new Entretien();
        entretien.setCandidature(c);
        entretien.setDateHeure(dateHeure);
        entretien.setLieuOuLien(lieuOuLien);
        entretien.setNotes(notes);
        entretienRepository.save(entretien);

        c.setStatut(StatutCandidature.ENTRETIEN);
        c.setEntretien(entretien);
        Candidature saved = candidatureRepository.save(c);

        notificationService.notifier(c.getEtudiant(), "Entretien planifié",
                "Un entretien pour '" + c.getOffre().getTitre() + "' est prévu le " + dateHeure + " (" + lieuOuLien + ").");
        return saved;
    }

    @Transactional
    public Candidature accepter(Long candidatureId, Long entrepriseId) {
        Candidature c = getOwnedByEntreprise(candidatureId, entrepriseId);
        if (c.getStatut() != StatutCandidature.EN_EXAMEN && c.getStatut() != StatutCandidature.ENTRETIEN) {
            throw new BusinessException("La candidature doit être EN_EXAMEN ou en ENTRETIEN pour être acceptée (RG18).");
        }
        // RG20: nb acceptées + confirmées < nombrePlaces
        long occupees = candidatureRepository.countByOffreIdAndStatutIn(
                c.getOffre().getId(), List.of(StatutCandidature.ACCEPTEE, StatutCandidature.CONFIRMEE));
        if (occupees >= c.getOffre().getNombrePlaces()) {
            throw new BusinessException("Le nombre de places de cette offre est déjà atteint (RG20).");
        }

        c.setStatut(StatutCandidature.ACCEPTEE);
        c.setDateAcceptation(LocalDateTime.now());
        Candidature saved = candidatureRepository.save(c);

        int delai = parametreService.getInt("DELAI_CONFIRMATION_JOURS", 7);
        notificationService.notifier(c.getEtudiant(), "Candidature acceptée !",
                "Félicitations ! Votre candidature pour '" + c.getOffre().getTitre() + "' est acceptée. Confirmez dans les " + delai + " jours.");
        return saved;
    }

    @Transactional
    public Candidature refuser(Long candidatureId, Long entrepriseId, String motif) {
        Candidature c = getOwnedByEntreprise(candidatureId, entrepriseId);
        if (c.getStatut() == StatutCandidature.ACCEPTEE || c.getStatut() == StatutCandidature.CONFIRMEE
                || c.getStatut() == StatutCandidature.RETIREE || c.getStatut() == StatutCandidature.ANNULEE) {
            throw new BusinessException("Transition vers REFUSEE interdite dans cet état (RG18).");
        }
        if (motif == null || motif.isBlank()) {
            throw new BusinessException("Le motif de refus est obligatoire (RG19).");
        }
        c.setStatut(StatutCandidature.REFUSEE);
        c.setMotifRefus(motif);
        Candidature saved = candidatureRepository.save(c);

        notificationService.notifier(c.getEtudiant(), "Candidature refusée",
                "Votre candidature pour '" + c.getOffre().getTitre() + "' a été refusée. Motif : " + motif);
        return saved;
    }

    @Transactional
    public Candidature retirer(Long candidatureId, Long etudiantId) {
        Candidature c = candidatureRepository.findById(candidatureId)
                .orElseThrow(() -> new ResourceNotFoundException("Candidature introuvable"));
        if (!c.getEtudiant().getId().equals(etudiantId)) {
            throw new BusinessException("Accès refusé (RG6).");
        }
        anneeService.assertNotClosed(c.getOffre().getAnneeUniversitaire());
        // RG18: retrait possible tant qu'elle n'est pas ACCEPTEE/CONFIRMEE
        if (!STATUTS_ACTIFS.contains(c.getStatut())) {
            throw new BusinessException("Impossible de retirer une candidature déjà acceptée ou clôturée (RG18).");
        }
        c.setStatut(StatutCandidature.RETIREE);
        return candidatureRepository.save(c);
    }

    @Transactional
    public Convention confirmer(Long candidatureId, Long etudiantId) {
        Candidature c = candidatureRepository.findById(candidatureId)
                .orElseThrow(() -> new ResourceNotFoundException("Candidature introuvable"));
        if (!c.getEtudiant().getId().equals(etudiantId)) {
            throw new BusinessException("Accès refusé (RG6).");
        }
        anneeService.assertNotClosed(c.getOffre().getAnneeUniversitaire());
        if (c.getStatut() != StatutCandidature.ACCEPTEE) {
            throw new BusinessException("Seule une candidature ACCEPTEE peut être confirmée (RG18).");
        }
        int delaiJours = parametreService.getInt("DELAI_CONFIRMATION_JOURS", 7);
        if (c.getDateAcceptation() != null && c.getDateAcceptation().plusDays(delaiJours).isBefore(LocalDateTime.now())) {
            c.setStatut(StatutCandidature.ANNULEE);
            candidatureRepository.save(c);
            throw new BusinessException("Le délai de confirmation de " + delaiJours + " jours est expiré (RG22).");
        }
        // RG23: un seul stage confirmé par type et par année
        if (candidatureRepository.existsConfirmedForTypeAndAnnee(
                etudiantId, c.getOffre().getType(), c.getOffre().getAnneeUniversitaire().getId())) {
            throw new BusinessException("Vous avez déjà confirmé un stage de ce type pour cette année universitaire (RG23).");
        }

        c.setStatut(StatutCandidature.CONFIRMEE);
        c.setDateConfirmation(LocalDateTime.now());
        candidatureRepository.save(c);

        // RG22: annuler automatiquement les autres candidatures acceptées
        List<Candidature> autresAcceptees = candidatureRepository.findByEtudiantIdAndStatutAndIdNot(
                etudiantId, StatutCandidature.ACCEPTEE, c.getId());
        for (Candidature autre : autresAcceptees) {
            autre.setStatut(StatutCandidature.ANNULEE);
        }
        candidatureRepository.saveAll(autresAcceptees);

        // RG13: clôturer l'offre si le nombre de confirmées atteint nombrePlaces
        OffreStage offre = c.getOffre();
        long confirmees = candidatureRepository.countByOffreIdAndStatutIn(
                offre.getId(), List.of(StatutCandidature.CONFIRMEE));
        if (confirmees >= offre.getNombrePlaces()) {
            offre.setStatut(StatutOffre.CLOTUREE);
            offreRepository.save(offre);
        }

        // RG24: création automatique de la convention
        return conventionService.creerDepuisCandidature(c);
    }

    public String resolveEffectiveCvPath(Candidature c) {
        if (c.getCvPath() != null && !c.getCvPath().isBlank()) {
            return c.getCvPath();
        }
        if (c.getEtudiant() != null && c.getEtudiant().getCvPath() != null && !c.getEtudiant().getCvPath().isBlank()) {
            return c.getEtudiant().getCvPath();
        }
        return null;
    }

    private Candidature getOwnedByEntreprise(Long candidatureId, Long entrepriseId) {
        Candidature c = candidatureRepository.findById(candidatureId)
                .orElseThrow(() -> new ResourceNotFoundException("Candidature introuvable"));
        if (!c.getOffre().getEntreprise().getId().equals(entrepriseId)) {
            throw new BusinessException("Accès refusé à cette candidature (RG6).");
        }
        anneeService.assertNotClosed(c.getOffre().getAnneeUniversitaire());
        return c;
    }
}
