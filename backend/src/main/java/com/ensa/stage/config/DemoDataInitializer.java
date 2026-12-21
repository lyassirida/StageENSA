package com.ensa.stage.config;

import com.ensa.stage.model.AnneeUniversitaire;
import com.ensa.stage.model.Candidature;
import com.ensa.stage.model.Enseignant;
import com.ensa.stage.model.Entreprise;
import com.ensa.stage.model.Etudiant;
import com.ensa.stage.model.Filiere;
import com.ensa.stage.model.OffreStage;
import com.ensa.stage.model.enums.Role;
import com.ensa.stage.model.enums.StatutCandidature;
import com.ensa.stage.model.enums.StatutOffre;
import com.ensa.stage.model.enums.TypeOffre;
import com.ensa.stage.repository.AnneeUniversitaireRepository;
import com.ensa.stage.repository.CandidatureRepository;
import com.ensa.stage.repository.CompteRepository;
import com.ensa.stage.repository.EnseignantRepository;
import com.ensa.stage.repository.EntrepriseRepository;
import com.ensa.stage.repository.EtudiantRepository;
import com.ensa.stage.repository.FiliereRepository;
import com.ensa.stage.repository.OffreStageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Repeatable demo data initializer active ONLY under the {@code demo} Spring profile.
 * Strictly guarded so it can NEVER write to {@code stage_ensa} or {@code stage_ensa_test}.
 */
@Slf4j
@Component
@Profile("demo")
@Order(20)
@RequiredArgsConstructor
public class DemoDataInitializer implements CommandLineRunner {

    private static final int MIN_DEMO_PASSWORD_LENGTH = 12;

    private final FiliereRepository filiereRepository;
    private final AnneeUniversitaireRepository anneeRepository;
    private final CompteRepository compteRepository;
    private final EtudiantRepository etudiantRepository;
    private final EnseignantRepository enseignantRepository;
    private final EntrepriseRepository entrepriseRepository;
    private final OffreStageRepository offreRepository;
    private final CandidatureRepository candidatureRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${spring.datasource.url:}")
    private String datasourceUrl;

    @Value("${app.demo.password:}")
    private String demoPassword;

