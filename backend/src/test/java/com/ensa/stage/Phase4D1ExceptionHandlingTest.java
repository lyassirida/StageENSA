package com.ensa.stage;

import com.ensa.stage.exception.BusinessException;
import com.ensa.stage.exception.GlobalExceptionHandler;
import com.ensa.stage.exception.ResourceNotFoundException;
import com.ensa.stage.model.AnneeUniversitaire;
import com.ensa.stage.model.Coordinateur;
import com.ensa.stage.model.Etudiant;
import com.ensa.stage.model.Filiere;
import com.ensa.stage.model.enums.Role;
import com.ensa.stage.repository.AnneeUniversitaireRepository;
import com.ensa.stage.repository.CompteRepository;
import com.ensa.stage.repository.FiliereRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase4D1ExceptionHandlingTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private GlobalExceptionHandler globalExceptionHandler;
    @Autowired private CompteRepository compteRepository;
    @Autowired private FiliereRepository filiereRepository;
    @Autowired private AnneeUniversitaireRepository anneeRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Value("${spring.servlet.multipart.max-file-size}")
    private String configuredMaxFileSize;

    private Etudiant student;
    private Coordinateur coord;
    private MockMvc adviceMvc;

    @BeforeEach
    void setUp() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        String pwd = passwordEncoder.encode("Test1234!");
        Filiere iid = filiereRepository.findByCode("IID").orElseThrow();
        AnneeUniversitaire annee = anneeRepository.findByActiveTrue().orElseThrow();

        student = new Etudiant();
        student.setEmail("p4d1-etu-" + s + "@ensa.ma"); student.setMotDePasseHash(pwd);
        student.setNom("Etu"); student.setPrenom("Test"); student.setRole(Role.ETUDIANT);
        student.setActif(true); student.setNumeroEtudiant("P4D1-" + s);
        student.setFiliere(iid); student.setAnneeUniversitaire(annee); student.setAnneeEtude(5);
        student = compteRepository.save(student);

        coord = new Coordinateur();
        coord.setEmail("p4d1-coord-" + s + "@ensa.ma"); coord.setMotDePasseHash(pwd);
        coord.setNom("Coord"); coord.setPrenom("Test"); coord.setRole(Role.COORDINATEUR);
        coord.setActif(true); coord.setFiliere(iid);
        coord = compteRepository.save(coord);

        adviceMvc = MockMvcBuilders.standaloneSetup(new FailingTestController())
                .setControllerAdvice(globalExceptionHandler)
                .build();
    }

    @Test
    void unmappedRouteAndWrongMethod_return404And405WithoutInternalDetails() throws Exception {
        String notFoundBody = mockMvc.perform(get("/api/route-inexistante-4d1")
                .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(notFoundBody.contains("NoResourceFoundException"));
        assertFalse(notFoundBody.contains("static resource"));

        String methodBody = mockMvc.perform(get("/api/auth/login"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(methodBody.contains("HttpRequestMethodNotSupportedException"));
    }

    @Test
    void malformedJsonMissingParamAndTypeMismatch_return400WithoutInternals() throws Exception {
        String jsonErr = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{invalid-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertNoInternalLeaks(jsonErr);

        String missingParamErr = mockMvc.perform(post("/api/candidatures/postuler")
                .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertNoInternalLeaks(missingParamErr);

        String typeErr = mockMvc.perform(get("/api/conventions/not-a-number/pdf")
                .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertNoInternalLeaks(typeErr);
    }

    @Test
    void uploadLimitDataIntegrityAndUnexpectedErrors_returnSafeStatusAndGenericMessages() throws Exception {
        String uploadErr = adviceMvc.perform(get("/test/max-upload"))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.status").value(413))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(uploadErr.contains(configuredMaxFileSize));
        assertNoInternalLeaks(uploadErr);

        String conflictErr = adviceMvc.perform(get("/test/integrity"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(conflictErr.contains("SQL"));
        assertFalse(conflictErr.contains("INSERT"));
        assertFalse(conflictErr.contains("comptes"));
        assertNoInternalLeaks(conflictErr);

        String serverErr = adviceMvc.perform(get("/test/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").value("Une erreur interne est survenue."))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(serverErr.contains("C:\\secret"));
        assertFalse(serverErr.contains("SQLException"));
        assertNoInternalLeaks(serverErr);
    }

    @Test
    void existingBusinessNotFound401And403Behavior_isPreserved() throws Exception {
        // 401 unauthenticated
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        // 403 unauthorized role
        mockMvc.perform(get("/api/offres/toutes")
                .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isForbidden());

        // 404 ResourceNotFoundException
        mockMvc.perform(get("/api/conventions/999999/pdf")
                .with(SecurityMockMvcRequestPostProcessors.user(student.getEmail()).roles("ETUDIANT")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        // 400 BusinessException (message preserved)
        mockMvc.perform(put("/api/coordinateur/parametres/MAX_CANDIDATURES_ACTIVES")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"valeur\":\"-5\"}")
                .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        adviceMvc.perform(get("/test/business"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Règle métier non respectée."));

        adviceMvc.perform(get("/test/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Élément introuvable."));
    }

    private void assertNoInternalLeaks(String body) {
        assertFalse(body.contains("Exception"));
        assertFalse(body.contains("com.ensa.stage"));
        assertFalse(body.contains("org.springframework"));
        assertFalse(body.contains("java.lang"));
        assertFalse(body.contains("uploads"));
        assertFalse(body.contains("\tat "));
    }

    @RestController
    static class FailingTestController {
        @GetMapping("/test/max-upload")
        public void maxUpload() {
            throw new MaxUploadSizeExceededException(20L * 1024 * 1024);
        }

        @GetMapping("/test/integrity")
        public void integrity() {
            throw new DataIntegrityViolationException("SQL [INSERT INTO comptes(email) VALUES ('x')] Duplicate entry");
        }

        @GetMapping("/test/unexpected")
        public void unexpected() {
            throw new RuntimeException("C:\\secret\\uploads\\doc.pdf caused java.sql.SQLException");
        }

        @GetMapping("/test/business")
        public void business() {
            throw new BusinessException("Règle métier non respectée.");
        }

        @GetMapping("/test/not-found")
        public void notFound() {
            throw new ResourceNotFoundException("Élément introuvable.");
        }
    }
}
