package com.ensa.stage.service;

import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.StatutCandidature;
import com.ensa.stage.model.enums.StatutConvention;
import com.ensa.stage.model.enums.StatutOffre;
import com.ensa.stage.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class SchedulerService {

    private final OffreStageRepository offreRepository;
    private final CandidatureRepository candidatureRepository;
    private final ConventionRepository conventionRepository;
    private final RapportAvancementRepository rapportRepository;
    private final CoordinateurRepository coordinateurRepository;
    private final ParametreService parametreService;
    private final NotificationService notificationService;

    /**
     * RG13 : Clôture automatique des offres dont la date limite est dépassée.
     */
    @Scheduled(cron = "0 0 1 * * *")
    @Transactional
    public void cloturerOffresExpirees() {
        List<OffreStage> expirees = offreRepository.findByStatutAndDateLimiteBefore(StatutOffre.PUBLIEE, LocalDate.now());
        for (OffreStage o : expirees) {
            o.setStatut(StatutOffre.CLOTUREE);
        }
        offreRepository.saveAll(expirees);
        log.info("Scheduler RG13 : {} offres clôturées.", expirees.size());
    }

    /**
     * RG22 : Expiration des candidatures ACCEPTEE non confirmées après 7 jours.
     */
    @Scheduled(cron = "0 30 1 * * *")
    @Transactional
    public void expirerAcceptationsNonConfirmees() {
        int delai = parametreService.getInt("DELAI_CONFIRMATION_JOURS", 7);
        LocalDateTime limite = LocalDateTime.now().minusDays(delai);
        List<Candidature> expirees = candidatureRepository.findByStatutAndDateAcceptationBefore(StatutCandidature.ACCEPTEE, limite);
        for (Candidature c : expirees) {
            c.setStatut(StatutCandidature.ANNULEE);
            notificationService.notifier(c.getEtudiant(), "Acceptation expirée",
                    "Votre acceptation pour '" + c.getOffre().getTitre() + "' a expiré faute de confirmation sous " + delai + " jours.");
        }
        candidatureRepository.saveAll(expirees);
        log.info("Scheduler RG22 : {} acceptations expirées.", expirees.size());
    }

    /**
     * RG28 : Alerte coordinateur J-7 avant début du stage si convention non signée.
     */
    @Scheduled(cron = "0 0 8 * * *")
    @Transactional
    public void alerterConventionsNonSignees() {
        int jours = parametreService.getInt("ALERTE_CONVENTION_JOURS", 7);
        LocalDate today = LocalDate.now();
        LocalDateTime startOfDay = today.atStartOfDay();
        List<Convention> aAlerter = conventionRepository.findByStatutInAndDateDebutBetween(
                List.of(StatutConvention.BROUILLON, StatutConvention.A_VALIDER, StatutConvention.VALIDEE),
                today, today.plusDays(jours));
        for (Convention conv : aAlerter) {
            List<Coordinateur> coords = coordinateurRepository.findByFiliereId(conv.getEtudiant().getFiliere().getId());
            String message = "La convention de " + conv.getEtudiant().getPrenom() + " " + conv.getEtudiant().getNom()
                    + " n'est toujours pas signée alors que le stage débute le " + conv.getDateDebut() + ".";
            for (Coordinateur coord : coords) {
                notificationService.notifierSiNonDupliqueDepuis(coord, "Alerte convention non signée", message, startOfDay);
            }
        }
    }

    /**
     * RG33 : Alerte étudiant et encadrant si aucun rapport d'avancement depuis 15 jours.
     */
    @Scheduled(cron = "0 30 8 * * *")
    @Transactional
    public void alerterRetardRapports() {
        int frequence = parametreService.getInt("FREQUENCE_RAPPORT_JOURS", 15);
        LocalDate today = LocalDate.now();
        LocalDateTime startOfDay = today.atStartOfDay();
        List<Convention> enCours = conventionRepository.findByStatut(StatutConvention.SIGNEE);
        for (Convention conv : enCours) {
            if (today.isAfter(conv.getDateDebut().plusDays(frequence)) && !today.isAfter(conv.getDateFin())) {
                List<RapportAvancement> rapports = rapportRepository.findByConventionIdOrderByDateDepotDesc(conv.getId());
                boolean enRetard = rapports.isEmpty() ||
                        rapports.get(0).getDateDepot().toLocalDate().plusDays(frequence).isBefore(today);
                if (enRetard) {
                    String msgEtudiant = "Vous devez déposer un rapport d'avancement tous les " + frequence + " jours.";
                    notificationService.notifierSiNonDupliqueDepuis(conv.getEtudiant(), "Rappel rapport d'avancement", msgEtudiant, startOfDay);
                    if (conv.getEncadrant() != null) {
                        String msgEncadrant = conv.getEtudiant().getPrenom() + " " + conv.getEtudiant().getNom()
                                + " est en retard sur son rapport d'avancement.";
                        notificationService.notifierSiNonDupliqueDepuis(conv.getEncadrant(), "Retard rapport étudiant", msgEncadrant, startOfDay);
                    }
                }
            }
        }
    }
}
