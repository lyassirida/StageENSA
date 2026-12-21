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

import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase3DOfferEditingTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AnneeUniversitaireRepository anneeRepository;
    @Autowired private CompteRepository compteRepository;
    @Autowired private FiliereRepository filiereRepository;
    @Autowired private OffreStageRepository offreRepository;
    @Autowired private CandidatureRepository candidatureRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private AnneeUniversitaire activeYear;
    private Filiere iid;
    private Filiere gi;
    private Coordinateur iidCoord;
    private Entreprise ownerCompany;
    private Entreprise otherCompany;
    private Etudiant student;
    private Enseignant teacher;

    private OffreStage draftOffer;
    private OffreStage pendingOffer;
    private OffreStage refusedOffer;
    private OffreStage publishedOffer;
    private OffreStage closedOffer;

    @BeforeEach
    void setUp() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        String pwd = passwordEncoder.encode("Test1234!");

        activeYear = anneeRepository.findByActiveTrue().orElseThrow();
        iid = filiereRepository.findByCode("IID").orElseThrow();
        gi = filiereRepository.findByCode("GI").orElseThrow();

        iidCoord = createCoord("coord3d-" + s + "@ensa.ma", iid, pwd);
        ownerCompany = createCompany("ent1-" + s + "@corp.ma", "Alpha " + s, pwd);
        otherCompany = createCompany("ent2-" + s + "@corp.ma", "Beta " + s, pwd);
        student = createStudent("stu3d-" + s + "@ensa.ma", "N3D-" + s, iid, activeYear, pwd);
        teacher = createTeacher("ens3d-" + s + "@ensa.ma", pwd);

        draftOffer = saveOffer("Draft " + s, StatutOffre.BROUILLON, null);
        pendingOffer = saveOffer("Pending " + s, StatutOffre.EN_ATTENTE, null);
        refusedOffer = saveOffer("Refused " + s, StatutOffre.REFUSEE, "Description insuffisante");
        publishedOffer = saveOffer("Published " + s, StatutOffre.PUBLIEE, null);
        closedOffer = saveOffer("Closed " + s, StatutOffre.CLOTUREE, null);
    }

    @Test
    void owningCompany_canEditAndSubmitDraftOffer() throws Exception {
        LocalDate newLimit = LocalDate.now().plusDays(12);
        LocalDate newStart = LocalDate.now().plusDays(30);
        LocalDate newEnd = LocalDate.now().plusMonths(6);

        Map<String, Object> body = buildOfferBody(
                "Draft Updated", "Nouvelle description", "Complément initial",
                "PFE", 5, newLimit, newStart, newEnd, "Rabat", "Java, Spring", 2, List.of(iid.getId(), gi.getId()));

        mockMvc.perform(put("/api/offres/" + draftOffer.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titre").value("Draft Updated"))
                .andExpect(jsonPath("$.lieu").value("Rabat"))
                .andExpect(jsonPath("$.nombrePlaces").value(2))
                .andExpect(jsonPath("$.statut").value("BROUILLON"));

        OffreStage reloaded = offreRepository.findById(draftOffer.getId()).orElseThrow();
        assertEquals(2, reloaded.getFilieresConcernees().size());

        // Submit draft -> EN_ATTENTE & coordinator notified
        mockMvc.perform(post("/api/offres/" + draftOffer.getId() + "/soumettre")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("EN_ATTENTE"));

        assertFalse(notificationRepository.findByDestinataireIdOrderByDateCreationDesc(iidCoord.getId()).isEmpty());
    }

    @Test
    void refusedOffer_mustReturnToDraftBeforeResubmission_perRG9() throws Exception {
        // Direct submission of REFUSEE rejected -> 400 (RG9 requires correction back to BROUILLON first)
        mockMvc.perform(post("/api/offres/" + refusedOffer.getId() + "/soumettre")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isBadRequest());

        // Edit/correct REFUSEE -> BROUILLON and clears motifRefus
        Map<String, Object> body = buildOfferBody(
                "Refused Corrected", "Description détaillée corrigée", "",
                "PFE", 5, LocalDate.now().plusDays(12), LocalDate.now().plusDays(30),
                LocalDate.now().plusMonths(6), "Khouribga", "Python", 1, List.of(iid.getId()));

        mockMvc.perform(put("/api/offres/" + refusedOffer.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body))
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("BROUILLON"))
                .andExpect(jsonPath("$.motifRefus").isEmpty());

        // Resubmit corrected BROUILLON -> EN_ATTENTE
        mockMvc.perform(post("/api/offres/" + refusedOffer.getId() + "/soumettre")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("EN_ATTENTE"));
    }

    @Test
    void publishedOffer_allowsOnlyRg12FieldsAndRejectsEssentialChanges() throws Exception {
        LocalDate validNewLimit = publishedOffer.getDateDebut().minusDays(2);

        // Allowed: update descriptionComplementaire and dateLimite only
        mockMvc.perform(put("/api/offres/" + publishedOffer.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "descriptionComplementaire", "Précisions ajoutées après publication",
                        "dateLimite", validNewLimit.toString())))
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descriptionComplementaire").value("Précisions ajoutées après publication"))
                .andExpect(jsonPath("$.dateLimite").value(validNewLimit.toString()));

        // Allowed: sending unchanged essential fields alongside descriptionComplementaire
        Map<String, Object> unchangedBody = buildOfferBody(
                publishedOffer.getTitre(), publishedOffer.getDescription(), "Deuxième précision",
                publishedOffer.getType().name(), publishedOffer.getDureeMois(), validNewLimit,
                publishedOffer.getDateDebut(), publishedOffer.getDateFin(), publishedOffer.getLieu(),
                publishedOffer.getCompetencesDemandees(), publishedOffer.getNombrePlaces(), List.of(iid.getId()));
        mockMvc.perform(put("/api/offres/" + publishedOffer.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(unchangedBody))
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descriptionComplementaire").value("Deuxième précision"));

        // Rejected (RG12): changing type, duration, dates, titre, lieu, filieres
        List<Map<String, Object>> forbiddenChanges = List.of(
                Map.of("type", "STAGE_ETE"),
                Map.of("dureeMois", 6),
                Map.of("dateDebut", publishedOffer.getDateDebut().plusDays(5).toString()),
                Map.of("dateFin", publishedOffer.getDateFin().plusDays(5).toString()),
                Map.of("titre", "Nouveau titre interdit"),
                Map.of("description", "Nouvelle description interdite"),
                Map.of("lieu", "Marrakech"),
                Map.of("nombrePlaces", 5),
                Map.of("competencesDemandees", "Rust"),
                Map.of("filiereIds", List.of(gi.getId()))
        );
        for (Map<String, Object> bad : forbiddenChanges) {
            mockMvc.perform(put("/api/offres/" + publishedOffer.getId())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(bad))
                    .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                    .andExpect(status().isBadRequest());
        }

        // Rejected (RG10): dateLimite <= today or >= dateDebut
        mockMvc.perform(put("/api/offres/" + publishedOffer.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("dateLimite", LocalDate.now().toString())))
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/offres/" + publishedOffer.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("dateLimite", publishedOffer.getDateDebut().toString())))
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void pendingAndClosedOffers_rejectModificationsAndSubmissions() throws Exception {
        Map<String, Object> body = buildOfferBody(
                "Attempt Edit", "Desc", "", "PFE", 5,
                LocalDate.now().plusDays(10), LocalDate.now().plusDays(25), LocalDate.now().plusMonths(6),
                "Khouribga", "Java", 1, List.of(iid.getId()));

        for (OffreStage immutable : List.of(pendingOffer, closedOffer)) {
            mockMvc.perform(put("/api/offres/" + immutable.getId())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body))
                    .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(post("/api/offres/" + immutable.getId() + "/soumettre")
                    .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void invalidRequiredFieldsAndFilieres_andStaleDraftSubmission_areRejected() throws Exception {
        // Blank titre
        mockMvc.perform(put("/api/offres/" + draftOffer.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(buildOfferBody(
                        "  ", "Desc", "", "PFE", 5,
                        LocalDate.now().plusDays(10), LocalDate.now().plusDays(25), LocalDate.now().plusMonths(6),
                        "Khouribga", "Java", 1, List.of(iid.getId()))))
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isBadRequest());

        // nombrePlaces = 0
        mockMvc.perform(put("/api/offres/" + draftOffer.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(buildOfferBody(
                        "Valid Title", "Desc", "", "PFE", 5,
                        LocalDate.now().plusDays(10), LocalDate.now().plusDays(25), LocalDate.now().plusMonths(6),
                        "Khouribga", "Java", 0, List.of(iid.getId()))))
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isBadRequest());

        // Empty filiereIds
        mockMvc.perform(put("/api/offres/" + draftOffer.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(buildOfferBody(
                        "Valid Title", "Desc", "", "PFE", 5,
                        LocalDate.now().plusDays(10), LocalDate.now().plusDays(25), LocalDate.now().plusMonths(6),
                        "Khouribga", "Java", 1, List.of())))
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isBadRequest());

        // Non-existent filiereId
        mockMvc.perform(put("/api/offres/" + draftOffer.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(buildOfferBody(
                        "Valid Title", "Desc", "", "PFE", 5,
                        LocalDate.now().plusDays(10), LocalDate.now().plusDays(25), LocalDate.now().plusMonths(6),
                        "Khouribga", "Java", 1, List.of(999999L))))
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isBadRequest());

        // Stale draft (expired dateLimite) rejected on submission (RG10)
        draftOffer.setDateLimite(LocalDate.now().minusDays(1));
        offreRepository.save(draftOffer);
        mockMvc.perform(post("/api/offres/" + draftOffer.getId() + "/soumettre")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unauthorizedActorsAndClosedAcademicYear_cannotModifyOrSubmitOffers() throws Exception {
        Map<String, Object> body = buildOfferBody(
                "Hijack", "Desc", "", "PFE", 5,
                LocalDate.now().plusDays(10), LocalDate.now().plusDays(25), LocalDate.now().plusMonths(6),
                "Khouribga", "Java", 1, List.of(iid.getId()));
        String json = objectMapper.writeValueAsString(body);

        // Unauthenticated -> 401
        mockMvc.perform(put("/api/offres/" + draftOffer.getId())
                .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isUnauthorized());

        // Other company, student, teacher, coordinator -> 403
        for (Compte unauthorized : List.of(otherCompany, student, teacher, iidCoord)) {
            mockMvc.perform(put("/api/offres/" + draftOffer.getId())
                    .contentType(MediaType.APPLICATION_JSON).content(json)
                    .with(SecurityMockMvcRequestPostProcessors.user(unauthorized.getEmail()).roles(unauthorized.getRole().name())))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(post("/api/offres/" + draftOffer.getId() + "/soumettre")
                .with(SecurityMockMvcRequestPostProcessors.user(otherCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/offres/" + draftOffer.getId())
                .with(SecurityMockMvcRequestPostProcessors.user(otherCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isForbidden());

        // Close academic year -> owner cannot edit or submit (RG48)
        mockMvc.perform(post("/api/coordinateur/annees/" + activeYear.getId() + "/cloturer")
                .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/offres/" + draftOffer.getId())
                .contentType(MediaType.APPLICATION_JSON).content(json)
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/offres/" + draftOffer.getId() + "/soumettre")
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void publishedOfferModification_notifiesOnlyApplicantsOnceAndNotOtherStudents() throws Exception {
        String s = UUID.randomUUID().toString().substring(0, 8);
        String pwd = passwordEncoder.encode("Test1234!");

        // Same-filiere applicant for publishedOffer
        Etudiant applicantSameFiliere = createStudent("app1-" + s + "@ensa.ma", "A1-" + s, iid, activeYear, pwd);
        // Second applicant for publishedOffer
        Etudiant applicantTwo = createStudent("app2-" + s + "@ensa.ma", "A2-" + s, iid, activeYear, pwd);
        // Same-filiere non-applicant (student field already in IID and did not apply)
        // Also an applicant on a different offer (draftOffer) who did NOT apply to publishedOffer
        Etudiant applicantOtherOffer = createStudent("appOther-" + s + "@ensa.ma", "AO-" + s, iid, activeYear, pwd);
        // Non-applicant from another filiere (GI)
        Etudiant nonApplicantGi = createStudent("giNon-" + s + "@ensa.ma", "NG-" + s, gi, activeYear, pwd);

        candidatureRepository.save(Candidature.builder()
                .etudiant(applicantSameFiliere).offre(publishedOffer).statut(StatutCandidature.SOUMISE).build());
        candidatureRepository.save(Candidature.builder()
                .etudiant(applicantTwo).offre(publishedOffer).statut(StatutCandidature.EN_EXAMEN).build());
        candidatureRepository.save(Candidature.builder()
                .etudiant(applicantOtherOffer).offre(draftOffer).statut(StatutCandidature.SOUMISE).build());

        LocalDate newLimit = publishedOffer.getDateDebut().minusDays(3);
        mockMvc.perform(put("/api/offres/" + publishedOffer.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "descriptionComplementaire", "Ajout d'un détail technique",
                        "dateLimite", newLimit.toString())))
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk());

        // Each applicant received exactly 1 notification
        List<Notification> app1Notifs = notificationRepository.findByDestinataireIdOrderByDateCreationDesc(applicantSameFiliere.getId());
        List<Notification> app2Notifs = notificationRepository.findByDestinataireIdOrderByDateCreationDesc(applicantTwo.getId());
        assertEquals(1, app1Notifs.size());
        assertEquals(1, app2Notifs.size());
        assertEquals("Offre modifiée", app1Notifs.get(0).getTitre());
        assertTrue(app1Notifs.get(0).getMessage().contains(publishedOffer.getTitre()));

        // Same-filiere non-applicant, applicant on another offer, and GI non-applicant received 0 notifications
        assertEquals(0, notificationRepository.findByDestinataireIdOrderByDateCreationDesc(student.getId()).size());
        assertEquals(0, notificationRepository.findByDestinataireIdOrderByDateCreationDesc(applicantOtherOffer.getId()).size());
        assertEquals(0, notificationRepository.findByDestinataireIdOrderByDateCreationDesc(nonApplicantGi.getId()).size());

        // Re-sending identical values (no actual change) creates no duplicate notification
        mockMvc.perform(put("/api/offres/" + publishedOffer.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "descriptionComplementaire", "Ajout d'un détail technique",
                        "dateLimite", newLimit.toString())))
                .with(SecurityMockMvcRequestPostProcessors.user(ownerCompany.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isOk());
        assertEquals(1, notificationRepository.findByDestinataireIdOrderByDateCreationDesc(applicantSameFiliere.getId()).size());
        assertEquals(1, notificationRepository.findByDestinataireIdOrderByDateCreationDesc(applicantTwo.getId()).size());
    }

    private Map<String, Object> buildOfferBody(
            String titre, String description, String descComp, String type, int duree,
            LocalDate dateLimite, LocalDate dateDebut, LocalDate dateFin,
            String lieu, String comp, int places, List<Long> filiereIds) {
        Map<String, Object> m = new HashMap<>();
        m.put("titre", titre);
        m.put("description", description);
        m.put("descriptionComplementaire", descComp);
        m.put("type", type);
        m.put("dureeMois", duree);
        m.put("dateLimite", dateLimite.toString());
        m.put("dateDebut", dateDebut.toString());
        m.put("dateFin", dateFin.toString());
        m.put("lieu", lieu);
        m.put("competencesDemandees", comp);
        m.put("nombrePlaces", places);
        m.put("filiereIds", filiereIds);
        return m;
    }

    private OffreStage saveOffer(String titre, StatutOffre statut, String motifRefus) {
        return offreRepository.save(OffreStage.builder()
                .titre(titre).description("Description " + titre).type(TypeOffre.PFE).dureeMois(5)
                .dateDebut(LocalDate.now().plusDays(25)).dateFin(LocalDate.now().plusMonths(6))
                .lieu("Khouribga").competencesDemandees("Java").nombrePlaces(1)
                .dateLimite(LocalDate.now().plusDays(10)).statut(statut).motifRefus(motifRefus)
                .entreprise(ownerCompany).anneeUniversitaire(activeYear)
                .filieresConcernees(new HashSet<>(Set.of(iid))).build());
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
