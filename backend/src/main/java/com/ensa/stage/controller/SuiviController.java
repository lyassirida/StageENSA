package com.ensa.stage.controller;

import com.ensa.stage.model.CommentaireRapport;
import com.ensa.stage.model.Compte;
import com.ensa.stage.model.Entreprise;
import com.ensa.stage.model.EvaluationTuteur;
import com.ensa.stage.model.RapportAvancement;
import com.ensa.stage.model.enums.TypeOffre;
import com.ensa.stage.repository.EvaluationTuteurRepository;
import com.ensa.stage.repository.RapportAvancementRepository;
import com.ensa.stage.service.FileStorageService;
import com.ensa.stage.service.SoutenanceService;
import com.ensa.stage.service.SuiviService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/suivi")
@RequiredArgsConstructor
public class SuiviController {

    private final SuiviService suiviService;
    private final RapportAvancementRepository rapportRepository;
    private final EvaluationTuteurRepository evaluationRepository;
    private final FileStorageService fileStorageService;
    private final CurrentUserHelper currentUserHelper;
    private final com.ensa.stage.service.AuthorizationService authorizationService;
    private final SoutenanceService soutenanceService;

    @GetMapping("/conventions/{conventionId}/rapports")
    public ResponseEntity<List<RapportView>> getRapports(@PathVariable Long conventionId, Authentication auth) {
        Compte user = currentUserHelper.getCompte(auth);
        authorizationService.getAuthorizedConventionForRead(conventionId, user);
        List<RapportView> views = rapportRepository.findByConventionIdOrderByDateDepotDesc(conventionId)
                .stream()
                .map(this::toRapportView)
                .toList();
        return ResponseEntity.ok(views);
    }

