package com.ensa.stage;

import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.*;
import com.ensa.stage.repository.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase4D2Part2DownloadsTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private CompteRepository compteRepository;
    @Autowired private FiliereRepository filiereRepository;
    @Autowired private AnneeUniversitaireRepository anneeRepository;
    @Autowired private SalleRepository salleRepository;
    @Autowired private OffreStageRepository offreRepository;
    @Autowired private CandidatureRepository candidatureRepository;
    @Autowired private ConventionRepository conventionRepository;
    @Autowired private RapportAvancementRepository rapportRepository;
    @Autowired private SoutenanceRepository soutenanceRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Value("${app.storage.upload-dir:./uploads}")
    private String uploadDir;

    private final List<Path> createdFiles = new ArrayList<>();
    private final byte[] signedBytes = "%PDF-1.4\n%Signed Convention 4D2P2\n".getBytes(StandardCharsets.US_ASCII);
    private final byte[] rapportBytes = "%PDF-1.4\n%Rapport 4D2P2\n".getBytes(StandardCharsets.US_ASCII);

    private Etudiant ownerStudent;
    private Etudiant otherStudent;
    private Entreprise ownerCompany;
    private Entreprise otherCompany;
    private Enseignant supervisor;
    private Enseignant juryOnly;
    private Enseignant unrelatedTeacher;
    private Coordinateur iidCoord;
    private Coordinateur giCoord;
    private Convention convention;
    private RapportAvancement rapport;
    private String suffix;

    @BeforeEach
    void setUp() throws Exception {
        suffix = UUID.randomUUID().toString().substring(0, 8);
        String pwd = passwordEncoder.encode("Test1234!");

        Filiere iid = filiereRepository.findByCode("IID").orElseThrow();
        Filiere gi = filiereRepository.findByCode("GI").orElseThrow();
        AnneeUniversitaire annee = anneeRepository.findByActiveTrue().orElseThrow();
        Salle salle = salleRepository.findAll().get(0);

        ownerStudent = createStudent("p4d2p2-e1-" + suffix + "@ensa.ma", "P4D2P2-1-" + suffix, iid, annee, pwd);
        otherStudent = createStudent("p4d2p2-e2-" + suffix + "@ensa.ma", "P4D2P2-2-" + suffix, iid, annee, pwd);
        ownerCompany = createCompany("p4d2p2-c1-" + suffix + "@corp.ma", "Alpha " + suffix, pwd);
        otherCompany = createCompany("p4d2p2-c2-" + suffix + "@corp.ma", "Beta " + suffix, pwd);
        supervisor = createTeacher("p4d2p2-sup-" + suffix + "@ensa.ma", pwd);
        juryOnly = createTeacher("p4d2p2-jury-" + suffix + "@ensa.ma", pwd);
        unrelatedTeacher = createTeacher("p4d2p2-unrel-" + suffix + "@ensa.ma", pwd);
        Enseignant thirdJury = createTeacher("p4d2p2-j3-" + suffix + "@ensa.ma", pwd);
        iidCoord = createCoord("p4d2p2-ciid-" + suffix + "@ensa.ma", iid, pwd);
        giCoord = createCoord("p4d2p2-cgi-" + suffix + "@ensa.ma", gi, pwd);

        OffreStage offer = offreRepository.save(OffreStage.builder()
                .titre("PFE 4D2P2 " + suffix).description("Desc").type(TypeOffre.PFE).dureeMois(5)
                .dateDebut(LocalDate.now().plusDays(15)).dateFin(LocalDate.now().plusMonths(5))
                .lieu("Khouribga").nombrePlaces(1).dateLimite(LocalDate.now().plusDays(5))
                .statut(StatutOffre.PUBLIEE).entreprise(ownerCompany).anneeUniversitaire(annee)
                .filieresConcernees(new HashSet<>(Set.of(iid))).build());

        Candidature cand = candidatureRepository.save(Candidature.builder()
                .etudiant(ownerStudent).offre(offer).statut(StatutCandidature.CONFIRMEE).build());

        Path signedDir = Paths.get(uploadDir, "conventions-signees").toAbsolutePath().normalize();
        Path rapportDir = Paths.get(uploadDir, "rapports").toAbsolutePath().normalize();
        Files.createDirectories(signedDir);
        Files.createDirectories(rapportDir);

        String signedRel = "conventions-signees/test_signed_" + suffix + ".pdf";
        String rapportRel = "rapports/test_rapport_" + suffix + ".pdf";
        Path signedFile = signedDir.resolve("test_signed_" + suffix + ".pdf");
        Path rapportFile = rapportDir.resolve("test_rapport_" + suffix + ".pdf");
        Files.write(signedFile, signedBytes);
        Files.write(rapportFile, rapportBytes);
        createdFiles.add(signedFile);
        createdFiles.add(rapportFile);

        convention = conventionRepository.save(Convention.builder()
                .numeroUnique("CONV-4D2P2-" + suffix).candidature(cand).etudiant(ownerStudent)
                .entreprise(ownerCompany).encadrant(supervisor).anneeUniversitaire(annee)
                .tuteurEntreprise("Tuteur").tuteurEmail("t@corp.ma").sujet("Sujet").missions("Missions")
                .dateDebut(LocalDate.now().minusDays(2)).dateFin(LocalDate.now().plusMonths(5))
                .statut(StatutConvention.SIGNEE).signedPdfPath(signedRel).build());

        rapport = rapportRepository.save(RapportAvancement.builder()
                .convention(convention).titre("Rapport 1").resume("Res").fichierPath(rapportRel).estFinal(false).build());

        Soutenance s = Soutenance.builder()
                .convention(convention).salle(salle).dateSoutenance(LocalDate.now().plusMonths(6))
                .heureDebut(LocalTime.of(10, 0)).dureeMinutes(45).build();
        s.getJury().add(JuryMembre.builder().soutenance(s).enseignant(supervisor).roleJury(RoleJury.ENCADRANT).build());
        s.getJury().add(JuryMembre.builder().soutenance(s).enseignant(juryOnly).roleJury(RoleJury.PRESIDENT).build());
        s.getJury().add(JuryMembre.builder().soutenance(s).enseignant(thirdJury).roleJury(RoleJury.EXAMINATEUR).build());
        soutenanceRepository.save(s);
    }

    @AfterEach
    void tearDown() {
        for (Path p : createdFiles) {
            try { Files.deleteIfExists(p); } catch (Exception ignored) {}
        }
    }

    @Test
    void signedConventionPdf_allowsAuthorizedAndBlocksUnauthorized() throws Exception {
        for (Compte ok : new Compte[]{ownerStudent, ownerCompany, supervisor, iidCoord}) {
            byte[] got = mockMvc.perform(get("/api/conventions/" + convention.getId() + "/pdf-signe")
                    .with(SecurityMockMvcRequestPostProcessors.user(ok.getEmail()).roles(ok.getRole().name())))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                    .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                    .andReturn().getResponse().getContentAsByteArray();
            assertArrayEquals(signedBytes, got);
        }

        mockMvc.perform(get("/api/conventions/" + convention.getId() + "/pdf-signe"))
                .andExpect(status().isUnauthorized());

        for (Compte denied : new Compte[]{otherStudent, otherCompany, juryOnly, unrelatedTeacher, giCoord}) {
            mockMvc.perform(get("/api/conventions/" + convention.getId() + "/pdf-signe")
                    .with(SecurityMockMvcRequestPostProcessors.user(denied.getEmail()).roles(denied.getRole().name())))
                    .andExpect(status().isForbidden());
        }

        mockMvc.perform(get("/api/conventions/999999/pdf-signe")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isNotFound());
    }

    @Test
    void reportPdf_allowsAuthorizedAndBlocksUnauthorized() throws Exception {
        for (Compte ok : new Compte[]{ownerStudent, ownerCompany, supervisor, iidCoord}) {
            byte[] got = mockMvc.perform(get("/api/suivi/rapports/" + rapport.getId() + "/pdf")
                    .with(SecurityMockMvcRequestPostProcessors.user(ok.getEmail()).roles(ok.getRole().name())))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                    .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                    .andReturn().getResponse().getContentAsByteArray();
            assertArrayEquals(rapportBytes, got);
        }

        mockMvc.perform(get("/api/suivi/rapports/" + rapport.getId() + "/pdf"))
                .andExpect(status().isUnauthorized());

        for (Compte denied : new Compte[]{otherStudent, otherCompany, juryOnly, unrelatedTeacher, giCoord}) {
            mockMvc.perform(get("/api/suivi/rapports/" + rapport.getId() + "/pdf")
                    .with(SecurityMockMvcRequestPostProcessors.user(denied.getEmail()).roles(denied.getRole().name())))
                    .andExpect(status().isForbidden());
        }

        mockMvc.perform(get("/api/suivi/rapports/999999/pdf")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isNotFound());
    }

    @Test
    void signedConventionAndReportPdf_rejectTraversalMissingAndInvalidFilesWithoutPathLeakage() throws Exception {
        // Path traversal on signedPdfPath
        convention.setSignedPdfPath("../pom.xml");
        conventionRepository.save(convention);
        String err1 = mockMvc.perform(get("/api/conventions/" + convention.getId() + "/pdf-signe")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(err1.contains("pom.xml"));
        assertFalse(err1.contains("uploads"));

        // Missing signedPdfPath
        convention.setSignedPdfPath(null);
        conventionRepository.save(convention);
        mockMvc.perform(get("/api/conventions/" + convention.getId() + "/pdf-signe")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isNotFound());

        // Path traversal on report fichierPath
        rapport.setFichierPath("../pom.xml");
        rapportRepository.save(rapport);
        String err2 = mockMvc.perform(get("/api/suivi/rapports/" + rapport.getId() + "/pdf")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(err2.contains("pom.xml"));
        assertFalse(err2.contains("uploads"));

        // Non-PDF bytes inside report .pdf file
        Path dir = Paths.get(uploadDir, "rapports").toAbsolutePath().normalize();
        String badName = "bad_rapport_" + suffix + ".pdf";
        Path badFile = dir.resolve(badName);
        Files.writeString(badFile, "NOT A PDF", StandardCharsets.UTF_8);
        createdFiles.add(badFile);
        rapport.setFichierPath("rapports/" + badName);
        rapportRepository.save(rapport);
        String err3 = mockMvc.perform(get("/api/suivi/rapports/" + rapport.getId() + "/pdf")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(err3.contains(badName));
        assertFalse(err3.contains("uploads"));
    }

    private Etudiant createStudent(String email, String num, Filiere f, AnneeUniversitaire a, String pwd) {
        Etudiant e = new Etudiant();
        e.setEmail(email); e.setMotDePasseHash(pwd); e.setNom("Etu"); e.setPrenom("Test");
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

    private Coordinateur createCoord(String email, Filiere f, String pwd) {
        Coordinateur c = new Coordinateur();
        c.setEmail(email); c.setMotDePasseHash(pwd); c.setNom("Coord"); c.setPrenom("Test");
        c.setRole(Role.COORDINATEUR); c.setActif(true); c.setFiliere(f);
        return compteRepository.save(c);
    }
}
