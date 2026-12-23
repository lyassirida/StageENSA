package com.ensa.stage.config;

import com.ensa.stage.model.AnneeUniversitaire;
import com.ensa.stage.model.Coordinateur;
import com.ensa.stage.model.Filiere;
import com.ensa.stage.model.ParametreConfig;
import com.ensa.stage.model.Salle;
import com.ensa.stage.model.enums.Role;
import com.ensa.stage.repository.AnneeUniversitaireRepository;
import com.ensa.stage.repository.CoordinateurRepository;
import com.ensa.stage.repository.FiliereRepository;
import com.ensa.stage.repository.ParametreConfigRepository;
import com.ensa.stage.repository.SalleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@Order(10)
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private static final int MIN_BOOTSTRAP_PASSWORD_LENGTH = 12;

    private final FiliereRepository filiereRepository;
    private final AnneeUniversitaireRepository anneeRepository;
    private final SalleRepository salleRepository;
    private final ParametreConfigRepository paramRepository;
    private final CoordinateurRepository coordinateurRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.bootstrap.coordinator-password:}")
    private String bootstrapCoordinatorPassword;

    @Override
    @Transactional
    public void run(String... args) {
        if (paramRepository.count() == 0) {
            paramRepository.saveAll(List.of(
                    new ParametreConfig("DUREE_MIN_INITIATION", "1", "Durée min stage initiation (mois)"),
                    new ParametreConfig("DUREE_MAX_INITIATION", "2", "Durée max stage initiation (mois)"),
                    new ParametreConfig("DUREE_MIN_ETE", "2", "Durée min stage été (mois)"),
                    new ParametreConfig("DUREE_MAX_ETE", "3", "Durée max stage été (mois)"),
                    new ParametreConfig("DUREE_MIN_PFE", "4", "Durée min PFE (mois)"),
                    new ParametreConfig("DUREE_MAX_PFE", "6", "Durée max PFE (mois)"),
                    new ParametreConfig("MAX_CANDIDATURES_ACTIVES", "5", "Nombre max de candidatures actives par étudiant"),
                    new ParametreConfig("DELAI_CONFIRMATION_JOURS", "7", "Délai de confirmation d'une offre acceptée (jours)"),
                    new ParametreConfig("MAX_ENCADREMENTS_PAR_ENSEIGNANT", "8", "Nombre max d'étudiants encadrés par enseignant"),
                    new ParametreConfig("ALERTE_CONVENTION_JOURS", "7", "Jours avant début pour alerte convention non signée"),
                    new ParametreConfig("FREQUENCE_RAPPORT_JOURS", "15", "Fréquence des rapports d'avancement (jours)"),
                    new ParametreConfig("DELAI_APRES_FIN_RAPPORT_JOURS", "15", "Délai dépôt rapport après fin stage (jours)"),
                    new ParametreConfig("DUREE_SOUTENANCE_MINUTES", "45", "Durée d'un créneau de soutenance (minutes)"),
                    new ParametreConfig("POIDS_JURY_PFE", "0.60", "Pondération moyenne jury PFE"),
                    new ParametreConfig("POIDS_TUTEUR_PFE", "0.40", "Pondération évaluation tuteur PFE")
            ));
        }

        ensureFiliere("IID", "Ingénierie Informatique et Données");
        ensureFiliere("GE", "Génie Électrique");
        ensureFiliere("GPEE", "Génie des Procédés, de l'Énergie et de l'Environnement");
        ensureFiliere("MGSI", "Management et Gouvernance des Systèmes d'Information");
        ensureFiliere("GI", "Génie Industriel");
        ensureFiliere("IRIC", "Ingénierie Réseaux, IoT et Cybersécurité");

        if (anneeRepository.count() == 0) {
            anneeRepository.save(AnneeUniversitaire.builder()
                    .libelle("2026-2027").active(true).cloturee(false).build());
        }

        if (salleRepository.count() == 0) {
            salleRepository.saveAll(List.of(
                    Salle.builder().nom("Salle A1").capacite(30).build(),
                    Salle.builder().nom("Salle A2").capacite(30).build(),
                    Salle.builder().nom("Salle Conférence B").capacite(60).build(),
                    Salle.builder().nom("Amphi C").capacite(120).build()
            ));
        }

        // Seed one Coordinator (X Y) for each Filiere only when missing and bootstrap password is explicitly supplied
        List<String> skippedFilieres = new ArrayList<>();
        for (Filiere f : filiereRepository.findAll()) {
            if (coordinateurRepository.findByFiliereId(f.getId()).isEmpty()) {
                if (bootstrapCoordinatorPassword == null || bootstrapCoordinatorPassword.isBlank()) {
                    skippedFilieres.add(f.getCode());
                    continue;
                }
                if (bootstrapCoordinatorPassword.length() < MIN_BOOTSTRAP_PASSWORD_LENGTH) {
                    throw new IllegalStateException(
                            "APP_BOOTSTRAP_COORDINATOR_PASSWORD must be at least " + MIN_BOOTSTRAP_PASSWORD_LENGTH
                                    + " characters long when bootstrapping missing coordinator accounts.");
                }
                Coordinateur coord = new Coordinateur();
                coord.setEmail("coord." + f.getCode().toLowerCase() + "@ensa.ma");
                coord.setMotDePasseHash(passwordEncoder.encode(bootstrapCoordinatorPassword));
                coord.setNom("X");
                coord.setPrenom("Y");
                coord.setTelephone("0661000000");
                coord.setRole(Role.COORDINATEUR);
                coord.setActif(true);
                coord.setFiliere(f);
                coordinateurRepository.save(coord);
                log.info("Bootstrapped missing coordinator account for filiere {} ({}).", f.getCode(), coord.getEmail());
            }
        }
        if (!skippedFilieres.isEmpty()) {
            log.warn("Skipped bootstrap creation of coordinator account(s) for filiere(s) {} because APP_BOOTSTRAP_COORDINATOR_PASSWORD is not set.",
                    skippedFilieres);
        }
    }

    private void ensureFiliere(String code, String libelle) {
        filiereRepository.findByCode(code).ifPresentOrElse(
                existing -> {
                    if (!libelle.equals(existing.getLibelle())) {
                        existing.setLibelle(libelle);
                        filiereRepository.save(existing);
                    }
                },
                () -> filiereRepository.save(Filiere.builder()
                        .code(code)
                        .libelle(libelle)
                        .anneeFinEtude(5)
                        .build())
        );
    }
}
