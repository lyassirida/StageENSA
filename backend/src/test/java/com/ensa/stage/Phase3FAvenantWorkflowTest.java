package com.ensa.stage;

import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.*;
import com.ensa.stage.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase3FAvenantWorkflowTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AnneeUniversitaireRepository anneeRepository;
    @Autowired private CompteRepository compteRepository;
    @Autowired private FiliereRepository filiereRepository;
    @Autowired private OffreStageRepository offreRepository;
    @Autowired private CandidatureRepository candidatureRepository;
    @Autowired private ConventionRepository conventionRepository;
    @Autowired private AvenantRepository avenantRepository;
    @Autowired private HistoriqueValidationRepository historiqueRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Filiere iid;
    private Filiere gi;
    private AnneeUniversitaire activeAnnee;
    private Coordinateur iidCoord;
    private Coordinateur giCoord;
    private Entreprise ownerCompany;
    private Entreprise otherCompany;
    private Enseignant supervisor;
    private Enseignant otherTeacher;
    private Etudiant student;
    private Convention signedConv;
    private Convention draftConv;
    private String pwd;

    @BeforeEach
    void setUp() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        pwd = passwordEncoder.encode("Pass3F123!");
        iid = filiereRepository.findByCode("IID").orElseThrow();
        gi = filiereRepository.findByCode("GI").orElseThrow();
        activeAnnee = anneeRepository.findByActiveTrue().orElseThrow();

        iidCoord = createCoord("ciid-" + s + "@ensa.ma", iid);
        giCoord = createCoord("cgi-" + s + "@ensa.ma", gi);
        ownerCompany = createCompany("own-" + s + "@corp.ma", "Owner Corp " + s);
        otherCompany = createCompany("oth-" + s + "@corp.ma", "Other Corp " + s);
        supervisor = createTeacher("sup-" + s + "@ensa.ma");
        otherTeacher = createTeacher("oth-" + s + "@ensa.ma");
        student = createStudent("stu-" + s + "@ensa.ma", "N3F-" + s, iid, activeAnnee);

        signedConv = createConvention(student, ownerCompany, supervisor, activeAnnee, StatutConvention.SIGNEE, "CONV-3F-S-" + s);
        draftConv = createConvention(
                createStudent("stu2-" + s + "@ensa.ma", "N3F2-" + s, iid, activeAnnee),
                ownerCompany, supervisor, activeAnnee, StatutConvention.A_VALIDER, "CONV-3F-D-" + s);
    }

    @Test
    void createAvenant_enforcesOwnerCompanySignedStatusAndBlankObject_andNotifiesCoordinator() throws Exception {
        String body = "{\"objetModification\":\"Prolongation de deux semaines\"}";

        // Student, supervisor, coordinator, and other company cannot create amendments -> 403
        mockMvc.perform(post("/api/conventions/" + signedConv.getId() + "/avenants")
                        .contentType(MediaType.APPLICATION_JSON).content(body)
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/conventions/" + signedConv.getId() + "/avenants")
                        .contentType(MediaType.APPLICATION_JSON).content(body)
                        .with(SecurityMockMvcRequestPostProcessors.user(supervisor.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/conventions/" + signedConv.getId() + "/avenants")
                        .contentType(MediaType.APPLICATION_JSON).content(body)
                        .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/conventions/" + signedConv.getId() + "/avenants")
                        .contentType(MediaType.APPLICATION_JSON).content(body)
                        .with(SecurityMockMvcRequestPostProcessors.user(otherCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isForbidden());

        // Non-SIGNEE convention rejected -> 400
        mockMvc.perform(post("/api/conventions/" + draftConv.getId() + "/avenants")
                        .contentType(MediaType.APPLICATION_JSON).content(body)
                        .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isBadRequest());

        // Blank objetModification rejected -> 400
        mockMvc.perform(post("/api/conventions/" + signedConv.getId() + "/avenants")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"objetModification\":\"   \"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isBadRequest());

        // Valid creation by owning company -> 200 clean DTO + coordinator notified
        mockMvc.perform(post("/api/conventions/" + signedConv.getId() + "/avenants")
                        .contentType(MediaType.APPLICATION_JSON).content(body)
                        .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conventionId").value(signedConv.getId()))
                .andExpect(jsonPath("$.numeroConvention").value(signedConv.getNumeroUnique()))
                .andExpect(jsonPath("$.objetModification").value("Prolongation de deux semaines"))
                .andExpect(jsonPath("$.statut").value("EN_ATTENTE"))
                .andExpect(jsonPath("$.dateDemande").exists())
                .andExpect(jsonPath("$.dateValidation").doesNotExist());

        assertTrue(notificationRepository.findByDestinataireIdOrderByDateCreationDesc(iidCoord.getId()).stream()
                .anyMatch(n -> "Nouvelle demande d'avenant".equals(n.getTitre())));
        assertTrue(notificationRepository.findByDestinataireIdOrderByDateCreationDesc(giCoord.getId()).isEmpty());
    }

    @Test
    void approveAvenant_isolatesFilierePreservesOriginalConventionRecordsAuditAndNotifiesParties() throws Exception {
        String originalSujet = signedConv.getSujet();
        String originalPdf = signedConv.getPdfPath();
        LocalDate originalDateFin = signedConv.getDateFin();

        String createdJson = mockMvc.perform(post("/api/conventions/" + signedConv.getId() + "/avenants")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"objetModification\":\"Changement de tuteur entreprise\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        long avenantId = objectMapper.readTree(createdJson).get("id").asLong();

        // Authorized readers can list cleanly without lazy-loading errors
        mockMvc.perform(get("/api/conventions/" + signedConv.getId() + "/avenants")
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(avenantId));
        mockMvc.perform(get("/api/conventions/" + signedConv.getId() + "/avenants")
                        .with(SecurityMockMvcRequestPostProcessors.user(supervisor.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(avenantId));
        mockMvc.perform(get("/api/conventions/" + signedConv.getId() + "/avenants")
                        .with(SecurityMockMvcRequestPostProcessors.user(otherTeacher.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/conventions/" + signedConv.getId() + "/avenants")
                        .with(SecurityMockMvcRequestPostProcessors.user(otherCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isForbidden());

        // Cross-filiere coordinator cannot see or validate the amendment
        mockMvc.perform(get("/api/conventions/avenants")
                        .with(SecurityMockMvcRequestPostProcessors.user(giCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", not(hasItem((int) avenantId))));
        mockMvc.perform(post("/api/conventions/avenants/" + avenantId + "/validation")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"approuver\":true}")
                        .with(SecurityMockMvcRequestPostProcessors.user(giCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isForbidden());

        // Same-filiere coordinator sees and approves it
        mockMvc.perform(get("/api/conventions/avenants")
                        .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem((int) avenantId)));

        mockMvc.perform(post("/api/conventions/avenants/" + avenantId + "/validation")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"approuver\":true}")
                        .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("VALIDEE"))
                .andExpect(jsonPath("$.objetModification").value("Changement de tuteur entreprise"))
                .andExpect(jsonPath("$.dateValidation").exists());

        // Original convention fields & signed PDF untouched
        Convention reloadedConv = conventionRepository.findById(signedConv.getId()).orElseThrow();
        assertEquals(originalSujet, reloadedConv.getSujet());
        assertEquals(originalPdf, reloadedConv.getPdfPath());
        assertEquals(originalDateFin, reloadedConv.getDateFin());

        // Audit history recorded (RG45)
        assertTrue(historiqueRepository.findAllByOrderByDateActionDesc().stream()
                .anyMatch(h -> "AVENANT".equals(h.getEntiteType())
                        && h.getEntiteId().equals(avenantId)
                        && "VALIDEE".equals(h.getAction())
                        && iidCoord.getId().equals(h.getActeur().getId())));

        // Both company and student notified (RG44)
        assertTrue(notificationRepository.findByDestinataireIdOrderByDateCreationDesc(ownerCompany.getId()).stream()
                .anyMatch(n -> "Avenant validé".equals(n.getTitre())));
        assertTrue(notificationRepository.findByDestinataireIdOrderByDateCreationDesc(student.getId()).stream()
                .anyMatch(n -> "Avenant validé".equals(n.getTitre())));

        // Duplicate processing rejected -> 400
        mockMvc.perform(post("/api/conventions/avenants/" + avenantId + "/validation")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"approuver\":false,\"motif\":\"Trop tard\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void refuseAvenant_requiresMotifPersistsInHistoryAndNotifiesParties() throws Exception {
        String createdJson = mockMvc.perform(post("/api/conventions/" + signedConv.getId() + "/avenants")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"objetModification\":\"Réduction de durée à 2 mois\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        long avenantId = objectMapper.readTree(createdJson).get("id").asLong();

        // Missing or blank motif rejected -> 400
        mockMvc.perform(post("/api/conventions/avenants/" + avenantId + "/validation")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"approuver\":false,\"motif\":\"   \"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isBadRequest());

        String motif = "Durée inférieure au minimum PFE (RG8)";
        mockMvc.perform(post("/api/conventions/avenants/" + avenantId + "/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approuver\":false,\"motif\":\"" + motif + "\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("REFUSEE"))
                .andExpect(jsonPath("$.dateValidation").exists());

        assertTrue(historiqueRepository.findAllByOrderByDateActionDesc().stream()
                .anyMatch(h -> "AVENANT".equals(h.getEntiteType())
                        && h.getEntiteId().equals(avenantId)
                        && "REFUSEE".equals(h.getAction())
                        && motif.equals(h.getMotif())));

        assertTrue(notificationRepository.findByDestinataireIdOrderByDateCreationDesc(ownerCompany.getId()).stream()
                .anyMatch(n -> "Avenant refusé".equals(n.getTitre()) && n.getMessage().contains(motif)));
        assertTrue(notificationRepository.findByDestinataireIdOrderByDateCreationDesc(student.getId()).stream()
                .anyMatch(n -> "Avenant refusé".equals(n.getTitre()) && n.getMessage().contains(motif)));
    }

    @Test
    void closedAcademicYear_blocksAvenantCreationAndProcessing() throws Exception {
        String s = UUID.randomUUID().toString().substring(0, 8);
        AnneeUniversitaire closedYear = anneeRepository.save(AnneeUniversitaire.builder()
                .libelle("2024-2025-" + s).active(false).cloturee(true).dateCloture(LocalDateTime.now()).build());
        Etudiant oldStu = createStudent("old-" + s + "@ensa.ma", "NOLD-" + s, iid, closedYear);
        Convention oldConv = createConvention(oldStu, ownerCompany, supervisor, closedYear, StatutConvention.SIGNEE, "CONV-OLD-" + s);

        // Creation blocked on closed year
        mockMvc.perform(post("/api/conventions/" + oldConv.getId() + "/avenants")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"objetModification\":\"Modification archivée\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isBadRequest());

        // Processing an existing EN_ATTENTE amendment on a closed year is also blocked
        Avenant oldAv = avenantRepository.save(Avenant.builder()
                .convention(oldConv).objetModification("Ancien avenant").statut("EN_ATTENTE").build());
        mockMvc.perform(post("/api/conventions/avenants/" + oldAv.getId() + "/validation")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"approuver\":true}")
                        .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isBadRequest());
    }

    private Coordinateur createCoord(String email, Filiere f) {
        Coordinateur c = new Coordinateur();
        c.setEmail(email); c.setMotDePasseHash(pwd); c.setNom("Coord"); c.setPrenom(f.getCode());
        c.setRole(Role.COORDINATEUR); c.setActif(true); c.setFiliere(f);
        return compteRepository.save(c);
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

    private Etudiant createStudent(String email, String num, Filiere f, AnneeUniversitaire annee) {
        Etudiant e = new Etudiant();
        e.setEmail(email); e.setMotDePasseHash(pwd); e.setNom("Etu"); e.setPrenom("Test");
        e.setRole(Role.ETUDIANT); e.setActif(true); e.setNumeroEtudiant(num);
        e.setFiliere(f); e.setAnneeEtude(5); e.setAnneeUniversitaire(annee);
        return compteRepository.save(e);
    }

    private Convention createConvention(Etudiant stu, Entreprise ent, Enseignant enc, AnneeUniversitaire annee,
                                        StatutConvention statut, String numero) {
        String s = UUID.randomUUID().toString().substring(0, 8);
        OffreStage offer = offreRepository.save(OffreStage.builder()
                .titre("PFE 3F " + s).description("Desc").type(TypeOffre.PFE).dureeMois(5)
                .dateDebut(LocalDate.now().plusMonths(1)).dateFin(LocalDate.now().plusMonths(6))
                .lieu("Khouribga").nombrePlaces(1).dateLimite(LocalDate.now().plusDays(10))
                .statut(StatutOffre.PUBLIEE).entreprise(ent).anneeUniversitaire(annee)
                .filieresConcernees(new HashSet<>(Set.of(stu.getFiliere()))).build());
        Candidature cand = candidatureRepository.save(Candidature.builder()
                .etudiant(stu).offre(offer).statut(StatutCandidature.CONFIRMEE).build());
        return conventionRepository.save(Convention.builder()
                .numeroUnique(numero).candidature(cand).etudiant(stu).entreprise(ent)
                .encadrant(enc).anneeUniversitaire(annee).tuteurEntreprise("Tuteur")
                .tuteurEmail("t@corp.ma").sujet("Sujet initial " + s).missions("Missions")
                .dateDebut(LocalDate.now().plusMonths(1)).dateFin(LocalDate.now().plusMonths(6))
                .statut(statut).pdfPath("conventions/" + numero + ".pdf")
                .signedPdfPath(statut == StatutConvention.SIGNEE ? "conventions-signees/" + numero + ".pdf" : null)
                .build());
    }
}
