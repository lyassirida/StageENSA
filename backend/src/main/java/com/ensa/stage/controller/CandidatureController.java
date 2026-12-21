package com.ensa.stage.controller;

import com.ensa.stage.exception.ResourceNotFoundException;
import com.ensa.stage.model.Candidature;
import com.ensa.stage.model.Compte;
import com.ensa.stage.model.Convention;
import com.ensa.stage.model.Entretien;
import com.ensa.stage.model.Etudiant;
import com.ensa.stage.model.OffreStage;
import com.ensa.stage.repository.CandidatureRepository;
import com.ensa.stage.service.AuthorizationService;
import com.ensa.stage.service.CandidatureService;
import com.ensa.stage.service.FileStorageService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/candidatures")
@RequiredArgsConstructor
public class CandidatureController {

    private final CandidatureService candidatureService;
    private final CandidatureRepository candidatureRepository;
    private final CurrentUserHelper currentUserHelper;
    private final FileStorageService fileStorageService;
    private final AuthorizationService authorizationService;

    @GetMapping("/etudiant")
    @PreAuthorize("hasRole('ETUDIANT')")
    public ResponseEntity<List<CandidatureEtudiantView>> mesCandidatures(Authentication auth) {
        Compte c = currentUserHelper.getCompte(auth);
        List<CandidatureEtudiantView> views = candidatureRepository
                .findByEtudiantIdOrderByDateCandidatureDesc(c.getId())
                .stream()
                .map(this::toEtudiantView)
                .toList();
        return ResponseEntity.ok(views);
    }

    @GetMapping("/entreprise")
    @PreAuthorize("hasRole('ENTREPRISE')")
    public ResponseEntity<List<CandidatureListItemView>> candidaturesEntreprise(Authentication auth) {
        Compte c = currentUserHelper.getCompte(auth);
        List<CandidatureListItemView> views = candidatureRepository
                .findByOffreEntrepriseIdOrderByDateCandidatureDesc(c.getId())
                .stream()
                .map(this::toListItemView)
                .toList();
        return ResponseEntity.ok(views);
    }

    @GetMapping("/{id}/details")
    @PreAuthorize("hasRole('ENTREPRISE')")
    public ResponseEntity<CandidatureDetailView> getCandidateDetails(@PathVariable Long id, Authentication auth) {
        Compte user = currentUserHelper.getCompte(auth);
        Candidature cand = authorizationService.getOwnedCandidatureForEntrepriseRead(id, user);
        return ResponseEntity.ok(toDetailView(cand));
    }

    @GetMapping("/{id}/cv")
    @PreAuthorize("hasRole('ENTREPRISE')")
    public ResponseEntity<byte[]> downloadCandidateCv(@PathVariable Long id, Authentication auth) {
        Compte user = currentUserHelper.getCompte(auth);
        Candidature cand = authorizationService.getOwnedCandidatureForEntrepriseRead(id, user);
        String cvPath = candidatureService.resolveEffectiveCvPath(cand);
        if (cvPath == null || cvPath.isBlank()) {
            throw new ResourceNotFoundException("Aucun CV disponible pour cette candidature.");
        }
        byte[] bytes = fileStorageService.loadPdfBytes(cvPath);
        String rawNum = cand.getEtudiant().getNumeroEtudiant();
        String safeNum = (rawNum != null && !rawNum.isBlank())
                ? rawNum.replaceAll("[^a-zA-Z0-9_-]", "_")
                : String.valueOf(cand.getId());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"CV_" + safeNum + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(bytes);
    }

    @PostMapping("/postuler")
    @PreAuthorize("hasRole('ETUDIANT')")
    public ResponseEntity<CandidatureEtudiantView> postuler(
            Authentication auth,
            @RequestParam Long offreId,
            @RequestParam(required = false) String lettreMotivation,
            @RequestParam(required = false) String message,
            @RequestParam(required = false) MultipartFile cv) {
        Compte c = currentUserHelper.getCompte(auth);
        boolean hasUploadedCv = cv != null && !cv.isEmpty();
        if (hasUploadedCv) {
            // Validate authorization, RG48, and business rules before writing to disk
            candidatureService.assertCanPostuler(c.getId(), offreId);
        }
        String uploadedCvPath = hasUploadedCv ? fileStorageService.storePdf(cv, "cv") : null;
        try {
            return ResponseEntity.ok(toEtudiantView(
                    candidatureService.postuler(c.getId(), offreId, uploadedCvPath, lettreMotivation, message)));
        } catch (RuntimeException ex) {
            if (uploadedCvPath != null) {
                fileStorageService.deleteQuietly(uploadedCvPath);
            }
            throw ex;
        }
    }

