package com.ensa.stage.service;

import com.ensa.stage.exception.BusinessException;
import com.ensa.stage.exception.ResourceNotFoundException;
import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.StatutOffre;
import com.ensa.stage.model.enums.TypeOffre;
import com.ensa.stage.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OffreService {

    private final OffreStageRepository offreRepository;
    private final EntrepriseRepository entrepriseRepository;
    private final FiliereRepository filiereRepository;
    private final AnneeUniversitaireRepository anneeRepository;
    private final CandidatureRepository candidatureRepository;
    private final CoordinateurRepository coordinateurRepository;
    private final ParametreService parametreService;
    private final HistoriqueService historiqueService;
    private final NotificationService notificationService;
    private final AnneeUniversitaireService anneeService;

    @Transactional
    public OffreStage creerOffre(Long entrepriseId, OffreStage input, Set<Long> filiereIds, boolean soumettre) {
        Entreprise ent = entrepriseRepository.findById(entrepriseId)
                .orElseThrow(() -> new ResourceNotFoundException("Entreprise introuvable"));
        if (!ent.isValidee()) {
            throw new BusinessException("Votre compte entreprise n'est pas encore validé par le coordinateur (RG3).");
        }
        AnneeUniversitaire annee = anneeService.getActiveOpenYear();

        validerReglesOffre(input.getTitre(), input.getDescription(), input.getLieu(), input.getNombrePlaces(),
                input.getType(), input.getDureeMois(), input.getDateDebut(), input.getDateFin(), input.getDateLimite(), filiereIds);

        Set<Filiere> filieres = resolveAndValidateFilieres(filiereIds);

        OffreStage offre = OffreStage.builder()
                .titre(input.getTitre().trim())
                .description(input.getDescription().trim())
                .descriptionComplementaire(input.getDescriptionComplementaire())
                .type(input.getType())
                .dureeMois(input.getDureeMois())
                .dateDebut(input.getDateDebut())
                .dateFin(input.getDateFin())
                .lieu(input.getLieu().trim())
                .competencesDemandees(input.getCompetencesDemandees())
                .nombrePlaces(input.getNombrePlaces())
                .dateLimite(input.getDateLimite())
                .statut(soumettre ? StatutOffre.EN_ATTENTE : StatutOffre.BROUILLON)
                .entreprise(ent)
                .anneeUniversitaire(annee)
                .filieresConcernees(filieres)
                .build();

        OffreStage saved = offreRepository.save(offre);
        if (soumettre) {
            notifierCoordinateurs(saved);
        }
        return saved;
    }

    @Transactional
    public OffreStage modifierOffre(Long offreId, Long entrepriseId, OffreStage input, Set<Long> filiereIds) {
        OffreStage offre = offreRepository.findById(offreId)
                .orElseThrow(() -> new ResourceNotFoundException("Offre introuvable"));
        if (!offre.getEntreprise().getId().equals(entrepriseId)) {
            throw new AccessDeniedException("Accès refusé à cette offre (RG6).");
        }
        anneeService.assertNotClosed(offre.getAnneeUniversitaire());

        if (offre.getStatut() == StatutOffre.PUBLIEE) {
            // RG12: Seules la description complémentaire et la date limite peuvent évoluer
            assertPublishedImmutableFieldsUnchanged(offre, input, filiereIds);
            boolean modified = false;
            if (input.getDateLimite() != null) {
                if (!input.getDateLimite().isAfter(LocalDate.now()) || !input.getDateLimite().isBefore(offre.getDateDebut())) {
                    throw new BusinessException("La date limite doit être postérieure à aujourd'hui et antérieure au début du stage (RG10).");
                }
                if (!Objects.equals(offre.getDateLimite(), input.getDateLimite())) {
                    offre.setDateLimite(input.getDateLimite());
                    modified = true;
                }
            }
            if (input.getDescriptionComplementaire() != null
                    && !Objects.equals(offre.getDescriptionComplementaire(), input.getDescriptionComplementaire())) {
                offre.setDescriptionComplementaire(input.getDescriptionComplementaire());
                modified = true;
            }
            OffreStage saved = offreRepository.save(offre);
            if (modified) {
                notifierCandidatsOffreModifiee(saved);
            }
            return saved;
        }

        if (offre.getStatut() == StatutOffre.EN_ATTENTE) {
            throw new BusinessException("Une offre en attente de validation ne peut pas être modifiée (RG9).");
        }

        if (offre.getStatut() == StatutOffre.CLOTUREE) {
            throw new BusinessException("Une offre clôturée ne peut plus être modifiée.");
        }

        // BROUILLON or REFUSEE (validate everything before transitioning REFUSEE -> BROUILLON per RG9)
        validerReglesOffre(input.getTitre(), input.getDescription(), input.getLieu(), input.getNombrePlaces(),
                input.getType(), input.getDureeMois(), input.getDateDebut(), input.getDateFin(), input.getDateLimite(), filiereIds);
        Set<Filiere> filieres = resolveAndValidateFilieres(filiereIds);

        if (offre.getStatut() == StatutOffre.REFUSEE) {
            // RG9: retour à BROUILLON lors de la correction
            offre.setStatut(StatutOffre.BROUILLON);
            offre.setMotifRefus(null);
        }

        offre.setTitre(input.getTitre().trim());
        offre.setDescription(input.getDescription().trim());
        offre.setDescriptionComplementaire(input.getDescriptionComplementaire());
        offre.setType(input.getType());
        offre.setDureeMois(input.getDureeMois());
        offre.setDateDebut(input.getDateDebut());
        offre.setDateFin(input.getDateFin());
        offre.setLieu(input.getLieu().trim());
        offre.setCompetencesDemandees(input.getCompetencesDemandees());
        offre.setNombrePlaces(input.getNombrePlaces());
        offre.setDateLimite(input.getDateLimite());
        offre.setFilieresConcernees(filieres);

        return offreRepository.save(offre);
    }

    @Transactional
    public OffreStage soumettreOffre(Long offreId, Long entrepriseId) {
        OffreStage offre = offreRepository.findById(offreId)
                .orElseThrow(() -> new ResourceNotFoundException("Offre introuvable"));
        if (!offre.getEntreprise().getId().equals(entrepriseId)) {
            throw new AccessDeniedException("Accès refusé à cette offre (RG6).");
        }
        anneeService.assertNotClosed(offre.getAnneeUniversitaire());
        if (offre.getStatut() != StatutOffre.BROUILLON) {
            throw new BusinessException("Seule une offre en brouillon peut être soumise pour validation. Corrigez d'abord une offre refusée pour la remettre en brouillon (RG9).");
        }
        Set<Long> filiereIds = offre.getFilieresConcernees().stream()
                .map(Filiere::getId)
                .collect(Collectors.toSet());
        validerReglesOffre(offre.getTitre(), offre.getDescription(), offre.getLieu(), offre.getNombrePlaces(),
                offre.getType(), offre.getDureeMois(), offre.getDateDebut(), offre.getDateFin(), offre.getDateLimite(), filiereIds);
        offre.setStatut(StatutOffre.EN_ATTENTE);
        offre.setMotifRefus(null);
        OffreStage saved = offreRepository.save(offre);
        notifierCoordinateurs(saved);
        return saved;
    }

    @Transactional
    public OffreStage validerOuRefuser(Long offreId, boolean approuver, String motif, Compte coordinateur) {
        OffreStage offre = offreRepository.findById(offreId)
                .orElseThrow(() -> new ResourceNotFoundException("Offre introuvable"));
        if (!(coordinateur instanceof Coordinateur coord) ||
                offre.getFilieresConcernees().stream().noneMatch(f -> f.getId().equals(coord.getFiliere().getId()))) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Vous ne pouvez valider ou refuser que les offres destinées à votre filière (RG6).");
        }
        anneeService.assertNotClosed(offre.getAnneeUniversitaire());
        if (offre.getStatut() != StatutOffre.EN_ATTENTE) {
            throw new BusinessException("L'offre doit être EN_ATTENTE pour être validée ou refusée (RG9).");
        }
        if (!approuver && (motif == null || motif.isBlank())) {
            throw new BusinessException("Le motif de refus est obligatoire (RG9).");
        }
        offre.setStatut(approuver ? StatutOffre.PUBLIEE : StatutOffre.REFUSEE);
        offre.setMotifRefus(approuver ? null : motif);
        OffreStage saved = offreRepository.save(offre);

        historiqueService.enregistrer("OFFRE", offreId, approuver ? "VALIDEE" : "REFUSEE", motif, coordinateur);
        notificationService.notifier(offre.getEntreprise(),
                approuver ? "Offre publiée" : "Offre refusée",
                approuver ? "Votre offre '" + offre.getTitre() + "' a été validée et publiée."
                          : "Votre offre '" + offre.getTitre() + "' a été refusée. Motif : " + motif);
        return saved;
    }

    @Transactional
    public void supprimerOuCloturer(Long offreId, Long entrepriseId) {
        OffreStage offre = offreRepository.findById(offreId)
                .orElseThrow(() -> new ResourceNotFoundException("Offre introuvable"));
        if (!offre.getEntreprise().getId().equals(entrepriseId)) {
            throw new AccessDeniedException("Accès refusé à cette offre (RG6).");
        }
        anneeService.assertNotClosed(offre.getAnneeUniversitaire());
        long nbCands = candidatureRepository.countByOffreId(offreId);
        if (nbCands > 0) {
            // RG14: Ne peut pas être supprimée -> clôturée
            offre.setStatut(StatutOffre.CLOTUREE);
            offreRepository.save(offre);
        } else {
            offreRepository.delete(offre);
        }
    }

    public Page<OffreStage> getCatalogueEtudiant(Long filiereId, TypeOffre type, String ville,
                                                 String entreprise, String competence, String q, Pageable pageable) {
        return offreRepository.searchCatalogue(
                LocalDate.now(),
                filiereId,
                type,
                emptyToNull(ville),
                emptyToNull(entreprise),
                emptyToNull(competence),
                emptyToNull(q),
                pageable);
    }

    private Set<Filiere> resolveAndValidateFilieres(Set<Long> filiereIds) {
        if (filiereIds == null || filiereIds.isEmpty()) {
            throw new BusinessException("Au moins une filière concernée est requise (RG7).");
        }
        Set<Filiere> filieres = new HashSet<>(filiereRepository.findAllById(filiereIds));
        if (filieres.isEmpty() || filieres.size() != filiereIds.size()) {
            throw new BusinessException("Une ou plusieurs filières sélectionnées sont invalides (RG7).");
        }
        return filieres;
    }

    private void assertPublishedImmutableFieldsUnchanged(OffreStage offre, OffreStage input, Set<Long> filiereIds) {
        if (input.getType() != null && input.getType() != offre.getType()) {
            throw new BusinessException("Une offre publiée ne permet pas de modifier le type (RG12).");
        }
        if (input.getDureeMois() != null && !input.getDureeMois().equals(offre.getDureeMois())) {
            throw new BusinessException("Une offre publiée ne permet pas de modifier la durée (RG12).");
        }
        if (input.getDateDebut() != null && !input.getDateDebut().equals(offre.getDateDebut())) {
            throw new BusinessException("Une offre publiée ne permet pas de modifier la date de début (RG12).");
        }
        if (input.getDateFin() != null && !input.getDateFin().equals(offre.getDateFin())) {
            throw new BusinessException("Une offre publiée ne permet pas de modifier la date de fin (RG12).");
        }
        if (input.getTitre() != null && !input.getTitre().equals(offre.getTitre())) {
            throw new BusinessException("Une offre publiée ne permet pas de modifier le titre (RG12).");
        }
        if (input.getDescription() != null && !input.getDescription().equals(offre.getDescription())) {
            throw new BusinessException("Une offre publiée ne permet pas de modifier la description principale (RG12).");
        }
        if (input.getLieu() != null && !input.getLieu().equals(offre.getLieu())) {
            throw new BusinessException("Une offre publiée ne permet pas de modifier le lieu (RG12).");
        }
        if (input.getNombrePlaces() != null && !input.getNombrePlaces().equals(offre.getNombrePlaces())) {
            throw new BusinessException("Une offre publiée ne permet pas de modifier le nombre de places (RG12).");
        }
        if (input.getCompetencesDemandees() != null
                && !Objects.equals(emptyToNull(input.getCompetencesDemandees()), emptyToNull(offre.getCompetencesDemandees()))) {
            throw new BusinessException("Une offre publiée ne permet pas de modifier les compétences demandées (RG12).");
        }
        if (filiereIds != null) {
            Set<Long> currentIds = offre.getFilieresConcernees().stream()
                    .map(Filiere::getId)
                    .collect(Collectors.toSet());
            if (!currentIds.equals(filiereIds)) {
                throw new BusinessException("Une offre publiée ne permet pas de modifier les filières concernées (RG12).");
            }
        }
    }

    private String emptyToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    private void validerReglesOffre(String titre, String description, String lieu, Integer nombrePlaces,
                                    TypeOffre type, Integer dureeMois, LocalDate debut, LocalDate fin,
                                    LocalDate dateLimite, Set<Long> filiereIds) {
        if (titre == null || titre.isBlank()) {
            throw new BusinessException("Le titre de l'offre est obligatoire.");
        }
        if (description == null || description.isBlank()) {
            throw new BusinessException("La description de l'offre est obligatoire.");
        }
        if (lieu == null || lieu.isBlank()) {
            throw new BusinessException("Le lieu du stage est obligatoire.");
        }
        if (nombrePlaces == null || nombrePlaces < 1) {
            throw new BusinessException("Le nombre de places doit être au moins égal à 1.");
        }
        if (type == null) {
            throw new BusinessException("Le type d'offre est obligatoire.");
        }
        if (filiereIds == null || filiereIds.isEmpty()) {
            throw new BusinessException("Au moins une filière concernée est requise (RG7).");
        }
        if (dureeMois == null) throw new BusinessException("La durée est obligatoire.");

        // RG8 + RG46 (paramétrable)
        switch (type) {
            case STAGE_INITIATION -> {
                int min = parametreService.getInt("DUREE_MIN_INITIATION", 1);
                int max = parametreService.getInt("DUREE_MAX_INITIATION", 2);
                if (dureeMois < min || dureeMois > max) {
                    throw new BusinessException("Un stage d'initiation doit durer entre " + min + " et " + max + " mois (RG8).");
                }
            }
            case STAGE_ETE -> {
                int min = parametreService.getInt("DUREE_MIN_ETE", 2);
                int max = parametreService.getInt("DUREE_MAX_ETE", 3);
                if (dureeMois < min || dureeMois > max) {
                    throw new BusinessException("Un stage d'été doit durer entre " + min + " et " + max + " mois (RG8).");
                }
            }
            case PFE -> {
                int min = parametreService.getInt("DUREE_MIN_PFE", 4);
                int max = parametreService.getInt("DUREE_MAX_PFE", 6);
                if (dureeMois < min || dureeMois > max) {
                    throw new BusinessException("Un PFE doit durer entre " + min + " et " + max + " mois (RG8).");
                }
            }
        }

        if (dateLimite == null || !dateLimite.isAfter(LocalDate.now())) {
            throw new BusinessException("La date limite de candidature doit être postérieure à aujourd'hui (RG10).");
        }
        if (debut == null || !dateLimite.isBefore(debut)) {
            throw new BusinessException("La date limite doit être antérieure à la date de début du stage (RG10).");
        }
        if (fin == null || !fin.isAfter(debut)) {
            throw new BusinessException("La date de fin doit être postérieure à la date de début.");
        }
    }

    private void notifierCoordinateurs(OffreStage offre) {
        for (Filiere f : offre.getFilieresConcernees()) {
            List<Coordinateur> coords = coordinateurRepository.findByFiliereId(f.getId());
            for (Coordinateur c : coords) {
                notificationService.notifier(c, "Nouvelle offre en attente",
                        "L'entreprise " + offre.getEntreprise().getRaisonSociale() + " a soumis l'offre : " + offre.getTitre());
            }
        }
    }

    private void notifierCandidatsOffreModifiee(OffreStage offre) {
        Set<Long> notifiedStudentIds = new HashSet<>();
        for (Candidature candidature : candidatureRepository.findByOffreIdOrderByDateCandidatureDesc(offre.getId())) {
            Etudiant etudiant = candidature.getEtudiant();
            if (etudiant != null && notifiedStudentIds.add(etudiant.getId())) {
                notificationService.notifier(etudiant, "Offre modifiée",
                        "L'offre '" + offre.getTitre() + "' de " + offre.getEntreprise().getRaisonSociale()
                                + " à laquelle vous avez postulé a été mise à jour.");
            }
        }
    }
}
