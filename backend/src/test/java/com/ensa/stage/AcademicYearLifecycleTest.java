package com.ensa.stage;

import com.ensa.stage.exception.BusinessException;
import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.*;
import com.ensa.stage.repository.*;
import com.ensa.stage.service.*;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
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
class AcademicYearLifecycleTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private AnneeUniversitaireRepository anneeRepository;
    @Autowired private CompteRepository compteRepository;
    @Autowired private FiliereRepository filiereRepository;
    @Autowired private SalleRepository salleRepository;
    @Autowired private OffreStageRepository offreRepository;
    @Autowired private CandidatureRepository candidatureRepository;
    @Autowired private ConventionRepository conventionRepository;
    @Autowired private RapportAvancementRepository rapportRepository;
    @Autowired private SoutenanceRepository soutenanceRepository;
    @Autowired private AuthService authService;
    @Autowired private OffreService offreService;
    @Autowired private CandidatureService candidatureService;
    @Autowired private ConventionService conventionService;
    @Autowired private SuiviService suiviService;
    @Autowired private SoutenanceService soutenanceService;
    @Autowired private AnneeUniversitaireService anneeService;
    @Autowired private DemandeModificationNoteRepository demandeModifRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Filiere iid;
    private AnneeUniversitaire activeYear;
    private AnneeUniversitaire otherYear;
    private Coordinateur coord;
    private Etudiant student;
    private Entreprise company;
    private Enseignant teacher1;
    private Enseignant teacher2;
    private Enseignant teacher3;
    private Salle salle;

    private OffreStage offer;
    private Convention convention;
    private RapportAvancement rapport;
    private Soutenance soutenance;

    @BeforeEach
    void setUp() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        String pwd = passwordEncoder.encode("Test1234!");

        iid = filiereRepository.findByCode("IID").orElseThrow();
        activeYear = anneeRepository.findByActiveTrue().orElseThrow();
        otherYear = anneeRepository.save(AnneeUniversitaire.builder()
                .libelle("2027-2028-" + s).active(false).cloturee(false).build());
        salle = salleRepository.findAll().get(0);

        coord = createCoord("coord-" + s + "@ensa.ma", iid, pwd);
        student = createStudent("stu-" + s + "@ensa.ma", "N-" + s, iid, activeYear, pwd);
        company = createCompany("ent-" + s + "@corp.ma", "Corp " + s, pwd);
        teacher1 = createTeacher("t1-" + s + "@ensa.ma", pwd);
        teacher2 = createTeacher("t2-" + s + "@ensa.ma", pwd);
        teacher3 = createTeacher("t3-" + s + "@ensa.ma", pwd);

        offer = offreRepository.save(OffreStage.builder()
                .titre("PFE " + s).description("Desc").type(TypeOffre.PFE).dureeMois(5)
                .dateDebut(LocalDate.now().minusMonths(5)).dateFin(LocalDate.now().minusDays(2))
                .lieu("Khouribga").nombrePlaces(1).dateLimite(LocalDate.now().minusMonths(6))
                .statut(StatutOffre.PUBLIEE).entreprise(company).anneeUniversitaire(activeYear)
                .filieresConcernees(new HashSet<>(Set.of(iid))).build());

        Candidature cand = candidatureRepository.save(Candidature.builder()
                .etudiant(student).offre(offer).statut(StatutCandidature.CONFIRMEE).build());

        convention = conventionRepository.save(Convention.builder()
                .numeroUnique("CONV-" + s).candidature(cand).etudiant(student).entreprise(company)
                .encadrant(teacher1).anneeUniversitaire(activeYear).tuteurEntreprise("Tuteur")
                .tuteurEmail("t@c.ma").sujet("Sujet").missions("Missions")
                .dateDebut(LocalDate.now().minusMonths(5)).dateFin(LocalDate.now().minusDays(2))
                .statut(StatutConvention.SIGNEE).build());

        rapport = rapportRepository.save(RapportAvancement.builder()
                .convention(convention).titre("Rapport Final").fichierPath("rapports-finaux/f.pdf")
                .estFinal(true).build());

        Soutenance so = Soutenance.builder()
                .convention(convention).salle(salle)
                .dateSoutenance(LocalDate.now().plusDays(5)).heureDebut(LocalTime.of(9, 0))
                .dureeMinutes(45).build();
        so.getJury().add(JuryMembre.builder().soutenance(so).enseignant(teacher1).roleJury(RoleJury.ENCADRANT).build());
        so.getJury().add(JuryMembre.builder().soutenance(so).enseignant(teacher2).roleJury(RoleJury.PRESIDENT).build());
        so.getJury().add(JuryMembre.builder().soutenance(so).enseignant(teacher3).roleJury(RoleJury.EXAMINATEUR).build());
        soutenance = soutenanceRepository.save(so);
    }

    @Test
    void closingYear_preservesReadAccessAndDoesNotBreakDashboardOrOtherYears() throws Exception {
        mockMvc.perform(post("/api/coordinateur/annees/" + activeYear.getId() + "/cloturer")
                .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cloturee").value(true))
                .andExpect(jsonPath("$.active").value(false));

        // Closing again returns 400 BusinessException
        mockMvc.perform(post("/api/coordinateur/annees/" + activeYear.getId() + "/cloturer")
                .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isBadRequest());

        // Other year remains untouched
        AnneeUniversitaire reloadedOther = anneeRepository.findById(otherYear.getId()).orElseThrow();
        assertFalse(reloadedOther.isCloturee());

        // Historical read access still works even when NO active year exists (no HTTP 500)
        mockMvc.perform(get("/api/coordinateur/dashboard")
                .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/coordinateur/dashboard?anneeId=" + activeYear.getId())
                .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.annee.cloturee").value(true));

        mockMvc.perform(get("/api/conventions/coordinateur?anneeId=" + activeYear.getId())
                .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/soutenances?anneeId=" + activeYear.getId())
                .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/coordinateur/exports/conventions.xlsx?anneeId=" + activeYear.getId())
                .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk());
    }

    @Test
    void whenNoActiveYearExists_newRegistrationsAndOffersFailGracefullyWith400() throws Exception {
        mockMvc.perform(post("/api/coordinateur/annees/" + activeYear.getId() + "/cloturer")
                .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk());

        String s = UUID.randomUUID().toString().substring(0, 8);
        assertThrows(BusinessException.class, () ->
                authService.registerEtudiant("new-" + s + "@ensa.ma", "Pass1234!", "Nom", "Prenom", "0600", "NUM-" + s, iid.getId(), 5));

        OffreStage newOffer = OffreStage.builder()
                .titre("Offre Sans Annee").description("Desc").type(TypeOffre.PFE).dureeMois(5)
                .dateDebut(LocalDate.now().plusDays(15)).dateFin(LocalDate.now().plusMonths(5))
                .lieu("Khouribga").nombrePlaces(1).dateLimite(LocalDate.now().plusDays(5)).build();
        assertThrows(BusinessException.class, () ->
                offreService.creerOffre(company.getId(), newOffer, Set.of(iid.getId()), false));
    }

    @Test
    void closedYear_blocksAllWriteOperationsOnConventionsReportsEvaluationsAndSoutenances() throws Exception {
        mockMvc.perform(post("/api/coordinateur/annees/" + activeYear.getId() + "/cloturer")
                .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk());

        // Convention writes blocked
        assertThrows(BusinessException.class, () ->
                conventionService.creerAvenant(convention.getId(), "Modif"));
        assertThrows(BusinessException.class, () ->
                conventionService.affecterEncadrant(convention.getId(), teacher2.getId(), coord));
        assertThrows(BusinessException.class, () ->
                conventionService.completer(convention.getId(), company.getId(), "T", "t@c.ma", "06", "S", "M", false, BigDecimal.ZERO));

        // Report, comment & evaluation writes blocked
        assertThrows(BusinessException.class, () ->
                suiviService.deposerRapport(convention.getId(), student.getId(), "R2", "Res", "rapports/r2.pdf", false));
        assertThrows(BusinessException.class, () ->
                suiviService.ajouterCommentaire(rapport.getId(), teacher1, "Commentaire"));
        assertThrows(BusinessException.class, () ->
                suiviService.evaluerStagiaire(convention.getId(), company.getId(), 15.0, 15.0, 15.0, 15.0, "Bien"));

        // Soutenance writes blocked
        assertThrows(BusinessException.class, () ->
                soutenanceService.saisirNote(soutenance.getId(), teacher1.getId(), 16.0));
        assertThrows(BusinessException.class, () ->
                soutenanceService.validerPv(soutenance.getId(), coord));
        assertThrows(BusinessException.class, () ->
                soutenanceService.demanderModification(soutenance.getId(), teacher1.getId(), "Motif", 17.0));
    }

    @Test
    void resolveYearForRead_selectsLatestChronologicalYearEvenWhenIdsOutOfOrder() throws Exception {
        // Close activeYear (2026-2027) and remove otherYear (2027-2028) so no active year exists
        anneeRepository.delete(otherYear);
        mockMvc.perform(post("/api/coordinateur/annees/" + activeYear.getId() + "/cloturer")
                .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk());

        // Insert an older year (2024-2025) AFTER activeYear so it has a higher DB ID
        AnneeUniversitaire olderYear = anneeRepository.save(AnneeUniversitaire.builder()
                .libelle("2024-2025").active(false).cloturee(true).build());
        assertTrue(olderYear.getId() > activeYear.getId());

        // Fallback must pick activeYear (2026-2027) chronologically, not olderYear with higher ID
        AnneeUniversitaire resolved = anneeService.resolveYearForRead(null);
        assertEquals(activeYear.getId(), resolved.getId());
    }

    @Test
    void historicalYearSelection_filtersDataWithoutMixingYearsOrExposingOtherFilieres() throws Exception {
        String s = UUID.randomUUID().toString().substring(0, 8);
        Filiere gi = filiereRepository.findByCode("GI").orElseThrow();
        Etudiant giStudent = createStudent("gi-" + s + "@ensa.ma", "GI-" + s, gi, activeYear, passwordEncoder.encode("Test1234!"));
        OffreStage giOffer = offreRepository.save(OffreStage.builder()
                .titre("GI Offer " + s).description("Desc").type(TypeOffre.PFE).dureeMois(5)
                .dateDebut(LocalDate.now().minusMonths(5)).dateFin(LocalDate.now().minusDays(2))
                .lieu("Khouribga").nombrePlaces(1).dateLimite(LocalDate.now().minusMonths(6))
                .statut(StatutOffre.PUBLIEE).entreprise(company).anneeUniversitaire(activeYear)
                .filieresConcernees(new HashSet<>(Set.of(gi))).build());
        Candidature giCand = candidatureRepository.save(Candidature.builder()
                .etudiant(giStudent).offre(giOffer).statut(StatutCandidature.CONFIRMEE).build());
        Convention giConv = conventionRepository.save(Convention.builder()
                .numeroUnique("CONV-GI-" + s).candidature(giCand).etudiant(giStudent).entreprise(company)
                .encadrant(teacher2).anneeUniversitaire(activeYear).tuteurEntreprise("T")
                .tuteurEmail("t@c.ma").sujet("S").missions("M")
                .dateDebut(LocalDate.now().minusMonths(5)).dateFin(LocalDate.now().minusDays(2))
                .statut(StatutConvention.SIGNEE).build());
        Soutenance giSout = Soutenance.builder()
                .convention(giConv).salle(salle)
                .dateSoutenance(LocalDate.now().plusDays(7)).heureDebut(LocalTime.of(11, 0))
                .dureeMinutes(45).build();
        soutenanceRepository.save(giSout);

        // otherYear has 0 offers/conventions/soutenances for IID
        mockMvc.perform(get("/api/coordinateur/dashboard?anneeId=" + otherYear.getId())
                .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.annee.id").value(otherYear.getId()))
                .andExpect(jsonPath("$.totalOffres").value(0))
                .andExpect(jsonPath("$.totalConventions").value(0));

        mockMvc.perform(get("/api/conventions/coordinateur?anneeId=" + otherYear.getId())
                .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(0)));

        mockMvc.perform(get("/api/soutenances?anneeId=" + otherYear.getId())
                .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(0)));

        // activeYear returns only IID data (1 convention, 1 soutenance), never GI data
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        String convJson = mockMvc.perform(get("/api/conventions/coordinateur?anneeId=" + activeYear.getId())
                .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        var convNode = mapper.readTree(convJson);
        assertEquals(1, convNode.size());
        assertEquals(convention.getId().longValue(), convNode.get(0).get("id").asLong());

        String soutJson = mockMvc.perform(get("/api/soutenances?anneeId=" + activeYear.getId())
                .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(soutJson.contains(convention.getNumeroUnique()));
        assertFalse(soutJson.contains(giConv.getNumeroUnique()));
    }

    @Test
    void closedYear_blocksOfferCandidatureInterviewAndDefensePlanningWrites() throws Exception {
        String s = UUID.randomUUID().toString().substring(0, 8);
        Etudiant student2 = createStudent("stu2-" + s + "@ensa.ma", "N2-" + s, iid, activeYear, passwordEncoder.encode("Test1234!"));
        OffreStage openOffer = offreRepository.save(OffreStage.builder()
                .titre("Open " + s).description("Desc").type(TypeOffre.PFE).dureeMois(5)
                .dateDebut(LocalDate.now().plusDays(20)).dateFin(LocalDate.now().plusMonths(6))
                .lieu("Khouribga").nombrePlaces(2).dateLimite(LocalDate.now().plusDays(10))
                .statut(StatutOffre.PUBLIEE).entreprise(company).anneeUniversitaire(activeYear)
                .filieresConcernees(new HashSet<>(Set.of(iid))).build());
        Candidature cand = candidatureRepository.save(Candidature.builder()
                .etudiant(student2).offre(openOffer).statut(StatutCandidature.ENTRETIEN).build());
        DemandeModificationNote demande = demandeModifRepository.save(DemandeModificationNote.builder()
                .soutenance(soutenance).demandeur(teacher1).motif("Erreur").nouvelleNote(18.0)
                .statut("EN_ATTENTE").build());

        // Close activeYear
        mockMvc.perform(post("/api/coordinateur/annees/" + activeYear.getId() + "/cloturer")
                .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk());

        // Offer writes blocked
        assertThrows(BusinessException.class, () ->
                offreService.modifierOffre(openOffer.getId(), company.getId(), openOffer, null));
        assertThrows(BusinessException.class, () ->
                offreService.soumettreOffre(openOffer.getId(), company.getId()));
        assertThrows(BusinessException.class, () ->
                offreService.validerOuRefuser(openOffer.getId(), true, null, coord));
        assertThrows(BusinessException.class, () ->
                offreService.supprimerOuCloturer(openOffer.getId(), company.getId()));

        // Candidature & interview writes blocked
        assertThrows(BusinessException.class, () ->
                candidatureService.postuler(student2.getId(), openOffer.getId(), "cv.pdf", "lm.pdf", "msg"));
        assertThrows(BusinessException.class, () ->
                candidatureService.examiner(cand.getId(), company.getId()));
        assertThrows(BusinessException.class, () ->
                candidatureService.planifierEntretien(cand.getId(), company.getId(), java.time.LocalDateTime.now().plusDays(2), "Salle A", null));
        assertThrows(BusinessException.class, () ->
                candidatureService.accepter(cand.getId(), company.getId()));
        assertThrows(BusinessException.class, () ->
                candidatureService.refuser(cand.getId(), company.getId(), "Motif"));
        assertThrows(BusinessException.class, () ->
                candidatureService.retirer(cand.getId(), student2.getId()));
        assertThrows(BusinessException.class, () ->
                candidatureService.confirmer(cand.getId(), student2.getId()));

        // Defense planning & grade modification request handling blocked
        assertThrows(BusinessException.class, () ->
                soutenanceService.planifier(convention.getId(), salle.getId(), LocalDate.now().plusDays(10), LocalTime.of(10, 0), teacher2.getId(), teacher3.getId(), coord));
        assertThrows(BusinessException.class, () ->
                soutenanceService.traiterDemandeModification(demande.getId(), true, coord));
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
        e.setAnneeUniversitaire(a); e.setAnneeEtude(5);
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
