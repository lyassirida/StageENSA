package com.ensa.stage;

import com.ensa.stage.model.AnneeUniversitaire;
import com.ensa.stage.model.Coordinateur;
import com.ensa.stage.model.Entreprise;
import com.ensa.stage.model.Etudiant;
import com.ensa.stage.model.Filiere;
import com.ensa.stage.model.enums.Role;
import com.ensa.stage.repository.AnneeUniversitaireRepository;
import com.ensa.stage.repository.CompteRepository;
import com.ensa.stage.repository.EtudiantRepository;
import com.ensa.stage.repository.FiliereRepository;
import com.ensa.stage.repository.HistoriqueValidationRepository;
import com.ensa.stage.repository.NotificationRepository;
import com.ensa.stage.security.JwtService;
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
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class StudentAccountValidationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CompteRepository compteRepository;
    @Autowired private EtudiantRepository etudiantRepository;
    @Autowired private FiliereRepository filiereRepository;
    @Autowired private AnneeUniversitaireRepository anneeRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private HistoriqueValidationRepository historiqueRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private String suffix;
    private String rawPassword;
    private Filiere iid;
    private Filiere gi;
    private AnneeUniversitaire activeYear;
    private Coordinateur iidCoord;
    private Coordinateur giCoord;

    @BeforeEach
    void setUp() {
        suffix = UUID.randomUUID().toString().substring(0, 8);
        rawPassword = "StrongPass-" + suffix + "!";
        String encoded = passwordEncoder.encode(rawPassword);

        iid = filiereRepository.findByCode("IID").orElseThrow();
        gi = filiereRepository.findByCode("GI").orElseThrow();
        activeYear = anneeRepository.findByActiveTrue().orElseThrow();

        iidCoord = createCoord("coord-iid-" + suffix + "@ensa.ma", iid, encoded);
        giCoord = createCoord("coord-gi-" + suffix + "@ensa.ma", gi, encoded);
    }

    @Test
    void registrationCreatesPendingStudentNotifiesCoordinatorAndBlocksLoginAndJwt() throws Exception {
        String email = "etu-pend-" + suffix + "@ensa.ma";
        String num = "EP-" + suffix;

        String regJson = mockMvc.perform(post("/api/auth/register/etudiant")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format(
                                "{\"email\":\"%s\",\"password\":\"%s\",\"nom\":\"Alami\",\"prenom\":\"Sara\",\"telephone\":\"0611223344\",\"numeroEtudiant\":\"%s\",\"filiereId\":%d,\"anneeEtude\":5}",
                                email, rawPassword, num, iid.getId())))
                .andExpect(status().isOk())
                .andExpect(cookie().doesNotExist("STAGEENSA_TOKEN"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertFalse(regJson.contains("motDePasseHash"));
        assertFalse(regJson.contains("cvPath"));
        assertFalse(regJson.contains("\"token\""));

        JsonNode regNode = objectMapper.readTree(regJson);
        long studentId = regNode.get("id").asLong();
        assertFalse(regNode.get("validee").asBoolean());
        assertEquals("EN_ATTENTE", regNode.get("statutValidation").asText());

        Etudiant saved = etudiantRepository.findById(studentId).orElseThrow();
        assertFalse(saved.isValidee());
        assertNull(saved.getMotifRefus());

        // Coordinator of student's filiere received a notification
        assertTrue(notificationRepository.findByDestinataireIdOrderByDateCreationDesc(iidCoord.getId()).stream()
                .anyMatch(n -> n.getTitre().contains("valider") && n.getMessage().contains(num)));

        // Pending student login is rejected with 403 and no cookie/token
        String loginErr = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"email\":\"%s\",\"password\":\"%s\",\"role\":\"ETUDIANT\"}", email, rawPassword)))
                .andExpect(status().isForbidden())
                .andExpect(cookie().doesNotExist("STAGEENSA_TOKEN"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(loginErr.toLowerCase().contains("attente"));
        assertFalse(loginErr.contains("token"));

        // Even a pre-issued JWT for the pending student is rejected on protected endpoints
        String token = jwtService.generateToken(email, Role.ETUDIANT.name(), studentId);
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/session").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void coordinatorFiliereIsolationRefusalMotifAndApprovalWorkflow() throws Exception {
        Etudiant student = createStudent("etu-wf-" + suffix + "@ensa.ma", "EWF-" + suffix, iid, activeYear, false, null);

        // Cross-filiere coordinator does not see the student in GET /api/coordinateur/etudiants
        String giList = mockMvc.perform(get("/api/coordinateur/etudiants")
                        .with(SecurityMockMvcRequestPostProcessors.user(giCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(giList.contains(student.getEmail()));

        // Cross-filiere coordinator cannot validate or refuse -> 403
        mockMvc.perform(post("/api/coordinateur/etudiants/" + student.getId() + "/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approuver\":true}")
                        .with(SecurityMockMvcRequestPostProcessors.user(giCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isForbidden());

        // Same-filiere coordinator sees the student without sensitive fields
        String iidList = mockMvc.perform(get("/api/coordinateur/etudiants")
                        .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(iidList.contains(student.getEmail()));
        assertFalse(iidList.contains("motDePasseHash"));
        assertFalse(iidList.contains("cvPath"));

        // Refusal with blank reason is rejected -> 400
        mockMvc.perform(post("/api/coordinateur/etudiants/" + student.getId() + "/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approuver\":false,\"motif\":\"   \"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isBadRequest());

        // Refusal with valid reason succeeds -> stores motifRefus, notifies student, logs history
        String motif = "Numéro étudiant non reconnu";
        String refuseJson = mockMvc.perform(post("/api/coordinateur/etudiants/" + student.getId() + "/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"approuver\":false,\"motif\":\"%s\"}", motif))
                        .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode refuseNode = objectMapper.readTree(refuseJson);
        assertFalse(refuseNode.get("validee").asBoolean());
        assertEquals("REFUSEE", refuseNode.get("statutValidation").asText());
        assertEquals(motif, refuseNode.get("motifRefus").asText());

        // Refused student login is rejected with 403 and includes motifRefus
        String refusedLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"email\":\"%s\",\"password\":\"%s\",\"role\":\"ETUDIANT\"}", student.getEmail(), rawPassword)))
                .andExpect(status().isForbidden())
                .andExpect(cookie().doesNotExist("STAGEENSA_TOKEN"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(refusedLogin.contains(motif));

        // Refused student JWT cannot access protected endpoints
        String refusedToken = jwtService.generateToken(student.getEmail(), Role.ETUDIANT.name(), student.getId());
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + refusedToken))
                .andExpect(status().isUnauthorized());

        // History entry is visible to IID coordinator, hidden from GI coordinator (RG6)
        String iidHistory = mockMvc.perform(get("/api/coordinateur/historique")
                        .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(iidHistory.contains(motif));

        String giHistory = mockMvc.perform(get("/api/coordinateur/historique")
                        .with(SecurityMockMvcRequestPostProcessors.user(giCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(giHistory.contains(motif));

        // Student notification contains refusal reason
        assertTrue(notificationRepository.findByDestinataireIdOrderByDateCreationDesc(student.getId()).stream()
                .anyMatch(n -> n.getTitre().contains("refusé") && n.getMessage().contains(motif)));

        // Coordinator later approves the student -> motif cleared, login succeeds
        mockMvc.perform(post("/api/coordinateur/etudiants/" + student.getId() + "/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approuver\":true}")
                        .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validee").value(true))
                .andExpect(jsonPath("$.statutValidation").value("VALIDEE"));

        String okLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"email\":\"%s\",\"password\":\"%s\",\"role\":\"ETUDIANT\"}", student.getEmail(), rawPassword)))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("STAGEENSA_TOKEN"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode loginNode = objectMapper.readTree(okLogin);
        assertTrue(loginNode.get("validee").asBoolean());
        String validToken = loginNode.get("token").asText();

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + validToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(student.getEmail()));

        assertTrue(historiqueRepository.findAllByOrderByDateActionDesc().stream()
                .anyMatch(h -> "ETUDIANT".equals(h.getEntiteType())
                        && student.getId().equals(h.getEntiteId())
                        && "VALIDEE".equals(h.getAction())));
    }

    @Test
    void existingCompanyValidationStillWorks() throws Exception {
        Entreprise ent = new Entreprise();
        ent.setEmail("ent-val-" + suffix + "@corp.ma");
        ent.setMotDePasseHash(passwordEncoder.encode(rawPassword));
        ent.setNom("Corp " + suffix);
        ent.setPrenom("");
        ent.setRole(Role.ENTREPRISE);
        ent.setActif(true);
        ent.setRaisonSociale("Corp " + suffix);
        ent.setSecteur("IT");
        ent.setVille("Khouribga");
        ent.setResponsable("RH");
        ent.setValidee(false);
        ent = compteRepository.save(ent);

        mockMvc.perform(post("/api/coordinateur/entreprises/" + ent.getId() + "/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"approuver\":true}")
                        .with(SecurityMockMvcRequestPostProcessors.user(iidCoord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validee").value(true));
    }

    private Coordinateur createCoord(String email, Filiere f, String encodedPwd) {
        Coordinateur c = new Coordinateur();
        c.setEmail(email);
        c.setMotDePasseHash(encodedPwd);
        c.setNom("Coord");
        c.setPrenom("Test");
        c.setRole(Role.COORDINATEUR);
        c.setActif(true);
        c.setFiliere(f);
        return compteRepository.save(c);
    }

    private Etudiant createStudent(String email, String num, Filiere f, AnneeUniversitaire a, boolean validee, String motif) {
        Etudiant e = new Etudiant();
        e.setEmail(email);
        e.setMotDePasseHash(passwordEncoder.encode(rawPassword));
        e.setNom("Benali");
        e.setPrenom("Youssef");
        e.setRole(Role.ETUDIANT);
        e.setActif(true);
        e.setNumeroEtudiant(num);
        e.setFiliere(f);
        e.setAnneeUniversitaire(a);
        e.setAnneeEtude(5);
        e.setValidee(validee);
        e.setMotifRefus(motif);
        return compteRepository.save(e);
    }
}
