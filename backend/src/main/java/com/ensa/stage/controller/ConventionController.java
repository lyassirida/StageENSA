package com.ensa.stage.controller;

import com.ensa.stage.model.Avenant;
import com.ensa.stage.model.Compte;
import com.ensa.stage.model.Convention;
import com.ensa.stage.model.Coordinateur;
import com.ensa.stage.repository.AnneeUniversitaireRepository;
import com.ensa.stage.repository.AvenantRepository;
import com.ensa.stage.repository.ConventionRepository;
import com.ensa.stage.service.AuthorizationService;
import com.ensa.stage.service.ConventionService;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/conventions")
@RequiredArgsConstructor
public class ConventionController {

    private final ConventionService conventionService;
    private final ConventionRepository conventionRepository;
    private final AvenantRepository avenantRepository;
    private final AnneeUniversitaireRepository anneeRepository;
    private final com.ensa.stage.service.AnneeUniversitaireService anneeService;
    private final CurrentUserHelper currentUserHelper;
    private final FileStorageService fileStorageService;
    private final AuthorizationService authorizationService;

    @GetMapping("/etudiant")
    @PreAuthorize("hasRole('ETUDIANT')")
    public ResponseEntity<List<ConventionView>> mesConventionsEtudiant(Authentication auth) {
        Compte c = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(conventionRepository.findByEtudiantId(c.getId())
                .stream().map(ConventionController::toConventionView).toList());
    }

    @GetMapping("/entreprise")
    @PreAuthorize("hasRole('ENTREPRISE')")
    public ResponseEntity<List<ConventionView>> mesConventionsEntreprise(Authentication auth) {
        Compte c = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(conventionRepository.findByEntrepriseId(c.getId())
                .stream().map(ConventionController::toConventionView).toList());
    }

    @GetMapping("/enseignant")
    @PreAuthorize("hasRole('ENSEIGNANT')")
    public ResponseEntity<List<ConventionView>> mesEncadrements(Authentication auth) {
        Compte c = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(conventionRepository.findByEncadrantId(c.getId())
                .stream().map(ConventionController::toConventionView).toList());
    }

    @GetMapping("/coordinateur")
    @PreAuthorize("hasRole('COORDINATEUR')")
    public ResponseEntity<List<ConventionView>> conventionsFiliere(Authentication auth, @RequestParam(required = false) Long anneeId) {
        Compte c = currentUserHelper.getCompte(auth);
        Long targetAnneeId = anneeService.resolveYearForRead(anneeId).getId();
        List<Convention> list = (c instanceof Coordinateur coord)
                ? conventionRepository.findByEtudiantFiliereIdAndAnneeUniversitaireId(coord.getFiliere().getId(), targetAnneeId)
                : conventionRepository.findByAnneeUniversitaireId(targetAnneeId);
        return ResponseEntity.ok(list.stream().map(ConventionController::toConventionView).toList());
    }

    @PutMapping("/{id}/completer")
    @PreAuthorize("hasRole('ENTREPRISE')")
    public ResponseEntity<ConventionView> completer(@PathVariable Long id, Authentication auth, @RequestBody CompleterRequest req) {
        Compte c = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(toConventionView(conventionService.completer(
                id, c.getId(), req.getTuteurEntreprise(), req.getTuteurEmail(), req.getTuteurTelephone(),
                req.getSujet(), req.getMissions(), req.isGratificationPrevue(), req.getMontantGratification())));
    }