    @GetMapping("/rapports/{rapportId}/pdf")
    public ResponseEntity<byte[]> downloadRapportPdf(@PathVariable Long rapportId, Authentication auth) {
        Compte user = currentUserHelper.getCompte(auth);
        RapportAvancement rapport = rapportRepository.findById(rapportId)
                .orElseThrow(() -> new com.ensa.stage.exception.ResourceNotFoundException("Rapport introuvable."));
        authorizationService.getAuthorizedConventionForRead(rapport.getConvention().getId(), user);
        if (rapport.getFichierPath() == null || rapport.getFichierPath().isBlank()) {
            throw new com.ensa.stage.exception.ResourceNotFoundException("Document PDF du rapport non disponible.");
        }
        byte[] bytes = fileStorageService.loadPdfBytes(rapport.getFichierPath());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"Rapport_" + rapport.getId() + ".pdf\"")
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.PRAGMA, "no-cache")
                .cacheControl(CacheControl.noStore().cachePrivate())
                .contentType(MediaType.APPLICATION_PDF)
                .body(bytes);
    }

    @PostMapping("/conventions/{conventionId}/rapports")
    @PreAuthorize("hasRole('ETUDIANT')")
    public ResponseEntity<RapportView> deposerRapport(
            @PathVariable Long conventionId,
            Authentication auth,
            @RequestParam String titre,
            @RequestParam(required = false) String resume,
            @RequestParam(defaultValue = "false") boolean estFinal,
            @RequestParam("file") MultipartFile file) {
        Compte c = currentUserHelper.getCompte(auth);
        // Validate ownership, RG48, convention status, and deposit window before writing to disk
        suiviService.assertCanDeposerRapport(conventionId, c.getId(), estFinal);
        String uploadedPath = fileStorageService.storePdf(file, estFinal ? "rapports-finaux" : "rapports");
        try {
            return ResponseEntity.ok(toRapportView(
                    suiviService.deposerRapport(conventionId, c.getId(), titre, resume, uploadedPath, estFinal)));
        } catch (RuntimeException ex) {
            fileStorageService.deleteQuietly(uploadedPath);
            throw ex;
        }
    }

    @PostMapping("/rapports/{rapportId}/commentaires")
    @PreAuthorize("hasAnyRole('ENSEIGNANT', 'ENTREPRISE')")
    public ResponseEntity<CommentaireView> commenter(@PathVariable Long rapportId, Authentication auth, @RequestBody CommentRequest req) {
        Compte auteur = currentUserHelper.getCompte(auth);
        CommentaireRapport saved = suiviService.ajouterCommentaire(rapportId, auteur, req.getContenu());
        return ResponseEntity.ok(toCommentaireView(saved));
    }

    private RapportView toRapportView(RapportAvancement r) {
        List<CommentaireView> commentaires = r.getCommentaires() != null
                ? r.getCommentaires().stream().map(this::toCommentaireView).toList()
                : List.of();
        boolean fichierDisponible = r.getFichierPath() != null && !r.getFichierPath().isBlank();
        return new RapportView(r.getId(), r.getTitre(), r.getResume(), fichierDisponible,
                r.isEstFinal(), r.getDateDepot(), commentaires);
    }

    private CommentaireView toCommentaireView(CommentaireRapport c) {
        Compte a = c.getAuteur();
        String raisonSociale = (a instanceof Entreprise ent) ? ent.getRaisonSociale() : null;
        AuteurView auteurView = new AuteurView(a.getId(), a.getNom(), a.getPrenom(), a.getRole().name(), raisonSociale);
        return new CommentaireView(c.getId(), c.getContenu(), c.getDateCommentaire(), auteurView);
    }

    public record AuteurView(Long id, String nom, String prenom, String role, String raisonSociale) {}
    public record CommentaireView(Long id, String contenu, LocalDateTime dateCommentaire, AuteurView auteur) {}
    public record RapportView(Long id, String titre, String resume, boolean fichierDisponible,
                              boolean estFinal, LocalDateTime dateDepot, List<CommentaireView> commentaires) {}

    @GetMapping("/conventions/{conventionId}/evaluation")
    public ResponseEntity<EvaluationView> getEvaluation(@PathVariable Long conventionId, Authentication auth) {
        Compte user = currentUserHelper.getCompte(auth);
        authorizationService.getAuthorizedConventionForRead(conventionId, user);
        return ResponseEntity.ok(evaluationRepository.findByConventionId(conventionId)
                .map(this::toEvaluationView)
                .orElse(null));
    }

    @PostMapping("/conventions/{conventionId}/evaluation")
    @PreAuthorize("hasRole('ENTREPRISE')")
    public ResponseEntity<EvaluationView> evaluer(@PathVariable Long conventionId, Authentication auth, @RequestBody EvaluationRequest req) {
        Compte c = currentUserHelper.getCompte(auth);
        EvaluationTuteur saved = suiviService.evaluerStagiaire(
                conventionId, c.getId(), req.getNoteTechnique(), req.getNoteAutonomie(),
                req.getNoteCommunication(), req.getNoteIntegration(), req.getAppreciation());
        return ResponseEntity.ok(toEvaluationView(saved));
    }

    private EvaluationView toEvaluationView(EvaluationTuteur eval) {
        TypeOffre type = eval.getConvention() != null
                && eval.getConvention().getCandidature() != null
                && eval.getConvention().getCandidature().getOffre() != null
                ? eval.getConvention().getCandidature().getOffre().getType()
                : null;
        boolean nonPfe = type == TypeOffre.STAGE_INITIATION || type == TypeOffre.STAGE_ETE;
        Double noteFinale = nonPfe ? eval.getNoteGlobale() : null;
        Boolean admis = nonPfe ? (eval.getNoteGlobale() >= 10.0) : null;
        String mention = nonPfe ? soutenanceService.determinerMention(eval.getNoteGlobale()) : null;
        return new EvaluationView(
                eval.getId(),
                eval.getNoteTechnique(),
                eval.getNoteAutonomie(),
                eval.getNoteCommunication(),
                eval.getNoteIntegration(),
                eval.getNoteGlobale(),
                eval.getAppreciation(),
                eval.getDateEvaluation(),
                type != null ? type.name() : null,
                noteFinale,
                admis,
                mention
        );
    }

    public record EvaluationView(
            Long id,
            Double noteTechnique,
            Double noteAutonomie,
            Double noteCommunication,
            Double noteIntegration,
            Double noteGlobale,
            String appreciation,
            LocalDateTime dateEvaluation,
            String typeStage,
            Double noteFinale,
            Boolean admis,
            String mention
    ) {}

    @Data
    public static class CommentRequest {
        private String contenu;
    }

    @Data
    public static class EvaluationRequest {
        private Double noteTechnique;
        private Double noteAutonomie;
        private Double noteCommunication;
        private Double noteIntegration;
        private String appreciation;
    }
}