    @PostMapping("/{id}/examiner")
    @PreAuthorize("hasRole('ENTREPRISE')")
    public ResponseEntity<CandidatureDetailView> examiner(@PathVariable Long id, Authentication auth) {
        Compte c = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(toDetailView(candidatureService.examiner(id, c.getId())));
    }

    @PostMapping("/{id}/entretien")
    @PreAuthorize("hasRole('ENTREPRISE')")
    public ResponseEntity<CandidatureDetailView> planifierEntretien(@PathVariable Long id, Authentication auth, @RequestBody EntretienRequest req) {
        Compte c = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(toDetailView(candidatureService.planifierEntretien(id, c.getId(), req.getDateHeure(), req.getLieuOuLien(), req.getNotes())));
    }

    @PostMapping("/{id}/accepter")
    @PreAuthorize("hasRole('ENTREPRISE')")
    public ResponseEntity<CandidatureDetailView> accepter(@PathVariable Long id, Authentication auth) {
        Compte c = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(toDetailView(candidatureService.accepter(id, c.getId())));
    }

    @PostMapping("/{id}/refuser")
    @PreAuthorize("hasRole('ENTREPRISE')")
    public ResponseEntity<CandidatureDetailView> refuser(@PathVariable Long id, Authentication auth, @RequestBody MotifRequest req) {
        Compte c = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(toDetailView(candidatureService.refuser(id, c.getId(), req.getMotif())));
    }

    @PostMapping("/{id}/retirer")
    @PreAuthorize("hasRole('ETUDIANT')")
    public ResponseEntity<CandidatureEtudiantView> retirer(@PathVariable Long id, Authentication auth) {
        Compte c = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(toEtudiantView(candidatureService.retirer(id, c.getId())));
    }

    @PostMapping("/{id}/confirmer")
    @PreAuthorize("hasRole('ETUDIANT')")
    public ResponseEntity<ConventionController.ConventionView> confirmer(@PathVariable Long id, Authentication auth) {
        Compte c = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(ConventionController.toConventionView(candidatureService.confirmer(id, c.getId())));
    }

    private CandidatureEtudiantView toEtudiantView(Candidature c) {
        OffreStage o = c.getOffre();
        EntreprisePublicView entView = (o != null && o.getEntreprise() != null)
                ? new EntreprisePublicView(
                        o.getEntreprise().getRaisonSociale(),
                        o.getEntreprise().getSecteur(),
                        o.getEntreprise().getVille(),
                        o.getEntreprise().getSiteWeb())
                : null;
        OffreCardView offreView = o != null
                ? new OffreCardView(o.getId(), o.getTitre(), o.getType() != null ? o.getType().name() : null, entView)
                : null;
        EntretienView ent = c.getEntretien() != null
                ? new EntretienView(c.getEntretien().getDateHeure(), c.getEntretien().getLieuOuLien(), c.getEntretien().getNotes())
                : null;
        boolean cvDisponible = candidatureService.resolveEffectiveCvPath(c) != null;
        return new CandidatureEtudiantView(
                c.getId(),
                c.getStatut() != null ? c.getStatut().name() : null,
                c.getMotifRefus(),
                c.getDateCandidature(),
                c.getDateAcceptation(),
                c.getDateConfirmation(),
                cvDisponible,
                offreView,
                ent
        );
    }

