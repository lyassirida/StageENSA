package com.ensa.stage.controller;

import com.ensa.stage.model.*;
import com.ensa.stage.repository.*;
import com.ensa.stage.service.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/coordinateur")
@PreAuthorize("hasRole('COORDINATEUR')")
@RequiredArgsConstructor
public class CoordinateurController {

    private final DashboardService dashboardService;
    private final AuthService authService;
    private final EntrepriseRepository entrepriseRepository;
    private final EnseignantRepository enseignantRepository;
    private final CompteRepository compteRepository;
    private final ParametreService parametreService;
    private final HistoriqueService historiqueService;
    private final ExportService exportService;
    private final EtudiantRepository etudiantRepository;
    private final ConventionRepository conventionRepository;
    private final SoutenanceRepository soutenanceRepository;
    private final AnneeUniversitaireRepository anneeRepository;
    private final AnneeUniversitaireService anneeService;
    private final OffreStageRepository offreRepository;
    private final CurrentUserHelper currentUserHelper;

    @GetMapping("/dashboard")
    public ResponseEntity<Map<String, Object>> dashboard(@RequestParam(required = false) Long anneeId, Authentication auth) {
        Long filiereId = getCoordinatorFiliereId(auth);
        return ResponseEntity.ok(dashboardService.getCoordinateurDashboard(anneeId, filiereId));
    }

    @GetMapping("/entreprises")
    public ResponseEntity<List<EntrepriseCoordView>> allEntreprises(Authentication auth) {
        Long filiereId = getCoordinatorFiliereId(auth);
        java.util.Set<Long> allowedIds = new java.util.HashSet<>();
        allowedIds.addAll(offreRepository.findEntrepriseIdsByFiliereId(filiereId));
        allowedIds.addAll(conventionRepository.findEntrepriseIdsByFiliereId(filiereId));

        List<EntrepriseCoordView> filtered = entrepriseRepository.findAll().stream()
                .filter(e -> !e.isValidee() || allowedIds.contains(e.getId()))
                .map(this::toEntrepriseCoordView)
                .toList();
        return ResponseEntity.ok(filtered);
    }

    @PostMapping("/entreprises/{id}/validation")
    public ResponseEntity<EntrepriseCoordView> validerEntreprise(@PathVariable Long id, Authentication auth,
                                                      @RequestBody OffreController.ValidationRequest req) {
        Compte coord = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(toEntrepriseCoordView(
                authService.validerEntreprise(id, req.isApprouver(), req.getMotif(), coord)));
    }

    @GetMapping("/etudiants")
    public ResponseEntity<List<EtudiantCoordView>> allEtudiants(Authentication auth) {
        Long filiereId = getCoordinatorFiliereId(auth);
        List<EtudiantCoordView> list = etudiantRepository.findByFiliereId(filiereId).stream()
                .map(this::toEtudiantCoordView)
                .toList();
        return ResponseEntity.ok(list);
    }

    @PostMapping("/etudiants/{id}/validation")
    public ResponseEntity<EtudiantCoordView> validerEtudiant(@PathVariable Long id, Authentication auth,
                                                             @RequestBody OffreController.ValidationRequest req) {
        Compte coord = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(toEtudiantCoordView(
                authService.validerEtudiant(id, req.isApprouver(), req.getMotif(), coord)));
    }

    @GetMapping("/enseignants")
    public ResponseEntity<List<EnseignantView>> allEnseignants() {
        return ResponseEntity.ok(enseignantRepository.findAll().stream().map(this::toEnseignantView).toList());
    }

    @PostMapping("/enseignants")
    public ResponseEntity<EnseignantView> createEnseignant(@Valid @RequestBody CreateEnseignantRequest req) {
        return ResponseEntity.ok(toEnseignantView(authService.createEnseignant(
                req.getEmail(), req.getPassword(), req.getNom(), req.getPrenom(),
                req.getTelephone(), req.getDepartement(), req.getSpecialite())));
    }

