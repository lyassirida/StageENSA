package com.ensa.stage;

import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.*;
import com.ensa.stage.repository.*;
import com.ensa.stage.service.NotificationService;
import com.ensa.stage.service.SchedulerService;
import com.ensa.stage.testconfig.TestDatabaseGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class Phase4ENotificationAndTestDbTest {

    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private NotificationService notificationService;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private SchedulerService schedulerService;
    @Autowired private CompteRepository compteRepository;
    @Autowired private FiliereRepository filiereRepository;
    @Autowired private AnneeUniversitaireRepository anneeRepository;
    @Autowired private OffreStageRepository offreRepository;
    @Autowired private CandidatureRepository candidatureRepository;
    @Autowired private ConventionRepository conventionRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Value("${app.storage.upload-dir}")
    private String uploadDir;

    private String suffix;
    private Filiere iid;
    private AnneeUniversitaire activeYear;
    private Coordinateur coord;
    private Etudiant student1;
    private Etudiant student2;
    private Entreprise company;
    private Enseignant supervisor;

    @BeforeEach
    void setUp() {
        suffix = UUID.randomUUID().toString().substring(0, 8);
        String pwd = passwordEncoder.encode("Test1234!");

        iid = filiereRepository.findByCode("IID").orElseThrow();
        activeYear = anneeRepository.findByActiveTrue().orElseThrow();

        coord = createCoord("p4e-coord-" + suffix + "@ensa.ma", iid, pwd);
        student1 = createStudent("p4e-s1-" + suffix + "@ensa.ma", "P4E1-" + suffix, iid, activeYear, pwd, "EtuOne", "Alice");
        student2 = createStudent("p4e-s2-" + suffix + "@ensa.ma", "P4E2-" + suffix, iid, activeYear, pwd, "EtuTwo", "Bob");
        company = createCompany("p4e-ent-" + suffix + "@corp.ma", "P4E Corp " + suffix, pwd);
        supervisor = createTeacher("p4e-ens-" + suffix + "@ensa.ma", pwd);
    }

    @Test
    void testEnvironment_isStrictlyIsolatedToStageEnsaTestAndTestUploads() {
        String activeDb = jdbcTemplate.queryForObject("SELECT DATABASE()", String.class);
        assertEquals("stage_ensa_test", activeDb, "Automated tests must run strictly against stage_ensa_test");

        String normalizedUpload = uploadDir.replace('\\', '/').toLowerCase();
        assertTrue(normalizedUpload.contains("target/test-uploads"),
                "Test upload dir must stay under target/test-uploads, was: " + uploadDir);

        // Guard rejects production & unexpected DB names
        assertThrows(IllegalStateException.class, () -> TestDatabaseGuard.assertTestDatabaseUrl(null));
        assertThrows(IllegalStateException.class, () -> TestDatabaseGuard.assertTestDatabaseUrl(""));
        assertThrows(IllegalStateException.class, () -> TestDatabaseGuard.assertTestDatabaseUrl("jdbc:mysql://localhost:3306/stage_ensa"));
        assertThrows(IllegalStateException.class, () -> TestDatabaseGuard.assertTestDatabaseUrl("jdbc:mysql://localhost:3306/stage_ensa?useSSL=false"));
        assertThrows(IllegalStateException.class, () -> TestDatabaseGuard.assertTestDatabaseUrl("jdbc:mysql://localhost:3306/stage_ensa_test2"));
        assertThrows(IllegalStateException.class, () -> TestDatabaseGuard.assertTestDatabaseUrl("jdbc:mysql://localhost:3306/other_db"));

        // Guard accepts dedicated test database with or without query params
        assertDoesNotThrow(() -> TestDatabaseGuard.assertTestDatabaseUrl("jdbc:mysql://localhost:3306/stage_ensa_test"));
        assertDoesNotThrow(() -> TestDatabaseGuard.assertTestDatabaseUrl(
                "jdbc:mysql://localhost:3306/stage_ensa_test?createDatabaseIfNotExist=true&useSSL=false"));
    }

    @Test
    void rg28Scheduler_deduplicatesSameDayButKeepsDistinctStudentsSeparate() {
        LocalDate startSoon = LocalDate.now().plusDays(3);
        createConvention(student1, StatutConvention.VALIDEE, startSoon, startSoon.plusMonths(5), null);
        createConvention(student2, StatutConvention.VALIDEE, startSoon, startSoon.plusMonths(5), null);

        schedulerService.alerterConventionsNonSignees();
        long afterFirstRun = notificationRepository.findByDestinataireIdOrderByDateCreationDesc(coord.getId())
                .stream().filter(n -> "Alerte convention non signée".equals(n.getTitre())).count();
        assertEquals(2, afterFirstRun, "Two distinct students should each generate one RG28 alert");

        // Second run on the same day must NOT create duplicates
        schedulerService.alerterConventionsNonSignees();
        long afterSecondRun = notificationRepository.findByDestinataireIdOrderByDateCreationDesc(coord.getId())
                .stream().filter(n -> "Alerte convention non signée".equals(n.getTitre())).count();
        assertEquals(2, afterSecondRun, "Repeated RG28 run on same day must not duplicate alerts");
    }

    @Test
    void rg33Scheduler_deduplicatesSameDayForBothStudentAndSupervisor() {
        LocalDate startedLongAgo = LocalDate.now().minusDays(25);
        LocalDate endsLater = LocalDate.now().plusMonths(3);
        createConvention(student1, StatutConvention.SIGNEE, startedLongAgo, endsLater, supervisor);

        schedulerService.alerterRetardRapports();
        assertEquals(1, countByTitle(student1.getId(), "Rappel rapport d'avancement"));
        assertEquals(1, countByTitle(supervisor.getId(), "Retard rapport étudiant"));

        // Re-running on same day must NOT duplicate
        schedulerService.alerterRetardRapports();
        assertEquals(1, countByTitle(student1.getId(), "Rappel rapport d'avancement"));
        assertEquals(1, countByTitle(supervisor.getId(), "Retard rapport étudiant"));
    }

    @Test
    void deduplicationHelperAndGenericNotifier_preserveDistinctAndRepeatedEvents() {
        String title = "Rappel test " + suffix;
        String msg = "Contenu identique " + suffix;
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();

        assertTrue(notificationService.notifierSiNonDupliqueDepuis(student1, title, msg, startOfDay));
        assertFalse(notificationService.notifierSiNonDupliqueDepuis(student1, title, msg, startOfDay));
        // Different recipient with same title/message -> distinct
        assertTrue(notificationService.notifierSiNonDupliqueDepuis(student2, title, msg, startOfDay));
        // Same recipient with different message -> distinct
        assertTrue(notificationService.notifierSiNonDupliqueDepuis(student1, title, msg + " (v2)", startOfDay));
        // Window starting in the future simulates a new day -> allowed again
        assertTrue(notificationService.notifierSiNonDupliqueDepuis(student1, title, msg, LocalDateTime.now().plusDays(1)));

        // Generic notifier(...) remains untouched and always creates distinct notifications
        notificationService.notifier(student1, "Event " + suffix, "Same payload");
        notificationService.notifier(student1, "Event " + suffix, "Same payload");
        assertEquals(2, countByTitle(student1.getId(), "Event " + suffix));
    }

    private long countByTitle(Long userId, String title) {
        return notificationRepository.findByDestinataireIdOrderByDateCreationDesc(userId)
                .stream().filter(n -> title.equals(n.getTitre())).count();
    }

    private Convention createConvention(Etudiant etu, StatutConvention statut, LocalDate debut, LocalDate fin, Enseignant enc) {
        OffreStage offer = offreRepository.save(OffreStage.builder()
                .titre("Offre P4E " + UUID.randomUUID().toString().substring(0, 6))
                .description("Desc").type(TypeOffre.PFE).dureeMois(5)
                .dateDebut(debut).dateFin(fin).lieu("Khouribga").nombrePlaces(1)
                .dateLimite(LocalDate.now().plusDays(5)).statut(StatutOffre.PUBLIEE)
                .entreprise(company).anneeUniversitaire(activeYear)
                .filieresConcernees(new HashSet<>(Set.of(iid))).build());
        Candidature cand = candidatureRepository.save(Candidature.builder()
                .etudiant(etu).offre(offer).statut(StatutCandidature.CONFIRMEE).build());
        return conventionRepository.save(Convention.builder()
                .numeroUnique("CONV-P4E-" + UUID.randomUUID().toString().substring(0, 6))
                .candidature(cand).etudiant(etu).entreprise(company).encadrant(enc)
                .anneeUniversitaire(activeYear).dateDebut(debut).dateFin(fin).statut(statut).build());
    }

    private Coordinateur createCoord(String email, Filiere f, String pwd) {
        Coordinateur c = new Coordinateur();
        c.setEmail(email); c.setMotDePasseHash(pwd); c.setNom("Coord"); c.setPrenom("Test");
        c.setRole(Role.COORDINATEUR); c.setActif(true); c.setFiliere(f);
        return compteRepository.save(c);
    }

    private Etudiant createStudent(String email, String num, Filiere f, AnneeUniversitaire a, String pwd, String nom, String prenom) {
        Etudiant e = new Etudiant();
        e.setEmail(email); e.setMotDePasseHash(pwd); e.setNom(nom); e.setPrenom(prenom);
        e.setRole(Role.ETUDIANT); e.setActif(true); e.setNumeroEtudiant(num);
        e.setFiliere(f); e.setAnneeUniversitaire(a); e.setAnneeEtude(5);
        return compteRepository.save(e);
    }

    private Entreprise createCompany(String email, String rs, String pwd) {
        Entreprise ent = new Entreprise();
        ent.setEmail(email); ent.setMotDePasseHash(pwd); ent.setNom(rs); ent.setPrenom("");
        ent.setRole(Role.ENTREPRISE); ent.setActif(true); ent.setRaisonSociale(rs);
        ent.setSecteur("IT"); ent.setVille("Khouribga"); ent.setResponsable("RH"); ent.setValidee(true);
        return compteRepository.save(ent);
    }

    private Enseignant createTeacher(String email, String pwd) {
        Enseignant ens = new Enseignant();
        ens.setEmail(email); ens.setMotDePasseHash(pwd); ens.setNom("Prof"); ens.setPrenom("Test");
        ens.setRole(Role.ENSEIGNANT); ens.setActif(true);
        return compteRepository.save(ens);
    }
}
