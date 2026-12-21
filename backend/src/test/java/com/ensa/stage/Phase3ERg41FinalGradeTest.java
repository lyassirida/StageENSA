package com.ensa.stage;

import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.*;
import com.ensa.stage.repository.*;
import com.ensa.stage.service.ExportService;
import com.ensa.stage.service.PdfGeneratorService;
import com.ensa.stage.service.SoutenanceService;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase3ERg41FinalGradeTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private AnneeUniversitaireRepository anneeRepository;
    @Autowired private CompteRepository compteRepository;
    @Autowired private FiliereRepository filiereRepository;
    @Autowired private SalleRepository salleRepository;
    @Autowired private OffreStageRepository offreRepository;
    @Autowired private CandidatureRepository candidatureRepository;
    @Autowired private ConventionRepository conventionRepository;
    @Autowired private SoutenanceRepository soutenanceRepository;
    @Autowired private EvaluationTuteurRepository evaluationRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private SoutenanceService soutenanceService;
    @Autowired private PdfGeneratorService pdfGeneratorService;
    @Autowired private ExportService exportService;
    @Autowired private PasswordEncoder passwordEncoder;

    private Filiere iid;
    private AnneeUniversitaire annee;
    private Salle salle;
    private Coordinateur coord;
    private Entreprise company;
    private Enseignant t1;
    private Enseignant t2;
    private Enseignant t3;
    private String suffix;
    private String pwd;

    @BeforeEach
    void setUp() {
        suffix = UUID.randomUUID().toString().substring(0, 8);
        pwd = passwordEncoder.encode("Pass3E123!");
        iid = filiereRepository.findByCode("IID").orElseThrow();
        annee = anneeRepository.findByActiveTrue().orElseThrow();
        salle = salleRepository.findAll().get(0);

        coord = new Coordinateur();
        coord.setEmail("coord-3e-" + suffix + "@ensa.ma");
        coord.setMotDePasseHash(pwd);
        coord.setNom("Coord");
        coord.setPrenom("3E");
        coord.setRole(Role.COORDINATEUR);
        coord.setActif(true);
        coord.setFiliere(iid);
        coord = compteRepository.save(coord);

        company = new Entreprise();
        company.setEmail("ent-3e-" + suffix + "@corp.ma");
        company.setMotDePasseHash(pwd);
        company.setNom("Corp");
        company.setPrenom("RH");
        company.setRole(Role.ENTREPRISE);
        company.setActif(true);
        company.setValidee(true);
        company.setRaisonSociale("Corp 3E " + suffix);
        company.setSecteur("IT");
        company.setVille("Khouribga");
        company.setResponsable("RH Manager");
        company = compteRepository.save(company);

        t1 = createTeacher("t1");
        t2 = createTeacher("t2");
        t3 = createTeacher("t3");
    }

    @Test
    void pfe_withoutTutorEvaluation_staysPending_andPvValidationSucceeds() throws Exception {
        Soutenance s = createPfeWithJuryNotes(12.0, 14.0, 16.0);
        Etudiant stu = s.getConvention().getEtudiant();

        // Trigger calculation via direct jury note update (no tutor evaluation exists)
        soutenanceService.saisirNote(s.getId(), t1.getId(), 12.0);
        Soutenance afterNote = soutenanceRepository.findById(s.getId()).orElseThrow();
        assertNull(afterNote.getNoteFinale());
        assertNull(afterNote.getAdmis());
        assertNull(afterNote.getMention());

        // PV validation remains possible even when tutor evaluation is missing
        mockMvc.perform(post("/api/soutenances/" + s.getId() + "/valider-pv")
                        .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pvValide").value(true))
                .andExpect(jsonPath("$.notesVerrouillees").value(true))
                .andExpect(jsonPath("$.noteFinale").doesNotExist())
                .andExpect(jsonPath("$.admis").doesNotExist())
                .andExpect(jsonPath("$.mention").doesNotExist());

        Soutenance afterPv = soutenanceRepository.findById(s.getId()).orElseThrow();
        assertTrue(afterPv.isPvValide());
        assertTrue(afterPv.isNotesVerrouillees());
        assertNull(afterPv.getNoteFinale());
        assertNull(afterPv.getAdmis());
        assertNull(afterPv.getMention());

        List<Notification> notifs = notificationRepository.findByDestinataireIdOrderByDateCreationDesc(stu.getId());
        assertTrue(notifs.stream().anyMatch(n -> n.getMessage().toLowerCase().contains("en attente")));
    }

    @Test
    void pfe_evaluationSubmittedAfterPvValidation_recalculatesPreservesLockAndNotifiesOnce() throws Exception {
        Soutenance s = createPfeWithJuryNotes(12.0, 14.0, 16.0); // jury avg = 14.0
        Convention conv = s.getConvention();
        Etudiant stu = conv.getEtudiant();

        // Validate PV first with missing tutor evaluation
        soutenanceService.validerPv(s.getId(), coord);
        assertNull(soutenanceRepository.findById(s.getId()).orElseThrow().getNoteFinale());

        // Submit company tutor evaluation (globale = 17.0) -> 0.6*14.0 + 0.4*17.0 = 15.2 (Bien)
        mockMvc.perform(post("/api/suivi/conventions/" + conv.getId() + "/evaluation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"noteTechnique\":17,\"noteAutonomie\":17,\"noteCommunication\":17,\"noteIntegration\":17,\"appreciation\":\"Excellent\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(company.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.typeStage").value("PFE"))
                .andExpect(jsonPath("$.noteGlobale").value(17.0))
                .andExpect(jsonPath("$.noteFinale").doesNotExist());

        Soutenance updated = soutenanceRepository.findById(s.getId()).orElseThrow();
        assertEquals(15.2, updated.getNoteFinale());
        assertTrue(updated.getAdmis());
        assertEquals("Bien", updated.getMention());
        assertTrue(updated.isPvValide());
        assertTrue(updated.isNotesVerrouillees());
        assertEquals(12.0, updated.getJury().stream().filter(j -> j.getEnseignant().getId().equals(t1.getId())).findFirst().orElseThrow().getNote());

        long gradeNotifCount = notificationRepository.findByDestinataireIdOrderByDateCreationDesc(stu.getId()).stream()
                .filter(n -> "Note finale de soutenance disponible".equals(n.getTitre()))
                .count();
        assertEquals(1, gradeNotifCount);

        // Calling recalculation again must not emit duplicate notifications
        soutenanceService.recalculerNoteSiComplete(conv.getId());
        long gradeNotifCountAfter = notificationRepository.findByDestinataireIdOrderByDateCreationDesc(stu.getId()).stream()
                .filter(n -> "Note finale de soutenance disponible".equals(n.getTitre()))
                .count();
        assertEquals(1, gradeNotifCountAfter);
    }

    @Test
    void nonPfe_evaluationEndpointExposesFinalGradeAdmissionAndMention() throws Exception {
        Convention convInit = createConvention(TypeOffre.STAGE_INITIATION, "init");
        Convention convEte = createConvention(TypeOffre.STAGE_ETE, "ete");

        mockMvc.perform(post("/api/suivi/conventions/" + convInit.getId() + "/evaluation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"noteTechnique\":13,\"noteAutonomie\":13,\"noteCommunication\":13,\"noteIntegration\":13,\"appreciation\":\"Bien\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(company.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/suivi/conventions/" + convInit.getId() + "/evaluation")
                        .with(SecurityMockMvcRequestPostProcessors.user(convInit.getEtudiant().getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.typeStage").value("STAGE_INITIATION"))
                .andExpect(jsonPath("$.noteGlobale").value(13.0))
                .andExpect(jsonPath("$.noteFinale").value(13.0))
                .andExpect(jsonPath("$.admis").value(true))
                .andExpect(jsonPath("$.mention").value("Assez Bien"));

        mockMvc.perform(post("/api/suivi/conventions/" + convEte.getId() + "/evaluation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"noteTechnique\":9,\"noteAutonomie\":9,\"noteCommunication\":9,\"noteIntegration\":9,\"appreciation\":\"Insuffisant\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(company.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/suivi/conventions/" + convEte.getId() + "/evaluation")
                        .with(SecurityMockMvcRequestPostProcessors.user(convEte.getEtudiant().getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.typeStage").value("STAGE_ETE"))
                .andExpect(jsonPath("$.noteGlobale").value(9.0))
                .andExpect(jsonPath("$.noteFinale").value(9.0))
                .andExpect(jsonPath("$.admis").value(false))
                .andExpect(jsonPath("$.mention").value("Ajourné"));
    }

    @Test
    void mentionBoundaries_followRg41Thresholds() {
        assertEquals("Ajourné", soutenanceService.determinerMention(0.0));
        assertEquals("Ajourné", soutenanceService.determinerMention(9.99));
        assertEquals("Passable", soutenanceService.determinerMention(10.0));
        assertEquals("Passable", soutenanceService.determinerMention(11.99));
        assertEquals("Assez Bien", soutenanceService.determinerMention(12.0));
        assertEquals("Assez Bien", soutenanceService.determinerMention(13.99));
        assertEquals("Bien", soutenanceService.determinerMention(14.0));
        assertEquals("Bien", soutenanceService.determinerMention(15.99));
        assertEquals("Très Bien", soutenanceService.determinerMention(16.0));
        assertEquals("Très Bien", soutenanceService.determinerMention(20.0));
    }

    @Test
    void pdfAndExcel_whenPending_distinguishIncompleteJuryFromMissingTutor() throws Exception {
        // Case 1: Incomplete jury notes (2/3)
        Soutenance incomplete = createPfeWithOptionalJuryNotes(12.0, 14.0, null);
        byte[] incompletePdf = pdfGeneratorService.genererProcesVerbalBytes(incomplete);
        try (PdfReader reader = new PdfReader(incompletePdf)) {
            String text = new PdfTextExtractor(reader).getTextFromPage(1);
            assertTrue(text.contains("Notes du jury incomplètes (2/3)"));
            assertFalse(text.contains("En attente de l'évaluation du tuteur entreprise"));
            assertFalse(text.contains("AJOURNÉ"));
        }

        // Case 2: All 3 jury notes present, missing tutor evaluation
        Soutenance pendingTutor = createPfeWithJuryNotes(12.0, 14.0, 16.0);
        soutenanceService.validerPv(pendingTutor.getId(), coord);
        pendingTutor = soutenanceRepository.findById(pendingTutor.getId()).orElseThrow();
        assertNull(pendingTutor.getNoteFinale());

        byte[] pendingPdf = pdfGeneratorService.genererProcesVerbalBytes(pendingTutor);
        try (PdfReader reader = new PdfReader(pendingPdf)) {
            String text = new PdfTextExtractor(reader).getTextFromPage(1);
            assertTrue(text.contains("En attente de l'évaluation du tuteur entreprise"));
            assertFalse(text.contains("Notes du jury incomplètes"));
            assertFalse(text.contains("AJOURNÉ"));
        }

        // Excel check for both cases
        byte[] xlsxBytes = exportService.exportSoutenancesExcel(List.of(incomplete, pendingTutor));
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsxBytes))) {
            Row r1 = wb.getSheetAt(0).getRow(1);
            assertEquals(CellType.STRING, r1.getCell(5).getCellType());
            assertEquals("Notes du jury incomplètes (2/3)", r1.getCell(5).getStringCellValue());
            assertEquals("Notes du jury incomplètes (2/3)", r1.getCell(6).getStringCellValue());

            Row r2 = wb.getSheetAt(0).getRow(2);
            assertEquals(CellType.STRING, r2.getCell(5).getCellType());
            assertEquals("En attente (éval. tuteur)", r2.getCell(5).getStringCellValue());
            assertEquals("En attente (éval. tuteur)", r2.getCell(6).getStringCellValue());
        }
    }

    @Test
    void rg43ModificationApproval_respectsRg41WithAndWithoutTutorEvaluation() throws Exception {
        // Without tutor evaluation: approved modification keeps final grade pending
        Soutenance noEval = createPfeWithJuryNotes(12.0, 14.0, 16.0);
        soutenanceService.validerPv(noEval.getId(), coord);
        DemandeModificationNote reqPending = soutenanceService.demanderModification(noEval.getId(), t1.getId(), "Correction grille", 18.0);
        soutenanceService.traiterDemandeModification(reqPending.getId(), true, coord);

        Soutenance afterPending = soutenanceRepository.findById(noEval.getId()).orElseThrow();
        assertNull(afterPending.getNoteFinale());
        assertNull(afterPending.getAdmis());
        assertNull(afterPending.getMention());
        assertTrue(afterPending.isNotesVerrouillees());

        // With tutor evaluation (15.0): approved 12->18 makes jury avg 16.0 -> 0.6*16.0 + 0.4*15.0 = 15.6 (Bien)
        Soutenance withEval = createPfeWithJuryNotes(12.0, 14.0, 16.0);
        evaluationRepository.save(EvaluationTuteur.builder()
                .convention(withEval.getConvention())
                .noteTechnique(15.0).noteAutonomie(15.0).noteCommunication(15.0).noteIntegration(15.0)
                .noteGlobale(15.0).appreciation("Très sérieux").build());
        soutenanceService.validerPv(withEval.getId(), coord);
        DemandeModificationNote reqEval = soutenanceService.demanderModification(withEval.getId(), t1.getId(), "Correction grille", 18.0);
        soutenanceService.traiterDemandeModification(reqEval.getId(), true, coord);

        Soutenance afterEval = soutenanceRepository.findById(withEval.getId()).orElseThrow();
        assertEquals(15.6, afterEval.getNoteFinale());
        assertTrue(afterEval.getAdmis());
        assertEquals("Bien", afterEval.getMention());
        assertTrue(afterEval.isNotesVerrouillees());
    }

    private Enseignant createTeacher(String tag) {
        Enseignant e = new Enseignant();
        e.setEmail(tag + "-3e-" + suffix + "@ensa.ma");
        e.setMotDePasseHash(pwd);
        e.setNom("Prof");
        e.setPrenom(tag);
        e.setRole(Role.ENSEIGNANT);
        e.setActif(true);
        e.setDepartement("Info");
        return compteRepository.save(e);
    }

    private Convention createConvention(TypeOffre type, String tag) {
        String s = UUID.randomUUID().toString().substring(0, 8);
        Etudiant stu = new Etudiant();
        stu.setEmail("stu-" + tag + "-" + s + "@ensa.ma");
        stu.setMotDePasseHash(pwd);
        stu.setNom("Etu");
        stu.setPrenom(tag);
        stu.setRole(Role.ETUDIANT);
        stu.setActif(true);
        stu.setNumeroEtudiant("N3E-" + s);
        stu.setFiliere(iid);
        stu.setAnneeEtude(type == TypeOffre.PFE ? 5 : 4);
        stu.setAnneeUniversitaire(annee);
        stu = compteRepository.save(stu);

        OffreStage offer = offreRepository.save(OffreStage.builder()
                .titre("Stage " + tag + " " + s).description("Desc").type(type)
                .dureeMois(type == TypeOffre.PFE ? 5 : 2)
                .dateDebut(LocalDate.now().minusMonths(5)).dateFin(LocalDate.now().minusDays(2))
                .lieu("Khouribga").nombrePlaces(1).dateLimite(LocalDate.now().minusMonths(6))
                .statut(StatutOffre.PUBLIEE).entreprise(company).anneeUniversitaire(annee)
                .filieresConcernees(new HashSet<>(Set.of(iid))).build());

        Candidature cand = candidatureRepository.save(Candidature.builder()
                .etudiant(stu).offre(offer).statut(StatutCandidature.CONFIRMEE).build());

        return conventionRepository.save(Convention.builder()
                .numeroUnique("CONV-3E-" + s).candidature(cand).etudiant(stu).entreprise(company)
                .encadrant(t1).anneeUniversitaire(annee).tuteurEntreprise("Tuteur")
                .tuteurEmail("t@corp.ma").sujet("Sujet " + tag).missions("Missions " + tag)
                .dateDebut(LocalDate.now().minusMonths(5)).dateFin(LocalDate.now().minusDays(2))
                .statut(StatutConvention.SIGNEE).build());
    }

    private Soutenance createPfeWithJuryNotes(double n1, double n2, double n3) {
        return createPfeWithOptionalJuryNotes(n1, n2, n3);
    }

    private Soutenance createPfeWithOptionalJuryNotes(Double n1, Double n2, Double n3) {
        Convention conv = createConvention(TypeOffre.PFE, "pfe");
        Soutenance s = Soutenance.builder()
                .convention(conv).salle(salle)
                .dateSoutenance(LocalDate.now().plusDays(5))
                .heureDebut(LocalTime.of(10, 0))
                .dureeMinutes(45)
                .build();
        s.getJury().add(JuryMembre.builder().soutenance(s).enseignant(t1).roleJury(RoleJury.ENCADRANT).note(n1).build());
        s.getJury().add(JuryMembre.builder().soutenance(s).enseignant(t2).roleJury(RoleJury.PRESIDENT).note(n2).build());
        s.getJury().add(JuryMembre.builder().soutenance(s).enseignant(t3).roleJury(RoleJury.EXAMINATEUR).note(n3).build());
        return soutenanceRepository.save(s);
    }
}
