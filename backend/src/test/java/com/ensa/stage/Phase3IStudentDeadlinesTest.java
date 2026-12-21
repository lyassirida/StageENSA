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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase3IStudentDeadlinesTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AnneeUniversitaireRepository anneeRepository;
    @Autowired private CompteRepository compteRepository;
    @Autowired private FiliereRepository filiereRepository;
    @Autowired private SalleRepository salleRepository;
    @Autowired private OffreStageRepository offreRepository;
    @Autowired private CandidatureRepository candidatureRepository;
    @Autowired private EntretienRepository entretienRepository;
    @Autowired private ConventionRepository conventionRepository;
    @Autowired private RapportAvancementRepository rapportRepository;
    @Autowired private SoutenanceRepository soutenanceRepository;
    @Autowired private ParametreConfigRepository paramRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Filiere iid;
    private AnneeUniversitaire activeAnnee;
    private Salle salle;
    private Entreprise company;
    private Enseignant teacher;
    private Etudiant student;
    private Etudiant otherStudent;
    private String pwd;
    private String s;

    @BeforeEach
    void setUp() {
        s = UUID.randomUUID().toString().substring(0, 6);
        pwd = passwordEncoder.encode("Pass3I123!");
        iid = filiereRepository.findByCode("IID").orElseThrow();
        activeAnnee = anneeRepository.findByActiveTrue().orElseThrow();
        salle = salleRepository.findAll().get(0);

        company = new Entreprise();
        company.setEmail("ent3i-" + s + "@corp.ma");
        company.setMotDePasseHash(pwd);
        company.setNom("Corp 3I " + s);
        company.setPrenom("");
        company.setRole(Role.ENTREPRISE);
        company.setActif(true);
        company.setValidee(true);
        company.setRaisonSociale("Corp 3I " + s);
        company.setSecteur("IT");
        company.setVille("Casablanca");
        company.setResponsable("RH");
        company = compteRepository.save(company);

        teacher = new Enseignant();
        teacher.setEmail("ens3i-" + s + "@ensa.ma");
        teacher.setMotDePasseHash(pwd);
        teacher.setNom("Prof");
        teacher.setPrenom("3I");
        teacher.setRole(Role.ENSEIGNANT);
        teacher.setActif(true);
        teacher.setDepartement("Info");
        teacher = compteRepository.save(teacher);

        student = createStudent("stu3i-" + s + "@ensa.ma", "N3I-" + s, activeAnnee);
        otherStudent = createStudent("stu3i2-" + s + "@ensa.ma", "N3I2-" + s, activeAnnee);
    }

    @Test
    void echeances_includesRequiredTypesSortedChronologically_andFlagsOverdueCorrectly() throws Exception {
        // 1. Overdue RG22 confirmation (accepted 10 days ago with default 7d delay)
        OffreStage oAcc = createOffer("OfferAcc", TypeOffre.PFE, activeAnnee, LocalDate.now().plusDays(30));
        candidatureRepository.save(Candidature.builder()
                .etudiant(student).offre(oAcc).statut(StatutCandidature.ACCEPTEE)
                .dateAcceptation(LocalDateTime.now().minusDays(10)).build());

        // 2. Upcoming RG21 interview (no JSON recursion via GET /api/candidatures/etudiant too)
        OffreStage oInt = createOffer("OfferInt", TypeOffre.PFE, activeAnnee, LocalDate.now().plusDays(30));
        Candidature cInt = candidatureRepository.save(Candidature.builder()
                .etudiant(student).offre(oInt).statut(StatutCandidature.ENTRETIEN).build());
        Entretien ent = entretienRepository.save(Entretien.builder()
                .candidature(cInt).dateHeure(LocalDateTime.now().plusDays(3))
                .lieuOuLien("https://meet.example/3i").build());
        cInt.setEntretien(ent);
        candidatureRepository.save(cInt);

        // 3. SOUMISE / EN_EXAMEN must NOT emit offer dateLimite
        OffreStage oSub = createOffer("OfferSub", TypeOffre.PFE, activeAnnee, LocalDate.now().plusDays(2));
        candidatureRepository.save(Candidature.builder()
                .etudiant(student).offre(oSub).statut(StatutCandidature.SOUMISE).build());
        OffreStage oEx = createOffer("OfferExam", TypeOffre.PFE, activeAnnee, LocalDate.now().plusDays(2));
        candidatureRepository.save(Candidature.builder()
                .etudiant(student).offre(oEx).statut(StatutCandidature.EN_EXAMEN).build());

        // 4. Non-SIGNEE convention (RG27 upcoming start)
        OffreStage oConvDraft = createOffer("OfferConvDraft", TypeOffre.STAGE_ETE, activeAnnee, LocalDate.now().plusDays(15));
        Candidature cConvDraft = candidatureRepository.save(Candidature.builder()
                .etudiant(student).offre(oConvDraft).statut(StatutCandidature.CONFIRMEE).build());
        conventionRepository.save(Convention.builder()
                .numeroUnique("CONV-3ID-" + s).candidature(cConvDraft).etudiant(student).entreprise(company)
                .anneeUniversitaire(activeAnnee).sujet("Stage Ete 3I")
                .dateDebut(LocalDate.now().plusDays(10)).dateFin(LocalDate.now().plusDays(70))
                .statut(StatutConvention.VALIDEE).build());

        // 5. Active SIGNEE convention (RG33 overdue report + RG34 window end + F6.3/RG38 defense)
        OffreStage oSign = createOffer("OfferSign", TypeOffre.PFE, activeAnnee, LocalDate.now().minusMonths(2));
        Candidature cSign = candidatureRepository.save(Candidature.builder()
                .etudiant(student).offre(oSign).statut(StatutCandidature.CONFIRMEE).build());
        Convention signed = conventionRepository.save(Convention.builder()
                .numeroUnique("CONV-3IS-" + s).candidature(cSign).etudiant(student).entreprise(company)
                .encadrant(teacher).anneeUniversitaire(activeAnnee).sujet("PFE 3I")
                .dateDebut(LocalDate.now().minusDays(25)).dateFin(LocalDate.now().plusDays(20))
                .statut(StatutConvention.SIGNEE).build());
        soutenanceRepository.save(Soutenance.builder()
                .convention(signed).salle(salle)
                .dateSoutenance(LocalDate.now().plusDays(25)).heureDebut(LocalTime.of(10, 0))
                .dureeMinutes(45).pvValide(false).build());

        // 6. Cancelled convention must be excluded
        OffreStage oCanc = createOffer("OfferCanc", TypeOffre.STAGE_INITIATION, activeAnnee, LocalDate.now().plusDays(10));
        Candidature cCanc = candidatureRepository.save(Candidature.builder()
                .etudiant(student).offre(oCanc).statut(StatutCandidature.CONFIRMEE).build());
        conventionRepository.save(Convention.builder()
                .numeroUnique("CONV-3IC-" + s).candidature(cCanc).etudiant(student).entreprise(company)
                .anneeUniversitaire(activeAnnee).sujet("Stage Annule")
                .dateDebut(LocalDate.now().minusDays(5)).dateFin(LocalDate.now().plusDays(25))
                .statut(StatutConvention.ANNULEE).build());

        // 7. Other student's interview must NOT leak into student's deadlines
        OffreStage oOther = createOffer("OfferOther", TypeOffre.PFE, activeAnnee, LocalDate.now().plusDays(30));
        Candidature cOther = candidatureRepository.save(Candidature.builder()
                .etudiant(otherStudent).offre(oOther).statut(StatutCandidature.ENTRETIEN).build());
        Entretien entOther = entretienRepository.save(Entretien.builder()
                .candidature(cOther).dateHeure(LocalDateTime.now().plusDays(4)).lieuOuLien("Room 99").build());
        cOther.setEntretien(entOther);
        candidatureRepository.save(cOther);

        // Verify GET /api/candidatures/etudiant serializes Entretien cleanly without recursion
        String candsJson = mockMvc.perform(get("/api/candidatures/etudiant")
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(candsJson.contains("https://meet.example/3i"));

        // Verify GET /api/etudiant/echeances
        String json = mockMvc.perform(get("/api/etudiant/echeances")
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxCandidaturesActives").isNumber())
                .andExpect(jsonPath("$.delaiConfirmationJours").isNumber())
                .andExpect(jsonPath("$.echeances[*].type", hasItem("CONFIRMATION_CANDIDATURE")))
                .andExpect(jsonPath("$.echeances[*].type", hasItem("ENTRETIEN")))
                .andExpect(jsonPath("$.echeances[*].type", hasItem("CONVENTION_SIGNATURE")))
                .andExpect(jsonPath("$.echeances[*].type", hasItem("RAPPORT_AVANCEMENT")))
                .andExpect(jsonPath("$.echeances[*].type", hasItem("CLOTURE_RAPPORTS")))
                .andExpect(jsonPath("$.echeances[*].type", hasItem("SOUTENANCE_PFE")))
                .andExpect(jsonPath("$.echeances[*].titre", not(hasItem("OfferSub"))))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertFalse(json.contains("OfferSub"));
        assertFalse(json.contains("OfferExam"));
        assertFalse(json.contains("Stage Annule"));
        assertFalse(json.contains("Room 99"));

        JsonNode arr = objectMapper.readTree(json).get("echeances");
        assertEquals(6, arr.size());

        // Confirm chronological ordering and overdue flags
        LocalDateTime prev = null;
        for (JsonNode item : arr) {
            LocalDateTime dt = LocalDateTime.parse(item.get("dateEcheance").asText());
            if (prev != null) {
                assertFalse(dt.isBefore(prev), "Deadlines must be sorted chronologically");
            }
            prev = dt;
            String type = item.get("type").asText();
            if ("CONFIRMATION_CANDIDATURE".equals(type) || "RAPPORT_AVANCEMENT".equals(type)) {
                assertTrue(item.get("enRetard").asBoolean(), type + " should be marked overdue");
            } else {
                assertFalse(item.get("enRetard").asBoolean(), type + " should be upcoming");
            }
        }
    }

    @Test
    void echeances_usesDynamicRg46ParametersWithoutHardcodedFallbacks() throws Exception {
        paramRepository.save(new ParametreConfig("MAX_CANDIDATURES_ACTIVES", "9", "Test max"));
        paramRepository.save(new ParametreConfig("DELAI_CONFIRMATION_JOURS", "12", "Test confirm"));

        LocalDateTime acceptedAt = LocalDateTime.now().minusDays(10);
        OffreStage oAcc = createOffer("OfferRg46", TypeOffre.PFE, activeAnnee, LocalDate.now().plusDays(30));
        candidatureRepository.save(Candidature.builder()
                .etudiant(student).offre(oAcc).statut(StatutCandidature.ACCEPTEE)
                .dateAcceptation(acceptedAt).build());

        // With delay = 12 days, accepted 10 days ago is NOT overdue yet
        mockMvc.perform(get("/api/etudiant/echeances")
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxCandidaturesActives").value(9))
                .andExpect(jsonPath("$.delaiConfirmationJours").value(12))
                .andExpect(jsonPath("$.echeances[0].type").value("CONFIRMATION_CANDIDATURE"))
                .andExpect(jsonPath("$.echeances[0].enRetard").value(false));

        // When DELAI_CONFIRMATION_JOURS is missing, no hardcoded fallback is invented
        paramRepository.deleteById("DELAI_CONFIRMATION_JOURS");
        mockMvc.perform(get("/api/etudiant/echeances")
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.delaiConfirmationJours").doesNotExist())
                .andExpect(jsonPath("$.echeances.length()").value(0));
    }

    @Test
    void echeances_enforcesAuthAndExcludesClosedYearAndCompletedItems() throws Exception {
        // 401 unauthenticated & 403 non-student
        mockMvc.perform(get("/api/etudiant/echeances")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/etudiant/echeances")
                        .with(SecurityMockMvcRequestPostProcessors.user(company.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isForbidden());

        // Closed academic year items must NOT appear as upcoming/actionable
        AnneeUniversitaire closedYear = anneeRepository.save(AnneeUniversitaire.builder()
                .libelle("2022-2023-" + s).active(false).cloturee(true).dateCloture(LocalDateTime.now()).build());
        OffreStage oldOffer = createOffer("OldClosed", TypeOffre.PFE, closedYear, LocalDate.now().plusDays(10));
        candidatureRepository.save(Candidature.builder()
                .etudiant(student).offre(oldOffer).statut(StatutCandidature.ACCEPTEE)
                .dateAcceptation(LocalDateTime.now().minusDays(2)).build());
        Candidature oldCand = candidatureRepository.save(Candidature.builder()
                .etudiant(otherStudent).offre(oldOffer).statut(StatutCandidature.CONFIRMEE).build());
        conventionRepository.save(Convention.builder()
                .numeroUnique("CONV-CL-" + s).candidature(oldCand).etudiant(student).entreprise(company)
                .anneeUniversitaire(closedYear).sujet("Old Conv")
                .dateDebut(LocalDate.now().plusDays(5)).dateFin(LocalDate.now().plusDays(60))
                .statut(StatutConvention.VALIDEE).build());

        // Final report deposited + PV validated -> no report/defense deadlines remain
        OffreStage oDone = createOffer("OfferDone", TypeOffre.PFE, activeAnnee, LocalDate.now().minusMonths(3));
        Candidature cDone = candidatureRepository.save(Candidature.builder()
                .etudiant(student).offre(oDone).statut(StatutCandidature.CONFIRMEE).build());
        Convention convDone = conventionRepository.save(Convention.builder()
                .numeroUnique("CONV-DN-" + s).candidature(cDone).etudiant(student).entreprise(company)
                .encadrant(teacher).anneeUniversitaire(activeAnnee).sujet("PFE Done")
                .dateDebut(LocalDate.now().minusDays(30)).dateFin(LocalDate.now().plusDays(10))
                .statut(StatutConvention.SIGNEE).build());
        rapportRepository.save(RapportAvancement.builder()
                .convention(convDone).titre("Rapport final").fichierPath("rapports-finaux/done.pdf").estFinal(true).build());
        soutenanceRepository.save(Soutenance.builder()
                .convention(convDone).salle(salle)
                .dateSoutenance(LocalDate.now().plusDays(12)).heureDebut(LocalTime.of(14, 0))
                .dureeMinutes(45).pvValide(true).notesVerrouillees(true).build());

        mockMvc.perform(get("/api/etudiant/echeances")
                        .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.echeances.length()").value(0));
    }

    private Etudiant createStudent(String email, String num, AnneeUniversitaire annee) {
        Etudiant e = new Etudiant();
        e.setEmail(email); e.setMotDePasseHash(pwd); e.setNom("Etu"); e.setPrenom("3I");
        e.setRole(Role.ETUDIANT); e.setActif(true); e.setNumeroEtudiant(num);
        e.setFiliere(iid); e.setAnneeEtude(5); e.setAnneeUniversitaire(annee);
        return compteRepository.save(e);
    }

    private OffreStage createOffer(String titre, TypeOffre type, AnneeUniversitaire annee, LocalDate dateLimite) {
        return offreRepository.save(OffreStage.builder()
                .titre(titre + " " + s).description("Desc").type(type).dureeMois(type == TypeOffre.PFE ? 5 : 2)
                .dateDebut(LocalDate.now().plusDays(40)).dateFin(LocalDate.now().plusDays(180))
                .lieu("Casablanca").competencesDemandees("Java").nombrePlaces(2).dateLimite(dateLimite)
                .statut(StatutOffre.PUBLIEE).entreprise(company).anneeUniversitaire(annee)
                .filieresConcernees(new HashSet<>(Set.of(iid))).build());
    }
}
