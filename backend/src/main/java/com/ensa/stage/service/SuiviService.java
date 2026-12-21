package com.ensa.stage.service;

import com.ensa.stage.exception.BusinessException;
import com.ensa.stage.exception.ResourceNotFoundException;
import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.StatutConvention;
import com.ensa.stage.model.enums.TypeOffre;
import com.ensa.stage.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
public class SuiviService {

    private final ConventionRepository conventionRepository;
    private final RapportAvancementRepository rapportRepository;
    private final CommentaireRapportRepository commentaireRepository;
    private final EvaluationTuteurRepository evaluationRepository;
    private final ParametreService parametreService;
    private final AnneeUniversitaireService anneeService;
    private final AuthorizationService authorizationService;
    private final SoutenanceService soutenanceService;

    public void assertCanDeposerRapport(Long conventionId, Long etudiantId, boolean estFinal) {
        Convention conv = conventionRepository.findById(conventionId)
                .orElseThrow(() -> new ResourceNotFoundException("Convention introuvable"));
        validateDeposerRapportPreconditions(conv, etudiantId, estFinal);
    }

    private void validateDeposerRapportPreconditions(Convention conv, Long etudiantId, boolean estFinal) {
        if (!conv.getEtudiant().getId().equals(etudiantId)) {
            throw new BusinessException("Accès refusé (RG6).");
        }
        anneeService.assertNotClosed(conv.getAnneeUniversitaire());
        if (conv.getStatut() != StatutConvention.SIGNEE) {
            throw new BusinessException("Le stage ne peut pas démarrer sans convention SIGNEE (RG27).");
        }
        // RG34: entre dateDebut et dateFin + 15 jours
        int graceDays = parametreService.getInt("DELAI_APRES_FIN_RAPPORT_JOURS", 15);
        LocalDate today = LocalDate.now();
        if (!estFinal && (today.isBefore(conv.getDateDebut()) || today.isAfter(conv.getDateFin().plusDays(graceDays)))) {
            throw new BusinessException("Un rapport d'avancement ne peut être déposé qu'entre le début du stage et " + graceDays + " jours après la fin (RG34).");
        }
    }

    @Transactional
    public RapportAvancement deposerRapport(Long conventionId, Long etudiantId, String titre, String resume,
                                            String fichierPath, boolean estFinal) {
        Convention conv = conventionRepository.findById(conventionId)
                .orElseThrow(() -> new ResourceNotFoundException("Convention introuvable"));
        validateDeposerRapportPreconditions(conv, etudiantId, estFinal);

        RapportAvancement r = RapportAvancement.builder()
                .convention(conv)
                .titre(titre)
                .resume(resume)
                .fichierPath(fichierPath)
                .estFinal(estFinal)
                .build();
        return rapportRepository.save(r);
    }

    @Transactional
    public CommentaireRapport ajouterCommentaire(Long rapportId, Compte auteur, String contenu) {
        RapportAvancement rapport = rapportRepository.findById(rapportId)
                .orElseThrow(() -> new ResourceNotFoundException("Rapport introuvable"));
        authorizationService.assertCanCommentRapport(rapport.getConvention(), auteur);
        anneeService.assertNotClosed(rapport.getConvention().getAnneeUniversitaire());
        if (contenu == null || contenu.isBlank()) {
            throw new BusinessException("Le commentaire ne peut pas être vide.");
        }
        // RG35: horodaté automatiquement, pas de suppression possible
        CommentaireRapport c = CommentaireRapport.builder()
                .rapport(rapport)
                .auteur(auteur)
                .contenu(contenu.trim())
                .build();
        CommentaireRapport saved = commentaireRepository.save(c);
        rapport.getCommentaires().add(saved);
        return saved;
    }

    @Transactional
    public EvaluationTuteur evaluerStagiaire(Long conventionId, Long entrepriseId, Double noteTechnique,
                                             Double noteAutonomie, Double noteCommunication, Double noteIntegration,
                                             String appreciation) {
        Convention conv = conventionRepository.findById(conventionId)
                .orElseThrow(() -> new ResourceNotFoundException("Convention introuvable"));
        if (!conv.getEntreprise().getId().equals(entrepriseId)) {
            throw new BusinessException("Accès refusé (RG6).");
        }
        anneeService.assertNotClosed(conv.getAnneeUniversitaire());
        // RG36: après la date de fin du stage, unique par stage, critères 0..20
        if (LocalDate.now().isBefore(conv.getDateFin())) {
            throw new BusinessException("L'évaluation du tuteur n'est possible qu'après la date de fin du stage (RG36).");
        }
        if (evaluationRepository.existsByConventionId(conventionId)) {
            throw new BusinessException("Ce stage a déjà été évalué par le tuteur (RG36).");
        }
        validerNote(noteTechnique);
        validerNote(noteAutonomie);
        validerNote(noteCommunication);
        validerNote(noteIntegration);

        double globale = (noteTechnique + noteAutonomie + noteCommunication + noteIntegration) / 4.0;
        EvaluationTuteur eval = EvaluationTuteur.builder()
                .convention(conv)
                .noteTechnique(noteTechnique)
                .noteAutonomie(noteAutonomie)
                .noteCommunication(noteCommunication)
                .noteIntegration(noteIntegration)
                .noteGlobale(Math.round(globale * 100.0) / 100.0)
                .appreciation(appreciation)
                .build();
        EvaluationTuteur saved = evaluationRepository.save(eval);
        if (conv.getCandidature() != null
                && conv.getCandidature().getOffre() != null
                && conv.getCandidature().getOffre().getType() == TypeOffre.PFE) {
            soutenanceService.recalculerNoteSiComplete(conventionId);
        }
        return saved;
    }

    private void validerNote(Double n) {
        if (n == null || n < 0.0 || n > 20.0) {
            throw new BusinessException("Chaque critère d'évaluation doit être noté entre 0 et 20 (RG36).");
        }
    }
}
