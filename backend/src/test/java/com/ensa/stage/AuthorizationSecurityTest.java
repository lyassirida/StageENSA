package com.ensa.stage;

import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.*;
import com.ensa.stage.repository.*;
import com.ensa.stage.service.PdfGeneratorService;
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
import java.time.LocalTime;
import java.util.Set;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthorizationSecurityTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private CompteRepository compteRepository;
    @Autowired private FiliereRepository filiereRepository;
    @Autowired private AnneeUniversitaireRepository anneeRepository;
    @Autowired private SalleRepository salleRepository;
    @Autowired private OffreStageRepository offreRepository;
    @Autowired private CandidatureRepository candidatureRepository;
    @Autowired private ConventionRepository conventionRepository;
    @Autowired private SoutenanceRepository soutenanceRepository;
    @Autowired private PdfGeneratorService pdfGeneratorService;
    @Autowired private PasswordEncoder passwordEncoder;

    private Etudiant ownerStudent;
    private Etudiant otherStudent;
    private Entreprise ownerCompany;
    private Entreprise otherCompany;
    private Enseignant supervisorTeacher;
    private Enseignant juryTeacher;
    private Enseignant unrelatedTeacher;
    private Coordinateur iidCoord;
    private Coordinateur giCoord;

    private Convention convention;
    private Soutenance soutenance;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String pwd = passwordEncoder.encode("Test1234!");

        Filiere iid = filiereRepository.findByCode("IID").orElseThrow();
        Filiere gi = filiereRepository.findByCode("GI").orElseThrow();
        AnneeUniversitaire annee = anneeRepository.findByActiveTrue().orElseThrow();
        Salle salle = salleRepository.findAll().get(0);

        ownerStudent = createStudent("etu1-" + suffix + "@ensa.ma", "NUM1-" + suffix, iid, annee, pwd);
        otherStudent = createStudent("etu2-" + suffix + "@ensa.ma", "NUM2-" + suffix, iid, annee, pwd);

        ownerCompany = createCompany("ent1-" + suffix + "@corp.ma", "Corp One", pwd);
        otherCompany = createCompany("ent2-" + suffix + "@corp.ma", "Corp Two", pwd);

        supervisorTeacher = createTeacher("ens1-" + suffix + "@ensa.ma", pwd);
        juryTeacher = createTeacher("ens2-" + suffix + "@ensa.ma", pwd);
        unrelatedTeacher = createTeacher("ens3-" + suffix + "@ensa.ma", pwd);
        Enseignant thirdJury = createTeacher("ens4-" + suffix + "@ensa.ma", pwd);

        iidCoord = createCoordinator("coord1-" + suffix + "@ensa.ma", iid, pwd);
        giCoord = createCoordinator("coord2-" + suffix + "@ensa.ma", gi, pwd);

        OffreStage offre = offreRepository.save(OffreStage.builder()
                .titre("PFE Sécurité " + suffix)
                .description("Test")
                .type(TypeOffre.PFE)
                .dureeMois(5)
                .dateDebut(LocalDate.now().plusDays(10))
                .dateFin(LocalDate.now().plusMonths(5))
                .lieu("Khouribga")
                .nombrePlaces(1)
                .dateLimite(LocalDate.now().plusDays(5))
                .statut(StatutOffre.PUBLIEE)
                .entreprise(ownerCompany)
                .anneeUniversitaire(annee)
                .filieresConcernees(Set.of(iid))
                .build());

        Candidature cand = candidatureRepository.save(Candidature.builder()
                .etudiant(ownerStudent)
                .offre(offre)
                .statut(StatutCandidature.CONFIRMEE)
                .build());

        convention = conventionRepository.save(Convention.builder()
                .numeroUnique("CONV-TEST-" + suffix)
                .candidature(cand)
                .etudiant(ownerStudent)
                .entreprise(ownerCompany)
                .encadrant(supervisorTeacher)
                .anneeUniversitaire(annee)
                .tuteurEntreprise("Tuteur Test")
                .tuteurEmail("tuteur@corp.ma")
                .sujet("Sujet Test")
                .missions("Missions Test")
                .dateDebut(LocalDate.now().plusDays(10))
                .dateFin(LocalDate.now().plusMonths(5))
                .statut(StatutConvention.SIGNEE)
                .build());

        String pdfPath = pdfGeneratorService.genererConventionPdf(convention);
        convention.setPdfPath(pdfPath);
        convention = conventionRepository.save(convention);

        Soutenance s = Soutenance.builder()
                .convention(convention)
                .salle(salle)
                .dateSoutenance(LocalDate.now().plusMonths(6))
                .heureDebut(LocalTime.of(10, 0))
                .dureeMinutes(45)
                .build();
        s.getJury().add(JuryMembre.builder().soutenance(s).enseignant(supervisorTeacher).roleJury(RoleJury.ENCADRANT).build());
        s.getJury().add(JuryMembre.builder().soutenance(s).enseignant(juryTeacher).roleJury(RoleJury.PRESIDENT).build());
        s.getJury().add(JuryMembre.builder().soutenance(s).enseignant(thirdJury).roleJury(RoleJury.EXAMINATEUR).build());
        soutenance = soutenanceRepository.save(s);
    }

    @Test
    void authorizedUsers_canAccessOwnConventionAndSoutenanceResources() throws Exception {
        // Owner Student
        mockMvc.perform(get("/api/conventions/" + convention.getId() + "/pdf")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/suivi/conventions/" + convention.getId() + "/rapports")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/soutenances/" + soutenance.getId() + "/pv-pdf")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk());

        // Owner Company can read convention/suivi/avenants & create avenant, but NOT download PV PDF
        mockMvc.perform(get("/api/conventions/" + convention.getId() + "/pdf")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/conventions/" + convention.getId() + "/avenants")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"objetModification\":\"Prolongation 2 semaines\"}")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/soutenances/" + soutenance.getId() + "/pv-pdf")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isForbidden());

        // Supervisor can read convention/reports and download PV, but cannot create avenant
        mockMvc.perform(get("/api/suivi/conventions/" + convention.getId() + "/rapports")
                .with(SecurityMockMvcRequestPostProcessors.user(supervisorTeacher.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/soutenances/" + soutenance.getId() + "/pv-pdf")
                .with(SecurityMockMvcRequestPostProcessors.user(supervisorTeacher.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/conventions/" + convention.getId() + "/avenants")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"objetModification\":\"Test\"}")
                .with(SecurityMockMvcRequestPostProcessors.user(supervisorTeacher.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isForbidden());

        // Jury Member (not supervisor) can read soutenance and download PV, but NOT access convention PDF, reports, or avenants
        mockMvc.perform(get("/api/soutenances/convention/" + convention.getId())
                .with(SecurityMockMvcRequestPostProcessors.user(juryTeacher.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/soutenances/" + soutenance.getId() + "/pv-pdf")
                .with(SecurityMockMvcRequestPostProcessors.user(juryTeacher.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/conventions/" + convention.getId() + "/pdf")
                .with(SecurityMockMvcRequestPostProcessors.user(juryTeacher.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/suivi/conventions/" + convention.getId() + "/rapports")
                .with(SecurityMockMvcRequestPostProcessors.user(juryTeacher.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isForbidden());

        // Student and Coordinator cannot create avenants (only owning Entreprise per F4.2/RG29)
        mockMvc.perform(post("/api/conventions/" + convention.getId() + "/avenants")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"objetModification\":\"Test\"}")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/conventions/" + convention.getId() + "/avenants")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"objetModification\":\"Test\"}")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isForbidden());

        // Same-filiere Coordinator
        mockMvc.perform(get("/api/conventions/" + convention.getId() + "/avenants")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/soutenances/" + soutenance.getId() + "/pv-pdf")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk());
    }

    @Test
    void crossUserCrossCompanyCrossTeacherAndCrossFiliere_areForbidden() throws Exception {
        for (Compte unauthorized : new Compte[]{otherStudent, otherCompany, unrelatedTeacher, giCoord}) {
            String role = unauthorized.getRole().name();
            mockMvc.perform(get("/api/conventions/" + convention.getId() + "/pdf")
                    .with(SecurityMockMvcRequestPostProcessors.user(unauthorized.getEmail()).roles(role)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/conventions/" + convention.getId() + "/avenants")
                    .with(SecurityMockMvcRequestPostProcessors.user(unauthorized.getEmail()).roles(role)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/conventions/" + convention.getId() + "/avenants")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"objetModification\":\"Hack\"}")
                    .with(SecurityMockMvcRequestPostProcessors.user(unauthorized.getEmail()).roles(role)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/suivi/conventions/" + convention.getId() + "/rapports")
                    .with(SecurityMockMvcRequestPostProcessors.user(unauthorized.getEmail()).roles(role)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/suivi/conventions/" + convention.getId() + "/evaluation")
                    .with(SecurityMockMvcRequestPostProcessors.user(unauthorized.getEmail()).roles(role)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/soutenances/convention/" + convention.getId())
                    .with(SecurityMockMvcRequestPostProcessors.user(unauthorized.getEmail()).roles(role)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/soutenances/" + soutenance.getId() + "/pv-pdf")
                    .with(SecurityMockMvcRequestPostProcessors.user(unauthorized.getEmail()).roles(role)))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void nonExistentResource_returns404() throws Exception {
        mockMvc.perform(get("/api/conventions/999999/pdf")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/soutenances/999999/pv-pdf")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isNotFound());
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

    private Enseignant createTeacher(String email, String pwd) {
        Enseignant ens = new Enseignant();
        ens.setEmail(email); ens.setMotDePasseHash(pwd); ens.setNom("Prof"); ens.setPrenom("Test");
        ens.setRole(Role.ENSEIGNANT); ens.setActif(true);
        return compteRepository.save(ens);
    }

    private Coordinateur createCoordinator(String email, Filiere f, String pwd) {
        Coordinateur c = new Coordinateur();
        c.setEmail(email); c.setMotDePasseHash(pwd); c.setNom("Coord"); c.setPrenom("Test");
        c.setRole(Role.COORDINATEUR); c.setActif(true); c.setFiliere(f);
        return compteRepository.save(c);
    }
}
