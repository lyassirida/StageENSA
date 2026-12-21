package com.ensa.stage.controller;

import com.ensa.stage.model.Compte;
import com.ensa.stage.model.Coordinateur;
import com.ensa.stage.model.Etudiant;
import com.ensa.stage.model.Filiere;
import com.ensa.stage.model.OffreStage;
import com.ensa.stage.model.enums.StatutOffre;
import com.ensa.stage.model.enums.TypeOffre;
import com.ensa.stage.repository.OffreStageRepository;
import com.ensa.stage.service.OffreService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/offres")
@RequiredArgsConstructor
public class OffreController {

    private final OffreService offreService;
    private final OffreStageRepository offreRepository;
    private final CurrentUserHelper currentUserHelper;

    @GetMapping("/catalogue")
    @PreAuthorize("hasRole('ETUDIANT')")
    public ResponseEntity<Page<OffreCatalogueView>> catalogue(
            Authentication auth,
            @RequestParam(required = false) TypeOffre type,
            @RequestParam(required = false) String ville,
            @RequestParam(required = false) String entreprise,
            @RequestParam(required = false) String competence,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "9") int size) {
        Etudiant etu = (Etudiant) currentUserHelper.getCompte(auth);
        Page<OffreCatalogueView> result = offreService.getCatalogueEtudiant(
                etu.getFiliere().getId(), type, ville, entreprise, competence, q,
                PageRequest.of(page, size, Sort.by("dateCreation").descending()))
                .map(this::toCatalogueView);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/entreprise")
    @PreAuthorize("hasRole('ENTREPRISE')")
    public ResponseEntity<List<OffreManagementView>> mesOffres(Authentication auth) {
        Compte c = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(offreRepository.findByEntrepriseId(c.getId())
                .stream().map(this::toManagementView).toList());
    }

    @GetMapping("/en-attente")
    @PreAuthorize("hasRole('COORDINATEUR')")
    public ResponseEntity<List<OffreManagementView>> offresEnAttente(Authentication auth) {
        Compte c = currentUserHelper.getCompte(auth);
        List<OffreStage> list = (c instanceof Coordinateur coord)
                ? offreRepository.findByFiliereIdAndStatut(coord.getFiliere().getId(), StatutOffre.EN_ATTENTE)
                : offreRepository.findByStatut(StatutOffre.EN_ATTENTE);
        return ResponseEntity.ok(list.stream().map(this::toManagementView).toList());
    }

    @GetMapping("/toutes")
    @PreAuthorize("hasRole('COORDINATEUR')")
    public ResponseEntity<List<OffreManagementView>> toutesOffres(Authentication auth) {
        Compte c = currentUserHelper.getCompte(auth);
        if (c instanceof Coordinateur coord) {
            return ResponseEntity.ok(offreRepository.findByFiliereId(coord.getFiliere().getId())
                    .stream().map(this::toManagementView).toList());
        }
        throw new org.springframework.security.access.AccessDeniedException("Accès réservé aux coordinateurs (RG6).");
    }

    @PostMapping
    @PreAuthorize("hasRole('ENTREPRISE')")
    public ResponseEntity<OffreManagementView> creer(Authentication auth, @RequestBody OffreRequest req) {
        Compte c = currentUserHelper.getCompte(auth);
        OffreStage o = toEntity(req);
        return ResponseEntity.ok(toManagementView(offreService.creerOffre(c.getId(), o, req.getFiliereIds(), req.isSoumettre())));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ENTREPRISE')")
    public ResponseEntity<OffreManagementView> modifier(@PathVariable Long id, Authentication auth, @RequestBody OffreRequest req) {
        Compte c = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(toManagementView(offreService.modifierOffre(id, c.getId(), toEntity(req), req.getFiliereIds())));
    }

    @PostMapping("/{id}/soumettre")
    @PreAuthorize("hasRole('ENTREPRISE')")
    public ResponseEntity<OffreManagementView> soumettre(@PathVariable Long id, Authentication auth) {
        Compte c = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(toManagementView(offreService.soumettreOffre(id, c.getId())));
    }

    @PostMapping("/{id}/validation")
    @PreAuthorize("hasRole('COORDINATEUR')")
    public ResponseEntity<OffreManagementView> valider(@PathVariable Long id, Authentication auth, @RequestBody ValidationRequest req) {
        Compte coord = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(toManagementView(offreService.validerOuRefuser(id, req.isApprouver(), req.getMotif(), coord)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ENTREPRISE')")
    public ResponseEntity<?> supprimer(@PathVariable Long id, Authentication auth) {
        Compte c = currentUserHelper.getCompte(auth);
        offreService.supprimerOuCloturer(id, c.getId());
        return ResponseEntity.ok().build();
    }

    private OffreStage toEntity(OffreRequest req) {
        return OffreStage.builder()
                .titre(req.getTitre())
                .description(req.getDescription())
                .descriptionComplementaire(req.getDescriptionComplementaire())
                .type(req.getType())
                .dureeMois(req.getDureeMois())
                .dateDebut(req.getDateDebut())
                .dateFin(req.getDateFin())
                .lieu(req.getLieu())
                .competencesDemandees(req.getCompetencesDemandees())
                .nombrePlaces(req.getNombrePlaces())
                .dateLimite(req.getDateLimite())
                .build();
    }

    private OffreCatalogueView toCatalogueView(OffreStage o) {
        EntreprisePublicView entView = o.getEntreprise() != null
                ? new EntreprisePublicView(
                        o.getEntreprise().getRaisonSociale(),
                        o.getEntreprise().getSecteur(),
                        o.getEntreprise().getVille(),
                        o.getEntreprise().getSiteWeb())
                : null;
        return new OffreCatalogueView(
                o.getId(), o.getTitre(), o.getDescription(), o.getDescriptionComplementaire(),
                o.getType() != null ? o.getType().name() : null,
                o.getDureeMois(), o.getDateDebut(), o.getDateFin(), o.getLieu(),
                o.getCompetencesDemandees(), o.getNombrePlaces(), o.getDateLimite(),
                o.getStatut() != null ? o.getStatut().name() : null,
                toFiliereSummaries(o.getFilieresConcernees()),
                entView
        );
    }

    private OffreManagementView toManagementView(OffreStage o) {
        EntrepriseRefView entView = o.getEntreprise() != null
                ? new EntrepriseRefView(
                        o.getEntreprise().getId(),
                        o.getEntreprise().getRaisonSociale(),
                        o.getEntreprise().getSecteur(),
                        o.getEntreprise().getVille())
                : null;
        return new OffreManagementView(
                o.getId(), o.getTitre(), o.getDescription(), o.getDescriptionComplementaire(),
                o.getType() != null ? o.getType().name() : null,
                o.getDureeMois(), o.getDateDebut(), o.getDateFin(), o.getLieu(),
                o.getCompetencesDemandees(), o.getNombrePlaces(), o.getDateLimite(),
                o.getStatut() != null ? o.getStatut().name() : null,
                o.getMotifRefus(),
                o.getDateCreation(),
                o.getAnneeUniversitaire() != null ? o.getAnneeUniversitaire().getLibelle() : null,
                o.getAnneeUniversitaire() != null && o.getAnneeUniversitaire().isCloturee(),
                toFiliereSummaries(o.getFilieresConcernees()),
                entView
        );
    }

    private List<FiliereSummary> toFiliereSummaries(Set<Filiere> filieres) {
        if (filieres == null) return List.of();
        return filieres.stream()
                .sorted(Comparator.comparing(Filiere::getCode, Comparator.nullsLast(String::compareTo)))
                .map(f -> new FiliereSummary(f.getId(), f.getCode(), f.getLibelle()))
                .toList();
    }

    public record FiliereSummary(Long id, String code, String libelle) {}
    public record EntreprisePublicView(String raisonSociale, String secteur, String ville, String siteWeb) {}
    public record EntrepriseRefView(Long id, String raisonSociale, String secteur, String ville) {}
    public record OffreCatalogueView(
            Long id, String titre, String description, String descriptionComplementaire,
            String type, Integer dureeMois, LocalDate dateDebut, LocalDate dateFin,
            String lieu, String competencesDemandees, Integer nombrePlaces, LocalDate dateLimite,
            String statut, List<FiliereSummary> filieresConcernees, EntreprisePublicView entreprise) {}
    public record OffreManagementView(
            Long id, String titre, String description, String descriptionComplementaire,
            String type, Integer dureeMois, LocalDate dateDebut, LocalDate dateFin,
            String lieu, String competencesDemandees, Integer nombrePlaces, LocalDate dateLimite,
            String statut, String motifRefus, LocalDateTime dateCreation,
            String anneeUniversitaireLibelle, boolean anneeCloturee,
            List<FiliereSummary> filieresConcernees, EntrepriseRefView entreprise) {}

    @Data
    public static class OffreRequest {
        private String titre;
        private String description;
        private String descriptionComplementaire;
        private TypeOffre type;
        private Integer dureeMois;
        private LocalDate dateDebut;
        private LocalDate dateFin;
        private String lieu;
        private String competencesDemandees;
        private Integer nombrePlaces;
        private LocalDate dateLimite;
        private Set<Long> filiereIds;
        private boolean soumettre;
    }

    @Data
    public static class ValidationRequest {
        private boolean approuver;
        private String motif;
    }
}