    @GetMapping("/comptes")
    public ResponseEntity<List<CompteSummaryView>> allComptes(Authentication auth) {
        Compte actor = currentUserHelper.getCompte(auth);
        Long filiereId = (actor instanceof Coordinateur coord) ? coord.getFiliere().getId() : null;
        List<CompteSummaryView> filtered = compteRepository.findAll().stream()
                .filter(c -> c.getRole() != com.ensa.stage.model.enums.Role.COORDINATEUR)
                .filter(c -> !(c instanceof Etudiant etu) || filiereId == null || etu.getFiliere().getId().equals(filiereId))
                .map(this::toCompteSummaryView)
                .toList();
        return ResponseEntity.ok(filtered);
    }

    @PatchMapping("/comptes/{id}/actif")
    public ResponseEntity<CompteSummaryView> toggleActif(@PathVariable Long id, @RequestParam boolean actif, Authentication auth) {
        Compte actor = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(toCompteSummaryView(authService.toggleActif(id, actif, actor)));
    }

    @GetMapping("/parametres")
    public ResponseEntity<List<ParametreConfig>> getParametres() {
        return ResponseEntity.ok(parametreService.findAll());
    }

    @PutMapping("/parametres/{cle}")
    public ResponseEntity<ParametreConfig> updateParametre(
            @PathVariable String cle,
            @RequestBody(required = false) Map<String, String> body) {
        String valeur = body != null ? body.get("valeur") : null;
        return ResponseEntity.ok(parametreService.update(cle, valeur));
    }

    @GetMapping("/historique")
    public ResponseEntity<List<HistoriqueView>> getHistorique(Authentication auth) {
        Long filiereId = getCoordinatorFiliereId(auth);
        return ResponseEntity.ok(historiqueService.findByFiliere(filiereId).stream()
                .map(this::toHistoriqueView)
                .toList());
    }

