package com.ensa.stage;

import com.ensa.stage.exception.BusinessException;
import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.Role;
import com.ensa.stage.repository.AnneeUniversitaireRepository;
import com.ensa.stage.repository.CompteRepository;
import com.ensa.stage.repository.FiliereRepository;
import com.ensa.stage.repository.ParametreConfigRepository;
import com.ensa.stage.service.ParametreService;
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

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase4CRg46ValidationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ParametreConfigRepository paramRepository;
    @Autowired private ParametreService parametreService;
    @Autowired private CompteRepository compteRepository;
    @Autowired private FiliereRepository filiereRepository;
    @Autowired private AnneeUniversitaireRepository anneeRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Coordinateur coord;
    private Etudiant student;
    private Entreprise company;
    private Enseignant teacher;

    @BeforeEach
    void setUp() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        String pwd = passwordEncoder.encode("Test1234!");
        Filiere iid = filiereRepository.findByCode("IID").orElseThrow();
        AnneeUniversitaire annee = anneeRepository.findByActiveTrue().orElseThrow();

        coord = new Coordinateur();
        coord.setEmail("p4c-coord-" + s + "@ensa.ma"); coord.setMotDePasseHash(pwd);
        coord.setNom("Coord"); coord.setPrenom("Test"); coord.setRole(Role.COORDINATEUR);
        coord.setActif(true); coord.setFiliere(iid);
        coord = compteRepository.save(coord);

        student = new Etudiant();
        student.setEmail("p4c-etu-" + s + "@ensa.ma"); student.setMotDePasseHash(pwd);
        student.setNom("Etu"); student.setPrenom("Test"); student.setRole(Role.ETUDIANT);
        student.setActif(true); student.setNumeroEtudiant("P4C-" + s); student.setFiliere(iid);
        student.setAnneeUniversitaire(annee); student.setAnneeEtude(5);
        student = compteRepository.save(student);

        company = new Entreprise();
        company.setEmail("p4c-ent-" + s + "@corp.ma"); company.setMotDePasseHash(pwd);
        company.setNom("Corp " + s); company.setPrenom(""); company.setRole(Role.ENTREPRISE);
        company.setActif(true); company.setRaisonSociale("Corp " + s);
        company.setSecteur("IT"); company.setVille("Khouribga"); company.setResponsable("RH"); company.setValidee(true);
        company = compteRepository.save(company);

        teacher = new Enseignant();
        teacher.setEmail("p4c-ens-" + s + "@ensa.ma"); teacher.setMotDePasseHash(pwd);
        teacher.setNom("Prof"); teacher.setPrenom("Test"); teacher.setRole(Role.ENSEIGNANT);
        teacher.setActif(true);
        teacher = compteRepository.save(teacher);
    }

    @Test
    void validUpdates_trimAndPersistValuesAndAllowZeroForApprovedKeys() throws Exception {
        mockMvc.perform(put("/api/coordinateur/parametres/MAX_CANDIDATURES_ACTIVES")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"valeur\":\"  7  \"}")
                .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cle").value("MAX_CANDIDATURES_ACTIVES"))
                .andExpect(jsonPath("$.valeur").value("7"));
        assertEquals("7", paramRepository.findById("MAX_CANDIDATURES_ACTIVES").orElseThrow().getValeur());

        for (String zeroAllowedKey : List.of("ALERTE_CONVENTION_JOURS", "DELAI_APRES_FIN_RAPPORT_JOURS")) {
            mockMvc.perform(put("/api/coordinateur/parametres/" + zeroAllowedKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"valeur\":\"0\"}")
                    .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.valeur").value("0"));
            assertEquals("0", paramRepository.findById(zeroAllowedKey).orElseThrow().getValeur());
        }
    }

    @Test
    void negativeZeroDecimalAndInvalidInputs_areRejectedAndPreserveExistingValue() throws Exception {
        String key = "MAX_CANDIDATURES_ACTIVES";
        String original = paramRepository.findById(key).orElseThrow().getValeur();

        List<String> invalidPayloads = List.of(
                "{}",
                "{\"valeur\":null}",
                "{\"valeur\":\"\"}",
                "{\"valeur\":\"   \"}",
                "{\"valeur\":\"abc\"}",
                "{\"valeur\":\"15j\"}",
                "{\"valeur\":\"1.5\"}",
                "{\"valeur\":\"5,0\"}",
                "{\"valeur\":\"-3\"}",
                "{\"valeur\":\"0\"}",
                "{\"valeur\":\"99999999999999\"}",
                "{\"valeur\":\"" + "1".repeat(121) + "\"}"
        );

        for (String payload : invalidPayloads) {
            mockMvc.perform(put("/api/coordinateur/parametres/" + key)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(payload)
                    .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                    .andExpect(status().isBadRequest());
            assertEquals(original, paramRepository.findById(key).orElseThrow().getValeur(),
                    "Existing value must remain intact after rejected payload: " + payload);
        }

        // Empty HTTP body (no JSON) -> 400
        mockMvc.perform(put("/api/coordinateur/parametres/" + key)
                .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isBadRequest());

        // Zero is rejected for ALL strictly positive keys
        List<String> strictlyPositive = List.of(
                "DUREE_MIN_INITIATION", "DUREE_MAX_INITIATION",
                "DUREE_MIN_ETE", "DUREE_MAX_ETE",
                "DUREE_MIN_PFE", "DUREE_MAX_PFE",
                "MAX_CANDIDATURES_ACTIVES", "DELAI_CONFIRMATION_JOURS",
                "MAX_ENCADREMENTS_PAR_ENSEIGNANT", "FREQUENCE_RAPPORT_JOURS",
                "DUREE_SOUTENANCE_MINUTES"
        );
        for (String spKey : strictlyPositive) {
            String prev = paramRepository.findById(spKey).orElseThrow().getValeur();
            mockMvc.perform(put("/api/coordinateur/parametres/" + spKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"valeur\":\"0\"}")
                    .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                    .andExpect(status().isBadRequest());
            assertEquals(prev, paramRepository.findById(spKey).orElseThrow().getValeur());
        }

        // Negative is rejected for zero-allowed keys too
        for (String nnKey : List.of("ALERTE_CONVENTION_JOURS", "DELAI_APRES_FIN_RAPPORT_JOURS")) {
            String prev = paramRepository.findById(nnKey).orElseThrow().getValeur();
            mockMvc.perform(put("/api/coordinateur/parametres/" + nnKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"valeur\":\"-1\"}")
                    .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                    .andExpect(status().isBadRequest());
            assertEquals(prev, paramRepository.findById(nnKey).orElseThrow().getValeur());
        }
    }

    @Test
    void pfeWeights_areLockedPerRg41AndRejectInvalidOrModifiedValues() throws Exception {
        for (String weightKey : List.of("POIDS_JURY_PFE", "POIDS_TUTEUR_PFE")) {
            String original = paramRepository.findById(weightKey).orElseThrow().getValeur();
            for (String candidate : List.of("0.50", "0.70", "-0.40", "NaN", "Infinity", "-Infinity", "abc", "", "0.60")) {
                mockMvc.perform(put("/api/coordinateur/parametres/" + weightKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valeur\":\"" + candidate + "\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                        .andExpect(status().isBadRequest());
                assertEquals(original, paramRepository.findById(weightKey).orElseThrow().getValeur());
            }
        }
    }

    @Test
    void durationPairs_rejectInvertedRangesAndPreserveExistingValues() throws Exception {
        String[][] pairs = {
                {"DUREE_MIN_INITIATION", "DUREE_MAX_INITIATION"},
                {"DUREE_MIN_ETE", "DUREE_MAX_ETE"},
                {"DUREE_MIN_PFE", "DUREE_MAX_PFE"}
        };

        for (String[] pair : pairs) {
            String minKey = pair[0];
            String maxKey = pair[1];
            int minVal = Integer.parseInt(paramRepository.findById(minKey).orElseThrow().getValeur());
            int maxVal = Integer.parseInt(paramRepository.findById(maxKey).orElseThrow().getValeur());

            // MIN > MAX rejected
            mockMvc.perform(put("/api/coordinateur/parametres/" + minKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"valeur\":\"" + (maxVal + 1) + "\"}")
                    .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                    .andExpect(status().isBadRequest());
            assertEquals(String.valueOf(minVal), paramRepository.findById(minKey).orElseThrow().getValeur());

            // MAX < MIN rejected (when min > 1, test min - 1)
            if (minVal > 1) {
                mockMvc.perform(put("/api/coordinateur/parametres/" + maxKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"valeur\":\"" + (minVal - 1) + "\"}")
                        .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                        .andExpect(status().isBadRequest());
                assertEquals(String.valueOf(maxVal), paramRepository.findById(maxKey).orElseThrow().getValeur());
            }
        }
    }

    @Test
    void unknownKeyReturns404_andAuthIsEnforced() throws Exception {
        mockMvc.perform(put("/api/coordinateur/parametres/CLE_INCONNUE")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"valeur\":\"10\"}")
                .with(SecurityMockMvcRequestPostProcessors.user(coord.getEmail()).roles("COORDINATEUR")))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/coordinateur/parametres/MAX_CANDIDATURES_ACTIVES")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"valeur\":\"6\"}"))
                .andExpect(status().isUnauthorized());

        for (Compte denied : List.of(student, company, teacher)) {
            mockMvc.perform(put("/api/coordinateur/parametres/MAX_CANDIDATURES_ACTIVES")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"valeur\":\"6\"}")
                    .with(SecurityMockMvcRequestPostProcessors.user(denied.getEmail()).roles(denied.getRole().name())))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void storedCorruptValues_throwBusinessExceptionInsteadOfRawNumberFormatException() {
        paramRepository.save(new ParametreConfig("MAX_CANDIDATURES_ACTIVES", "  9  ", "test"));
        assertEquals(9, parametreService.getInt("MAX_CANDIDATURES_ACTIVES", 5));

        paramRepository.save(new ParametreConfig("MAX_CANDIDATURES_ACTIVES", "not-an-int", "test"));
        assertThrows(BusinessException.class, () -> parametreService.getInt("MAX_CANDIDATURES_ACTIVES", 5));

        paramRepository.save(new ParametreConfig("POIDS_JURY_PFE", "  0.60  ", "test"));
        assertEquals(0.60, parametreService.getDouble("POIDS_JURY_PFE", 0.60), 1e-9);

        paramRepository.save(new ParametreConfig("POIDS_JURY_PFE", "NaN", "test"));
        assertThrows(BusinessException.class, () -> parametreService.getDouble("POIDS_JURY_PFE", 0.60));

        paramRepository.save(new ParametreConfig("POIDS_JURY_PFE", "Infinity", "test"));
        assertThrows(BusinessException.class, () -> parametreService.getDouble("POIDS_JURY_PFE", 0.60));
    }
}
