package com.ensa.stage;

import com.ensa.stage.exception.BusinessException;
import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.*;
import com.ensa.stage.repository.*;
import com.ensa.stage.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class BusinessRulesTest {

    @Autowired private OffreService offreService;
    @Autowired private CandidatureService candidatureService;
    @Autowired private ConventionService conventionService;
    @Autowired private EntrepriseRepository entrepriseRepository;
    @Autowired private EtudiantRepository etudiantRepository;
    @Autowired private FiliereRepository filiereRepository;
    @Autowired private OffreStageRepository offreRepository;
    @Autowired private ConventionRepository conventionRepository;

    @Test
    void rg8_shouldRejectInvalidOfferDuration() {
        Entreprise ent = entrepriseRepository.findAll().stream().filter(Entreprise::isValidee).findFirst().orElseThrow();
        Filiere f = filiereRepository.findAll().get(0);

        OffreStage invalidPfe = OffreStage.builder()
                .titre("PFE trop court")
                .description("Test")
                .type(TypeOffre.PFE)
                .dureeMois(2) // RG8: PFE doit être 4 à 6 mois
                .dateDebut(LocalDate.now().plusDays(20))
                .dateFin(LocalDate.now().plusDays(80))
                .lieu("Casablanca")
                .nombrePlaces(1)
                .dateLimite(LocalDate.now().plusDays(10))
                .build();

        assertThrows(BusinessException.class, () ->
                offreService.creerOffre(ent.getId(), invalidPfe, Set.of(f.getId()), false));
    }

    @Test
    void rg3_shouldBlockUnvalidatedCompanyFromCreatingOffer() {
        Entreprise unvalidated = entrepriseRepository.findByValideeFalse().get(0);
        Filiere f = filiereRepository.findAll().get(0);

        OffreStage offer = OffreStage.builder()
                .titre("Offre bloquée")
                .description("Test")
                .type(TypeOffre.PFE)
                .dureeMois(5)
                .dateDebut(LocalDate.now().plusDays(20))
                .dateFin(LocalDate.now().plusMonths(5).plusDays(20))
                .lieu("Rabat")
                .nombrePlaces(1)
                .dateLimite(LocalDate.now().plusDays(10))
                .build();

        assertThrows(BusinessException.class, () ->
                offreService.creerOffre(unvalidated.getId(), offer, Set.of(f.getId()), false));
    }

    @Test
    void rg25_shouldRequirePositiveGratificationWhenEnabled() {
        Convention conv = conventionRepository.findAll().stream()
                .filter(c -> c.getStatut() == StatutConvention.BROUILLON || c.getStatut() == StatutConvention.A_VALIDER)
                .findFirst().orElse(null);
        if (conv != null) {
            assertThrows(BusinessException.class, () ->
                    conventionService.completer(conv.getId(), conv.getEntreprise().getId(),
                            "Tuteur", "t@e.ma", "0600", "Sujet", "Missions", true, BigDecimal.ZERO));
        }
    }

    @Test
    void referenceData_shouldBeInitializedInMySQL() {
        assertTrue(filiereRepository.count() >= 6, "Les 6 filières doivent être présentes");
    }
}
