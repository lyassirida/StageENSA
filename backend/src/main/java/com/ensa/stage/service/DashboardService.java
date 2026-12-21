package com.ensa.stage.service;

import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.StatutCandidature;
import com.ensa.stage.model.enums.StatutConvention;
import com.ensa.stage.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final OffreStageRepository offreRepository;
    private final ConventionRepository conventionRepository;
    private final EtudiantRepository etudiantRepository;
    private final FiliereRepository filiereRepository;
    private final CandidatureRepository candidatureRepository;
    private final RapportAvancementRepository rapportRepository;
    private final SoutenanceRepository soutenanceRepository;
    private final ParametreService parametreService;
    private final AnneeUniversitaireService anneeService;
    private final EntrepriseRepository entrepriseRepository;

    public Map<String, Object> getCoordinateurDashboard(Long anneeId, Long filiereId) {
        AnneeUniversitaire annee = anneeService.resolveYearForRead(anneeId);

        Filiere filiere = filiereRepository.findById(filiereId).orElseThrow();

        Map<String, Object> data = new HashMap<>();
        data.put("annee", annee);
        data.put("filiere", filiere);
        data.put("totalOffres", offreRepository.countByAnneeUniversitaireIdAndFiliereId(annee.getId(), filiereId));
        data.put("totalConventions", conventionRepository.countByEtudiantFiliereIdAndAnneeUniversitaireId(filiereId, annee.getId()));
        data.put("entreprisesEnAttente", entrepriseRepository.findByValideeFalse().size());

        // Taux de placement de la filière du coordinateur (RG6 + RG47)
        long totalEtu = etudiantRepository.countByFiliereIdAndAnneeUniversitaireId(filiereId, annee.getId());
        long signees = conventionRepository.countSigneesByFiliereAndAnnee(filiereId, annee.getId());
        double taux = totalEtu > 0 ? Math.round((signees * 100.0 / totalEtu) * 10.0) / 10.0 : 0.0;
        data.put("tauxPlacementParFiliere", List.of(Map.of(
                "filiere", filiere.getCode(),
                "libelle", filiere.getLibelle(),
                "etudiants", totalEtu,
                "places", signees,
                "taux", taux
        )));

        // Répartition offres par secteur (filtrée par filière)
        List<Map<String, Object>> parSecteur = new ArrayList<>();
        for (Object[] row : offreRepository.countOffresBySecteurAndFiliere(annee.getId(), filiereId)) {
            parSecteur.add(Map.of("secteur", row[0], "count", row[1]));
        }
        data.put("offresParSecteur", parSecteur);

        // Répartition offres par ville (filtrée par filière)
        List<Map<String, Object>> parVille = new ArrayList<>();
        for (Object[] row : offreRepository.countOffresByVilleAndFiliere(annee.getId(), filiereId)) {
            parVille.add(Map.of("ville", row[0], "count", row[1]));
        }
        data.put("offresParVille", parVille);

        // Charge globale des encadrants (RG32: plafond 8 étudiants/an par enseignant)
        List<Map<String, Object>> chargeEncadrants = new ArrayList<>();
        for (Object[] row : conventionRepository.countChargeEncadrants(annee.getId())) {
            chargeEncadrants.add(Map.of("id", row[0], "enseignant", row[1], "charge", row[2]));
        }
        data.put("chargeEncadrants", chargeEncadrants);

        return data;
    }

    @Transactional(readOnly = true)
    public EtudiantEcheancesView getEtudiantEcheances(Long etudiantId) {
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();

        Optional<Integer> maxCandidaturesOpt = parametreService.findInt("MAX_CANDIDATURES_ACTIVES");
        Optional<Integer> delaiConfirmationOpt = parametreService.findInt("DELAI_CONFIRMATION_JOURS");
        Optional<Integer> frequenceRapportOpt = parametreService.findInt("FREQUENCE_RAPPORT_JOURS");
        Optional<Integer> delaiApresFinRapportOpt = parametreService.findInt("DELAI_APRES_FIN_RAPPORT_JOURS");

        List<EcheanceView> echeances = new ArrayList<>();

        // Candidatures (RG21 scheduled interviews & RG22 confirmation deadlines)
        List<Candidature> candidatures = candidatureRepository.findByEtudiantIdOrderByDateCandidatureDesc(etudiantId);
        for (Candidature c : candidatures) {
            if (isClosedYear(c.getOffre() != null ? c.getOffre().getAnneeUniversitaire() : null)) {
                continue;
            }
            String offreTitre = c.getOffre() != null ? c.getOffre().getTitre() : "Offre";
            String entNom = (c.getOffre() != null && c.getOffre().getEntreprise() != null)
                    ? c.getOffre().getEntreprise().getRaisonSociale() : "";

            if (c.getStatut() == StatutCandidature.ACCEPTEE
                    && c.getDateAcceptation() != null
                    && delaiConfirmationOpt.isPresent()) {
                LocalDateTime expiry = c.getDateAcceptation().plusDays(delaiConfirmationOpt.get());
                echeances.add(new EcheanceView(
                        "CONFIRMATION_CANDIDATURE",
                        "Confirmer l'offre : " + offreTitre,
                        entNom,
                        expiry,
                        expiry.isBefore(now)
                ));
            } else if (c.getStatut() == StatutCandidature.ENTRETIEN
                    && c.getEntretien() != null
                    && c.getEntretien().getDateHeure() != null
                    && !c.getEntretien().getDateHeure().isBefore(now)) {
                String details = entNom.isBlank()
                        ? c.getEntretien().getLieuOuLien()
                        : entNom + " · " + c.getEntretien().getLieuOuLien();
                echeances.add(new EcheanceView(
                        "ENTRETIEN",
                        "Entretien : " + offreTitre,
                        details,
                        c.getEntretien().getDateHeure(),
                        false
                ));
            }
        }

        // Conventions (RG27 signature before start, RG33 progress reports, RG34 deposit window end, F6.3/RG38 defense)
        List<Convention> conventions = conventionRepository.findByEtudiantId(etudiantId);
        for (Convention conv : conventions) {
            if (isClosedYear(conv.getAnneeUniversitaire())) {
                continue;
            }
            if (conv.getStatut() == StatutConvention.ANNULEE) {
                continue;
            }
            String entNom = conv.getEntreprise() != null ? conv.getEntreprise().getRaisonSociale() : "";
            String convLabel = (conv.getSujet() != null && !conv.getSujet().isBlank()) ? conv.getSujet() : "Convention";

            if (conv.getStatut() != StatutConvention.SIGNEE) {
                if (conv.getDateDebut() != null) {
                    String title = conv.getStatut() == StatutConvention.VALIDEE
                            ? "Déposer la convention signée"
                            : "Convention requise avant début du stage";
                    echeances.add(new EcheanceView(
                            "CONVENTION_SIGNATURE",
                            title,
                            convLabel + (entNom.isBlank() ? "" : " · " + entNom),
                            conv.getDateDebut().atStartOfDay(),
                            conv.getDateDebut().isBefore(today)
                    ));
                }
                continue;
            }

            // SIGNEE convention
            List<RapportAvancement> rapports = rapportRepository.findByConventionIdOrderByDateDepotDesc(conv.getId());
            boolean hasFinalReport = rapports.stream().anyMatch(RapportAvancement::isEstFinal);

            if (!hasFinalReport && frequenceRapportOpt.isPresent()
                    && conv.getDateDebut() != null && conv.getDateFin() != null
                    && !today.isAfter(conv.getDateFin())) {
                LocalDate baseDate = rapports.isEmpty()
                        ? conv.getDateDebut()
                        : rapports.get(0).getDateDepot().toLocalDate();
                LocalDate nextDue = baseDate.plusDays(frequenceRapportOpt.get());
                if (!nextDue.isAfter(conv.getDateFin())) {
                    echeances.add(new EcheanceView(
                            "RAPPORT_AVANCEMENT",
                            "Déposer un rapport d'avancement",
                            convLabel,
                            nextDue.atStartOfDay(),
                            nextDue.isBefore(today)
                    ));
                }
            }

            if (!hasFinalReport && delaiApresFinRapportOpt.isPresent() && conv.getDateFin() != null) {
                LocalDate windowEnd = conv.getDateFin().plusDays(delaiApresFinRapportOpt.get());
                if (!windowEnd.isBefore(today)) {
                    echeances.add(new EcheanceView(
                            "CLOTURE_RAPPORTS",
                            "Clôture du dépôt des rapports",
                            convLabel,
                            windowEnd.atStartOfDay(),
                            false
                    ));
                }
            }

            soutenanceRepository.findByConventionId(conv.getId()).ifPresent(s -> {
                if (!s.isPvValide() && s.getDateSoutenance() != null && s.getHeureDebut() != null) {
                    LocalDateTime defenseAt = LocalDateTime.of(s.getDateSoutenance(), s.getHeureDebut());
                    if (!defenseAt.isBefore(now)) {
                        String salle = s.getSalle() != null ? "Salle " + s.getSalle().getNom() : convLabel;
                        echeances.add(new EcheanceView(
                                "SOUTENANCE_PFE",
                                "Soutenance PFE",
                                salle,
                                defenseAt,
                                false
                        ));
                    }
                }
            });
        }

        echeances.sort(Comparator.comparing(EcheanceView::dateEcheance));
        return new EtudiantEcheancesView(
                maxCandidaturesOpt.orElse(null),
                delaiConfirmationOpt.orElse(null),
                echeances
        );
    }

    private boolean isClosedYear(AnneeUniversitaire annee) {
        return annee != null && annee.isCloturee();
    }

    public record EcheanceView(
            String type,
            String titre,
            String details,
            LocalDateTime dateEcheance,
            boolean enRetard
    ) {}

    public record EtudiantEcheancesView(
            Integer maxCandidaturesActives,
            Integer delaiConfirmationJours,
            List<EcheanceView> echeances
    ) {}
}
