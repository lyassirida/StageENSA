package com.ensa.stage;

import com.ensa.stage.exception.BusinessException;
import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.*;
import com.ensa.stage.repository.*;
import com.ensa.stage.service.FileStorageService;
import com.ensa.stage.service.HistoriqueService;
import com.ensa.stage.service.PdfGeneratorService;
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
import java.time.LocalTime;
import java.util.*;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase4BSecurityHardeningTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CompteRepository compteRepository;
    @Autowired private FiliereRepository filiereRepository;
    @Autowired private AnneeUniversitaireRepository anneeRepository;
    @Autowired private SalleRepository salleRepository;
    @Autowired private OffreStageRepository offreRepository;
    @Autowired private CandidatureRepository candidatureRepository;
    @Autowired private ConventionRepository conventionRepository;
    @Autowired private AvenantRepository avenantRepository;
    @Autowired private SoutenanceRepository soutenanceRepository;
    @Autowired private DemandeModificationNoteRepository demandeRepository;
    @Autowired private HistoriqueService historiqueService;
    @Autowired private PdfGeneratorService pdfGeneratorService;
    @Autowired private FileStorageService fileStorageService;
    @Autowired private PasswordEncoder passwordEncoder;

    @Value("${app.storage.upload-dir:./uploads}")
    private String uploadDir;

    private final List<Path> createdFiles = new ArrayList<>();

    private Coordinateur iidCoord;
    private Coordinateur giCoord;
    private Etudiant iidStudent;
    private Etudiant giStudent;
    private Entreprise iidCompany;
    private Entreprise giCompany;
    private Enseignant supervisor;
    private Enseignant unrelatedTeacher;
    private Enseignant juryTeacher;
    private AnneeUniversitaire annee;

    private OffreStage iidOnlyOffer;
    private OffreStage giOnlyOffer;
    private OffreStage sharedOffer;

    private Convention iidConvention;
    private Convention giConvention;
    private Avenant iidAvenant;
    private Avenant giAvenant;
    private Soutenance iidSoutenance;
    private Soutenance giSoutenance;
    private DemandeModificationNote iidDemande;
    private DemandeModificationNote giDemande;

    private String suffix;

    @BeforeEach
    void setUp() {
        suffix = UUID.randomUUID().toString().substring(0, 8);
        String pwd = passwordEncoder.encode("Test1234!");

        Filiere iid = filiereRepository.findByCode("IID").orElseThrow();
        Filiere gi = filiereRepository.findByCode("GI").orElseThrow();
        annee = anneeRepository.findByActiveTrue().orElseThrow();
        Salle salle = salleRepository.findAll().get(0);

        iidCoord = createCoord("p4b-ciid-" + suffix + "@ensa.ma", iid, pwd);
        giCoord = createCoord("p4b-cgi-" + suffix + "@ensa.ma", gi, pwd);

        iidStudent = createStudent("p4b-siid-" + suffix + "@ensa.ma", "P4BI-" + suffix, iid, annee, pwd);
        giStudent = createStudent("p4b-sgi-" + suffix + "@ensa.ma", "P4BG-" + suffix, gi, annee, pwd);

        iidCompany = createCompany("p4b-entiid-" + suffix + "@corp.ma", "P4B IID Corp " + suffix, pwd);
        giCompany = createCompany("p4b-entgi-" + suffix + "@corp.ma", "P4B GI Corp " + suffix, pwd);

        supervisor = createTeacher("p4b-sup-" + suffix + "@ensa.ma", pwd);
        unrelatedTeacher = createTeacher("p4b-unrel-" + suffix + "@ensa.ma", pwd);
        juryTeacher = createTeacher("p4b-jury-" + suffix + "@ensa.ma", pwd);
        Enseignant thirdJury = createTeacher("p4b-jury3-" + suffix + "@ensa.ma", pwd);

        iidOnlyOffer = saveOffer("Offre IID Only " + suffix, iidCompany, Set.of(iid));
        giOnlyOffer = saveOffer("Offre GI Only " + suffix, giCompany, Set.of(gi));
        sharedOffer = saveOffer("Offre Shared " + suffix, iidCompany, Set.of(iid, gi));

        iidConvention = saveConvention("CONV-P4BI-" + suffix, iidOnlyOffer, iidStudent, iidCompany, supervisor);
        giConvention = saveConvention("CONV-P4BG-" + suffix, giOnlyOffer, giStudent, giCompany, supervisor);

        String iidPdf = pdfGeneratorService.genererConventionPdf(iidConvention);
        iidConvention.setPdfPath(iidPdf);
        iidConvention = conventionRepository.save(iidConvention);
        createdFiles.add(Paths.get(uploadDir).toAbsolutePath().normalize().resolve(iidPdf));

        iidAvenant = avenantRepository.save(Avenant.builder()
                .convention(iidConvention).objetModification("Avenant IID " + suffix).statut("EN_ATTENTE").build());
        giAvenant = avenantRepository.save(Avenant.builder()
                .convention(giConvention).objetModification("Avenant GI " + suffix).statut("EN_ATTENTE").build());

        iidSoutenance = saveSoutenance(iidConvention, salle, supervisor, juryTeacher, thirdJury, LocalDate.now().plusDays(10));
        giSoutenance = saveSoutenance(giConvention, salle, supervisor, juryTeacher, thirdJury, LocalDate.now().plusDays(11));

        iidDemande = demandeRepository.save(DemandeModificationNote.builder()
                .soutenance(iidSoutenance).demandeur(juryTeacher)
                .nouvelleNote(14.0)
                .motif("Motif IID " + suffix).statut("EN_ATTENTE").build());
        giDemande = demandeRepository.save(DemandeModificationNote.builder()
                .soutenance(giSoutenance).demandeur(juryTeacher)
                .nouvelleNote(13.0)
                .motif("Motif GI " + suffix).statut("EN_ATTENTE").build());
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
    void conventionPdfDownload_allowsAuthorizedAndBlocksUnauthorized() throws Exception {
        // Authorized: owning student, owning company, supervisor, same-filiere coordinator
        for (Compte ok : new Compte[]{iidStudent, iidCompany, supervisor, iidCoord}) {
            byte[] pdf = mockMvc.perform(get("/api/conventions/" + iidConvention.getId() + "/pdf")
                    .with(SecurityMockMvcRequestPostProcessors.user(ok.getEmail()).roles(ok.getRole().name())))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                    .andExpect(header().string("Content-Disposition", "attachment; filename=" + iidConvention.getNumeroUnique() + ".pdf"))
                    .andReturn().getResponse().getContentAsByteArray();
            assertTrue(pdf.length > 5 && pdf[0] == '%' && pdf[1] == 'P' && pdf[2] == 'D' && pdf[3] == 'F' && pdf[4] == '-');
        }

        // Unauthenticated -> 401
        mockMvc.perform(get("/api/conventions/" + iidConvention.getId() + "/pdf"))
                .andExpect(status().isUnauthorized());

        // Unauthorized -> 403
        for (Compte denied : new Compte[]{giStudent, giCompany, unrelatedTeacher, juryTeacher, giCoord}) {
            mockMvc.perform(get("/api/conventions/" + iidConvention.getId() + "/pdf")
                    .with(SecurityMockMvcRequestPostProcessors.user(denied.getEmail()).roles(denied.getRole().name())))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void conventionPdfDownload_rejectsTraversalInvalidAndMissingFilesWithoutPathLeakage() throws Exception {
        // Path traversal stored on entity -> 400, no path leakage
        for (String badPath : new String[]{
                "../pom.xml",
                "conventions/../../pom.xml",
                "/etc/passwd",
                "C:\\Windows\\win.ini",
                "conventions/bad\0.pdf",
                "conventions/not_a_pdf.txt"
        }) {
            iidConvention.setPdfPath(badPath);
            conventionRepository.save(iidConvention);

            String err = mockMvc.perform(get("/api/conventions/" + iidConvention.getId() + "/pdf")
                    .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                    .andExpect(status().isBadRequest())
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            assertFalse(err.contains("pom.xml"));
            assertFalse(err.contains("uploads"));
            assertFalse(err.contains("passwd"));
            assertFalse(err.contains("win.ini"));
            assertFalse(err.contains("not_a_pdf.txt"));

            assertThrows(BusinessException.class, () -> fileStorageService.loadPdfBytes(badPath));
        }

        // Direct loadBytes() also rejects traversal paths
        assertThrows(BusinessException.class, () -> fileStorageService.loadBytes("../pom.xml"));
        assertThrows(BusinessException.class, () -> fileStorageService.loadBytes("/etc/passwd"));

        // Non-PDF bytes inside a .pdf file -> 400 without leaking filename/path
        Path fakeDir = Paths.get(uploadDir, "conventions").toAbsolutePath().normalize();
        Files.createDirectories(fakeDir);
        String fakeName = "fake_p4b_" + suffix + ".pdf";
        Path fakeFile = fakeDir.resolve(fakeName);
        Files.writeString(fakeFile, "NOT A VALID PDF CONTENT", StandardCharsets.UTF_8);
        createdFiles.add(fakeFile);

        iidConvention.setPdfPath("conventions/" + fakeName);
        conventionRepository.save(iidConvention);
        String invalidPdfErr = mockMvc.perform(get("/api/conventions/" + iidConvention.getId() + "/pdf")
                .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(invalidPdfErr.contains(fakeName));
        assertFalse(invalidPdfErr.contains("uploads"));

        // Missing file on disk -> 404 without leaking filename/path
        String missingName = "missing_p4b_" + suffix + ".pdf";
        iidConvention.setPdfPath("conventions/" + missingName);
        conventionRepository.save(iidConvention);
        String missingErr = mockMvc.perform(get("/api/conventions/" + iidConvention.getId() + "/pdf")
                .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(missingErr.contains(missingName));
        assertFalse(missingErr.contains("uploads"));
    }

    @Test
    void coordinatorOfferList_isScopedToCoordinatorFiliereAndPreservesSharedOffers() throws Exception {
        mockMvc.perform(get("/api/offres/toutes")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].titre", hasItem(iidOnlyOffer.getTitre())))
                .andExpect(jsonPath("$[*].titre", hasItem(sharedOffer.getTitre())))
                .andExpect(jsonPath("$[*].titre", not(hasItem(giOnlyOffer.getTitre()))));

        mockMvc.perform(get("/api/offres/toutes")
                .with(SecurityMockMvcRequestPostProcessors.user(giCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].titre", hasItem(giOnlyOffer.getTitre())))
                .andExpect(jsonPath("$[*].titre", hasItem(sharedOffer.getTitre())))
                .andExpect(jsonPath("$[*].titre", not(hasItem(iidOnlyOffer.getTitre()))));

        // Other roles remain denied
        for (Compte nonCoord : new Compte[]{iidStudent, iidCompany, supervisor}) {
            mockMvc.perform(get("/api/offres/toutes")
                    .with(SecurityMockMvcRequestPostProcessors.user(nonCoord.getEmail()).roles(nonCoord.getRole().name())))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void coordinatorValidationHistory_isScopedToCoordinatorFiliereAndPreservesGlobalEvents() throws Exception {
        String iidOffreMotif = "HIST-OFFRE-IID-" + suffix;
        String giOffreMotif = "HIST-OFFRE-GI-" + suffix;
        String sharedOffreMotif = "HIST-OFFRE-SHARED-" + suffix;
        String iidConvMotif = "HIST-CONV-IID-" + suffix;
        String giConvMotif = "HIST-CONV-GI-" + suffix;
        String iidAvMotif = "HIST-AV-IID-" + suffix;
        String giAvMotif = "HIST-AV-GI-" + suffix;
        String iidPvMotif = "HIST-PV-IID-" + suffix;
        String giPvMotif = "HIST-PV-GI-" + suffix;
        String iidDemMotif = "HIST-DEM-IID-" + suffix;
        String giDemMotif = "HIST-DEM-GI-" + suffix;
        String globalEntMotif = "HIST-ENT-GLOBAL-" + suffix;
        String globalAnneeMotif = "HIST-ANNEE-GLOBAL-" + suffix;
        String unknownMotif = "HIST-UNKNOWN-" + suffix;
        String orphanMotif = "HIST-ORPHAN-" + suffix;

        historiqueService.enregistrer("OFFRE", iidOnlyOffer.getId(), "VALIDEE", iidOffreMotif, iidCoord);
        historiqueService.enregistrer("OFFRE", giOnlyOffer.getId(), "VALIDEE", giOffreMotif, giCoord);
        historiqueService.enregistrer("OFFRE", sharedOffer.getId(), "VALIDEE", sharedOffreMotif, iidCoord);
        historiqueService.enregistrer("CONVENTION", iidConvention.getId(), "VALIDEE", iidConvMotif, iidCoord);
        historiqueService.enregistrer("CONVENTION", giConvention.getId(), "VALIDEE", giConvMotif, giCoord);
        historiqueService.enregistrer("AVENANT", iidAvenant.getId(), "VALIDEE", iidAvMotif, iidCoord);
        historiqueService.enregistrer("AVENANT", giAvenant.getId(), "REFUSEE", giAvMotif, giCoord);
        historiqueService.enregistrer("SOUTENANCE_PV", iidSoutenance.getId(), "VALIDEE", iidPvMotif, iidCoord);
        historiqueService.enregistrer("SOUTENANCE_PV", giSoutenance.getId(), "VALIDEE", giPvMotif, giCoord);
        historiqueService.enregistrer("DEMANDE_MODIFICATION_NOTE", iidDemande.getId(), "APPROUVEE", iidDemMotif, iidCoord);
        historiqueService.enregistrer("DEMANDE_MODIFICATION_NOTE", giDemande.getId(), "REFUSEE", giDemMotif, giCoord);
        historiqueService.enregistrer("ENTREPRISE", iidCompany.getId(), "VALIDEE", globalEntMotif, iidCoord);
        historiqueService.enregistrer("ANNEE_UNIVERSITAIRE", annee.getId(), "CLOTUREE", globalAnneeMotif, iidCoord);
        historiqueService.enregistrer("UNKNOWN_TYPE", 1L, "INFO", unknownMotif, iidCoord);
        historiqueService.enregistrer("CONVENTION", 999999999L, "VALIDEE", orphanMotif, iidCoord);

        // IID Coordinator sees IID + shared + global only
        String iidJson = mockMvc.perform(get("/api/coordinateur/historique")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        Set<String> iidMotifs = extractMotifs(iidJson);

        assertTrue(iidMotifs.containsAll(Set.of(
                iidOffreMotif, sharedOffreMotif, iidConvMotif, iidAvMotif,
                iidPvMotif, iidDemMotif, globalEntMotif, globalAnneeMotif)));
        assertFalse(iidMotifs.contains(giOffreMotif));
        assertFalse(iidMotifs.contains(giConvMotif));
        assertFalse(iidMotifs.contains(giAvMotif));
        assertFalse(iidMotifs.contains(giPvMotif));
        assertFalse(iidMotifs.contains(giDemMotif));
        assertFalse(iidMotifs.contains(unknownMotif));
        assertFalse(iidMotifs.contains(orphanMotif));

        // GI Coordinator sees GI + shared + global only
        String giJson = mockMvc.perform(get("/api/coordinateur/historique")
                .with(SecurityMockMvcRequestPostProcessors.user(giCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        Set<String> giMotifs = extractMotifs(giJson);

        assertTrue(giMotifs.containsAll(Set.of(
                giOffreMotif, sharedOffreMotif, giConvMotif, giAvMotif,
                giPvMotif, giDemMotif, globalEntMotif, globalAnneeMotif)));
        assertFalse(giMotifs.contains(iidOffreMotif));
        assertFalse(giMotifs.contains(iidConvMotif));
        assertFalse(giMotifs.contains(iidAvMotif));
        assertFalse(giMotifs.contains(iidPvMotif));
        assertFalse(giMotifs.contains(iidDemMotif));
        assertFalse(giMotifs.contains(unknownMotif));
        assertFalse(giMotifs.contains(orphanMotif));

        // Non-coordinator roles remain denied
        for (Compte nonCoord : new Compte[]{iidStudent, iidCompany, supervisor}) {
            mockMvc.perform(get("/api/coordinateur/historique")
                    .with(SecurityMockMvcRequestPostProcessors.user(nonCoord.getEmail()).roles(nonCoord.getRole().name())))
                    .andExpect(status().isForbidden());
        }
    }

    private Set<String> extractMotifs(String json) throws Exception {
        JsonNode arr = objectMapper.readTree(json);
        Set<String> motifs = new HashSet<>();
        for (JsonNode n : arr) {
            if (n.hasNonNull("motif")) {
                motifs.add(n.get("motif").asText());
            }
        }
        return motifs;
    }

    private OffreStage saveOffer(String titre, Entreprise ent, Set<Filiere> filieres) {
        return offreRepository.save(OffreStage.builder()
                .titre(titre).description("Desc").type(TypeOffre.PFE).dureeMois(5)
                .dateDebut(LocalDate.now().plusDays(15)).dateFin(LocalDate.now().plusMonths(5))
                .lieu("Khouribga").nombrePlaces(1).dateLimite(LocalDate.now().plusDays(5))
                .statut(StatutOffre.PUBLIEE).entreprise(ent).anneeUniversitaire(annee)
                .filieresConcernees(new HashSet<>(filieres)).build());
    }

    private Convention saveConvention(String numero, OffreStage offer, Etudiant etu, Entreprise ent, Enseignant enc) {
        Candidature cand = candidatureRepository.save(Candidature.builder()
                .etudiant(etu).offre(offer).statut(StatutCandidature.CONFIRMEE).build());
        return conventionRepository.save(Convention.builder()
                .numeroUnique(numero).candidature(cand).etudiant(etu).entreprise(ent)
                .encadrant(enc).anneeUniversitaire(annee).tuteurEntreprise("Tuteur").tuteurEmail("t@corp.ma")
                .sujet("Sujet " + numero).missions("Missions").dateDebut(LocalDate.now().plusDays(10))
                .dateFin(LocalDate.now().plusMonths(5)).statut(StatutConvention.SIGNEE).build());
    }

    private Soutenance saveSoutenance(Convention conv, Salle salle, Enseignant enc, Enseignant pres, Enseignant exam, LocalDate date) {
        Soutenance s = Soutenance.builder()
                .convention(conv).salle(salle).dateSoutenance(date)
                .heureDebut(LocalTime.of(10, 0)).dureeMinutes(45).build();
        s.getJury().add(JuryMembre.builder().soutenance(s).enseignant(enc).roleJury(RoleJury.ENCADRANT).build());
        s.getJury().add(JuryMembre.builder().soutenance(s).enseignant(pres).roleJury(RoleJury.PRESIDENT).build());
        s.getJury().add(JuryMembre.builder().soutenance(s).enseignant(exam).roleJury(RoleJury.EXAMINATEUR).build());
        return soutenanceRepository.save(s);
    }

    private Coordinateur createCoord(String email, Filiere f, String pwd) {
        Coordinateur c = new Coordinateur();
        c.setEmail(email); c.setMotDePasseHash(pwd); c.setNom("Coord"); c.setPrenom("Test");
        c.setRole(Role.COORDINATEUR); c.setActif(true); c.setFiliere(f);
        return compteRepository.save(c);
    }

    private Etudiant createStudent(String email, String num, Filiere f, AnneeUniversitaire a, String pwd) {
        Etudiant e = new Etudiant();
        e.setEmail(email); e.setMotDePasseHash(pwd); e.setNom("Nom"); e.setPrenom("Prenom");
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