    @Override
    @Transactional
    public void run(String... args) {
        if (datasourceUrl == null || !datasourceUrl.contains("/stage_ensa_demo")) {
            throw new IllegalStateException(
                    "DemoDataInitializer aborted: profile 'demo' must target the dedicated 'stage_ensa_demo' database.");
        }
        if (demoPassword == null || demoPassword.isBlank()) {
            log.warn("DemoDataInitializer skipped: APP_DEMO_PASSWORD is not set.");
            return;
        }
        if (demoPassword.length() < MIN_DEMO_PASSWORD_LENGTH) {
            throw new IllegalStateException(
                    "APP_DEMO_PASSWORD must be at least " + MIN_DEMO_PASSWORD_LENGTH + " characters long.");
        }

        Filiere iid = filiereRepository.findByCode("IID")
                .orElseThrow(() -> new IllegalStateException("Filière IID introuvable dans stage_ensa_demo."));
        AnneeUniversitaire activeYear = anneeRepository.findByActiveTrue()
                .orElseThrow(() -> new IllegalStateException("Aucune année universitaire active dans stage_ensa_demo."));

        String encoded = passwordEncoder.encode(demoPassword);

        // 1) Demo Students (IID, 2ème année cycle ingénieur = 4ème année ENSA)
        Etudiant rida = ensureStudent(
                "rida.lyassi@demo.stageensa.ma", encoded,
                "Lyassi", "Rida", "0600000001", "IID-DEMO-2026-001",
                iid, activeYear, 4,
                "Java, Spring Boot, React, SQL, Docker",
                "https://example.invalid/rida-lyassi-demo");
        ensureStudent(
                "amine.hachami@demo.stageensa.ma", encoded,
                "Hachami", "Amine", "0600000002", "IID-DEMO-2026-002",
                iid, activeYear, 4,
                "Python, Data Engineering, Machine Learning, PostgreSQL, React",
                "https://example.invalid/amine-hachami-demo");

        // 2) Demo Teachers (no direct filiere FK in schema — associated via departement/specialite)
        ensureTeacher(
                "noreddine.gherabi@demo.stageensa.ma", encoded,
                "Gherabi", "Noreddine", "0600000011",
                "Mathématiques & Informatique", "Ingénierie Informatique et Données (IID) — IA & JEE");
        ensureTeacher(
                "nidal.elmghari@demo.stageensa.ma", encoded,
                "El Mghari", "Nidal", "0600000012",
                "Mathématiques & Informatique", "Ingénierie Informatique et Données (IID) — Systèmes d'Information");

        // 3) Clearly fictional Demo Companies
        Entreprise atlas = ensureCompany(
                "atlas.cloud.demo@example.invalid", encoded,
                "Atlas Cloud Solutions [DEMO]", "Cloud & DevOps", "Casablanca",
                "Contact RH Démo", "Quartier Technopark (données fictives)", "https://example.invalid/atlas-cloud-demo",
                true);
        Entreprise maghreb = ensureCompany(
                "maghreb.data.demo@example.invalid", encoded,
                "Maghreb Data Analytics [DEMO]", "Data & Intelligence Artificielle", "Rabat",
                "Équipe Talents Démo", "Avenue de la Technologie (données fictives)", "https://example.invalid/maghreb-data-demo",
                true);
        ensureCompany(
                "khouribga.digital.demo@example.invalid", encoded,
                "Khouribga Digital Labs [DEMO]", "Génie Logiciel", "Khouribga",
                "Responsable Stages Démo", "Zone Universitaire (données fictives)", "https://example.invalid/khouribga-digital-demo",
                false); // Pending validation for live F1.6 demo

        // 4) Coherent Demo Offers
        LocalDate today = LocalDate.now();
        OffreStage offreEteAtlas = ensureOffer(
                "Développement d'une plateforme DevOps Cloud [DEMO]",
                "Conception et déploiement d'un portail interne CI/CD avec monitoring et conteneurisation (offre de démonstration).",
                TypeOffre.STAGE_ETE, 2,
                today.plusDays(30), today.plusDays(90), "Casablanca",
                "Docker, Spring Boot, React, CI/CD", 2, today.plusDays(20),
                StatutOffre.PUBLIEE, atlas, activeYear, iid);

        ensureOffer(
                "Pipeline ETL & Tableau de bord analytique [DEMO]",
                "Mise en place d'un pipeline de traitement de données et d'indicateurs de performance métier (offre de démonstration).",
                TypeOffre.STAGE_ETE, 2,
                today.plusDays(35), today.plusDays(95), "Rabat",
                "Python, SQL, ETL, Visualisation de données", 2, today.plusDays(25),
                StatutOffre.PUBLIEE, maghreb, activeYear, iid);

        ensureOffer(
                "Architecture Microservices pour gestion académique [DEMO]",
                "Conception d'une architecture distribuée sécurisée pour le suivi académique et documentaire (offre de démonstration en attente de validation).",
                TypeOffre.PFE, 5,
                today.plusDays(40), today.plusDays(190), "Casablanca",
                "Java, Spring Boot, Microservices, Sécurité", 1, today.plusDays(25),
                StatutOffre.EN_ATTENTE, atlas, activeYear, iid);

        // 5) One coherent pending application by Rida Lyassi (ready for live company review)
        if (!candidatureRepository.existsByEtudiantIdAndOffreId(rida.getId(), offreEteAtlas.getId())) {
            candidatureRepository.save(Candidature.builder()
                    .etudiant(rida)
                    .offre(offreEteAtlas)
                    .lettreMotivation("Candidature de démonstration : très motivé par l'ingénierie Cloud, Spring Boot et React.")
                    .statut(StatutCandidature.SOUMISE)
                    .build());
        }

        log.info("DemoDataInitializer completed safely on stage_ensa_demo (idempotent).");
    }

