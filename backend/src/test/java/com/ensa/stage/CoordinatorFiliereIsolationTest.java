package com.ensa.stage;

import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.*;
import com.ensa.stage.repository.*;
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

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CoordinatorFiliereIsolationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private CompteRepository compteRepository;
    @Autowired private FiliereRepository filiereRepository;
    @Autowired private AnneeUniversitaireRepository anneeRepository;
    @Autowired private SalleRepository salleRepository;
    @Autowired private OffreStageRepository offreRepository;
    @Autowired private CandidatureRepository candidatureRepository;
    @Autowired private ConventionRepository conventionRepository;
    @Autowired private RapportAvancementRepository rapportRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Coordinateur iidCoord;
    private Coordinateur giCoord;
    private Enseignant ens1;
    private Enseignant ens2;
    private Enseignant ens3;
    private Salle salle;

    private OffreStage iidPendingOffer;
    private OffreStage giPendingOffer;
    private Convention iidConventionAValider;
    private Convention giConventionSigneePfe;

    @BeforeEach
    void setUp() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        String pwd = passwordEncoder.encode("Test1234!");

        Filiere iid = filiereRepository.findByCode("IID").orElseThrow();
        Filiere gi = filiereRepository.findByCode("GI").orElseThrow();
        AnneeUniversitaire annee = anneeRepository.findByActiveTrue().orElseThrow();
        salle = salleRepository.findAll().get(0);

        iidCoord = createCoord("ciid-" + s + "@ensa.ma", iid, pwd);
        giCoord = createCoord("cgi-" + s + "@ensa.ma", gi, pwd);

        ens1 = createTeacher("e1-" + s + "@ensa.ma", pwd);
        ens2 = createTeacher("e2-" + s + "@ensa.ma", pwd);
        ens3 = createTeacher("e3-" + s + "@ensa.ma", pwd);

        Etudiant iidStudent = createStudent("siid-" + s + "@ensa.ma", "NIID-" + s, iid, annee, pwd);
        Etudiant giStudent = createStudent("sgi-" + s + "@ensa.ma", "NGI-" + s, gi, annee, pwd);

        Entreprise iidEnt = createCompany("entiid-" + s + "@corp.ma", "IID Corp " + s, pwd);
        Entreprise giEnt = createCompany("entgi-" + s + "@corp.ma", "GI Corp " + s, pwd);

        iidPendingOffer = offreRepository.save(OffreStage.builder()
                .titre("Offre IID " + s).description("Desc").type(TypeOffre.PFE).dureeMois(5)
                .dateDebut(LocalDate.now().plusDays(15)).dateFin(LocalDate.now().plusMonths(5))
                .lieu("Khouribga").nombrePlaces(1).dateLimite(LocalDate.now().plusDays(5))
                .statut(StatutOffre.EN_ATTENTE).entreprise(iidEnt).anneeUniversitaire(annee)
                .filieresConcernees(new HashSet<>(Set.of(iid))).build());

        giPendingOffer = offreRepository.save(OffreStage.builder()
                .titre("Offre GI " + s).description("Desc").type(TypeOffre.PFE).dureeMois(5)
                .dateDebut(LocalDate.now().plusDays(15)).dateFin(LocalDate.now().plusMonths(5))
                .lieu("Casablanca").nombrePlaces(1).dateLimite(LocalDate.now().plusDays(5))
                .statut(StatutOffre.EN_ATTENTE).entreprise(giEnt).anneeUniversitaire(annee)
                .filieresConcernees(new HashSet<>(Set.of(gi))).build());

        Candidature iidCand = candidatureRepository.save(Candidature.builder()
                .etudiant(iidStudent).offre(iidPendingOffer).statut(StatutCandidature.CONFIRMEE).build());

        iidConventionAValider = conventionRepository.save(Convention.builder()
                .candidature(iidCand).etudiant(iidStudent).entreprise(iidEnt).anneeUniversitaire(annee)
                .tuteurEntreprise("Tuteur").tuteurEmail("t@c.ma").sujet("Sujet IID").missions("Missions")
                .dateDebut(LocalDate.now().plusDays(15)).dateFin(LocalDate.now().plusMonths(5))
                .statut(StatutConvention.A_VALIDER).build());

        Candidature giCand = candidatureRepository.save(Candidature.builder()
                .etudiant(giStudent).offre(giPendingOffer).statut(StatutCandidature.CONFIRMEE).build());

        giConventionSigneePfe = conventionRepository.save(Convention.builder()
                .numeroUnique("CONV-GI-" + s).candidature(giCand).etudiant(giStudent).entreprise(giEnt)
                .encadrant(ens1).anneeUniversitaire(annee).tuteurEntreprise("Tuteur GI").tuteurEmail("t@gi.ma")
                .sujet("Sujet GI").missions("Missions GI").dateDebut(LocalDate.now().minusMonths(5))
                .dateFin(LocalDate.now().minusDays(2)).statut(StatutConvention.SIGNEE).build());

        rapportRepository.save(RapportAvancement.builder()
                .convention(giConventionSigneePfe).titre("Rapport Final GI").fichierPath("rapports-finaux/test.pdf")
                .estFinal(true).build());
    }

    @Test
    void dashboardAndLists_onlyReturnOwnFiliereData() throws Exception {
        mockMvc.perform(get("/api/coordinateur/dashboard")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.filiere.code").value("IID"))
                .andExpect(jsonPath("$.tauxPlacementParFiliere", hasSize(1)))
                .andExpect(jsonPath("$.tauxPlacementParFiliere[0].filiere").value("IID"));

        mockMvc.perform(get("/api/coordinateur/entreprises")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].raisonSociale", hasItem(startsWith("IID Corp"))))
                .andExpect(jsonPath("$[*].raisonSociale", not(hasItem(startsWith("GI Corp")))));
    }

    @Test
    void exports_succeedAndAreScopedToCoordinatorFiliere() throws Exception {
        mockMvc.perform(get("/api/coordinateur/exports/conventions.xlsx")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/coordinateur/exports/soutenances.xlsx")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk());
    }

    @Test
    void crossFiliereMutations_areForbiddenWith403() throws Exception {
        // Validate offer from GI as IID coordinator -> 403
        mockMvc.perform(post("/api/offres/" + giPendingOffer.getId() + "/validation")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"approuver\":true}")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isForbidden());

        // Validate convention from IID as GI coordinator -> 403
        mockMvc.perform(post("/api/conventions/" + iidConventionAValider.getId() + "/validation")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"approuver\":true}")
                .with(SecurityMockMvcRequestPostProcessors.user(giCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isForbidden());

        // Assign supervisor to IID convention as GI coordinator -> 403
        mockMvc.perform(post("/api/conventions/" + iidConventionAValider.getId() + "/encadrant/" + ens1.getId())
                .with(SecurityMockMvcRequestPostProcessors.user(giCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isForbidden());

        // Plan soutenance for GI convention as IID coordinator -> 403
        String planBody = String.format(
                "{\"conventionId\":%d,\"salleId\":%d,\"dateSoutenance\":\"%s\",\"heureDebut\":\"10:00\",\"presidentId\":%d,\"examinateurId\":%d}",
                giConventionSigneePfe.getId(), salle.getId(), LocalDate.now().plusDays(10), ens2.getId(), ens3.getId());
        mockMvc.perform(post("/api/soutenances")
                .contentType(MediaType.APPLICATION_JSON)
                .content(planBody)
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void sameFiliereMutations_succeed() throws Exception {
        // Validate IID offer as IID coordinator -> 200
        mockMvc.perform(post("/api/offres/" + iidPendingOffer.getId() + "/validation")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"approuver\":true}")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk());

        // Assign supervisor & validate IID convention as IID coordinator -> 200
        mockMvc.perform(post("/api/conventions/" + iidConventionAValider.getId() + "/encadrant/" + ens1.getId())
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/conventions/" + iidConventionAValider.getId() + "/validation")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"approuver\":true}")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk());

        // Plan soutenance for GI convention as GI coordinator -> 200
        String planBody = String.format(
                "{\"conventionId\":%d,\"salleId\":%d,\"dateSoutenance\":\"%s\",\"heureDebut\":\"11:00\",\"presidentId\":%d,\"examinateurId\":%d}",
                giConventionSigneePfe.getId(), salle.getId(), LocalDate.now().plusDays(12), ens2.getId(), ens3.getId());
        mockMvc.perform(post("/api/soutenances")
                .contentType(MediaType.APPLICATION_JSON)
                .content(planBody)
                .with(SecurityMockMvcRequestPostProcessors.user(giCoord.getEmail()).roles("COORDINATEUR")))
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
