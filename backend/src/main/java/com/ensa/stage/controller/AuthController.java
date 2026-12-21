package com.ensa.stage.controller;

import com.ensa.stage.exception.ResourceNotFoundException;
import com.ensa.stage.model.Compte;
import com.ensa.stage.model.Coordinateur;
import com.ensa.stage.model.Enseignant;
import com.ensa.stage.model.Entreprise;
import com.ensa.stage.model.Etudiant;
import com.ensa.stage.repository.CoordinateurRepository;
import com.ensa.stage.repository.EnseignantRepository;
import com.ensa.stage.repository.EntrepriseRepository;
import com.ensa.stage.repository.EtudiantRepository;
import com.ensa.stage.service.AuthService;
import com.ensa.stage.service.FileStorageService;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final CurrentUserHelper currentUserHelper;
    private final EtudiantRepository etudiantRepository;
    private final EntrepriseRepository entrepriseRepository;
    private final EnseignantRepository enseignantRepository;
    private final CoordinateurRepository coordinateurRepository;
    private final FileStorageService fileStorageService;

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@Valid @RequestBody LoginRequest req, HttpServletResponse response) {
        Map<String, Object> data = authService.login(req.getEmail(), req.getPassword(), req.getRole());
        ResponseCookie cookie = ResponseCookie.from("STAGEENSA_TOKEN", String.valueOf(data.get("token")))
                .httpOnly(true)
                .path("/")
                .maxAge(86400)
                .sameSite("Lax")
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        return ResponseEntity.ok(data);
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletResponse response) {
        ResponseCookie cookie = ResponseCookie.from("STAGEENSA_TOKEN", "")
                .httpOnly(true)
                .path("/")
                .maxAge(0)
                .sameSite("Lax")
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/session")
    public ResponseEntity<?> session(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) {
            return ResponseEntity.status(401).build();
        }
        Compte compte = currentUserHelper.getCompte(auth);
        Map<String, Object> res = new HashMap<>();
        res.put("id", compte.getId());
        res.put("email", compte.getEmail());
        res.put("nom", compte.getNom());
        res.put("prenom", compte.getPrenom());
        res.put("role", compte.getRole().name());
        if (compte instanceof com.ensa.stage.model.Entreprise ent) {
            res.put("validee", ent.isValidee());
            res.put("raisonSociale", ent.getRaisonSociale());
        } else if (compte instanceof Etudiant etu) {
            res.put("validee", etu.isValidee());
            res.put("filiereId", etu.getFiliere().getId());
            res.put("filiereCode", etu.getFiliere().getCode());
            res.put("anneeEtude", etu.getAnneeEtude());
        } else if (compte instanceof com.ensa.stage.model.Coordinateur coord) {
            res.put("filiereId", coord.getFiliere().getId());
            res.put("filiereCode", coord.getFiliere().getCode());
        }
        return ResponseEntity.ok(res);
    }

    @PostMapping("/register/etudiant")
    public ResponseEntity<RegisterEtudiantResponse> registerEtudiant(@Valid @RequestBody RegisterEtudiantRequest req) {
        Etudiant e = authService.registerEtudiant(
                req.getEmail(), req.getPassword(), req.getNom(), req.getPrenom(),
                req.getTelephone(), req.getNumeroEtudiant(), req.getFiliereId(), req.getAnneeEtude());
        return ResponseEntity.ok(new RegisterEtudiantResponse(
                e.getId(),
                e.getEmail(),
                e.getNom(),
                e.getPrenom(),
                e.getNumeroEtudiant(),
                e.getFiliere() != null ? e.getFiliere().getCode() : null,
                e.getAnneeEtude(),
                e.isValidee(),
                "EN_ATTENTE",
                "Inscription enregistrée. Votre compte est en attente de validation par le coordinateur de votre filière."
        ));
    }

    @PostMapping("/register/entreprise")
    public ResponseEntity<?> registerEntreprise(@Valid @RequestBody RegisterEntrepriseRequest req) {
        return ResponseEntity.ok(authService.registerEntreprise(
                req.getEmail(), req.getPassword(), req.getNom(), req.getPrenom(),
                req.getTelephone(), req.getRaisonSociale(), req.getSecteur(),
                req.getVille(), req.getResponsable(), req.getAdresse(), req.getSiteWeb()));
    }

    @GetMapping("/me")
    public ResponseEntity<ProfileView> me(Authentication auth) {
        return ResponseEntity.ok(toProfileView(currentUserHelper.getCompte(auth)));
    }

    @PutMapping("/profil/etudiant")
    @PreAuthorize("hasRole('ETUDIANT')")
    public ResponseEntity<ProfileView> updateProfilEtudiant(Authentication auth, @Valid @RequestBody UpdateProfilEtudiant req) {
        Compte c = currentUserHelper.getCompte(auth);
        Etudiant e = etudiantRepository.findById(c.getId()).orElseThrow(() -> new ResourceNotFoundException("Profil introuvable."));
        e.setCompetences(req.getCompetences());
        e.setLiensProfessionnels(req.getLiensProfessionnels());
        e.setTelephone(req.getTelephone());
        return ResponseEntity.ok(toProfileView(etudiantRepository.save(e)));
    }

    @PostMapping("/profil/etudiant/cv")
    @PreAuthorize("hasRole('ETUDIANT')")
    public ResponseEntity<ProfileView> uploadCv(Authentication auth, @RequestParam("file") MultipartFile file) {
        Compte c = currentUserHelper.getCompte(auth);
        Etudiant e = etudiantRepository.findById(c.getId()).orElseThrow(() -> new ResourceNotFoundException("Profil introuvable."));
        // Never delete the previous profile CV: existing Candidature records may still reference it.
        String uploadedPath = fileStorageService.storePdf(file, "cv");
        try {
            e.setCvPath(uploadedPath);
            return ResponseEntity.ok(toProfileView(etudiantRepository.save(e)));
        } catch (RuntimeException ex) {
            fileStorageService.deleteQuietly(uploadedPath);
            throw ex;
        }
    }

    @GetMapping("/profil/etudiant/cv/preview")
    @PreAuthorize("hasRole('ETUDIANT')")
    public ResponseEntity<byte[]> previewOwnCv(Authentication auth) {
        return serveOwnStudentCv(auth, true);
    }

    @GetMapping("/profil/etudiant/cv/download")
    @PreAuthorize("hasRole('ETUDIANT')")
    public ResponseEntity<byte[]> downloadOwnCv(Authentication auth) {
        return serveOwnStudentCv(auth, false);
    }

    @PutMapping("/profil/entreprise")
    @PreAuthorize("hasRole('ENTREPRISE')")
    public ResponseEntity<ProfileView> updateProfilEntreprise(Authentication auth, @Valid @RequestBody UpdateProfilEntreprise req) {
        Compte c = currentUserHelper.getCompte(auth);
        Entreprise ent = entrepriseRepository.findById(c.getId()).orElseThrow(() -> new ResourceNotFoundException("Profil introuvable."));
        ent.setTelephone(req.getTelephone());
        ent.setResponsable(req.getResponsable().trim());
        ent.setAdresse(req.getAdresse());
        ent.setSiteWeb(req.getSiteWeb());
        ent.setSecteur(req.getSecteur().trim());
        ent.setVille(req.getVille().trim());
        return ResponseEntity.ok(toProfileView(entrepriseRepository.save(ent)));
    }

    @PutMapping("/profil/enseignant")
    @PreAuthorize("hasRole('ENSEIGNANT')")
    public ResponseEntity<ProfileView> updateProfilEnseignant(Authentication auth, @Valid @RequestBody UpdateProfilEnseignant req) {
        Compte c = currentUserHelper.getCompte(auth);
        Enseignant ens = enseignantRepository.findById(c.getId()).orElseThrow(() -> new ResourceNotFoundException("Profil introuvable."));
        ens.setTelephone(req.getTelephone());
        ens.setDepartement(req.getDepartement());
        ens.setSpecialite(req.getSpecialite());
        return ResponseEntity.ok(toProfileView(enseignantRepository.save(ens)));
    }

    @PutMapping("/profil/coordinateur")
    @PreAuthorize("hasRole('COORDINATEUR')")
    public ResponseEntity<ProfileView> updateProfilCoordinateur(Authentication auth, @Valid @RequestBody UpdateProfilCoordinateur req) {
        Compte c = currentUserHelper.getCompte(auth);
        Coordinateur coord = coordinateurRepository.findById(c.getId()).orElseThrow(() -> new ResourceNotFoundException("Profil introuvable."));
        coord.setTelephone(req.getTelephone());
        return ResponseEntity.ok(toProfileView(coordinateurRepository.save(coord)));
    }

    private ResponseEntity<byte[]> serveOwnStudentCv(Authentication auth, boolean inline) {
        Compte c = currentUserHelper.getCompte(auth);
        Etudiant etu = etudiantRepository.findById(c.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Profil introuvable."));
        if (etu.getCvPath() == null || etu.getCvPath().isBlank()) {
            throw new ResourceNotFoundException("Aucun CV enregistré.");
        }
        byte[] bytes = fileStorageService.loadPdfBytes(etu.getCvPath());
        String safeNum = (etu.getNumeroEtudiant() != null ? etu.getNumeroEtudiant() : "etudiant")
                .replaceAll("[^a-zA-Z0-9_-]", "_");
        String disposition = (inline ? "inline" : "attachment") + "; filename=\"CV_" + safeNum + ".pdf\"";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.PRAGMA, "no-cache")
                .cacheControl(CacheControl.noStore().cachePrivate())
                .contentType(MediaType.APPLICATION_PDF)
                .body(bytes);
    }

    private ProfileView toProfileView(Compte compte) {
        if (compte instanceof Etudiant e) {
            boolean cvDisponible = e.getCvPath() != null && !e.getCvPath().isBlank();
            return new ProfileView(
                    e.getId(), e.getEmail(), e.getNom(), e.getPrenom(), e.getTelephone(), e.getRole().name(),
                    e.getNumeroEtudiant(),
                    e.getFiliere() != null ? e.getFiliere().getCode() : null,
                    e.getFiliere() != null ? e.getFiliere().getLibelle() : null,
                    e.getAnneeEtude(),
                    e.getAnneeUniversitaire() != null ? e.getAnneeUniversitaire().getLibelle() : null,
                    e.getCompetences(), e.getLiensProfessionnels(), cvDisponible,
                    null, null, null, null, null, null, null,
                    null, null
            );
        }
        if (compte instanceof Entreprise ent) {
            return new ProfileView(
                    ent.getId(), ent.getEmail(), ent.getNom(), null, ent.getTelephone(), ent.getRole().name(),
                    null, null, null, null, null, null, null, null,
                    ent.getRaisonSociale(), ent.getSecteur(), ent.getVille(),
                    ent.getResponsable(), ent.getAdresse(), ent.getSiteWeb(), ent.isValidee(),
                    null, null
            );
        }
        if (compte instanceof Enseignant ens) {
            return new ProfileView(
                    ens.getId(), ens.getEmail(), ens.getNom(), ens.getPrenom(), ens.getTelephone(), ens.getRole().name(),
                    null, null, null, null, null, null, null, null,
                    null, null, null, null, null, null, null,
                    ens.getDepartement(), ens.getSpecialite()
            );
        }
        if (compte instanceof Coordinateur coord) {
            return new ProfileView(
                    coord.getId(), coord.getEmail(), coord.getNom(), coord.getPrenom(), coord.getTelephone(), coord.getRole().name(),
                    null,
                    coord.getFiliere() != null ? coord.getFiliere().getCode() : null,
                    coord.getFiliere() != null ? coord.getFiliere().getLibelle() : null,
                    null, null, null, null, null,
                    null, null, null, null, null, null, null,
                    null, null
            );
        }
        return new ProfileView(
                compte.getId(), compte.getEmail(), compte.getNom(), compte.getPrenom(), compte.getTelephone(), compte.getRole().name(),
                null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null,
                null, null
        );
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ProfileView(
            Long id,
            String email,
            String nom,
            String prenom,
            String telephone,
            String role,
            String numeroEtudiant,
            String filiereCode,
            String filiereLibelle,
            Integer anneeEtude,
            String anneeLibelle,
            String competences,
            String liensProfessionnels,
            Boolean cvDisponible,
            String raisonSociale,
            String secteur,
            String ville,
            String responsable,
            String adresse,
            String siteWeb,
            Boolean validee,
            String departement,
            String specialite
    ) {}

    public record RegisterEtudiantResponse(
            Long id,
            String email,
            String nom,
            String prenom,
            String numeroEtudiant,
            String filiereCode,
            Integer anneeEtude,
            boolean validee,
            String statutValidation,
            String message
    ) {}

    @Data
    public static class LoginRequest {
        @NotBlank @Email private String email;
        @NotBlank private String password;
        private com.ensa.stage.model.enums.Role role;
    }

    @Data
    public static class RegisterEtudiantRequest {
        @NotBlank @Email private String email;
        @NotBlank private String password;
        @NotBlank private String nom;
        @NotBlank private String prenom;
        private String telephone;
        @NotBlank private String numeroEtudiant;
        @NotNull private Long filiereId;
        @NotNull private Integer anneeEtude;
    }

    @Data
    public static class RegisterEntrepriseRequest {
        @NotBlank @Email private String email;
        @NotBlank private String password;
        private String nom;
        private String prenom;
        private String telephone;
        @NotBlank private String raisonSociale;
        @NotBlank private String secteur;
        @NotBlank private String ville;
        @NotBlank private String responsable;
        private String adresse;
        private String siteWeb;
    }

    @Data
    public static class UpdateProfilEtudiant {
        @Size(max = 500) private String competences;
        @Size(max = 500) private String liensProfessionnels;
        @Size(max = 30) private String telephone;
    }

    @Data
    public static class UpdateProfilEntreprise {
        @Size(max = 30) private String telephone;
        @NotBlank @Size(max = 120) private String responsable;
        @Size(max = 250) private String adresse;
        @Size(max = 250) private String siteWeb;
        @NotBlank @Size(max = 100) private String secteur;
        @NotBlank @Size(max = 80) private String ville;
    }

    @Data
    public static class UpdateProfilEnseignant {
        @Size(max = 30) private String telephone;
        @Size(max = 120) private String departement;
        @Size(max = 150) private String specialite;
    }

    @Data
    public static class UpdateProfilCoordinateur {
        @Size(max = 30) private String telephone;
    }
}
