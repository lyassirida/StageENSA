package com.ensa.stage;

import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.*;
import com.ensa.stage.repository.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase3ASecurityAndRg43Test {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AnneeUniversitaireRepository anneeRepository;
    @Autowired private CompteRepository compteRepository;
    @Autowired private FiliereRepository filiereRepository;
    @Autowired private SalleRepository salleRepository;
    @Autowired private OffreStageRepository offreRepository;
    @Autowired private CandidatureRepository candidatureRepository;
    @Autowired private ConventionRepository conventionRepository;
    @Autowired private SoutenanceRepository soutenanceRepository;
    @Autowired private EvaluationTuteurRepository evaluationRepository;
    @Autowired private DemandeModificationNoteRepository demandeModifRepository;
    @Autowired private HistoriqueValidationRepository historiqueRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Coordinateur iidCoord;
    private Coordinateur giCoord;
    private Etudiant student;
    private Entreprise company;
    private Enseignant juryTeacher1;
    private Enseignant juryTeacher2;
    private Enseignant juryTeacher3;
    private Enseignant outsideTeacher;
    private Soutenance soutenance;
    private String rawPassword = "TestPassword123!";

    @BeforeEach
    void setUp() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        String pwd = passwordEncoder.encode(rawPassword);

        Filiere iid = filiereRepository.findByCode("IID").orElseThrow();
        Filiere gi = filiereRepository.findByCode("GI").orElseThrow();
        AnneeUniversitaire annee = anneeRepository.findByActiveTrue().orElseThrow();
        Salle salle = salleRepository.findAll().get(0);

        iidCoord = createCoord("ciid-" + s + "@ensa.ma", iid, pwd);
        giCoord = createCoord("cgi-" + s + "@ensa.ma", gi, pwd);
        student = createStudent("stu-" + s + "@ensa.ma", "N3A-" + s, iid, annee, pwd);
        company = createCompany("ent-" + s + "@corp.ma", "Corp " + s, pwd);
        juryTeacher1 = createTeacher("jt1-" + s + "@ensa.ma", pwd);
        juryTeacher2 = createTeacher("jt2-" + s + "@ensa.ma", pwd);
        juryTeacher3 = createTeacher("jt3-" + s + "@ensa.ma", pwd);
        outsideTeacher = createTeacher("out-" + s + "@ensa.ma", pwd);

        OffreStage offer = offreRepository.save(OffreStage.builder()
                .titre("PFE 3A " + s).description("Desc").type(TypeOffre.PFE).dureeMois(5)
                .dateDebut(LocalDate.now().minusMonths(5)).dateFin(LocalDate.now().minusDays(2))
                .lieu("Khouribga").nombrePlaces(1).dateLimite(LocalDate.now().minusMonths(6))
                .statut(StatutOffre.PUBLIEE).entreprise(company).anneeUniversitaire(annee)
                .filieresConcernees(new HashSet<>(Set.of(iid))).build());

        Candidature cand = candidatureRepository.save(Candidature.builder()
                .etudiant(student).offre(offer).statut(StatutCandidature.CONFIRMEE).build());

        Convention conv = conventionRepository.save(Convention.builder()
                .numeroUnique("CONV-3A-" + s).candidature(cand).etudiant(student).entreprise(company)
                .encadrant(juryTeacher1).anneeUniversitaire(annee).tuteurEntreprise("Tuteur")
                .tuteurEmail("t@corp.ma").sujet("Sujet 3A").missions("Missions 3A")
                .dateDebut(LocalDate.now().minusMonths(5)).dateFin(LocalDate.now().minusDays(2))
                .statut(StatutConvention.SIGNEE).build());

        Soutenance so = Soutenance.builder()
                .convention(conv).salle(salle)
                .dateSoutenance(LocalDate.now().plusDays(5)).heureDebut(LocalTime.of(10, 0))
                .dureeMinutes(45).build();
        so.getJury().add(JuryMembre.builder().soutenance(so).enseignant(juryTeacher1).roleJury(RoleJury.ENCADRANT).note(12.0).build());
        so.getJury().add(JuryMembre.builder().soutenance(so).enseignant(juryTeacher2).roleJury(RoleJury.PRESIDENT).note(14.0).build());
        so.getJury().add(JuryMembre.builder().soutenance(so).enseignant(juryTeacher3).roleJury(RoleJury.EXAMINATEUR).note(16.0).build());
        soutenance = soutenanceRepository.save(so);

        // RG41: Seed tutor evaluation so weighted PFE final grade can be computed (0.6*jury + 0.4*14.0)
        evaluationRepository.save(EvaluationTuteur.builder()
                .convention(conv)
                .noteTechnique(14.0).noteAutonomie(14.0).noteCommunication(14.0).noteIntegration(14.0)
                .noteGlobale(14.0).appreciation("Bon travail")
                .build());
    }

    @Test
    void pvValidation_enforcesFiliereIsolationPreventsRepeatAndLogsHistory() throws Exception {
        // Cross-filiere coordinator cannot validate PV -> 403
        mockMvc.perform(post("/api/soutenances/" + soutenance.getId() + "/valider-pv")
                .with(SecurityMockMvcRequestPostProcessors.user(giCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isForbidden());

        // Same-filiere coordinator validates PV -> 200 & locked
        mockMvc.perform(post("/api/soutenances/" + soutenance.getId() + "/valider-pv")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pvValide").value(true))
                .andExpect(jsonPath("$.notesVerrouillees").value(true))
                .andExpect(jsonPath("$.noteFinale").value(14.0));

        // Repeated PV validation rejected -> 400
        mockMvc.perform(post("/api/soutenances/" + soutenance.getId() + "/valider-pv")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isBadRequest());

        // Direct grade edit remains blocked -> 400
        mockMvc.perform(post("/api/soutenances/" + soutenance.getId() + "/note")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"note\":18.0}")
                .with(SecurityMockMvcRequestPostProcessors.user(juryTeacher1.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isBadRequest());

        // RG45 history recorded
        assertTrue(historiqueRepository.findAllByOrderByDateActionDesc().stream()
                .anyMatch(h -> "SOUTENANCE_PV".equals(h.getEntiteType())
                        && soutenance.getId().equals(h.getEntiteId())
                        && "VALIDEE".equals(h.getAction())
                        && iidCoord.getId().equals(h.getActeur().getId())));

        // RG44 notifications delivered to student and jury members
        assertFalse(notificationRepository.findByDestinataireIdOrderByDateCreationDesc(student.getId()).isEmpty());
        assertFalse(notificationRepository.findByDestinataireIdOrderByDateCreationDesc(juryTeacher1.getId()).isEmpty());
    }

    @Test
    void modificationRequest_enforcesJuryAuthLockStateMotifAndGradeRange() throws Exception {
        // Non-jury teacher denied even before lock -> 403
        mockMvc.perform(post("/api/soutenances/" + soutenance.getId() + "/demande-modification")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"motif\":\"Correction\",\"nouvelleNote\":15.0}")
                .with(SecurityMockMvcRequestPostProcessors.user(outsideTeacher.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isForbidden());

        // Jury teacher before PV lock rejected -> 400
        mockMvc.perform(post("/api/soutenances/" + soutenance.getId() + "/demande-modification")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"motif\":\"Correction\",\"nouvelleNote\":15.0}")
                .with(SecurityMockMvcRequestPostProcessors.user(juryTeacher1.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isBadRequest());

        // Lock PV
        mockMvc.perform(post("/api/soutenances/" + soutenance.getId() + "/valider-pv")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk());

        // Non-jury teacher denied after lock -> 403
        mockMvc.perform(post("/api/soutenances/" + soutenance.getId() + "/demande-modification")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"motif\":\"Correction\",\"nouvelleNote\":15.0}")
                .with(SecurityMockMvcRequestPostProcessors.user(outsideTeacher.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isForbidden());

        // Blank motif -> 400
        mockMvc.perform(post("/api/soutenances/" + soutenance.getId() + "/demande-modification")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"motif\":\"   \",\"nouvelleNote\":15.0}")
                .with(SecurityMockMvcRequestPostProcessors.user(juryTeacher1.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isBadRequest());

        // Invalid grades (null, <0, >20) -> 400
        for (String body : new String[]{
                "{\"motif\":\"Erreur saisie\"}",
                "{\"motif\":\"Erreur saisie\",\"nouvelleNote\":-1}",
                "{\"motif\":\"Erreur saisie\",\"nouvelleNote\":21}"
        }) {
            mockMvc.perform(post("/api/soutenances/" + soutenance.getId() + "/demande-modification")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(body)
                    .with(SecurityMockMvcRequestPostProcessors.user(juryTeacher1.getEmail()).roles("ENSEIGNANT")))
                    .andExpect(status().isBadRequest());
        }

        // Valid request -> 200 EN_ATTENTE & coordinator notified
        mockMvc.perform(post("/api/soutenances/" + soutenance.getId() + "/demande-modification")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"motif\":\"Erreur de transcription\",\"nouvelleNote\":18.0}")
                .with(SecurityMockMvcRequestPostProcessors.user(juryTeacher1.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("EN_ATTENTE"))
                .andExpect(jsonPath("$.nouvelleNote").value(18.0));

        assertFalse(notificationRepository.findByDestinataireIdOrderByDateCreationDesc(iidCoord.getId()).isEmpty());
    }

    @Test
    void processingModificationRequest_enforcesFiliereIsolationSingleTransitionAndPreservesLock() throws Exception {
        // Lock PV
        mockMvc.perform(post("/api/soutenances/" + soutenance.getId() + "/valider-pv")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk());

        // Teacher 1 creates request to change 12 -> 18 (mean becomes (18+14+16)/3 = 16.0, Très Bien)
        String reqJson = mockMvc.perform(post("/api/soutenances/" + soutenance.getId() + "/demande-modification")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"motif\":\"Relecture grille\",\"nouvelleNote\":18.0}")
                .with(SecurityMockMvcRequestPostProcessors.user(juryTeacher1.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long demandeId = objectMapper.readTree(reqJson).get("id").asLong();

        // GI coordinator cannot list or process IID request
        mockMvc.perform(get("/api/soutenances/demandes-modification")
                .with(SecurityMockMvcRequestPostProcessors.user(giCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", not(hasItem((int) demandeId))));

        mockMvc.perform(post("/api/soutenances/demandes-modification/" + demandeId + "/traiter")
                .param("approuver", "true")
                .with(SecurityMockMvcRequestPostProcessors.user(giCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isForbidden());

        // IID coordinator sees the request and approves it
        mockMvc.perform(get("/api/soutenances/demandes-modification")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem((int) demandeId)));

        mockMvc.perform(post("/api/soutenances/demandes-modification/" + demandeId + "/traiter")
                .param("approuver", "true")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("APPROUVEE"));

        // Grade recalculated with RG41 60/40 formula: 0.6 * 16.0 + 0.4 * 14.0 = 15.2 (Bien), lock preserved
        Soutenance reloaded = soutenanceRepository.findById(soutenance.getId()).orElseThrow();
        assertEquals(15.2, reloaded.getNoteFinale());
        assertEquals("Bien", reloaded.getMention());
        assertTrue(reloaded.isNotesVerrouillees());
        assertTrue(reloaded.isPvValide());

        // Re-processing already-approved request fails -> 400
        mockMvc.perform(post("/api/soutenances/demandes-modification/" + demandeId + "/traiter")
                .param("approuver", "false")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/soutenances/demandes-modification/" + demandeId + "/traiter")
                .param("approuver", "false")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isBadRequest());

        // Teacher 2 creates request, IID coordinator refuses it -> note unchanged & RG45 logged
        String req2Json = mockMvc.perform(post("/api/soutenances/" + soutenance.getId() + "/demande-modification")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"motif\":\"Demande contestée\",\"nouvelleNote\":10.0}")
                .with(SecurityMockMvcRequestPostProcessors.user(juryTeacher2.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long demande2Id = objectMapper.readTree(req2Json).get("id").asLong();

        mockMvc.perform(post("/api/soutenances/demandes-modification/" + demande2Id + "/traiter")
                .param("approuver", "false")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("REFUSEE"));

        assertEquals(15.2, soutenanceRepository.findById(soutenance.getId()).orElseThrow().getNoteFinale());
        assertTrue(historiqueRepository.findAllByOrderByDateActionDesc().stream()
                .anyMatch(h -> "DEMANDE_MODIFICATION_NOTE".equals(h.getEntiteType())
                        && h.getEntiteId().equals(demandeId) && "APPROUVEE".equals(h.getAction())));
        assertTrue(historiqueRepository.findAllByOrderByDateActionDesc().stream()
                .anyMatch(h -> "DEMANDE_MODIFICATION_NOTE".equals(h.getEntiteType())
                        && h.getEntiteId().equals(demande2Id) && "REFUSEE".equals(h.getAction())));

        // Invalid persisted EN_ATTENTE request rejected on approval -> 400
        DemandeModificationNote bad = demandeModifRepository.save(DemandeModificationNote.builder()
                .soutenance(reloaded).demandeur(juryTeacher3).motif("Note hors borne").nouvelleNote(25.0)
                .statut("EN_ATTENTE").build());
        mockMvc.perform(post("/api/soutenances/demandes-modification/" + bad.getId() + "/traiter")
                .param("approuver", "true")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isBadRequest());

        // Teacher can view own requests via /mes-demandes-modification
        mockMvc.perform(get("/api/soutenances/mes-demandes-modification")
                .with(SecurityMockMvcRequestPostProcessors.user(juryTeacher1.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem((int) demandeId)))
                .andExpect(jsonPath("$[*].id", not(hasItem((int) demande2Id))));
    }

    @Test
    void passwordHash_isNeverSerializedInApiResponses() throws Exception {
        // Lock PV & create a request so demandes endpoints return populated payloads
        mockMvc.perform(post("/api/soutenances/" + soutenance.getId() + "/valider-pv")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/soutenances/" + soutenance.getId() + "/demande-modification")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"motif\":\"Check JSON\",\"nouvelleNote\":13.0}")
                .with(SecurityMockMvcRequestPostProcessors.user(juryTeacher1.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isOk());

        String loginJson = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("{\"email\":\"%s\",\"password\":\"%s\",\"role\":\"ETUDIANT\"}", student.getEmail(), rawPassword)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertFalse(loginJson.contains("motDePasseHash"));

        String meJson = mockMvc.perform(get("/api/auth/me")
                .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertFalse(meJson.contains("motDePasseHash"));

        String soutJson = mockMvc.perform(get("/api/soutenances")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertFalse(soutJson.contains("motDePasseHash"));
        // Also confirms JuryMembre.soutenance cycle is resolved and JSON parses cleanly
        JsonNode soutTree = objectMapper.readTree(soutJson);
        assertTrue(soutTree.isArray() && soutTree.size() >= 1);

        String demandesJson = mockMvc.perform(get("/api/soutenances/demandes-modification")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertFalse(demandesJson.contains("motDePasseHash"));

        String candJson = mockMvc.perform(get("/api/candidatures/entreprise")
                .with(SecurityMockMvcRequestPostProcessors.user(company.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertFalse(candJson.contains("motDePasseHash"));
    }

    @Test
    void authEndpoints_requireAuthenticationAndRoleWhereAppropriate() throws Exception {
        // Unauthenticated calls to protected auth endpoints return 401
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/auth/profil/etudiant")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"telephone\":\"0600\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(multipart("/api/auth/profil/etudiant/cv")
                .file(new MockMultipartFile("file", "cv.pdf", "application/pdf", "%PDF-1.4".getBytes())))
                .andExpect(status().isUnauthorized());

        // /api/auth/session remains reachable unauthenticated and returns 401
        mockMvc.perform(get("/api/auth/session")).andExpect(status().isUnauthorized());

        // Non-student authenticated caller gets 403 on student profile endpoints
        mockMvc.perform(put("/api/auth/profil/etudiant")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"telephone\":\"0600\"}")
                .with(SecurityMockMvcRequestPostProcessors.user(company.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isForbidden());
        mockMvc.perform(multipart("/api/auth/profil/etudiant/cv")
                .file(new MockMultipartFile("file", "cv.pdf", "application/pdf", "%PDF-1.4".getBytes()))
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isForbidden());

        // Authenticated student can still access /api/auth/me
        mockMvc.perform(get("/api/auth/me")
                .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk());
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

    private Etudiant createStudent(String email, String num, Filiere f, AnneeUniversitaire a, String pwd) {
        Etudiant e = new Etudiant();
        e.setEmail(email); e.setMotDePasseHash(pwd); e.setNom("Nom"); e.setPrenom("Prenom");
        e.setRole(Role.ETUDIANT); e.setActif(true); e.setNumeroEtudiant(num); e.setFiliere(f);
        e.setAnneeUniversitaire(a); e.setAnneeEtude(5); e.setValidee(true);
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
