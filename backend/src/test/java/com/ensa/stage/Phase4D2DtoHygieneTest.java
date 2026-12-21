package com.ensa.stage;

import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.*;
import com.ensa.stage.repository.*;
import com.ensa.stage.service.HistoriqueService;
import com.ensa.stage.service.NotificationService;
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
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase4D2DtoHygieneTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CompteRepository compteRepository;
    @Autowired private FiliereRepository filiereRepository;
    @Autowired private AnneeUniversitaireRepository anneeRepository;
    @Autowired private OffreStageRepository offreRepository;
    @Autowired private CandidatureRepository candidatureRepository;
    @Autowired private ConventionRepository conventionRepository;
    @Autowired private RapportAvancementRepository rapportRepository;
    @Autowired private NotificationService notificationService;
    @Autowired private HistoriqueService historiqueService;
    @Autowired private PasswordEncoder passwordEncoder;

    @Value("${app.storage.upload-dir:./uploads}")
    private String uploadDir;

    private final List<Path> createdFiles = new ArrayList<>();
    private final byte[] validPdf = "%PDF-1.4\n%Phase4D2 Test PDF\n".getBytes(StandardCharsets.US_ASCII);

    private String suffix;
    private Filiere iid;
    private Filiere gi;
    private AnneeUniversitaire annee;
    private Coordinateur iidCoord;
    private Coordinateur giCoord;
    private Etudiant iidStudent;
    private Etudiant giStudent;
    private Entreprise company;
    private Enseignant teacher;
    private OffreStage publishedIidOffer;
    private OffreStage publishedGiOffer;
    private OffreStage pendingIidOffer;
    private Convention signedIidConv;
    private RapportAvancement rapportIid;

    @BeforeEach
    void setUp() {
        suffix = UUID.randomUUID().toString().substring(0, 8);
        String pwd = passwordEncoder.encode("Test1234!");

        iid = filiereRepository.findByCode("IID").orElseThrow();
        gi = filiereRepository.findByCode("GI").orElseThrow();
        annee = anneeRepository.findByActiveTrue().orElseThrow();

        iidCoord = createCoord("p4d2-ciid-" + suffix + "@ensa.ma", iid, pwd);
        giCoord = createCoord("p4d2-cgi-" + suffix + "@ensa.ma", gi, pwd);
        iidStudent = createStudent("p4d2-siid-" + suffix + "@ensa.ma", "P4D2I-" + suffix, iid, annee, pwd);
        giStudent = createStudent("p4d2-sgi-" + suffix + "@ensa.ma", "P4D2G-" + suffix, gi, annee, pwd);
        company = createCompany("p4d2-ent-" + suffix + "@corp.ma", "P4D2 Corp " + suffix, pwd);
        teacher = createTeacher("p4d2-ens-" + suffix + "@ensa.ma", pwd);

        publishedIidOffer = saveOffer("Offre P4D2 IID " + suffix, StatutOffre.PUBLIEE, Set.of(iid));
        publishedGiOffer = saveOffer("Offre P4D2 GI " + suffix, StatutOffre.PUBLIEE, Set.of(gi));
        pendingIidOffer = saveOffer("Offre P4D2 Pending " + suffix, StatutOffre.EN_ATTENTE, Set.of(iid));

        Candidature signedCand = candidatureRepository.save(Candidature.builder()
                .etudiant(iidStudent).offre(publishedIidOffer)
                .cvPath("cv/secret_cv_" + suffix + ".pdf")
                .statut(StatutCandidature.CONFIRMEE).build());

        signedIidConv = conventionRepository.save(Convention.builder()
                .numeroUnique("CONV-P4D2-" + suffix)
                .candidature(signedCand)
                .etudiant(iidStudent)
                .entreprise(company)
                .encadrant(teacher)
                .anneeUniversitaire(annee)
                .tuteurEntreprise("Tuteur P4D2")
                .tuteurEmail("tuteur@corp.ma")
                .tuteurTelephone("0601020304")
                .sujet("Sujet P4D2")
                .missions("Missions P4D2")
                .dateDebut(LocalDate.now().minusDays(2))
                .dateFin(LocalDate.now().plusMonths(5))
                .statut(StatutConvention.SIGNEE)
                .pdfPath("conventions/CONV-P4D2-" + suffix + ".pdf")
                .signedPdfPath("conventions-signees/signed-" + suffix + ".pdf")
                .build());

        rapportIid = rapportRepository.save(RapportAvancement.builder()
                .convention(signedIidConv)
                .titre("Rapport P4D2")
                .resume("Résumé P4D2")
                .fichierPath("rapports/rapport-" + suffix + ".pdf")
                .estFinal(false)
                .build());

        notificationService.notifier(iidStudent, "Titre P4D2", "Message P4D2");
        historiqueService.enregistrer("CONVENTION", signedIidConv.getId(), "VALIDEE", "HIST-P4D2-IID-" + suffix, iidCoord);
    }

    @AfterEach
    void tearDown() {
        for (Path p : createdFiles) {
            try {
                java.nio.file.Files.deleteIfExists(p);
            } catch (Exception ignored) {
            }
        }
    }

    @Test
    void notificationsEndpoint_returnsMinimalDtoWithoutDestinataireOrSensitiveFields() throws Exception {
        String json = mockMvc.perform(get("/api/notifications")
                .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").exists())
                .andExpect(jsonPath("$[0].titre").value("Titre P4D2"))
                .andExpect(jsonPath("$[0].message").value("Message P4D2"))
                .andExpect(jsonPath("$[0].lue").value(false))
                .andExpect(jsonPath("$[0].dateCreation").exists())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertFalse(json.contains("destinataire"));
        assertNoGlobalSensitiveFields(json);
    }

    @Test
    void offerCatalogue_preservesSpringPageMetadataAndRestrictsCompanyFieldsStrictly() throws Exception {
        String json = mockMvc.perform(get("/api/offres/catalogue")
                .param("q", "Offre P4D2")
                .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalPages").isNumber())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.size").value(9))
                .andExpect(jsonPath("$.content[0].titre").value(publishedIidOffer.getTitre()))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode entreprise = objectMapper.readTree(json).get("content").get(0).get("entreprise");
        Set<String> keys = new HashSet<>();
        entreprise.fieldNames().forEachRemaining(keys::add);
        assertEquals(Set.of("raisonSociale", "secteur", "ville", "siteWeb"), keys);
        assertEquals(company.getRaisonSociale(), entreprise.get("raisonSociale").asText());
        assertNoGlobalSensitiveFields(json);
        assertFalse(json.contains(company.getEmail()));
        assertFalse(json.contains(company.getTelephone()));
        assertFalse(json.contains(company.getResponsable()));
        assertFalse(json.contains(company.getAdresse()));
        assertFalse(json.contains("motifRefus"));

        // Management endpoints remain RG6-scoped and omit sync fields
        String coordAll = mockMvc.perform(get("/api/offres/toutes")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(coordAll.contains(publishedIidOffer.getTitre()));
        assertFalse(coordAll.contains(publishedGiOffer.getTitre()));
        assertNoGlobalSensitiveFields(coordAll);
    }

    @Test
    void candidatureListAndMutations_returnSafeDtosWithoutPathsOrPrivateAccountDetails() throws Exception {
        // Student applies with a new offer
        OffreStage applyOffer = saveOffer("Offre Apply " + suffix, StatutOffre.PUBLIEE, Set.of(iid));
        String postulerJson = mockMvc.perform(multipart("/api/candidatures/postuler")
                .param("offreId", String.valueOf(applyOffer.getId()))
                .param("lettreMotivation", "Motivé")
                .param("message", "Bonjour")
                .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.offre.titre").value(applyOffer.getTitre()))
                .andExpect(jsonPath("$.offre.type").value("PFE"))
                .andExpect(jsonPath("$.offre.entreprise.raisonSociale").value(company.getRaisonSociale()))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertNoGlobalSensitiveFields(postulerJson);
        assertFalse(postulerJson.contains(company.getEmail()));
        assertFalse(postulerJson.contains(company.getTelephone()));

        long candId = objectMapper.readTree(postulerJson).get("id").asLong();

        // Student list endpoint
        String listJson = mockMvc.perform(get("/api/candidatures/etudiant")
                .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertNoGlobalSensitiveFields(listJson);
        assertFalse(listJson.contains(company.getEmail()));

        // Company mutation endpoints return safe CandidatureDetailView
        String examJson = mockMvc.perform(post("/api/candidatures/" + candId + "/examiner")
                .with(SecurityMockMvcRequestPostProcessors.user(company.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("EN_EXAMEN"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertNoGlobalSensitiveFields(examJson);

        String entJson = mockMvc.perform(post("/api/candidatures/" + candId + "/entretien")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"dateHeure\":\"" + LocalDateTime.now().plusDays(3).withNano(0) + "\",\"lieuOuLien\":\"Meet\"}")
                .with(SecurityMockMvcRequestPostProcessors.user(company.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("ENTRETIEN"))
                .andExpect(jsonPath("$.entretien.lieuOuLien").value("Meet"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertNoGlobalSensitiveFields(entJson);

        String accJson = mockMvc.perform(post("/api/candidatures/" + candId + "/accepter")
                .with(SecurityMockMvcRequestPostProcessors.user(company.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("ACCEPTEE"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertNoGlobalSensitiveFields(accJson);

        // Unauthorized cross-role access stays forbidden
        mockMvc.perform(post("/api/candidatures/" + candId + "/accepter")
                .with(SecurityMockMvcRequestPostProcessors.user(giStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isForbidden());
    }

    @Test
    void coordinatorEndpoints_returnSafeDtosAndPreserveRg6Isolation() throws Exception {
        String entJson = mockMvc.perform(get("/api/coordinateur/entreprises")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertNoGlobalSensitiveFields(entJson);
        assertTrue(entJson.contains(company.getRaisonSociale()));

        String ensJson = mockMvc.perform(get("/api/coordinateur/enseignants")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertNoGlobalSensitiveFields(ensJson);
        assertTrue(ensJson.contains(teacher.getEmail()));

        String comptesJson = mockMvc.perform(get("/api/coordinateur/comptes")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertNoGlobalSensitiveFields(comptesJson);
        assertTrue(comptesJson.contains(iidStudent.getEmail()));
        assertFalse(comptesJson.contains(giStudent.getEmail()));

        String histIidJson = mockMvc.perform(get("/api/coordinateur/historique")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertNoGlobalSensitiveFields(histIidJson);
        assertTrue(histIidJson.contains("HIST-P4D2-IID-" + suffix));
        assertFalse(histIidJson.contains(iidCoord.getEmail()));
        assertFalse(histIidJson.contains(iidCoord.getTelephone()));

        String histGiJson = mockMvc.perform(get("/api/coordinateur/historique")
                .with(SecurityMockMvcRequestPostProcessors.user(giCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(histGiJson.contains("HIST-P4D2-IID-" + suffix));

        // Non-coordinator remains forbidden
        mockMvc.perform(get("/api/coordinateur/comptes")
                .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isForbidden());
    }

    @Test
    void conventionAndRapportEndpoints_exposeBooleansInsteadOfPathsAndProtectPrivateContacts() throws Exception {
        String convJson = mockMvc.perform(get("/api/conventions/etudiant")
                .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].pdfDisponible").value(true))
                .andExpect(jsonPath("$[0].signedPdfDisponible").value(true))
                .andExpect(jsonPath("$[0].candidature.offre.type").value("PFE"))
                .andExpect(jsonPath("$[0].tuteurEntreprise").value("Tuteur P4D2"))
                .andExpect(jsonPath("$[0].tuteurEmail").value("tuteur@corp.ma"))
                .andExpect(jsonPath("$[0].tuteurTelephone").value("0601020304"))
                .andExpect(jsonPath("$[0].entreprise.raisonSociale").value(company.getRaisonSociale()))
                .andExpect(jsonPath("$[0].encadrant.prenom").value(teacher.getPrenom()))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertNoGlobalSensitiveFields(convJson);
        assertFalse(convJson.contains(company.getEmail()));
        assertFalse(convJson.contains(company.getTelephone()));
        assertFalse(convJson.contains(company.getResponsable()));
        assertFalse(convJson.contains(company.getAdresse()));
        assertFalse(convJson.contains(teacher.getEmail()));
        assertFalse(convJson.contains(teacher.getTelephone()));

        // GET rapports replaces fichierPath with fichierDisponible
        String rapListJson = mockMvc.perform(get("/api/suivi/conventions/" + signedIidConv.getId() + "/rapports")
                .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fichierDisponible").value(true))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertNoGlobalSensitiveFields(rapListJson);
        assertFalse(rapListJson.contains("rapport-" + suffix + ".pdf"));

        // POST rapport returns safe RapportView (not raw RapportAvancement)
        MockMultipartFile file = new MockMultipartFile("file", "avancement.pdf", "application/pdf", validPdf);
        String rapPostJson = mockMvc.perform(multipart("/api/suivi/conventions/" + signedIidConv.getId() + "/rapports")
                .file(file)
                .param("titre", "Avancement 1")
                .param("resume", "Test")
                .param("estFinal", "false")
                .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fichierDisponible").value(true))
                .andExpect(jsonPath("$.titre").value("Avancement 1"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertNoGlobalSensitiveFields(rapPostJson);

        // Track created upload file for cleanup
        long createdId = objectMapper.readTree(rapPostJson).get("id").asLong();
        rapportRepository.findById(createdId).ifPresent(r ->
                createdFiles.add(Paths.get(uploadDir).toAbsolutePath().normalize().resolve(r.getFichierPath())));

        // Unauthorized student cannot read reports -> 403
        mockMvc.perform(get("/api/suivi/conventions/" + signedIidConv.getId() + "/rapports")
                .with(SecurityMockMvcRequestPostProcessors.user(giStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isForbidden());
    }

    private void assertNoGlobalSensitiveFields(String json) {
        assertFalse(json.contains("motDePasseHash"), "Leaked motDePasseHash");
        assertFalse(json.contains("cvPath"), "Leaked cvPath");
        assertFalse(json.contains("pdfPath"), "Leaked pdfPath");
        assertFalse(json.contains("signedPdfPath"), "Leaked signedPdfPath");
        assertFalse(json.contains("fichierPath"), "Leaked fichierPath");
        assertFalse(json.contains("etudiantNom"), "Leaked etudiantNom");
        assertFalse(json.contains("etudiantPrenom"), "Leaked etudiantPrenom");
        assertFalse(json.contains("entrepriseNom"), "Leaked entrepriseNom");
        assertFalse(json.contains("enseignantNom"), "Leaked enseignantNom");
        assertFalse(json.contains("enseignantPrenom"), "Leaked enseignantPrenom");
        assertFalse(json.contains("coordinateurNom"), "Leaked coordinateurNom");
        assertFalse(json.contains("coordinateurPrenom"), "Leaked coordinateurPrenom");
    }

    private OffreStage saveOffer(String titre, StatutOffre statut, Set<Filiere> filieres) {
        return offreRepository.save(OffreStage.builder()
                .titre(titre).description("Description complète " + suffix)
                .type(TypeOffre.PFE).dureeMois(5)
                .dateDebut(LocalDate.now().plusDays(15))
                .dateFin(LocalDate.now().plusMonths(5))
                .lieu("Khouribga").competencesDemandees("Java, React")
                .nombrePlaces(2).dateLimite(LocalDate.now().plusDays(10))
                .statut(statut).entreprise(company).anneeUniversitaire(annee)
                .filieresConcernees(new HashSet<>(filieres)).build());
    }

    private Coordinateur createCoord(String email, Filiere f, String pwd) {
        Coordinateur c = new Coordinateur();
        c.setEmail(email); c.setMotDePasseHash(pwd); c.setNom("Coord"); c.setPrenom("Test");
        c.setTelephone("0660000001"); c.setRole(Role.COORDINATEUR); c.setActif(true); c.setFiliere(f);
        return compteRepository.save(c);
    }

    private Etudiant createStudent(String email, String num, Filiere f, AnneeUniversitaire a, String pwd) {
        Etudiant e = new Etudiant();
        e.setEmail(email); e.setMotDePasseHash(pwd); e.setNom("Etu"); e.setPrenom("Test");
        e.setTelephone("0660000002"); e.setCvPath("cv/profile_" + num + ".pdf");
        e.setRole(Role.ETUDIANT); e.setActif(true); e.setNumeroEtudiant(num);
        e.setFiliere(f); e.setAnneeUniversitaire(a); e.setAnneeEtude(5);
        return compteRepository.save(e);
    }

    private Entreprise createCompany(String email, String rs, String pwd) {
        Entreprise ent = new Entreprise();
        ent.setEmail(email); ent.setMotDePasseHash(pwd); ent.setNom(rs); ent.setPrenom("");
        ent.setTelephone("0522000099"); ent.setRole(Role.ENTREPRISE); ent.setActif(true);
        ent.setRaisonSociale(rs); ent.setSecteur("IT"); ent.setVille("Casablanca");
        ent.setResponsable("Secret RH"); ent.setAdresse("123 Rue Privée");
        ent.setSiteWeb("https://example.com"); ent.setValidee(true);
        return compteRepository.save(ent);
    }

    private Enseignant createTeacher(String email, String pwd) {
        Enseignant ens = new Enseignant();
        ens.setEmail(email); ens.setMotDePasseHash(pwd); ens.setNom("Prof"); ens.setPrenom("Test");
        ens.setTelephone("0660000003"); ens.setDepartement("Info"); ens.setSpecialite("GL");
        ens.setRole(Role.ENSEIGNANT); ens.setActif(true);
        return compteRepository.save(ens);
    }
}