    @PostMapping("/{id}/validation")
    @PreAuthorize("hasRole('COORDINATEUR')")
    public ResponseEntity<ConventionView> valider(@PathVariable Long id, Authentication auth, @RequestBody OffreController.ValidationRequest req) {
        Compte coord = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(toConventionView(
                conventionService.validerOuRefuser(id, req.isApprouver(), req.getMotif(), coord)));
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> downloadPdf(@PathVariable Long id, Authentication auth) {
        Compte user = currentUserHelper.getCompte(auth);
        Convention conv = authorizationService.getAuthorizedConventionForRead(id, user);
        if (conv.getPdfPath() == null || conv.getPdfPath().isBlank()) {
            throw new com.ensa.stage.exception.ResourceNotFoundException("Document PDF non disponible.");
        }
        byte[] bytes = fileStorageService.loadPdfBytes(conv.getPdfPath());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + conv.getNumeroUnique() + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(bytes);
    }

    @GetMapping("/{id}/pdf-signe")
    public ResponseEntity<byte[]> downloadSignedPdf(@PathVariable Long id, Authentication auth) {
        Compte user = currentUserHelper.getCompte(auth);
        Convention conv = authorizationService.getAuthorizedConventionForRead(id, user);
        if (conv.getSignedPdfPath() == null || conv.getSignedPdfPath().isBlank()) {
            throw new com.ensa.stage.exception.ResourceNotFoundException("Convention signée non disponible.");
        }
        byte[] bytes = fileStorageService.loadPdfBytes(conv.getSignedPdfPath());
        String rawNum = conv.getNumeroUnique();
        String safeNum = (rawNum != null && !rawNum.isBlank())
                ? rawNum.replaceAll("[^a-zA-Z0-9_-]", "_")
                : String.valueOf(conv.getId());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"Convention_Signee_" + safeNum + ".pdf\"")
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.PRAGMA, "no-cache")
                .cacheControl(org.springframework.http.CacheControl.noStore().cachePrivate())
                .contentType(MediaType.APPLICATION_PDF)
                .body(bytes);
    }

    @PostMapping("/{id}/signer")
    @PreAuthorize("hasRole('ETUDIANT')")
    public ResponseEntity<ConventionView> deposerSignee(@PathVariable Long id, Authentication auth, @RequestParam("file") MultipartFile file) {
        Compte c = currentUserHelper.getCompte(auth);
        // Validate ownership, RG48, and VALIDEE status before writing to disk
        conventionService.assertCanDeposerSignee(id, c.getId());
        String uploadedPath = fileStorageService.storePdf(file, "conventions-signees");
        try {
            return ResponseEntity.ok(toConventionView(conventionService.deposerSignee(id, c.getId(), uploadedPath)));
        } catch (RuntimeException ex) {
            fileStorageService.deleteQuietly(uploadedPath);
            throw ex;
        }
    }

    @PostMapping("/{id}/encadrant/{enseignantId}")
    @PreAuthorize("hasRole('COORDINATEUR')")
    public ResponseEntity<ConventionView> affecterEncadrant(@PathVariable Long id, @PathVariable Long enseignantId, Authentication auth) {
        Compte coord = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(toConventionView(conventionService.affecterEncadrant(id, enseignantId, coord)));
    }

    @PostMapping("/{id}/avenants")
    public ResponseEntity<AvenantView> creerAvenant(@PathVariable Long id, Authentication auth, @RequestBody AvenantRequest req) {
        Compte user = currentUserHelper.getCompte(auth);
        authorizationService.getAuthorizedConventionForAvenantCreate(id, user);
        return ResponseEntity.ok(toAvenantView(conventionService.creerAvenant(id, req.getObjetModification())));
    }

    @GetMapping("/{id}/avenants")
    public ResponseEntity<List<AvenantView>> listAvenants(@PathVariable Long id, Authentication auth) {
        Compte user = currentUserHelper.getCompte(auth);
        authorizationService.getAuthorizedConventionForRead(id, user);
        return ResponseEntity.ok(avenantRepository.findByConventionIdOrderByDateDemandeDesc(id)
                .stream()
                .map(this::toAvenantView)
                .toList());
    }

    @GetMapping("/avenants")
    @PreAuthorize("hasRole('COORDINATEUR')")
    public ResponseEntity<List<AvenantView>> listAvenantsCoordinateur(
            Authentication auth,
            @RequestParam(required = false) Long anneeId) {
        Compte user = currentUserHelper.getCompte(auth);
        if (!(user instanceof Coordinateur coord)) {
            throw new org.springframework.security.access.AccessDeniedException("Accès réservé aux coordinateurs (RG6).");
        }
        Long targetAnneeId = anneeService.resolveYearForRead(anneeId).getId();
        return ResponseEntity.ok(avenantRepository
                .findByConventionEtudiantFiliereIdAndConventionAnneeUniversitaireIdOrderByDateDemandeDesc(
                        coord.getFiliere().getId(), targetAnneeId)
                .stream()
                .map(this::toAvenantView)
                .toList());
    }

    @PostMapping("/avenants/{avenantId}/validation")
    @PreAuthorize("hasRole('COORDINATEUR')")
    public ResponseEntity<AvenantView> traiterAvenant(
            @PathVariable Long avenantId,
            Authentication auth,
            @RequestBody OffreController.ValidationRequest req) {
        Compte coord = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(toAvenantView(
                conventionService.traiterAvenant(avenantId, req.isApprouver(), req.getMotif(), coord)));
    }

    private AvenantView toAvenantView(Avenant a) {
        Convention c = a.getConvention();
        String etudiantNom = c.getEtudiant().getPrenom() + " " + c.getEtudiant().getNom();
        return new AvenantView(
                a.getId(),
                c.getId(),
                c.getNumeroUnique(),
                etudiantNom,
                c.getEntreprise().getRaisonSociale(),
                a.getObjetModification(),
                a.getStatut(),
                a.getDateDemande(),
                a.getDateValidation()
        );
    }

    public static ConventionView toConventionView(Convention c) {
        EtudiantRefView etuView = null;
        if (c.getEtudiant() != null) {
            var e = c.getEtudiant();
            FiliereSummary fil = e.getFiliere() != null
                    ? new FiliereSummary(e.getFiliere().getId(), e.getFiliere().getCode(), e.getFiliere().getLibelle())
                    : null;
            etuView = new EtudiantRefView(e.getId(), e.getNom(), e.getPrenom(), e.getNumeroEtudiant(), fil);
        }
        EntrepriseRefView entView = c.getEntreprise() != null
                ? new EntrepriseRefView(c.getEntreprise().getId(), c.getEntreprise().getRaisonSociale(),
                        c.getEntreprise().getSecteur(), c.getEntreprise().getVille())
                : null;
        EnseignantRefView encView = c.getEncadrant() != null
                ? new EnseignantRefView(c.getEncadrant().getId(), c.getEncadrant().getNom(), c.getEncadrant().getPrenom())
                : null;
        CandidatureOffreRefView candView = null;
        if (c.getCandidature() != null && c.getCandidature().getOffre() != null) {
            var o = c.getCandidature().getOffre();
            candView = new CandidatureOffreRefView(
                    c.getCandidature().getId(),
                    new OffreTypeRefView(o.getId(), o.getTitre(), o.getType() != null ? o.getType().name() : null));
        }
        boolean pdfDisponible = c.getPdfPath() != null && !c.getPdfPath().isBlank();
        boolean signedPdfDisponible = c.getSignedPdfPath() != null && !c.getSignedPdfPath().isBlank();
        return new ConventionView(
                c.getId(),
                c.getNumeroUnique(),
                c.getStatut() != null ? c.getStatut().name() : null,
                c.getSujet(),
                c.getMissions(),
                c.getTuteurEntreprise(),
                c.getTuteurEmail(),
                c.getTuteurTelephone(),
                c.isGratificationPrevue(),
                c.getMontantGratification(),
                c.getDateDebut(),
                c.getDateFin(),
                c.getMotifRefus(),
                c.getDateCreation(),
                c.getDateValidation(),
                c.getDateSignature(),
                pdfDisponible,
                signedPdfDisponible,
                etuView,
                entView,
                encView,
                candView
        );
    }

    public record FiliereSummary(Long id, String code, String libelle) {}
    public record EtudiantRefView(Long id, String nom, String prenom, String numeroEtudiant, FiliereSummary filiere) {}
    public record EntrepriseRefView(Long id, String raisonSociale, String secteur, String ville) {}
    public record EnseignantRefView(Long id, String nom, String prenom) {}
    public record OffreTypeRefView(Long id, String titre, String type) {}
    public record CandidatureOffreRefView(Long id, OffreTypeRefView offre) {}
    public record ConventionView(
            Long id,
            String numeroUnique,
            String statut,
            String sujet,
            String missions,
            String tuteurEntreprise,
            String tuteurEmail,
            String tuteurTelephone,
            boolean gratificationPrevue,
            BigDecimal montantGratification,
            java.time.LocalDate dateDebut,
            java.time.LocalDate dateFin,
            String motifRefus,
            LocalDateTime dateCreation,
            LocalDateTime dateValidation,
            LocalDateTime dateSignature,
            boolean pdfDisponible,
            boolean signedPdfDisponible,
            EtudiantRefView etudiant,
            EntrepriseRefView entreprise,
            EnseignantRefView encadrant,
            CandidatureOffreRefView candidature
    ) {}

    public record AvenantView(
            Long id,
            Long conventionId,
            String numeroConvention,
            String etudiantNom,
            String entrepriseNom,
            String objetModification,
            String statut,
            LocalDateTime dateDemande,
            LocalDateTime dateValidation
    ) {}

    @Data
    public static class CompleterRequest {
        private String tuteurEntreprise;
        private String tuteurEmail;
        private String tuteurTelephone;
        private String sujet;
        private String missions;
        private boolean gratificationPrevue;
        private BigDecimal montantGratification;
    }

    @Data
    public static class AvenantRequest {
        private String objetModification;
    }
}