    private Etudiant ensureStudent(String email, String encodedPwd, String nom, String prenom,
                                   String tel, String numero, Filiere filiere, AnneeUniversitaire year,
                                   int anneeEtude, String competences, String liens) {
        return compteRepository.findByEmail(email)
                .filter(Etudiant.class::isInstance)
                .map(Etudiant.class::cast)
                .orElseGet(() -> {
                    Etudiant e = new Etudiant();
                    e.setEmail(email);
                    e.setMotDePasseHash(encodedPwd);
                    e.setNom(nom);
                    e.setPrenom(prenom);
                    e.setTelephone(tel);
                    e.setRole(Role.ETUDIANT);
                    e.setActif(true);
                    e.setValidee(true);
                    e.setMotifRefus(null);
                    e.setNumeroEtudiant(numero);
                    e.setFiliere(filiere);
                    e.setAnneeUniversitaire(year);
                    e.setAnneeEtude(anneeEtude);
                    e.setCompetences(competences);
                    e.setLiensProfessionnels(liens);
                    return etudiantRepository.save(e);
                });
    }

    private Enseignant ensureTeacher(String email, String encodedPwd, String nom, String prenom,
                                     String tel, String departement, String specialite) {
        return compteRepository.findByEmail(email)
                .filter(Enseignant.class::isInstance)
                .map(Enseignant.class::cast)
                .orElseGet(() -> {
                    Enseignant ens = new Enseignant();
                    ens.setEmail(email);
                    ens.setMotDePasseHash(encodedPwd);
                    ens.setNom(nom);
                    ens.setPrenom(prenom);
                    ens.setTelephone(tel);
                    ens.setRole(Role.ENSEIGNANT);
                    ens.setActif(true);
                    ens.setDepartement(departement);
                    ens.setSpecialite(specialite);
                    return enseignantRepository.save(ens);
                });
    }

    private Entreprise ensureCompany(String email, String encodedPwd, String raisonSociale, String secteur,
                                     String ville, String responsable, String adresse, String siteWeb,
                                     boolean validee) {
        return compteRepository.findByEmail(email)
                .filter(Entreprise.class::isInstance)
                .map(Entreprise.class::cast)
                .orElseGet(() -> {
                    Entreprise ent = new Entreprise();
                    ent.setEmail(email);
                    ent.setMotDePasseHash(encodedPwd);
                    ent.setNom(raisonSociale);
                    ent.setPrenom("");
                    ent.setRole(Role.ENTREPRISE);
                    ent.setActif(true);
                    ent.setRaisonSociale(raisonSociale);
                    ent.setSecteur(secteur);
                    ent.setVille(ville);
                    ent.setResponsable(responsable);
                    ent.setAdresse(adresse);
                    ent.setSiteWeb(siteWeb);
                    ent.setValidee(validee);
                    ent.setMotifRefus(null);
                    return entrepriseRepository.save(ent);
                });
    }

    private OffreStage ensureOffer(String titre, String description, TypeOffre type, int dureeMois,
                                   LocalDate debut, LocalDate fin, String lieu, String competences,
                                   int places, LocalDate limite, StatutOffre statut, Entreprise entreprise,
                                   AnneeUniversitaire year, Filiere filiere) {
        List<OffreStage> existing = offreRepository.findByEntrepriseId(entreprise.getId());
        for (OffreStage o : existing) {
            if (titre.equals(o.getTitre())) {
                return o;
            }
        }
        return offreRepository.save(OffreStage.builder()
                .titre(titre)
                .description(description)
                .type(type)
                .dureeMois(dureeMois)
                .dateDebut(debut)
                .dateFin(fin)
                .lieu(lieu)
                .competencesDemandees(competences)
                .nombrePlaces(places)
                .dateLimite(limite)
                .statut(statut)
                .entreprise(entreprise)
                .anneeUniversitaire(year)
                .filieresConcernees(new HashSet<>(Set.of(filiere)))
                .build());
    }
}
