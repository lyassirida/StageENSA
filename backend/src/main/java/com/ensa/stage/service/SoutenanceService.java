package com.ensa.stage.service;

import com.ensa.stage.exception.BusinessException;
import com.ensa.stage.exception.ResourceNotFoundException;
import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.RoleJury;
import com.ensa.stage.model.enums.TypeOffre;
import com.ensa.stage.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class SoutenanceService {

    private final SoutenanceRepository soutenanceRepository;
    private final ConventionRepository conventionRepository;
    private final SalleRepository salleRepository;
    private final EnseignantRepository enseignantRepository;
    private final RapportAvancementRepository rapportRepository;
    private final EvaluationTuteurRepository evaluationRepository;
    private final DemandeModificationNoteRepository demandeModifRepository;
    private final CoordinateurRepository coordinateurRepository;
    private final HistoriqueService historiqueService;
    private final ParametreService parametreService;
    private final NotificationService notificationService;
    private final AnneeUniversitaireService anneeService;

    @Transactional
    public Soutenance planifier(Long conventionId, Long salleId, LocalDate dateSoutenance, LocalTime heureDebut,
                                Long presidentId, Long examinateurId, Compte coordinateur) {
        Convention conv = conventionRepository.findById(conventionId)
                .orElseThrow(() -> new ResourceNotFoundException("Convention introuvable"));
        if (!(coordinateur instanceof Coordinateur coord) ||
                !conv.getEtudiant().getFiliere().getId().equals(coord.getFiliere().getId())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Vous ne pouvez planifier une soutenance que pour votre filière (RG6).");
        }
        anneeService.assertNotClosed(conv.getAnneeUniversitaire());

        // RG37: Seuls les PFE donnent lieu à une soutenance
        if (conv.getCandidature().getOffre().getType() != TypeOffre.PFE) {
            throw new BusinessException("Seuls les stages de type PFE donnent lieu à une soutenance (RG37).");
        }
        if (soutenanceRepository.existsByConventionId(conventionId)) {
            throw new BusinessException("Une soutenance est déjà planifiée pour ce stage.");
        }
        // RG38: Rapport final déposé et soutenance après la fin du stage
        if (!rapportRepository.existsByConventionIdAndEstFinalTrue(conventionId)) {
            throw new BusinessException("Le rapport final (PDF) doit être déposé avant de programmer la soutenance (RG38).");
        }
        if (!dateSoutenance.isAfter(conv.getDateFin())) {
            throw new BusinessException("La soutenance doit avoir lieu après la date de fin du stage (RG38).");
        }
        if (conv.getEncadrant() == null) {
            throw new BusinessException("Un encadrant pédagogique doit être affecté avant la planification (RG31, RG39).");
        }

        // RG39: Exactement 3 enseignants distincts dont l'encadrant
        Long encadrantId = conv.getEncadrant().getId();
        Set<Long> juryIds = new HashSet<>(Arrays.asList(encadrantId, presidentId, examinateurId));
        if (juryIds.size() != 3) {
            throw new BusinessException("Le jury doit comprendre exactement 3 enseignants distincts, dont l'encadrant (RG39).");
        }

        Salle salle = salleRepository.findById(salleId)
                .orElseThrow(() -> new ResourceNotFoundException("Salle introuvable"));
        Enseignant president = enseignantRepository.findById(presidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Président du jury introuvable"));
        Enseignant examinateur = enseignantRepository.findById(examinateurId)
                .orElseThrow(() -> new ResourceNotFoundException("Examinateur introuvable"));

        int duree = parametreService.getInt("DUREE_SOUTENANCE_MINUTES", 45);
        LocalTime heureFin = heureDebut.plusMinutes(duree);

        // RG40: Conflit de salle
        List<Soutenance> memeSalle = soutenanceRepository.findByDateSoutenanceAndSalleId(dateSoutenance, salleId);
        for (Soutenance exist : memeSalle) {
            if (chevauche(heureDebut, heureFin, exist.getHeureDebut(), exist.getHeureDebut().plusMinutes(exist.getDureeMinutes()))) {
                throw new BusinessException("Conflit de salle : " + salle.getNom() + " est déjà occupée sur ce créneau (RG40).");
            }
        }

        // RG40: Conflit d'enseignant
        List<Soutenance> memejour = soutenanceRepository.findByDateSoutenance(dateSoutenance);
        for (Soutenance exist : memejour) {
            if (chevauche(heureDebut, heureFin, exist.getHeureDebut(), exist.getHeureDebut().plusMinutes(exist.getDureeMinutes()))) {
                for (JuryMembre jm : exist.getJury()) {
                    if (juryIds.contains(jm.getEnseignant().getId())) {
                        throw new BusinessException("Conflit de jury : l'enseignant " + jm.getEnseignant().getPrenom() + " " + jm.getEnseignant().getNom() + " appartient déjà à un jury sur ce créneau (RG40).");
                    }
                }
            }
        }

        Soutenance s = Soutenance.builder()
                .convention(conv)
                .salle(salle)
                .dateSoutenance(dateSoutenance)
                .heureDebut(heureDebut)
                .dureeMinutes(duree)
                .build();

        s.getJury().add(JuryMembre.builder().soutenance(s).enseignant(conv.getEncadrant()).roleJury(RoleJury.ENCADRANT).build());
        s.getJury().add(JuryMembre.builder().soutenance(s).enseignant(president).roleJury(RoleJury.PRESIDENT).build());
        s.getJury().add(JuryMembre.builder().soutenance(s).enseignant(examinateur).roleJury(RoleJury.EXAMINATEUR).build());

        Soutenance saved = soutenanceRepository.save(s);

        // F6.4: Notification étudiant et membres du jury
        String msg = "Soutenance planifiée le " + dateSoutenance + " à " + heureDebut + " en salle " + salle.getNom() + ".";
        notificationService.notifier(conv.getEtudiant(), "Soutenance planifiée", msg);
        for (JuryMembre jm : saved.getJury()) {
            notificationService.notifier(jm.getEnseignant(), "Convocation jury de soutenance",
                    msg + " Étudiant : " + conv.getEtudiant().getPrenom() + " " + conv.getEtudiant().getNom());
        }
        return saved;
    }

    @Transactional
    public Soutenance saisirNote(Long soutenanceId, Long enseignantId, Double note) {
        Soutenance s = soutenanceRepository.findById(soutenanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Soutenance introuvable"));
        anneeService.assertNotClosed(s.getConvention().getAnneeUniversitaire());
        if (s.isNotesVerrouillees()) {
            throw new BusinessException("Les notes sont verrouillées après validation du PV. Faites une demande motivée (RG43).");
        }
        if (note == null || note < 0.0 || note > 20.0) {
            throw new BusinessException("La note doit être comprise entre 0 et 20 (RG41).");
        }

        JuryMembre membre = s.getJury().stream()
                .filter(j -> j.getEnseignant().getId().equals(enseignantId))
                .findFirst()
                .orElseThrow(() -> new BusinessException("Vous n'êtes pas membre de ce jury (RG6)."));

        membre.setNote(note);
        calculerNoteFinale(s);
        return soutenanceRepository.save(s);
    }

    @Transactional
    public Soutenance validerPv(Long soutenanceId, Compte coordinateur) {
        Soutenance s = soutenanceRepository.findById(soutenanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Soutenance introuvable"));
        assertSameFiliere(s, coordinateur);
        anneeService.assertNotClosed(s.getConvention().getAnneeUniversitaire());
        if (s.isPvValide() || s.isNotesVerrouillees()) {
            throw new BusinessException("Le procès-verbal a déjà été validé et les notes sont verrouillées (RG43).");
        }
        boolean toutesNotes = s.getJury().size() == 3 && s.getJury().stream().allMatch(j -> j.getNote() != null);
        if (!toutesNotes) {
            throw new BusinessException("Tous les membres du jury doivent saisir leur note avant de valider le PV.");
        }
        calculerNoteFinale(s);
        s.setPvValide(true);
        s.setNotesVerrouillees(true); // RG43
        Soutenance saved = soutenanceRepository.save(s);

        // RG45: historisation de la validation du PV
        historiqueService.enregistrer("SOUTENANCE_PV", saved.getId(), "VALIDEE", null, coordinateur);

        // RG44: notification des personnes concernées (étudiant et membres du jury)
        Convention conv = saved.getConvention();
        String msgEtudiant = saved.getNoteFinale() != null
                ? "Le procès-verbal de votre soutenance PFE a été validé. Note finale : "
                        + saved.getNoteFinale() + "/20"
                        + (saved.getMention() != null ? " (" + saved.getMention() + ")." : ".")
                : "Le procès-verbal de votre soutenance PFE a été validé. Votre note finale est en attente de l'évaluation du tuteur entreprise (RG41).";
        notificationService.notifier(conv.getEtudiant(), "PV de soutenance validé", msgEtudiant);
        for (JuryMembre jm : saved.getJury()) {
            notificationService.notifier(jm.getEnseignant(), "PV de soutenance validé",
                    "Le procès-verbal de soutenance de " + conv.getEtudiant().getPrenom() + " " + conv.getEtudiant().getNom()
                            + " a été validé et les notes sont désormais verrouillées (RG43).");
        }
        return saved;
    }

    @Transactional
    public DemandeModificationNote demanderModification(Long soutenanceId, Long enseignantId, String motif, Double nouvelleNote) {
        Soutenance s = soutenanceRepository.findById(soutenanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Soutenance introuvable"));
        anneeService.assertNotClosed(s.getConvention().getAnneeUniversitaire());
        boolean isMember = s.getJury().stream()
                .anyMatch(j -> j.getEnseignant().getId().equals(enseignantId));
        if (!isMember) {
            throw new AccessDeniedException("Vous n'êtes pas membre de ce jury (RG6).");
        }
        if (!s.isNotesVerrouillees()) {
            throw new BusinessException("Les notes ne sont pas encore verrouillées : modifiez votre note directement (RG43).");
        }
        if (motif == null || motif.isBlank()) {
            throw new BusinessException("Un motif est obligatoire pour modifier une note verrouillée (RG43).");
        }
        if (nouvelleNote == null || nouvelleNote < 0.0 || nouvelleNote > 20.0) {
            throw new BusinessException("La nouvelle note doit être comprise entre 0 et 20 (RG41, RG43).");
        }
        Enseignant ens = enseignantRepository.findById(enseignantId)
                .orElseThrow(() -> new ResourceNotFoundException("Enseignant introuvable"));
        DemandeModificationNote d = DemandeModificationNote.builder()
                .soutenance(s)
                .demandeur(ens)
                .motif(motif.trim())
                .nouvelleNote(nouvelleNote)
                .statut("EN_ATTENTE")
                .build();
        DemandeModificationNote saved = demandeModifRepository.save(d);

        // RG44: notifier le coordinateur de la filière concernée
        Long filiereId = s.getConvention().getEtudiant().getFiliere().getId();
        for (Coordinateur coord : coordinateurRepository.findByFiliereId(filiereId)) {
            notificationService.notifier(coord, "Demande de modification de note",
                    ens.getPrenom() + " " + ens.getNom() + " demande la modification de sa note pour la soutenance de "
                            + s.getConvention().getEtudiant().getPrenom() + " " + s.getConvention().getEtudiant().getNom()
                            + " (nouvelle note : " + nouvelleNote + "/20).");
        }
        return saved;
    }

    @Transactional
    public DemandeModificationNote traiterDemandeModification(Long demandeId, boolean approuver, Compte coordinateur) {
        DemandeModificationNote d = demandeModifRepository.findById(demandeId)
                .orElseThrow(() -> new ResourceNotFoundException("Demande introuvable"));
        Soutenance s = d.getSoutenance();
        assertSameFiliere(s, coordinateur);
        anneeService.assertNotClosed(s.getConvention().getAnneeUniversitaire());
        if (!"EN_ATTENTE".equals(d.getStatut())) {
            throw new BusinessException("Cette demande de modification a déjà été traitée (RG43).");
        }

        if (approuver) {
            if (d.getNouvelleNote() == null || d.getNouvelleNote() < 0.0 || d.getNouvelleNote() > 20.0) {
                throw new BusinessException("La nouvelle note doit être comprise entre 0 et 20 (RG41, RG43).");
            }
            JuryMembre membre = s.getJury().stream()
                    .filter(j -> j.getEnseignant().getId().equals(d.getDemandeur().getId()))
                    .findFirst()
                    .orElseThrow(() -> new BusinessException("Le demandeur ne fait pas partie du jury de cette soutenance (RG43)."));
            membre.setNote(d.getNouvelleNote());
            s.setPvValide(true);
            s.setNotesVerrouillees(true); // Preserve RG43 lock
            calculerNoteFinale(s);
            soutenanceRepository.save(s);
            d.setStatut("APPROUVEE");
        } else {
            d.setStatut("REFUSEE");
        }
        DemandeModificationNote saved = demandeModifRepository.save(d);

        // RG45: historisation de la validation ou du refus
        historiqueService.enregistrer("DEMANDE_MODIFICATION_NOTE", saved.getId(), saved.getStatut(), saved.getMotif(), coordinateur);

        // RG44: notifier l'enseignant demandeur (et l'étudiant en cas d'approbation modifiant la note finale)
        Convention conv = s.getConvention();
        String etuName = conv.getEtudiant().getPrenom() + " " + conv.getEtudiant().getNom();
        notificationService.notifier(saved.getDemandeur(),
                approuver ? "Demande de modification approuvée" : "Demande de modification refusée",
                approuver
                        ? "Votre demande de modification de note pour " + etuName + " a été approuvée (note mise à jour : " + saved.getNouvelleNote() + "/20)."
                        : "Votre demande de modification de note pour " + etuName + " a été refusée.");
        if (approuver) {
            String msgEtudiant = s.getNoteFinale() != null
                    ? "Suite à une demande motivée approuvée par le coordinateur, votre note finale de soutenance est désormais "
                            + s.getNoteFinale() + "/20"
                            + (s.getMention() != null ? " (" + s.getMention() + ")." : ".")
                    : "Suite à une demande motivée approuvée par le coordinateur, la note du jury a été mise à jour. Votre note finale reste en attente de l'évaluation du tuteur entreprise (RG41).";
            notificationService.notifier(conv.getEtudiant(), "Note de soutenance mise à jour", msgEtudiant);
        }
        return saved;
    }

    private void assertSameFiliere(Soutenance s, Compte coordinateur) {
        if (!(coordinateur instanceof Coordinateur coord)
                || !s.getConvention().getEtudiant().getFiliere().getId().equals(coord.getFiliere().getId())) {
            throw new AccessDeniedException("Vous ne pouvez gérer que les soutenances de votre filière (RG6).");
        }
    }

    @Transactional
    public void recalculerNoteSiComplete(Long conventionId) {
        soutenanceRepository.findByConventionId(conventionId).ifPresent(s -> {
            boolean etaitEnAttente = s.getNoteFinale() == null;
            calculerNoteFinale(s);
            if (s.getNoteFinale() != null) {
                Soutenance saved = soutenanceRepository.save(s);
                if (saved.isPvValide() && etaitEnAttente) {
                    Convention conv = saved.getConvention();
                    notificationService.notifier(
                            conv.getEtudiant(),
                            "Note finale de soutenance disponible",
                            "L'évaluation du tuteur entreprise a été enregistrée. Votre note finale de soutenance PFE est désormais "
                                    + saved.getNoteFinale() + "/20"
                                    + (saved.getMention() != null ? " (" + saved.getMention() + ")." : "."));
                }
            }
        });
    }

    private void calculerNoteFinale(Soutenance s) {
        double poidJury = parametreService.getDouble("POIDS_JURY_PFE", 0.60);
        double poidTuteur = parametreService.getDouble("POIDS_TUTEUR_PFE", 0.40);

        List<Double> notesJury = s.getJury().stream().map(JuryMembre::getNote).filter(Objects::nonNull).toList();
        if (notesJury.size() < 3) {
            s.setNoteFinale(null);
            s.setAdmis(null);
            s.setMention(null);
            return;
        }

        Optional<EvaluationTuteur> evalOpt = evaluationRepository.findByConventionId(s.getConvention().getId());
        if (evalOpt.isEmpty()) {
            // RG41: Ne jamais remplacer l'évaluation du tuteur manquante par la moyenne du jury
            s.setNoteFinale(null);
            s.setAdmis(null);
            s.setMention(null);
            return;
        }

        double moyenneJury = notesJury.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        double noteTuteur = evalOpt.get().getNoteGlobale();

        double finale = Math.round((moyenneJury * poidJury + noteTuteur * poidTuteur) * 100.0) / 100.0;
        s.setNoteFinale(finale);
        s.setAdmis(finale >= 10.0);
        s.setMention(determinerMention(finale));
    }

    public String determinerMention(double note) {
        if (note < 10.0) return "Ajourné";
        if (note < 12.0) return "Passable";
        if (note < 14.0) return "Assez Bien";
        if (note < 16.0) return "Bien";
        return "Très Bien";
    }

    private boolean chevauche(LocalTime start1, LocalTime end1, LocalTime start2, LocalTime end2) {
        return start1.isBefore(end2) && start2.isBefore(end1);
    }
}