    private CandidatureListItemView toListItemView(Candidature c) {
        Etudiant e = c.getEtudiant();
        OffreStage o = c.getOffre();
        FiliereSummary fil = new FiliereSummary(e.getFiliere().getId(), e.getFiliere().getCode(), e.getFiliere().getLibelle());
        EtudiantSummary etu = new EtudiantSummary(e.getId(), e.getNom(), e.getPrenom(), e.getEmail(), fil);
        OffreSummary off = new OffreSummary(o.getId(), o.getTitre(), o.getType().name());
        boolean cvDisponible = candidatureService.resolveEffectiveCvPath(c) != null;
        return new CandidatureListItemView(c.getId(), c.getStatut().name(), c.getDateCandidature(), cvDisponible, etu, off);
    }

    private CandidatureDetailView toDetailView(Candidature c) {
        Etudiant e = c.getEtudiant();
        OffreStage o = c.getOffre();
        Entretien ent = c.getEntretien();
        boolean cvDisponible = candidatureService.resolveEffectiveCvPath(c) != null;
        EtudiantDetailView etuView = new EtudiantDetailView(
                e.getId(), e.getNom(), e.getPrenom(), e.getEmail(), e.getTelephone(),
                e.getNumeroEtudiant(), e.getAnneeEtude(), e.getCompetences(), e.getLiensProfessionnels(),
                e.getFiliere().getCode(), e.getFiliere().getLibelle());
        OffreDetailView offreView = new OffreDetailView(
                o.getId(), o.getTitre(), o.getType().name(), o.getLieu(), o.getDureeMois(),
                o.getDateDebut(), o.getDateFin(),
                o.getAnneeUniversitaire() != null ? o.getAnneeUniversitaire().getLibelle() : null,
                o.getAnneeUniversitaire() != null && o.getAnneeUniversitaire().isCloturee());
        EntretienView entView = ent != null
                ? new EntretienView(ent.getDateHeure(), ent.getLieuOuLien(), ent.getNotes())
                : null;
        return new CandidatureDetailView(
                c.getId(), c.getStatut().name(), c.getDateCandidature(),
                c.getDateAcceptation(), c.getDateConfirmation(),
                c.getLettreMotivation(), c.getMessage(), c.getMotifRefus(),
                cvDisponible, etuView, offreView, entView);
    }

    public record EntreprisePublicView(String raisonSociale, String secteur, String ville, String siteWeb) {}
    public record OffreCardView(Long id, String titre, String type, EntreprisePublicView entreprise) {}
    public record CandidatureEtudiantView(Long id, String statut, String motifRefus,
                                          LocalDateTime dateCandidature, LocalDateTime dateAcceptation,
                                          LocalDateTime dateConfirmation, boolean cvDisponible,
                                          OffreCardView offre, EntretienView entretien) {}

    public record FiliereSummary(Long id, String code, String libelle) {}
    public record EtudiantSummary(Long id, String nom, String prenom, String email, FiliereSummary filiere) {}
    public record OffreSummary(Long id, String titre, String type) {}
    public record CandidatureListItemView(Long id, String statut, LocalDateTime dateCandidature,
                                          boolean cvDisponible, EtudiantSummary etudiant, OffreSummary offre) {}

    public record EtudiantDetailView(Long id, String nom, String prenom, String email, String telephone,
                                     String numeroEtudiant, Integer anneeEtude, String competences,
                                     String liensProfessionnels, String filiereCode, String filiereLibelle) {}
    public record OffreDetailView(Long id, String titre, String type, String lieu, Integer dureeMois,
                                  LocalDate dateDebut, LocalDate dateFin,
                                  String anneeUniversitaireLibelle, boolean anneeCloturee) {}
    public record EntretienView(LocalDateTime dateHeure, String lieuOuLien, String notes) {}
    public record CandidatureDetailView(Long id, String statut, LocalDateTime dateCandidature,
                                        LocalDateTime dateAcceptation, LocalDateTime dateConfirmation,
                                        String lettreMotivation, String message, String motifRefus,
                                        boolean cvDisponible, EtudiantDetailView etudiant,
                                        OffreDetailView offre, EntretienView entretien) {}

    @Data
    public static class EntretienRequest {
        private LocalDateTime dateHeure;
        private String lieuOuLien;
        private String notes;
    }

    @Data
    public static class MotifRequest {
        private String motif;
    }
}