    @GetMapping("/exports/etudiants-sans-stage.csv")
    public ResponseEntity<byte[]> exportEtudiantsSansStage(Authentication auth, @RequestParam(required = false) Long anneeId) {
        Long filiereId = getCoordinatorFiliereId(auth);
        Long targetAnneeId = anneeService.resolveYearForRead(anneeId).getId();
        byte[] csv = exportService.exportEtudiantsSansStageCsv(etudiantRepository.findEtudiantsSansStage(filiereId, targetAnneeId));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=etudiants_sans_stage.csv")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }

    @GetMapping("/exports/conventions.xlsx")
    public ResponseEntity<byte[]> exportConventions(Authentication auth, @RequestParam(required = false) Long anneeId) {
        Long filiereId = getCoordinatorFiliereId(auth);
        Long targetAnneeId = anneeService.resolveYearForRead(anneeId).getId();
        byte[] xlsx = exportService.exportConventionsExcel(
                conventionRepository.findByEtudiantFiliereIdAndAnneeUniversitaireId(filiereId, targetAnneeId));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=conventions.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(xlsx);
    }

    @GetMapping("/exports/soutenances.xlsx")
    public ResponseEntity<byte[]> exportSoutenances(Authentication auth, @RequestParam(required = false) Long anneeId) {
        Long filiereId = getCoordinatorFiliereId(auth);
        Long targetAnneeId = anneeService.resolveYearForRead(anneeId).getId();
        byte[] xlsx = exportService.exportSoutenancesExcel(
                soutenanceRepository.findByConventionEtudiantFiliereIdAndConventionAnneeUniversitaireId(filiereId, targetAnneeId));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=soutenances.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(xlsx);
    }

    private Long getCoordinatorFiliereId(Authentication auth) {
        Compte c = currentUserHelper.getCompte(auth);
        if (!(c instanceof Coordinateur coord)) {
            throw new org.springframework.security.access.AccessDeniedException("Accès réservé aux coordinateurs (RG6).");
        }
        return coord.getFiliere().getId();
    }

    @PostMapping("/annees/{id}/cloturer")
    public ResponseEntity<AnneeUniversitaire> cloturerAnnee(@PathVariable Long id, Authentication auth) {
        AnneeUniversitaire a = anneeRepository.findById(id)
                .orElseThrow(() -> new com.ensa.stage.exception.ResourceNotFoundException("Année universitaire introuvable."));
        if (a.isCloturee()) {
            throw new com.ensa.stage.exception.BusinessException("Cette année universitaire est déjà clôturée (RG48).");
        }
        a.setCloturee(true);
        a.setActive(false);
        a.setDateCloture(LocalDateTime.now());
        AnneeUniversitaire saved = anneeRepository.save(a);
        historiqueService.enregistrer("ANNEE_UNIVERSITAIRE", id, "CLOTUREE", "Clôture et archivage en lecture seule (RG48)", currentUserHelper.getCompte(auth));
        return ResponseEntity.ok(saved);
    }

    private EntrepriseCoordView toEntrepriseCoordView(Entreprise e) {
        return new EntrepriseCoordView(
                e.getId(), e.getNom(), e.getRaisonSociale(), e.getEmail(), e.getTelephone(),
                e.getSecteur(), e.getVille(), e.getResponsable(), e.getAdresse(), e.getSiteWeb(),
                e.isValidee(), e.getMotifRefus(), e.isActif());
    }

    private EtudiantCoordView toEtudiantCoordView(Etudiant e) {
        String statutValidation = e.isValidee()
                ? "VALIDEE"
                : (e.getMotifRefus() != null && !e.getMotifRefus().isBlank() ? "REFUSEE" : "EN_ATTENTE");
        return new EtudiantCoordView(
                e.getId(), e.getNom(), e.getPrenom(), e.getEmail(), e.getTelephone(),
                e.getNumeroEtudiant(),
                e.getFiliere() != null ? e.getFiliere().getCode() : null,
                e.getAnneeEtude(),
                e.getAnneeUniversitaire() != null ? e.getAnneeUniversitaire().getLibelle() : null,
                e.isValidee(), statutValidation, e.getMotifRefus(), e.isActif());
    }

    private EnseignantView toEnseignantView(Enseignant e) {
        return new EnseignantView(
                e.getId(), e.getNom(), e.getPrenom(), e.getEmail(), e.getTelephone(),
                e.getDepartement(), e.getSpecialite(), e.isActif());
    }

    private CompteSummaryView toCompteSummaryView(Compte c) {
        return new CompteSummaryView(
                c.getId(), c.getNom(), c.getPrenom(), c.getEmail(),
                c.getRole() != null ? c.getRole().name() : null, c.isActif());
    }

    private HistoriqueView toHistoriqueView(HistoriqueValidation h) {
        ActeurSummaryView acteur = h.getActeur() != null
                ? new ActeurSummaryView(
                        h.getActeur().getId(), h.getActeur().getNom(), h.getActeur().getPrenom(),
                        h.getActeur().getRole() != null ? h.getActeur().getRole().name() : null)
                : null;
        return new HistoriqueView(
                h.getId(), h.getEntiteType(), h.getEntiteId(), h.getAction(), h.getMotif(),
                h.getDateAction(), acteur);
    }

    public record EntrepriseCoordView(
            Long id, String nom, String raisonSociale, String email, String telephone,
            String secteur, String ville, String responsable, String adresse, String siteWeb,
            boolean validee, String motifRefus, boolean actif) {}
    public record EtudiantCoordView(
            Long id, String nom, String prenom, String email, String telephone,
            String numeroEtudiant, String filiereCode, Integer anneeEtude, String anneeLibelle,
            boolean validee, String statutValidation, String motifRefus, boolean actif) {}
    public record EnseignantView(
            Long id, String nom, String prenom, String email, String telephone,
            String departement, String specialite, boolean actif) {}
    public record CompteSummaryView(
            Long id, String nom, String prenom, String email, String role, boolean actif) {}
    public record ActeurSummaryView(Long id, String nom, String prenom, String role) {}
    public record HistoriqueView(
            Long id, String entiteType, Long entiteId, String action, String motif,
            LocalDateTime dateAction, ActeurSummaryView acteur) {}

    @Data
    public static class CreateEnseignantRequest {
        @NotBlank @Email private String email;
        @NotBlank private String password;
        @NotBlank private String nom;
        @NotBlank private String prenom;
        private String telephone;
        private String departement;
        private String specialite;
    }
}
