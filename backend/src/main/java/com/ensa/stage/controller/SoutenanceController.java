package com.ensa.stage.controller;

import com.ensa.stage.model.Compte;
import com.ensa.stage.model.DemandeModificationNote;
import com.ensa.stage.model.Soutenance;
import com.ensa.stage.repository.AnneeUniversitaireRepository;
import com.ensa.stage.repository.DemandeModificationNoteRepository;
import com.ensa.stage.repository.SoutenanceRepository;
import com.ensa.stage.service.PdfGeneratorService;
import com.ensa.stage.service.SoutenanceService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@RestController
@RequestMapping("/api/soutenances")
@RequiredArgsConstructor
public class SoutenanceController {

    private final SoutenanceService soutenanceService;
    private final SoutenanceRepository soutenanceRepository;
    private final AnneeUniversitaireRepository anneeRepository;
    private final com.ensa.stage.service.AnneeUniversitaireService anneeService;
    private final DemandeModificationNoteRepository demandeModifRepository;
    private final PdfGeneratorService pdfGeneratorService;
    private final CurrentUserHelper currentUserHelper;
    private final com.ensa.stage.service.AuthorizationService authorizationService;

    @GetMapping
    @PreAuthorize("hasRole('COORDINATEUR')")
    public ResponseEntity<List<Soutenance>> listAll(Authentication auth, @RequestParam(required = false) Long anneeId) {
        Long targetAnneeId = anneeService.resolveYearForRead(anneeId).getId();
        Compte user = currentUserHelper.getCompte(auth);
        if (user instanceof com.ensa.stage.model.Coordinateur coord) {
            return ResponseEntity.ok(soutenanceRepository
                    .findByConventionEtudiantFiliereIdAndConventionAnneeUniversitaireId(coord.getFiliere().getId(), targetAnneeId));
        }
        return ResponseEntity.ok(soutenanceRepository.findByConventionAnneeUniversitaireId(targetAnneeId));
    }

    @GetMapping("/enseignant")
    @PreAuthorize("hasRole('ENSEIGNANT')")
    public ResponseEntity<List<Soutenance>> mesJury(Authentication auth) {
        Compte c = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(soutenanceRepository.findByJuryEnseignantId(c.getId()));
    }

    @GetMapping("/convention/{conventionId}")
    public ResponseEntity<?> byConvention(@PathVariable Long conventionId, Authentication auth) {
        Compte user = currentUserHelper.getCompte(auth);
        authorizationService.getAuthorizedConventionForSoutenanceRead(conventionId, user);
        return ResponseEntity.ok(soutenanceRepository.findByConventionId(conventionId).orElse(null));
    }

    @PostMapping
    @PreAuthorize("hasRole('COORDINATEUR')")
    public ResponseEntity<Soutenance> planifier(@RequestBody PlanifierRequest req, Authentication auth) {
        Compte coord = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(soutenanceService.planifier(
                req.getConventionId(), req.getSalleId(), req.getDateSoutenance(),
                req.getHeureDebut(), req.getPresidentId(), req.getExaminateurId(), coord));
    }

    @PostMapping("/{id}/note")
    @PreAuthorize("hasRole('ENSEIGNANT')")
    public ResponseEntity<Soutenance> saisirNote(@PathVariable Long id, Authentication auth, @RequestBody NoteRequest req) {
        Compte c = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(soutenanceService.saisirNote(id, c.getId(), req.getNote()));
    }

    @PostMapping("/{id}/valider-pv")
    @PreAuthorize("hasRole('COORDINATEUR')")
    public ResponseEntity<Soutenance> validerPv(@PathVariable Long id, Authentication auth) {
        Compte coord = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(soutenanceService.validerPv(id, coord));
    }

    @GetMapping("/{id}/pv-pdf")
    public ResponseEntity<byte[]> downloadPv(@PathVariable Long id, Authentication auth) {
        Compte user = currentUserHelper.getCompte(auth);
        Soutenance s = authorizationService.getAuthorizedSoutenanceForPv(id, user);
        byte[] bytes = pdfGeneratorService.genererProcesVerbalBytes(s);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=PV_Soutenance_" + id + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(bytes);
    }

    @PostMapping("/{id}/demande-modification")
    @PreAuthorize("hasRole('ENSEIGNANT')")
    public ResponseEntity<DemandeModificationNote> demanderModif(@PathVariable Long id, Authentication auth, @RequestBody DemandeModifRequest req) {
        Compte c = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(soutenanceService.demanderModification(id, c.getId(), req.getMotif(), req.getNouvelleNote()));
    }

    @GetMapping("/mes-demandes-modification")
    @PreAuthorize("hasRole('ENSEIGNANT')")
    public ResponseEntity<List<DemandeModificationNote>> mesDemandes(Authentication auth) {
        Compte c = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(demandeModifRepository.findByDemandeurIdOrderByDateDemandeDesc(c.getId()));
    }

    @GetMapping("/demandes-modification")
    @PreAuthorize("hasRole('COORDINATEUR')")
    public ResponseEntity<List<DemandeModificationNote>> listDemandes(Authentication auth) {
        Compte user = currentUserHelper.getCompte(auth);
        if (!(user instanceof com.ensa.stage.model.Coordinateur coord)) {
            throw new org.springframework.security.access.AccessDeniedException("Accès refusé pour ce rôle ou cette ressource (RG6).");
        }
        return ResponseEntity.ok(demandeModifRepository
                .findBySoutenanceConventionEtudiantFiliereIdOrderByDateDemandeDesc(coord.getFiliere().getId()));
    }

    @PostMapping("/demandes-modification/{demandeId}/traiter")
    @PreAuthorize("hasRole('COORDINATEUR')")
    public ResponseEntity<DemandeModificationNote> traiterDemande(@PathVariable Long demandeId,
                                                                  @RequestParam boolean approuver,
                                                                  Authentication auth) {
        Compte coord = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(soutenanceService.traiterDemandeModification(demandeId, approuver, coord));
    }

    @Data
    public static class PlanifierRequest {
        private Long conventionId;
        private Long salleId;
        private LocalDate dateSoutenance;
        private LocalTime heureDebut;
        private Long presidentId;
        private Long examinateurId;
    }

    @Data
    public static class NoteRequest {
        private Double note;
    }

    @Data
    public static class DemandeModifRequest {
        private String motif;
        private Double nouvelleNote;
    }
}
