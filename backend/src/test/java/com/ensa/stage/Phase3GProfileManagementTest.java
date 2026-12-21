package com.ensa.stage;

import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.*;
import com.ensa.stage.repository.*;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase3GProfileManagementTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AnneeUniversitaireRepository anneeRepository;
    @Autowired private CompteRepository compteRepository;
    @Autowired private EtudiantRepository etudiantRepository;
    @Autowired private EntrepriseRepository entrepriseRepository;
    @Autowired private EnseignantRepository enseignantRepository;
    @Autowired private CoordinateurRepository coordinateurRepository;
    @Autowired private FiliereRepository filiereRepository;
    @Autowired private OffreStageRepository offreRepository;
    @Autowired private CandidatureRepository candidatureRepository;
    @Autowired private ConventionRepository conventionRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Value("${app.storage.upload-dir:./uploads}")
    private String uploadDir;

    private Filiere iid;
    private AnneeUniversitaire activeAnnee;
    private Etudiant student;
    private Etudiant otherStudent;
    private Entreprise company;
    private Enseignant teacher;
    private Coordinateur coord;
    private String pwd;
    private final List<Path> createdFiles = new ArrayList<>();
    private final byte[] validPdfBytes = "%PDF-1.4\n%Phase 3G Student CV\n".getBytes(StandardCharsets.US_ASCII);

    @BeforeEach
    void setUp() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        pwd = passwordEncoder.encode("Pass3G123!");
        iid = filiereRepository.findByCode("IID").orElseThrow();
        activeAnnee = anneeRepository.findByActiveTrue().orElseThrow();

        student = createStudent("stu-" + s + "@ensa.ma", "N3G-" + s, iid, activeAnnee);
        otherStudent = createStudent("stu2-" + s + "@ensa.ma", "N3G2-" + s, iid, activeAnnee);
        company = createCompany("ent-" + s + "@corp.ma", "Corp 3G " + s);
        teacher = createTeacher("ens-" + s + "@ensa.ma");
        coord = createCoord("coord-" + s + "@ensa.ma", iid);
    }

    @AfterEach
    void cleanFiles() {
        for (Path p : createdFiles) {
            try { Files.deleteIfExists(p); } catch (Exception ignored) {}
        }
        createdFiles.clear();
    }

    @Test
    void profileView_hidesSensitiveInternalFieldsAndNestedEntities() throws Exception {
        student.setCvPath("cv/test_3g_hidden.pdf");
        etudiantRepository.save(student);

        List<Map.Entry<String, String>> callers = List.of(
                Map.entry(student.getEmail(), "ETUDIANT"),
                Map.entry(company.getEmail(), "ENTREPRISE"),
                Map.entry(teacher.getEmail(), "ENSEIGNANT"),
                Map.entry(coord.getEmail(), "COORDINATEUR")
        );

        for (Map.Entry<String, String> caller : callers) {
            String json = mockMvc.perform(get("/api/auth/me")
                            .with(SecurityMockMvcRequestPostProcessors.user(caller.getKey()).roles(caller.getValue())))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

            assertFalse(json.contains("motDePasseHash"), caller.getValue() + " leaked motDePasseHash");
            assertFalse(json.contains("cvPath"), caller.getValue() + " leaked cvPath");
            assertFalse(json.contains("etudiantNom"), caller.getValue() + " leaked etudiantNom");
            assertFalse(json.contains("etudiantPrenom"), caller.getValue() + " leaked etudiantPrenom");
            assertFalse(json.contains("entrepriseNom"), caller.getValue() + " leaked entrepriseNom");
            assertFalse(json.contains("enseignantNom"), caller.getValue() + " leaked enseignantNom");
            assertFalse(json.contains("enseignantPrenom"), caller.getValue() + " leaked enseignantPrenom");
            assertFalse(json.contains("coordinateurNom"), caller.getValue() + " leaked coordinateurNom");
            assertFalse(json.contains("coordinateurPrenom"), caller.getValue() + " leaked coordinateurPrenom");
            assertFalse(json.contains("\"actif\""), caller.getValue() + " leaked actif");
            assertFalse(json.contains("dateCreation"), caller.getValue() + " leaked dateCreation");
            assertFalse(json.contains("motifRefus"), caller.getValue() + " leaked motifRefus");

            JsonNode node = objectMapper.readTree(json);
            assertFalse(node.has("filiere"), "Should use flat filiereCode/filiereLibelle");
            assertFalse(node.has("anneeUniversitaire"), "Should use flat anneeLibelle");
        }

        // Verify student-specific flat fields
        mockMvc.perform(get("/api/auth/me")
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.filiereCode").value("IID"))
                .andExpect(jsonPath("$.filiereLibelle").exists())
                .andExpect(jsonPath("$.anneeLibelle").value(activeAnnee.getLibelle()))
                .andExpect(jsonPath("$.cvDisponible").value(true));
    }

    @Test
    void profileEndpoints_enforceAuthAndRoleRestrictions() throws Exception {
        // Unauthenticated -> 401
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/auth/profil/etudiant").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/auth/profil/entreprise").contentType(MediaType.APPLICATION_JSON)
                .content("{\"responsable\":\"R\",\"secteur\":\"S\",\"ville\":\"V\"}")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/auth/profil/enseignant").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/auth/profil/coordinateur").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/profil/etudiant/cv/preview")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/profil/etudiant/cv/download")).andExpect(status().isUnauthorized());

        // Cross-role -> 403
        mockMvc.perform(put("/api/auth/profil/entreprise").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"responsable\":\"R\",\"secteur\":\"S\",\"ville\":\"V\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/auth/profil/enseignant").contentType(MediaType.APPLICATION_JSON).content("{}")
                        .with(SecurityMockMvcRequestPostProcessors.user(company.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/auth/profil/coordinateur").contentType(MediaType.APPLICATION_JSON).content("{}")
                        .with(SecurityMockMvcRequestPostProcessors.user(teacher.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/auth/profil/etudiant").contentType(MediaType.APPLICATION_JSON).content("{}")
                        .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/auth/profil/etudiant/cv/preview")
                        .with(SecurityMockMvcRequestPostProcessors.user(company.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/auth/profil/etudiant/cv/download")
                        .with(SecurityMockMvcRequestPostProcessors.user(teacher.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isForbidden());
    }

    @Test
    void eachRole_updatesOnlyPermittedFields_andIgnoresProtectedFields() throws Exception {
        // ETUDIANT
        String origStuEmail = student.getEmail();
        String origStuNum = student.getNumeroEtudiant();
        mockMvc.perform(put("/api/auth/profil/etudiant")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"telephone\":\"0611111111\",\"competences\":\"Java, React\",\"liensProfessionnels\":\"https://github.com/x\","
                                + "\"nom\":\"HACK\",\"prenom\":\"HACK\",\"email\":\"hack@ensa.ma\",\"numeroEtudiant\":\"FAKE\","
                                + "\"anneeEtude\":1,\"role\":\"COORDINATEUR\",\"actif\":false}")
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.telephone").value("0611111111"))
                .andExpect(jsonPath("$.competences").value("Java, React"))
                .andExpect(jsonPath("$.liensProfessionnels").value("https://github.com/x"))
                .andExpect(jsonPath("$.nom").value("Etu"))
                .andExpect(jsonPath("$.email").value(origStuEmail))
                .andExpect(jsonPath("$.numeroEtudiant").value(origStuNum));
        Etudiant stuDb = etudiantRepository.findById(student.getId()).orElseThrow();
        assertEquals(Role.ETUDIANT, stuDb.getRole());
        assertTrue(stuDb.isActif());
        assertEquals(5, stuDb.getAnneeEtude());

        // ENTREPRISE
        String origRs = company.getRaisonSociale();
        String origEntNom = company.getNom();
        mockMvc.perform(put("/api/auth/profil/entreprise")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"telephone\":\"0522222222\",\"responsable\":\"Mme RH\",\"adresse\":\"Bd Hassan II\","
                                + "\"siteWeb\":\"https://corp.ma\",\"secteur\":\"Cloud\",\"ville\":\"Casablanca\","
                                + "\"nom\":\"HACK\",\"raisonSociale\":\"HACK CORP\",\"email\":\"h@corp.ma\",\"validee\":false,\"motifRefus\":\"fake\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(company.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.responsable").value("Mme RH"))
                .andExpect(jsonPath("$.secteur").value("Cloud"))
                .andExpect(jsonPath("$.ville").value("Casablanca"))
                .andExpect(jsonPath("$.adresse").value("Bd Hassan II"))
                .andExpect(jsonPath("$.siteWeb").value("https://corp.ma"))
                .andExpect(jsonPath("$.raisonSociale").value(origRs))
                .andExpect(jsonPath("$.nom").value(origEntNom))
                .andExpect(jsonPath("$.validee").value(true));

        // ENSEIGNANT
        mockMvc.perform(put("/api/auth/profil/enseignant")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"telephone\":\"0633333333\",\"departement\":\"Maths & Info\",\"specialite\":\"IA\","
                                + "\"nom\":\"HACK\",\"prenom\":\"HACK\",\"email\":\"h@ensa.ma\",\"role\":\"COORDINATEUR\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(teacher.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.telephone").value("0633333333"))
                .andExpect(jsonPath("$.departement").value("Maths & Info"))
                .andExpect(jsonPath("$.specialite").value("IA"))
                .andExpect(jsonPath("$.nom").value("Prof"))
                .andExpect(jsonPath("$.role").value("ENSEIGNANT"));

        // COORDINATEUR (telephone only)
        mockMvc.perform(put("/api/auth/profil/coordinateur")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"telephone\":\"0644444444\",\"nom\":\"HACK\",\"prenom\":\"HACK\",\"filiereCode\":\"GI\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.telephone").value("0644444444"))
                .andExpect(jsonPath("$.nom").value("Coord"))
                .andExpect(jsonPath("$.filiereCode").value("IID"));
    }

    @Test
    void invalidFieldValues_return400() throws Exception {
        // Student telephone > 30
        mockMvc.perform(put("/api/auth/profil/etudiant")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"telephone\":\"" + "1".repeat(35) + "\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isBadRequest());

        // Student competences > 500
        mockMvc.perform(put("/api/auth/profil/etudiant")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"competences\":\"" + "a".repeat(505) + "\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isBadRequest());

        // Company blank required fields
        mockMvc.perform(put("/api/auth/profil/entreprise")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"responsable\":\"  \",\"secteur\":\"IT\",\"ville\":\"Rabat\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(company.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isBadRequest());

        // Teacher department > 120
        mockMvc.perform(put("/api/auth/profil/enseignant")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"departement\":\"" + "d".repeat(125) + "\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(teacher.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isBadRequest());

        // Coordinator telephone > 30
        mockMvc.perform(put("/api/auth/profil/coordinateur")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"telephone\":\"" + "9".repeat(31) + "\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void closedAcademicYear_allowsStudentProfileAndCv_whileKeepingAcademicWritesBlocked() throws Exception {
        String s = UUID.randomUUID().toString().substring(0, 8);
        AnneeUniversitaire closedYear = anneeRepository.save(AnneeUniversitaire.builder()
                .libelle("2023-2024-" + s).active(false).cloturee(true).dateCloture(LocalDateTime.now()).build());
        Etudiant archivedStu = createStudent("arch-" + s + "@ensa.ma", "NARCH-" + s, iid, closedYear);

        // Profile update allowed on closed academic year
        mockMvc.perform(put("/api/auth/profil/etudiant")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"telephone\":\"0655555555\",\"competences\":\"Spring Boot\",\"liensProfessionnels\":\"https://linkedin.com/in/x\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(archivedStu.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.telephone").value("0655555555"))
                .andExpect(jsonPath("$.competences").value("Spring Boot"));

        // CV upload allowed on closed academic year
        mockMvc.perform(multipart("/api/auth/profil/etudiant/cv")
                        .file(new MockMultipartFile("file", "cv.pdf", "application/pdf", validPdfBytes))
                        .with(SecurityMockMvcRequestPostProcessors.user(archivedStu.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cvDisponible").value(true));

        Etudiant reloaded = etudiantRepository.findById(archivedStu.getId()).orElseThrow();
        if (reloaded.getCvPath() != null) {
            createdFiles.add(Paths.get(uploadDir).toAbsolutePath().normalize().resolve(reloaded.getCvPath()));
        }

        // Academic operation (creating an amendment on a closed-year convention) remains blocked (RG48)
        OffreStage oldOffer = offreRepository.save(OffreStage.builder()
                .titre("Old PFE " + s).description("Desc").type(TypeOffre.PFE).dureeMois(5)
                .dateDebut(LocalDate.now().minusYears(2)).dateFin(LocalDate.now().minusYears(2).plusMonths(5))
                .lieu("Khouribga").nombrePlaces(1).dateLimite(LocalDate.now().minusYears(2).minusDays(10))
                .statut(StatutOffre.PUBLIEE).entreprise(company).anneeUniversitaire(closedYear)
                .filieresConcernees(new HashSet<>(Set.of(iid))).build());
        Candidature oldCand = candidatureRepository.save(Candidature.builder()
                .etudiant(archivedStu).offre(oldOffer).statut(StatutCandidature.CONFIRMEE).build());
        Convention oldConv = conventionRepository.save(Convention.builder()
                .numeroUnique("CONV-ARCH-" + s).candidature(oldCand).etudiant(archivedStu).entreprise(company)
                .encadrant(teacher).anneeUniversitaire(closedYear).tuteurEntreprise("T").tuteurEmail("t@c.ma")
                .sujet("Old").missions("M").dateDebut(LocalDate.now().minusYears(2)).dateFin(LocalDate.now().minusYears(2).plusMonths(5))
                .statut(StatutConvention.SIGNEE).build());
        mockMvc.perform(post("/api/conventions/" + oldConv.getId() + "/avenants")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"objetModification\":\"Interdit\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(company.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cvPreviewAndDownload_returnPdfWithSecurityHeaders_andRestrictToOwner() throws Exception {
        // Upload valid CV
        mockMvc.perform(multipart("/api/auth/profil/etudiant/cv")
                        .file(new MockMultipartFile("file", "mon_cv.pdf", "application/pdf", validPdfBytes))
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cvDisponible").value(true));

        Etudiant stuDb = etudiantRepository.findById(student.getId()).orElseThrow();
        assertNotNull(stuDb.getCvPath());
        String savedCvPath = stuDb.getCvPath();
        createdFiles.add(Paths.get(uploadDir).toAbsolutePath().normalize().resolve(savedCvPath));

        // Subsequent GET /api/auth/me returns cvDisponible: true for owner and false for student without CV
        mockMvc.perform(get("/api/auth/me")
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cvDisponible").value(true))
                .andExpect(jsonPath("$.cvPath").doesNotExist());
        mockMvc.perform(get("/api/auth/me")
                        .with(SecurityMockMvcRequestPostProcessors.user(otherStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cvDisponible").value(false))
                .andExpect(jsonPath("$.cvPath").doesNotExist());

        // Uploading an invalid PDF must fail (400) without corrupting the existing CV path or bytes
        mockMvc.perform(multipart("/api/auth/profil/etudiant/cv")
                        .file(new MockMultipartFile("file", "corrupt.pdf", "application/pdf", "bad bytes".getBytes(StandardCharsets.UTF_8)))
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isBadRequest());
        assertEquals(savedCvPath, etudiantRepository.findById(student.getId()).orElseThrow().getCvPath());

        // Preview -> inline + security headers + original PDF bytes
        byte[] previewBytes = mockMvc.perform(get("/api/auth/profil/etudiant/cv/preview")
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PDF_VALUE))
                .andExpect(header().string("Content-Disposition", containsString("inline; filename=\"CV_" + student.getNumeroEtudiant() + ".pdf\"")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(header().string("Cache-Control", containsString("private")))
                .andReturn().getResponse().getContentAsByteArray();
        assertArrayEquals(validPdfBytes, previewBytes);

        // Download -> attachment + security headers + original PDF bytes
        byte[] downloadBytes = mockMvc.perform(get("/api/auth/profil/etudiant/cv/download")
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PDF_VALUE))
                .andExpect(header().string("Content-Disposition", containsString("attachment; filename=\"CV_" + student.getNumeroEtudiant() + ".pdf\"")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(header().string("Cache-Control", containsString("private")))
                .andReturn().getResponse().getContentAsByteArray();
        assertArrayEquals(validPdfBytes, downloadBytes);

        // Another student does NOT receive student's CV (gets 404 because identity comes solely from Authentication)
        mockMvc.perform(get("/api/auth/profil/etudiant/cv/preview")
                        .with(SecurityMockMvcRequestPostProcessors.user(otherStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/auth/profil/etudiant/cv/download")
                        .with(SecurityMockMvcRequestPostProcessors.user(otherStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isNotFound());
    }

    @Test
    void cvPreviewAndDownload_rejectMissingNonPdfAndUnsafePaths() throws Exception {
        // Upload non-PDF bytes disguised as .pdf -> 400
        mockMvc.perform(multipart("/api/auth/profil/etudiant/cv")
                        .file(new MockMultipartFile("file", "fake.pdf", "application/pdf", "not a pdf".getBytes(StandardCharsets.UTF_8)))
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isBadRequest());

        // Missing CV -> 404
        mockMvc.perform(get("/api/auth/profil/etudiant/cv/preview")
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/auth/profil/etudiant/cv/download")
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isNotFound());

        // Path traversal -> 400 without exposing path
        student.setCvPath("../pom.xml");
        etudiantRepository.save(student);
        String travErr = mockMvc.perform(get("/api/auth/profil/etudiant/cv/preview")
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(travErr.contains("pom.xml"));

        // Missing file on disk -> 404 without leaking path
        student.setCvPath("cv/missing_3g_file.pdf");
        etudiantRepository.save(student);
        String missErr = mockMvc.perform(get("/api/auth/profil/etudiant/cv/download")
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(missErr.contains("missing_3g_file.pdf"));

        // Non-PDF content stored on disk with .pdf extension -> 400
        Path cvDir = Paths.get(uploadDir, "cv").toAbsolutePath().normalize();
        Files.createDirectories(cvDir);
        Path badPdf = cvDir.resolve("bad_content_3g_" + UUID.randomUUID() + ".pdf");
        Files.write(badPdf, "plain text pretending to be pdf".getBytes(StandardCharsets.UTF_8));
        createdFiles.add(badPdf);
        student.setCvPath("cv/" + badPdf.getFileName());
        etudiantRepository.save(student);

        mockMvc.perform(get("/api/auth/profil/etudiant/cv/preview")
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/auth/profil/etudiant/cv/download")
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isBadRequest());
    }

    private Etudiant createStudent(String email, String num, Filiere f, AnneeUniversitaire annee) {
        Etudiant e = new Etudiant();
        e.setEmail(email); e.setMotDePasseHash(pwd); e.setNom("Etu"); e.setPrenom("Test");
        e.setRole(Role.ETUDIANT); e.setActif(true); e.setNumeroEtudiant(num);
        e.setFiliere(f); e.setAnneeEtude(5); e.setAnneeUniversitaire(annee);
        return compteRepository.save(e);
    }

    private Entreprise createCompany(String email, String rs) {
        Entreprise e = new Entreprise();
        e.setEmail(email); e.setMotDePasseHash(pwd); e.setNom(rs); e.setPrenom("");
        e.setRole(Role.ENTREPRISE); e.setActif(true); e.setValidee(true);
        e.setRaisonSociale(rs); e.setSecteur("IT"); e.setVille("Khouribga"); e.setResponsable("RH");
        return compteRepository.save(e);
    }

    private Enseignant createTeacher(String email) {
        Enseignant e = new Enseignant();
        e.setEmail(email); e.setMotDePasseHash(pwd); e.setNom("Prof"); e.setPrenom("Test");
        e.setRole(Role.ENSEIGNANT); e.setActif(true); e.setDepartement("Info");
        return compteRepository.save(e);
    }

    private Coordinateur createCoord(String email, Filiere f) {
        Coordinateur c = new Coordinateur();
        c.setEmail(email); c.setMotDePasseHash(pwd); c.setNom("Coord"); c.setPrenom(f.getCode());
        c.setRole(Role.COORDINATEUR); c.setActif(true); c.setFiliere(f);
        return compteRepository.save(c);
    }
}
