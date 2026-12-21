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
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase3HOfferCatalogueFilterTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AnneeUniversitaireRepository anneeRepository;
    @Autowired private CompteRepository compteRepository;
    @Autowired private FiliereRepository filiereRepository;
    @Autowired private OffreStageRepository offreRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Filiere iid;
    private Filiere gi;
    private AnneeUniversitaire annee;
    private Etudiant iidStudent;
    private Entreprise atlas;
    private Entreprise ocp;
    private OffreStage atlasPfeCasa;
    private OffreStage atlasEteRabat;
    private OffreStage atlasPfeCasa2;
    private OffreStage ocpPfeCasa;
    private OffreStage atlasDraft;
    private OffreStage atlasPending;
    private OffreStage atlasRefused;
    private OffreStage atlasClosed;
    private OffreStage atlasExpired;
    private OffreStage atlasOtherFiliere;
    private String pwd;
    private String s;

    @BeforeEach
    void setUp() {
        s = UUID.randomUUID().toString().substring(0, 6);
        pwd = passwordEncoder.encode("Pass3H123!");
        iid = filiereRepository.findByCode("IID").orElseThrow();
        gi = filiereRepository.findByCode("GI").orElseThrow();
        annee = anneeRepository.findByActiveTrue().orElseThrow();

        iidStudent = new Etudiant();
        iidStudent.setEmail("stu3h-" + s + "@ensa.ma");
        iidStudent.setMotDePasseHash(pwd);
        iidStudent.setNom("Etu");
        iidStudent.setPrenom("3H");
        iidStudent.setRole(Role.ETUDIANT);
        iidStudent.setActif(true);
        iidStudent.setNumeroEtudiant("N3H-" + s);
        iidStudent.setFiliere(iid);
        iidStudent.setAnneeEtude(5);
        iidStudent.setAnneeUniversitaire(annee);
        iidStudent = compteRepository.save(iidStudent);

        atlas = createCompany("atlas-" + s + "@corp.ma", "AtlasTech_" + s);
        ocp = createCompany("ocp-" + s + "@corp.ma", "OCPDigital_" + s);

        atlasPfeCasa = createOffer(atlas, iid, "Plateforme Spring " + s, "Backend microservices",
                TypeOffre.PFE, 5, "Casablanca", "Java, Spring", StatutOffre.PUBLIEE, LocalDate.now().plusDays(20));
        atlasPfeCasa2 = createOffer(atlas, iid, "Portail Analytics " + s, "Data platform",
                TypeOffre.PFE, 5, "Casablanca", "Python, SQL", StatutOffre.PUBLIEE, LocalDate.now().plusDays(25));
        atlasEteRabat = createOffer(atlas, iid, "App Mobile " + s, "Application React Native",
                TypeOffre.STAGE_ETE, 2, "Rabat", "React, TypeScript", StatutOffre.PUBLIEE, LocalDate.now().plusDays(20));
        ocpPfeCasa = createOffer(ocp, iid, "API Cloud " + s, "Backend Spring Cloud",
                TypeOffre.PFE, 5, "Casablanca", "Java, Spring", StatutOffre.PUBLIEE, LocalDate.now().plusDays(20));

        // Excluded offers belonging to AtlasTech
        atlasDraft = createOffer(atlas, iid, "Draft " + s, "D", TypeOffre.PFE, 5, "Casablanca", "Java", StatutOffre.BROUILLON, LocalDate.now().plusDays(20));
        atlasPending = createOffer(atlas, iid, "Pending " + s, "P", TypeOffre.PFE, 5, "Casablanca", "Java", StatutOffre.EN_ATTENTE, LocalDate.now().plusDays(20));
        atlasRefused = createOffer(atlas, iid, "Refused " + s, "R", TypeOffre.PFE, 5, "Casablanca", "Java", StatutOffre.REFUSEE, LocalDate.now().plusDays(20));
        atlasClosed = createOffer(atlas, iid, "Closed " + s, "C", TypeOffre.PFE, 5, "Casablanca", "Java", StatutOffre.CLOTUREE, LocalDate.now().plusDays(20));
        atlasExpired = createOffer(atlas, iid, "Expired " + s, "E", TypeOffre.PFE, 5, "Casablanca", "Java", StatutOffre.PUBLIEE, LocalDate.now().minusDays(1));
        atlasOtherFiliere = createOffer(atlas, gi, "GI Only " + s, "G", TypeOffre.PFE, 5, "Casablanca", "Java", StatutOffre.PUBLIEE, LocalDate.now().plusDays(20));
    }

    @Test
    void entrepriseFilter_supportsPartialCaseInsensitiveMatchingAndExcludesUnauthorizedOffers() throws Exception {
        String json = mockMvc.perform(get("/api/offres/catalogue")
                        .param("entreprise", "atlastech_" + s.toLowerCase())
                        .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[*].id", containsInAnyOrder(
                        atlasPfeCasa.getId().intValue(),
                        atlasPfeCasa2.getId().intValue(),
                        atlasEteRabat.getId().intValue())))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertFalse(json.contains(ocpPfeCasa.getTitre()));
        assertFalse(json.contains(atlasDraft.getTitre()));
        assertFalse(json.contains(atlasPending.getTitre()));
        assertFalse(json.contains(atlasRefused.getTitre()));
        assertFalse(json.contains(atlasClosed.getTitre()));
        assertFalse(json.contains(atlasExpired.getTitre()));
        assertFalse(json.contains(atlasOtherFiliere.getTitre()));

        // Partial match in uppercase
        mockMvc.perform(get("/api/offres/catalogue")
                        .param("entreprise", ("TECH_" + s).toUpperCase())
                        .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3));

        // Non-matching company returns empty page
        mockMvc.perform(get("/api/offres/catalogue")
                        .param("entreprise", "Inexistante_" + s)
                        .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    void entrepriseFilter_combinesWithAllOtherFiltersAndPagination() throws Exception {
        // Combine entreprise + type + ville + competence + q
        mockMvc.perform(get("/api/offres/catalogue")
                        .param("entreprise", "atlas")
                        .param("type", "PFE")
                        .param("ville", "casa")
                        .param("competence", "spring")
                        .param("q", "plateforme")
                        .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(atlasPfeCasa.getId()));

        // Pagination with size=2 across 3 matching AtlasTech offers
        String page0Json = mockMvc.perform(get("/api/offres/catalogue")
                        .param("entreprise", "atlastech_" + s)
                        .param("page", "0")
                        .param("size", "2")
                        .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        String page1Json = mockMvc.perform(get("/api/offres/catalogue")
                        .param("entreprise", "atlastech_" + s)
                        .param("page", "1")
                        .param("size", "2")
                        .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode p0 = objectMapper.readTree(page0Json).get("content");
        JsonNode p1 = objectMapper.readTree(page1Json).get("content");
        Set<Long> seen = new HashSet<>();
        p0.forEach(n -> seen.add(n.get("id").asLong()));
        p1.forEach(n -> seen.add(n.get("id").asLong()));
        assertEquals(3, seen.size());
    }

    @Test
    void catalogue_enforcesAuthAndTreatsWhitespaceFiltersAsUnfiltered() throws Exception {
        // Unauthenticated -> 401
        mockMvc.perform(get("/api/offres/catalogue").param("entreprise", "atlas"))
                .andExpect(status().isUnauthorized());

        // Non-student -> 403
        mockMvc.perform(get("/api/offres/catalogue").param("entreprise", "atlas")
                        .with(SecurityMockMvcRequestPostProcessors.user(atlas.getEmail()).roles("ENTREPRISE")))
                .andExpect(status().isForbidden());

        // Whitespace-only filters behave identically to unfiltered query
        String unfilteredJson = mockMvc.perform(get("/api/offres/catalogue")
                        .param("size", "100")
                        .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        int unfilteredTotal = objectMapper.readTree(unfilteredJson).get("totalElements").asInt();

        mockMvc.perform(get("/api/offres/catalogue")
                        .param("entreprise", "   ")
                        .param("ville", "  ")
                        .param("competence", "\t")
                        .param("q", "   ")
                        .param("size", "100")
                        .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(unfilteredTotal));

        // Trimmed match succeeds when surrounding whitespace is present
        mockMvc.perform(get("/api/offres/catalogue")
                        .param("entreprise", "  atlastech_" + s + "  ")
                        .with(SecurityMockMvcRequestPostProcessors.user(iidStudent.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3));
    }

    private Entreprise createCompany(String email, String rs) {
        Entreprise e = new Entreprise();
        e.setEmail(email); e.setMotDePasseHash(pwd); e.setNom(rs); e.setPrenom("");
        e.setRole(Role.ENTREPRISE); e.setActif(true); e.setValidee(true);
        e.setRaisonSociale(rs); e.setSecteur("IT"); e.setVille("Casablanca"); e.setResponsable("RH");
        return compteRepository.save(e);
    }

    private OffreStage createOffer(Entreprise ent, Filiere f, String titre, String desc, TypeOffre type,
                                   int duree, String lieu, String comp, StatutOffre statut, LocalDate dateLimite) {
        return offreRepository.save(OffreStage.builder()
                .titre(titre).description(desc).type(type).dureeMois(duree)
                .dateDebut(LocalDate.now().plusDays(40)).dateFin(LocalDate.now().plusDays(40).plusMonths(duree))
                .lieu(lieu).competencesDemandees(comp).nombrePlaces(2).dateLimite(dateLimite)
                .statut(statut).entreprise(ent).anneeUniversitaire(annee)
                .filieresConcernees(new HashSet<>(Set.of(f))).build());
    }
}
