package com.ensa.stage;

import com.ensa.stage.exception.BusinessException;
import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.*;
import com.ensa.stage.repository.*;
import com.ensa.stage.service.FileStorageService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase3CCandidateDetailsAndCvTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AnneeUniversitaireRepository anneeRepository;
    @Autowired private CompteRepository compteRepository;
    @Autowired private FiliereRepository filiereRepository;
    @Autowired private OffreStageRepository offreRepository;
    @Autowired private CandidatureRepository candidatureRepository;
    @Autowired private FileStorageService fileStorageService;
    @Autowired private PasswordEncoder passwordEncoder;

    @Value("${app.storage.upload-dir:./uploads}")
    private String uploadDir;

    private final List<Path> createdFiles = new ArrayList<>();
    private final byte[] fakePdfBytes = "%PDF-1.4\n%Test CV Phase 3C\n".getBytes(StandardCharsets.US_ASCII);
    private final byte[] fallbackPdfBytes = "%PDF-1.4\n%Profile Fallback CV\n".getBytes(StandardCharsets.US_ASCII);

    private AnneeUniversitaire activeYear;
    private Coordinateur iidCoord;
    private Entreprise ownerCompany;
    private Entreprise otherCompany;
    private Enseignant teacher;
    private Etudiant studentWithCv;
    private Etudiant studentFallbackCv;
    private Etudiant studentNoCv;
    private Candidature candWithOwnCv;
    private Candidature candFallbackCv;
    private Candidature candNoCv;
    private String appCvRelPath;
    private String profileCvRelPath;

    @BeforeEach
    void setUp() throws Exception {
        String s = UUID.randomUUID().toString().substring(0, 8);
        String pwd = passwordEncoder.encode("Test1234!");

        Path cvDir = Paths.get(uploadDir, "cv").toAbsolutePath().normalize();
        Files.createDirectories(cvDir);

        appCvRelPath = "cv/test_3c_app_" + s + ".pdf";
        profileCvRelPath = "cv/test_3c_profile_" + s + ".pdf";
        Path appFile = cvDir.resolve("test_3c_app_" + s + ".pdf");
        Path profileFile = cvDir.resolve("test_3c_profile_" + s + ".pdf");
        Files.write(appFile, fakePdfBytes);
        Files.write(profileFile, fallbackPdfBytes);
        createdFiles.add(appFile);
        createdFiles.add(profileFile);

        Filiere iid = filiereRepository.findByCode("IID").orElseThrow();
        activeYear = anneeRepository.findByActiveTrue().orElseThrow();

        iidCoord = createCoord("coord3c-" + s + "@ensa.ma", iid, pwd);
        ownerCompany = createCompany("ent1-" + s + "@corp.ma", "Alpha " + s, pwd);
        otherCompany = createCompany("ent2-" + s + "@corp.ma", "Beta " + s, pwd);
        teacher = createTeacher("ens3c-" + s + "@ensa.ma", pwd);

        studentWithCv = createStudent("e1-" + s + "@ensa.ma", "E1-" + s, iid, activeYear, pwd, profileCvRelPath);
        studentFallbackCv = createStudent("e2-" + s + "@ensa.ma", "E2-" + s, iid, activeYear, pwd, profileCvRelPath);
        studentNoCv = createStudent("e3-" + s + "@ensa.ma", "E3-" + s, iid, activeYear, pwd, null);

        OffreStage offer = offreRepository.save(OffreStage.builder()
                .titre("PFE 3C " + s).description("Desc").type(TypeOffre.PFE).dureeMois(5)
                .dateDebut(LocalDate.now().plusDays(20)).dateFin(LocalDate.now().plusMonths(5))
                .lieu("Khouribga").nombrePlaces(3).dateLimite(LocalDate.now().plusDays(10))
                .statut(StatutOffre.PUBLIEE).entreprise(ownerCompany).anneeUniversitaire(activeYear)
                .filieresConcernees(new HashSet<>(Set.of(iid))).build());

        candWithOwnCv = candidatureRepository.save(Candidature.builder()
                .etudiant(studentWithCv).offre(offer).cvPath(appCvRelPath)
                .lettreMotivation("Ma lettre motivée").message("Disponible dès février")
                .statut(StatutCandidature.SOUMISE).build());

        candFallbackCv = candidatureRepository.save(Candidature.builder()
                .etudiant(studentFallbackCv).offre(offer).cvPath(null)
                .lettreMotivation("Lettre fallback").message("CV depuis profil")
                .statut(StatutCandidature.EN_EXAMEN).build());

        candNoCv = candidatureRepository.save(Candidature.builder()
                .etudiant(studentNoCv).offre(offer).cvPath(null)
                .lettreMotivation("Sans CV").message("Envoi prochain")
                .statut(StatutCandidature.SOUMISE).build());
    }

    @AfterEach
    void tearDown() {
        for (Path p : createdFiles) {
            try {
                Files.deleteIfExists(p);
            } catch (Exception ignored) {
            }
        }
    }

    @Test
    void owningCompany_canViewDetailsAndListWithoutLeakingSensitiveFields() throws Exception {
        String detailJson = mockMvc.perform(get("/api/candidatures/" + candWithOwnCv.getId() + "/details")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode node = objectMapper.readTree(detailJson);
        assertEquals(candWithOwnCv.getId().longValue(), node.get("id").asLong());
        assertEquals("SOUMISE", node.get("statut").asText());
        assertEquals("Ma lettre motivée", node.get("lettreMotivation").asText());
        assertEquals("Disponible dès février", node.get("message").asText());
        assertTrue(node.get("cvDisponible").asBoolean());
        assertEquals(studentWithCv.getNumeroEtudiant(), node.get("etudiant").get("numeroEtudiant").asText());
        assertEquals("IID", node.get("etudiant").get("filiereCode").asText());

        // Sensitive/private/filesystem fields must NOT appear
        assertFalse(detailJson.contains("motDePasseHash"));
        assertFalse(detailJson.contains("cvPath"));
        assertFalse(detailJson.contains(appCvRelPath));
        assertFalse(detailJson.contains("\"actif\""));
        assertFalse(detailJson.contains("\"dateCreation\""));

        // List endpoint also uses DTO without sensitive/path fields
        String listJson = mockMvc.perform(get("/api/candidatures/entreprise")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(listJson.contains("motDePasseHash"));
        assertFalse(listJson.contains("cvPath"));
        assertFalse(listJson.contains(appCvRelPath));
        assertFalse(listJson.contains("\"actif\""));
    }

    @Test
    void owningCompany_canDownloadOwnAndFallbackCvWhileMissingCvReturns404() throws Exception {
        // Application CV takes precedence over profile CV
        byte[] appBytes = mockMvc.perform(get("/api/candidatures/" + candWithOwnCv.getId() + "/cv")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PDF_VALUE))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"CV_" + studentWithCv.getNumeroEtudiant() + ".pdf\""))
                .andReturn().getResponse().getContentAsByteArray();
        assertArrayEquals(fakePdfBytes, appBytes);

        // Fallback to student's profile CV when application cvPath is null
        byte[] fbBytes = mockMvc.perform(get("/api/candidatures/" + candFallbackCv.getId() + "/cv")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PDF_VALUE))
                .andReturn().getResponse().getContentAsByteArray();
        assertArrayEquals(fallbackPdfBytes, fbBytes);

        // Missing CV reports cvDisponible=false and 404 on download without path leakage
        String noCvDetail = mockMvc.perform(get("/api/candidatures/" + candNoCv.getId() + "/details")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(objectMapper.readTree(noCvDetail).get("cvDisponible").asBoolean());

        String noCvErr = mockMvc.perform(get("/api/candidatures/" + candNoCv.getId() + "/cv")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(noCvErr.contains("uploads"));

        // Non-existent file on disk returns 404 without leaking path
        candNoCv.setCvPath("cv/does_not_exist_3c.pdf");
        candidatureRepository.save(candNoCv);
        String missingDiskErr = mockMvc.perform(get("/api/candidatures/" + candNoCv.getId() + "/cv")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(missingDiskErr.contains("does_not_exist_3c.pdf"));

        // Non-existent candidature ID returns 404
        mockMvc.perform(get("/api/candidatures/999999/details")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/candidatures/999999/cv")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isNotFound());
    }

    @Test
    void unauthorizedActors_cannotAccessCandidateDetailsOrCv() throws Exception {
        // Unauthenticated -> 401
        mockMvc.perform(get("/api/candidatures/" + candWithOwnCv.getId() + "/details"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/candidatures/" + candWithOwnCv.getId() + "/cv"))
                .andExpect(status().isUnauthorized());

        // Other company, student, teacher, coordinator -> 403
        for (Compte unauthorized : new Compte[]{otherCompany, studentWithCv, teacher, iidCoord}) {
            mockMvc.perform(get("/api/candidatures/" + candWithOwnCv.getId() + "/details")
                    .with(SecurityMockMvcRequestPostProcessors.user(unauthorized.getEmail()).roles(unauthorized.getRole().name())))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/candidatures/" + candWithOwnCv.getId() + "/cv")
                    .with(SecurityMockMvcRequestPostProcessors.user(unauthorized.getEmail()).roles(unauthorized.getRole().name())))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void pathTraversalAttempts_areRejectedSafely() throws Exception {
        for (String badPath : new String[]{
                "../application.yml",
                "cv/../../pom.xml",
                "..\\..\\pom.xml",
                "/etc/passwd",
                "C:\\Windows\\win.ini",
                "cv/test\0.pdf"
        }) {
            assertThrows(BusinessException.class, () -> fileStorageService.loadPdfBytes(badPath));
        }

        // Also verify HTTP endpoint rejects traversal stored on entity without leaking path
        candNoCv.setCvPath("../pom.xml");
        candidatureRepository.save(candNoCv);
        String err = mockMvc.perform(get("/api/candidatures/" + candNoCv.getId() + "/cv")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(err.contains("pom.xml"));
        assertFalse(err.contains("uploads"));
    }

    @Test
    void closedAcademicYear_allowsReadOnlyDetailsAndCvWhileBlockingMutations() throws Exception {
        mockMvc.perform(post("/api/coordinateur/annees/" + activeYear.getId() + "/cloturer")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk());

        // RG48: historical read remains allowed
        String detailJson = mockMvc.perform(get("/api/candidatures/" + candWithOwnCv.getId() + "/details")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(objectMapper.readTree(detailJson).get("offre").get("anneeCloturee").asBoolean());

        mockMvc.perform(get("/api/candidatures/" + candWithOwnCv.getId() + "/cv")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk());

        // RG48: mutation remains blocked
        mockMvc.perform(post("/api/candidatures/" + candWithOwnCv.getId() + "/examiner")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isBadRequest());
    }

    private Coordinateur createCoord(String email, Filiere f, String pwd) {
        Coordinateur c = new Coordinateur();
        c.setEmail(email); c.setMotDePasseHash(pwd); c.setNom("Coord"); c.setPrenom("Test");
        c.setRole(Role.COORDINATEUR); c.setActif(true); c.setFiliere(f);
        return compteRepository.save(c);
    }

    private Enseignant createTeacher(String email, String pwd) {
        Enseignant e = new Enseignant();
        e.setEmail(email); e.setMotDePasseHash(pwd); e.setNom("Prof"); e.setPrenom("Test");
        e.setRole(Role.ENSEIGNANT); e.setActif(true);
        return compteRepository.save(e);
    }

    private Etudiant createStudent(String email, String num, Filiere f, AnneeUniversitaire a, String pwd, String cvPath) {
        Etudiant e = new Etudiant();
        e.setEmail(email); e.setMotDePasseHash(pwd); e.setNom("Nom"); e.setPrenom("Prenom");
        e.setTelephone("0600000000"); e.setCompetences("Java, React"); e.setLiensProfessionnels("https://github.com/test");
        e.setCvPath(cvPath); e.setRole(Role.ETUDIANT); e.setActif(true); e.setNumeroEtudiant(num);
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
}
