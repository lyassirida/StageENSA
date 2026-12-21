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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase3BReportCommentsTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AnneeUniversitaireRepository anneeRepository;
    @Autowired private CompteRepository compteRepository;
    @Autowired private FiliereRepository filiereRepository;
    @Autowired private SalleRepository salleRepository;
    @Autowired private OffreStageRepository offreRepository;
    @Autowired private CandidatureRepository candidatureRepository;
    @Autowired private ConventionRepository conventionRepository;
    @Autowired private RapportAvancementRepository rapportRepository;
    @Autowired private CommentaireRapportRepository commentaireRepository;
    @Autowired private SoutenanceRepository soutenanceRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private AnneeUniversitaire activeYear;
    private Coordinateur iidCoord;
    private Etudiant ownerStudent;
    private Etudiant otherStudent;
    private Entreprise ownerCompany;
    private Entreprise otherCompany;
    private Enseignant supervisor;
    private Enseignant otherTeacher;
    private Enseignant juryOnlyTeacher;
    private Convention convention;
    private RapportAvancement rapport;

    @BeforeEach
    void setUp() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        String pwd = passwordEncoder.encode("Test1234!");

        Filiere iid = filiereRepository.findByCode("IID").orElseThrow();
        activeYear = anneeRepository.findByActiveTrue().orElseThrow();
        Salle salle = salleRepository.findAll().get(0);

        iidCoord = createCoord("coord3b-" + s + "@ensa.ma", iid, pwd);
        ownerStudent = createStudent("etu1-" + s + "@ensa.ma", "N3B1-" + s, iid, activeYear, pwd);
        otherStudent = createStudent("etu2-" + s + "@ensa.ma", "N3B2-" + s, iid, activeYear, pwd);
        ownerCompany = createCompany("ent1-" + s + "@corp.ma", "Corp Alpha " + s, pwd);
        otherCompany = createCompany("ent2-" + s + "@corp.ma", "Corp Beta " + s, pwd);
        supervisor = createTeacher("sup-" + s + "@ensa.ma", "Encadrant", "Test", pwd);
        otherTeacher = createTeacher("oth-" + s + "@ensa.ma", "Autre", "Prof", pwd);
        juryOnlyTeacher = createTeacher("jury-" + s + "@ensa.ma", "Jury", "Seul", pwd);
        Enseignant thirdJury = createTeacher("jury3-" + s + "@ensa.ma", "Jury", "Trois", pwd);

        OffreStage offer = offreRepository.save(OffreStage.builder()
                .titre("PFE 3B " + s).description("Desc").type(TypeOffre.PFE).dureeMois(5)
                .dateDebut(LocalDate.now().minusMonths(3)).dateFin(LocalDate.now().plusMonths(2))
                .lieu("Khouribga").nombrePlaces(1).dateLimite(LocalDate.now().minusMonths(4))
                .statut(StatutOffre.PUBLIEE).entreprise(ownerCompany).anneeUniversitaire(activeYear)
                .filieresConcernees(new HashSet<>(Set.of(iid))).build());

        Candidature cand = candidatureRepository.save(Candidature.builder()
                .etudiant(ownerStudent).offre(offer).statut(StatutCandidature.CONFIRMEE).build());

        convention = conventionRepository.save(Convention.builder()
                .numeroUnique("CONV-3B-" + s).candidature(cand).etudiant(ownerStudent).entreprise(ownerCompany)
                .encadrant(supervisor).anneeUniversitaire(activeYear).tuteurEntreprise("M. Tuteur")
                .tuteurEmail("tuteur@alpha.ma").sujet("Sujet 3B").missions("Missions 3B")
                .dateDebut(LocalDate.now().minusMonths(3)).dateFin(LocalDate.now().plusMonths(2))
                .statut(StatutConvention.SIGNEE).build());

        rapport = rapportRepository.save(RapportAvancement.builder()
                .convention(convention).titre("Rapport avancement 1").resume("Avancement sprint 1")
                .fichierPath("rapports/test3b.pdf").estFinal(false).build());

        // Add juryOnlyTeacher as jury member (NOT supervisor) to verify jury membership doesn't grant comment access
        Soutenance so = Soutenance.builder()
                .convention(convention).salle(salle)
                .dateSoutenance(LocalDate.now().plusMonths(3)).heureDebut(LocalTime.of(9, 0))
                .dureeMinutes(45).build();
        so.getJury().add(JuryMembre.builder().soutenance(so).enseignant(supervisor).roleJury(RoleJury.ENCADRANT).build());
        so.getJury().add(JuryMembre.builder().soutenance(so).enseignant(juryOnlyTeacher).roleJury(RoleJury.PRESIDENT).build());
        so.getJury().add(JuryMembre.builder().soutenance(so).enseignant(thirdJury).roleJury(RoleJury.EXAMINATEUR).build());
        soutenanceRepository.save(so);
    }

    @Test
    void supervisorAndCompany_canCommentAndCommentsAreTimestampedMinimalAndReadable() throws Exception {
        // Supervisor posts comment (including spoofed auteurId in body, which must be ignored)
        String supJson = mockMvc.perform(post("/api/suivi/rapports/" + rapport.getId() + "/commentaires")
                .contentType(MediaType.APPLICATION_JSON)
                .content(String.format("{\"contenu\":\"  Bon avancement  \",\"auteurId\":%d,\"auteur\":{\"id\":%d}}",
                        otherTeacher.getId(), otherTeacher.getId()))
                .with(SecurityMockMvcRequestPostProcessors.user(supervisor.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode supNode = objectMapper.readTree(supJson);
        assertEquals("Bon avancement", supNode.get("contenu").asText());
        assertEquals(supervisor.getId().longValue(), supNode.get("auteur").get("id").asLong());
        assertEquals("ENSEIGNANT", supNode.get("auteur").get("role").asText());
        assertNotNull(supNode.get("dateCommentaire").asText());
        assertFalse(supNode.get("dateCommentaire").asText().isBlank());
        assertFalse(supJson.contains("motDePasseHash"));
        assertFalse(supJson.contains(supervisor.getEmail()));
        long supCommentId = supNode.get("id").asLong();

        // Owning company posts comment on behalf of company tutor
        String compJson = mockMvc.perform(post("/api/suivi/rapports/" + rapport.getId() + "/commentaires")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"contenu\":\"Validation technique côté entreprise\"}")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode compNode = objectMapper.readTree(compJson);
        assertEquals("Validation technique côté entreprise", compNode.get("contenu").asText());
        assertEquals(ownerCompany.getId().longValue(), compNode.get("auteur").get("id").asLong());
        assertEquals("ENTREPRISE", compNode.get("auteur").get("role").asText());
        assertEquals(ownerCompany.getRaisonSociale(), compNode.get("auteur").get("raisonSociale").asText());
        assertFalse(compNode.get("dateCommentaire").asText().isBlank());
        assertFalse(compJson.contains("motDePasseHash"));
        assertFalse(compJson.contains(ownerCompany.getEmail()));

        // Blank comment rejected -> 400
        mockMvc.perform(post("/api/suivi/rapports/" + rapport.getId() + "/commentaires")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"contenu\":\"   \"}")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isBadRequest());

        // Student, supervisor, and owning company can all read both comments cleanly without JSON cycle
        for (Compte reader : new Compte[]{ownerStudent, supervisor, ownerCompany}) {
            String listJson = mockMvc.perform(get("/api/suivi/conventions/" + convention.getId() + "/rapports")
                    .with(SecurityMockMvcRequestPostProcessors.user(reader.getEmail()).roles(reader.getRole().name())))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            JsonNode arr = objectMapper.readTree(listJson);
            assertEquals(1, arr.size());
            JsonNode comments = arr.get(0).get("commentaires");
            assertEquals(2, comments.size());
            assertFalse(listJson.contains("motDePasseHash"));
            assertFalse(listJson.contains(supervisor.getEmail()));
            assertFalse(listJson.contains(ownerCompany.getEmail()));
        }

        // Verify persisted comment records exist with timestamps
        assertEquals(2, commentaireRepository.findAll().stream()
                .filter(c -> c.getRapport().getId().equals(rapport.getId())).count());
        assertNotNull(commentaireRepository.findById(supCommentId).orElseThrow().getDateCommentaire());
    }

    @Test
    void unauthorizedRolesAndCrossOwnership_cannotCommentOrReadAndCommentsCannotBeDeleted() throws Exception {
        // Unauthenticated -> 401
        mockMvc.perform(post("/api/suivi/rapports/" + rapport.getId() + "/commentaires")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"contenu\":\"Anon\"}"))
                .andExpect(status().isUnauthorized());

        // Non-supervising teacher, jury-only teacher, other company, student, coordinator -> 403
        for (Compte forbidden : new Compte[]{otherTeacher, juryOnlyTeacher, otherCompany, ownerStudent, iidCoord}) {
            mockMvc.perform(post("/api/suivi/rapports/" + rapport.getId() + "/commentaires")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"contenu\":\"Interdit\"}")
                    .with(SecurityMockMvcRequestPostProcessors.user(forbidden.getEmail()).roles(forbidden.getRole().name())))
                    .andExpect(status().isForbidden());
        }

        // Non-existent report -> 404
        mockMvc.perform(post("/api/suivi/rapports/999999/commentaires")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"contenu\":\"Test\"}")
                .with(SecurityMockMvcRequestPostProcessors.user(supervisor.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isNotFound());

        // Unauthorized readers cannot read reports/comments -> 403
        for (Compte forbiddenReader : new Compte[]{otherStudent, otherCompany, otherTeacher, juryOnlyTeacher}) {
            mockMvc.perform(get("/api/suivi/conventions/" + convention.getId() + "/rapports")
                    .with(SecurityMockMvcRequestPostProcessors.user(forbiddenReader.getEmail()).roles(forbiddenReader.getRole().name())))
                    .andExpect(status().isForbidden());
        }

        // Create a comment and verify no deletion endpoint succeeds (RG35)
        String res = mockMvc.perform(post("/api/suivi/rapports/" + rapport.getId() + "/commentaires")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"contenu\":\"Permanent\"}")
                .with(SecurityMockMvcRequestPostProcessors.user(supervisor.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        long cid = objectMapper.readTree(res).get("id").asLong();

        int s1 = mockMvc.perform(delete("/api/suivi/rapports/" + rapport.getId() + "/commentaires/" + cid)
                .with(SecurityMockMvcRequestPostProcessors.user(supervisor.getEmail()).roles("ENSEIGNANT")))
                .andReturn().getResponse().getStatus();
        int s2 = mockMvc.perform(delete("/api/suivi/commentaires/" + cid)
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andReturn().getResponse().getStatus();
        assertTrue(s1 >= 400 && s2 >= 400, "No comment deletion endpoint must succeed (RG35)");
        assertTrue(commentaireRepository.existsById(cid));
    }

    @Test
    void closedAcademicYear_blocksSupervisorAndCompanyComments() throws Exception {
        mockMvc.perform(post("/api/coordinateur/annees/" + activeYear.getId() + "/cloturer")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/suivi/rapports/" + rapport.getId() + "/commentaires")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"contenu\":\"Après clôture\"}")
                .with(SecurityMockMvcRequestPostProcessors.user(supervisor.getEmail()).roles("ENSEIGNANT")))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/suivi/rapports/" + rapport.getId() + "/commentaires")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"contenu\":\"Après clôture entreprise\"}")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isBadRequest());

        // Historical read still works
        mockMvc.perform(get("/api/suivi/conventions/" + convention.getId() + "/rapports")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk());
    }

    private Coordinateur createCoord(String email, Filiere f, String pwd) {
        Coordinateur c = new Coordinateur();
        c.setEmail(email); c.setMotDePasseHash(pwd); c.setNom("Coord"); c.setPrenom("Test");
        c.setRole(Role.COORDINATEUR); c.setActif(true); c.setFiliere(f);
        return compteRepository.save(c);
    }

    private Enseignant createTeacher(String email, String nom, String prenom, String pwd) {
        Enseignant e = new Enseignant();
        e.setEmail(email); e.setMotDePasseHash(pwd); e.setNom(nom); e.setPrenom(prenom);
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
