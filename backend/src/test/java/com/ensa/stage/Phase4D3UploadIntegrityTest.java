package com.ensa.stage;

import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.*;
import com.ensa.stage.repository.*;
import com.ensa.stage.service.FileStorageService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase4D3UploadIntegrityTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private CompteRepository compteRepository;
    @Autowired private EtudiantRepository etudiantRepository;
    @Autowired private FiliereRepository filiereRepository;
    @Autowired private AnneeUniversitaireRepository anneeRepository;
    @Autowired private OffreStageRepository offreRepository;
    @Autowired private CandidatureRepository candidatureRepository;
    @Autowired private ConventionRepository conventionRepository;
    @Autowired private FileStorageService fileStorageService;
    @Autowired private PasswordEncoder passwordEncoder;

    @Value("${app.storage.upload-dir:./uploads}")
    private String uploadDir;

    private final List<Path> createdFiles = new ArrayList<>();
    private final byte[] validPdf = "%PDF-1.4\n%Phase4D3 Test PDF\n".getBytes(StandardCharsets.US_ASCII);

    private String suffix;
    private Filiere iid;
    private Filiere gi;
    private AnneeUniversitaire activeYear;
    private AnneeUniversitaire closedYear;
    private Etudiant iidStudent;
    private Etudiant otherStudent;
    private Entreprise company;
    private OffreStage giOffer;
    private OffreStage iidOffer;
    private OffreStage closedOffer;
    private Convention draftConv;
    private Convention signedOutOfWindowConv;
    private Convention validConv;

    @BeforeEach
    void setUp() {
        suffix = UUID.randomUUID().toString().substring(0, 8);
        String pwd = passwordEncoder.encode("Test1234!");

        iid = filiereRepository.findByCode("IID").orElseThrow();
        gi = filiereRepository.findByCode("GI").orElseThrow();
        activeYear = anneeRepository.findByActiveTrue().orElseThrow();
        closedYear = anneeRepository.save(AnneeUniversitaire.builder()
                .libelle("2020-2021-" + suffix).active(false).cloturee(true).build());

        iidStudent = createStudent("p4d3-e1-" + suffix + "@ensa.ma", "P4D3-1-" + suffix, iid, activeYear, pwd);
        otherStudent = createStudent("p4d3-e2-" + suffix + "@ensa.ma", "P4D3-2-" + suffix, iid, activeYear, pwd);
        company = createCompany("p4d3-c-" + suffix + "@corp.ma", "P4D3 Corp " + suffix, pwd);

        giOffer = saveOffer("Offre GI " + suffix, gi, activeYear, StatutOffre.PUBLIEE);
        iidOffer = saveOffer("Offre IID " + suffix, iid, activeYear, StatutOffre.PUBLIEE);
        closedOffer = saveOffer("Offre Closed " + suffix, iid, closedYear, StatutOffre.PUBLIEE);

        OffreStage iidOffer2 = saveOffer("Offre IID 2 " + suffix, iid, activeYear, StatutOffre.PUBLIEE);
        OffreStage iidOffer3 = saveOffer("Offre IID 3 " + suffix, iid, activeYear, StatutOffre.PUBLIEE);

        Candidature c1 = candidatureRepository.save(Candidature.builder()
                .etudiant(iidStudent).offre(iidOffer).statut(StatutCandidature.CONFIRMEE).build());
        draftConv = conventionRepository.save(Convention.builder()
                .numeroUnique("CONV-DRAFT-" + suffix).candidature(c1).etudiant(iidStudent).entreprise(company)
                .anneeUniversitaire(activeYear).dateDebut(LocalDate.now().plusDays(10))
                .dateFin(LocalDate.now().plusMonths(5)).statut(StatutConvention.BROUILLON).build());

        Candidature c2 = candidatureRepository.save(Candidature.builder()
                .etudiant(iidStudent).offre(iidOffer2).statut(StatutCandidature.CONFIRMEE).build());
        signedOutOfWindowConv = conventionRepository.save(Convention.builder()
                .numeroUnique("CONV-OLD-" + suffix).candidature(c2).etudiant(iidStudent).entreprise(company)
                .anneeUniversitaire(activeYear).dateDebut(LocalDate.now().minusMonths(6))
                .dateFin(LocalDate.now().minusMonths(2)).statut(StatutConvention.SIGNEE).build());

        Candidature c3 = candidatureRepository.save(Candidature.builder()
                .etudiant(iidStudent).offre(iidOffer3).statut(StatutCandidature.CONFIRMEE).build());
        validConv = conventionRepository.save(Convention.builder()
                .numeroUnique("CONV-VAL-" + suffix).candidature(c3).etudiant(iidStudent).entreprise(company)
                .anneeUniversitaire(activeYear).dateDebut(LocalDate.now().plusDays(5))
                .dateFin(LocalDate.now().plusMonths(5)).statut(StatutConvention.VALIDEE).build());
    }

    @AfterEach
    void tearDown() {
        for (Path p : createdFiles) {
            try { Files.deleteIfExists(p); } catch (Exception ignored) {}
        }
    }

    @Test
    void rejectedPostuler_createsNoOrphanCvFile() throws Exception {
        Set<String> before = listFileNames("cv");
        MockMultipartFile cv = new MockMultipartFile("cv", "cv_4d3.pdf", "application/pdf", validPdf);

        // Wrong filiere (RG16)
        mockMvc.perform(multipart("/api/candidatures/postuler")
                .file(cv).param("offreId", String.valueOf(giOffer.getId()))
                .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isBadRequest());

        // Closed academic year (RG48)
        mockMvc.perform(multipart("/api/candidatures/postuler")
                .file(cv).param("offreId", String.valueOf(closedOffer.getId()))
                .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isBadRequest());

        // Duplicate application (RG15) — iidStudent already applied to iidOffer in setUp
        mockMvc.perform(multipart("/api/candidatures/postuler")
                .file(cv).param("offreId", String.valueOf(iidOffer.getId()))
                .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isBadRequest());

        assertEquals(before, listFileNames("cv"), "Rejected applications must not leave orphan CV files");
    }

    @Test
    void rejectedRapportAndSignedConventionUploads_createNoOrphanFiles() throws Exception {
        Set<String> beforeRapports = listFileNames("rapports");
        MockMultipartFile file = new MockMultipartFile("file", "doc_4d3.pdf", "application/pdf", validPdf);

        // Unauthorized student on report upload (RG6)
        mockMvc.perform(multipart("/api/suivi/conventions/" + signedOutOfWindowConv.getId() + "/rapports")
                .file(file).param("titre", "Hack").param("estFinal", "false")
                .with(SecurityMockMvcRequestPostProcessors.user(otherStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isBadRequest());

        // Non-SIGNEE convention (RG27)
        mockMvc.perform(multipart("/api/suivi/conventions/" + draftConv.getId() + "/rapports")
                .file(file).param("titre", "Early").param("estFinal", "false")
                .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isBadRequest());

        // Out-of-window progress report (RG34)
        mockMvc.perform(multipart("/api/suivi/conventions/" + signedOutOfWindowConv.getId() + "/rapports")
                .file(file).param("titre", "Late").param("estFinal", "false")
                .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isBadRequest());

        assertEquals(beforeRapports, listFileNames("rapports"), "Rejected report uploads must not leave orphan files");

        // Signed convention rejections
        Set<String> beforeSigned = listFileNames("conventions-signees");

        // Unauthorized student (RG6)
        mockMvc.perform(multipart("/api/conventions/" + validConv.getId() + "/signer")
                .file(file)
                .with(SecurityMockMvcRequestPostProcessors.user(otherStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isBadRequest());

        // Non-VALIDEE convention (RG26)
        mockMvc.perform(multipart("/api/conventions/" + draftConv.getId() + "/signer")
                .file(file)
                .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isBadRequest());

        assertEquals(beforeSigned, listFileNames("conventions-signees"),
                "Rejected signed convention uploads must not leave orphan files");
    }

    @Test
    void profileCvReplacement_preservesPreviousCvReferencedByCandidature() throws Exception {
        MockMultipartFile firstCv = new MockMultipartFile("file", "cv_old.pdf", "application/pdf", validPdf);
        mockMvc.perform(multipart("/api/auth/profil/etudiant/cv")
                .file(firstCv)
                .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk());

        String oldRelPath = etudiantRepository.findById(iidStudent.getId()).orElseThrow().getCvPath();
        assertNotNull(oldRelPath);
        Path oldAbs = Paths.get(uploadDir).toAbsolutePath().normalize().resolve(oldRelPath);
        createdFiles.add(oldAbs);
        assertTrue(Files.exists(oldAbs));

        // Existing candidature references the old profile CV
        OffreStage refOffer = saveOffer("Offre Ref " + suffix, iid, activeYear, StatutOffre.PUBLIEE);
        candidatureRepository.save(Candidature.builder()
                .etudiant(iidStudent).offre(refOffer).cvPath(oldRelPath).statut(StatutCandidature.SOUMISE).build());

        // Upload a replacement CV
        byte[] newPdfBytes = "%PDF-1.4\n%Phase4D3 New CV\n".getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile secondCv = new MockMultipartFile("file", "cv_new.pdf", "application/pdf", newPdfBytes);
        mockMvc.perform(multipart("/api/auth/profil/etudiant/cv")
                .file(secondCv)
                .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk());

        String newRelPath = etudiantRepository.findById(iidStudent.getId()).orElseThrow().getCvPath();
        assertNotNull(newRelPath);
        assertNotEquals(oldRelPath, newRelPath);
        Path newAbs = Paths.get(uploadDir).toAbsolutePath().normalize().resolve(newRelPath);
        createdFiles.add(newAbs);

        // Both old (referenced by candidature) and new CVs MUST exist
        assertTrue(Files.exists(oldAbs), "Previous profile CV referenced by candidature must not be deleted");
        assertTrue(Files.exists(newAbs));
    }

    @Test
    void deleteQuietly_removesValidLocalFileAndIgnoresUnsafePaths() throws Exception {
        Path cvDir = Paths.get(uploadDir, "cv").toAbsolutePath().normalize();
        Files.createDirectories(cvDir);
        String name = "temp_cleanup_" + suffix + ".pdf";
        Path tempFile = cvDir.resolve(name);
        Files.write(tempFile, validPdf);
        assertTrue(Files.exists(tempFile));

        fileStorageService.deleteQuietly("cv/" + name);
        assertFalse(Files.exists(tempFile));

        // Unsafe traversal paths must be silently ignored without touching files outside uploadDir
        assertDoesNotThrow(() -> fileStorageService.deleteQuietly("../pom.xml"));
        assertDoesNotThrow(() -> fileStorageService.deleteQuietly("/etc/passwd"));
        assertTrue(Files.exists(Paths.get("pom.xml")));
    }

    private Set<String> listFileNames(String subFolder) throws IOException {
        Path dir = Paths.get(uploadDir, subFolder).toAbsolutePath().normalize();
        if (!Files.exists(dir)) return Set.of();
        try (Stream<Path> s = Files.list(dir)) {
            return s.map(p -> p.getFileName().toString()).collect(Collectors.toSet());
        }
    }

    private OffreStage saveOffer(String titre, Filiere f, AnneeUniversitaire year, StatutOffre statut) {
        return offreRepository.save(OffreStage.builder()
                .titre(titre).description("Desc").type(TypeOffre.PFE).dureeMois(5)
                .dateDebut(LocalDate.now().plusDays(15)).dateFin(LocalDate.now().plusMonths(5))
                .lieu("Khouribga").nombrePlaces(2).dateLimite(LocalDate.now().plusDays(10))
                .statut(statut).entreprise(company).anneeUniversitaire(year)
                .filieresConcernees(new HashSet<>(Set.of(f))).build());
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
}
