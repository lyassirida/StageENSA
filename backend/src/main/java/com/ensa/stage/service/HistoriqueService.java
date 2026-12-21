package com.ensa.stage.service;

import com.ensa.stage.model.Avenant;
import com.ensa.stage.model.Compte;
import com.ensa.stage.model.Convention;
import com.ensa.stage.model.DemandeModificationNote;
import com.ensa.stage.model.Etudiant;
import com.ensa.stage.model.HistoriqueValidation;
import com.ensa.stage.model.OffreStage;
import com.ensa.stage.model.Soutenance;
import com.ensa.stage.repository.AvenantRepository;
import com.ensa.stage.repository.ConventionRepository;
import com.ensa.stage.repository.DemandeModificationNoteRepository;
import com.ensa.stage.repository.EtudiantRepository;
import com.ensa.stage.repository.HistoriqueValidationRepository;
import com.ensa.stage.repository.OffreStageRepository;
import com.ensa.stage.repository.SoutenanceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class HistoriqueService {

    private final HistoriqueValidationRepository repository;
    private final OffreStageRepository offreRepository;
    private final ConventionRepository conventionRepository;
    private final AvenantRepository avenantRepository;
    private final SoutenanceRepository soutenanceRepository;
    private final DemandeModificationNoteRepository demandeRepository;
    private final EtudiantRepository etudiantRepository;

    public void enregistrer(String entiteType, Long entiteId, String action, String motif, Compte acteur) {
        HistoriqueValidation h = HistoriqueValidation.builder()
                .entiteType(entiteType)
                .entiteId(entiteId)
                .action(action)
                .motif(motif)
                .acteur(acteur)
                .build();
        repository.save(h);
    }

    public List<HistoriqueValidation> findAll() {
        return repository.findAllByOrderByDateActionDesc();
    }

    @Transactional(readOnly = true)
    public List<HistoriqueValidation> findByFiliere(Long filiereId) {
        if (filiereId == null) {
            throw new AccessDeniedException("Accès refusé pour ce rôle ou cette ressource (RG6).");
        }
        List<HistoriqueValidation> all = repository.findAllByOrderByDateActionDesc();
        if (all.isEmpty()) {
            return all;
        }

        Set<Long> offreIds = collectIds(all, "OFFRE");
        Set<Long> conventionIds = collectIds(all, "CONVENTION");
        Set<Long> avenantIds = collectIds(all, "AVENANT");
        Set<Long> soutenanceIds = collectIds(all, "SOUTENANCE_PV");
        Set<Long> demandeIds = collectIds(all, "DEMANDE_MODIFICATION_NOTE");
        Set<Long> etudiantIds = collectIds(all, "ETUDIANT");

        Set<Long> allowedOffres = offreIds.isEmpty() ? Set.of()
                : offreRepository.findAllById(offreIds).stream()
                    .filter(o -> o.getFilieresConcernees().stream().anyMatch(f -> filiereId.equals(f.getId())))
                    .map(OffreStage::getId)
                    .collect(Collectors.toSet());

        Set<Long> allowedConventions = conventionIds.isEmpty() ? Set.of()
                : conventionRepository.findAllById(conventionIds).stream()
                    .filter(c -> c.getEtudiant() != null && c.getEtudiant().getFiliere() != null
                            && filiereId.equals(c.getEtudiant().getFiliere().getId()))
                    .map(Convention::getId)
                    .collect(Collectors.toSet());

        Set<Long> allowedAvenants = avenantIds.isEmpty() ? Set.of()
                : avenantRepository.findAllById(avenantIds).stream()
                    .filter(a -> a.getConvention() != null && a.getConvention().getEtudiant() != null
                            && a.getConvention().getEtudiant().getFiliere() != null
                            && filiereId.equals(a.getConvention().getEtudiant().getFiliere().getId()))
                    .map(Avenant::getId)
                    .collect(Collectors.toSet());

        Set<Long> allowedSoutenances = soutenanceIds.isEmpty() ? Set.of()
                : soutenanceRepository.findAllById(soutenanceIds).stream()
                    .filter(s -> s.getConvention() != null && s.getConvention().getEtudiant() != null
                            && s.getConvention().getEtudiant().getFiliere() != null
                            && filiereId.equals(s.getConvention().getEtudiant().getFiliere().getId()))
                    .map(Soutenance::getId)
                    .collect(Collectors.toSet());

        Set<Long> allowedDemandes = demandeIds.isEmpty() ? Set.of()
                : demandeRepository.findAllById(demandeIds).stream()
                    .filter(d -> d.getSoutenance() != null && d.getSoutenance().getConvention() != null
                            && d.getSoutenance().getConvention().getEtudiant() != null
                            && d.getSoutenance().getConvention().getEtudiant().getFiliere() != null
                            && filiereId.equals(d.getSoutenance().getConvention().getEtudiant().getFiliere().getId()))
                    .map(DemandeModificationNote::getId)
                    .collect(Collectors.toSet());

        Set<Long> allowedEtudiants = etudiantIds.isEmpty() ? Set.of()
                : etudiantRepository.findAllById(etudiantIds).stream()
                    .filter(e -> e.getFiliere() != null && filiereId.equals(e.getFiliere().getId()))
                    .map(Etudiant::getId)
                    .collect(Collectors.toSet());

        return all.stream()
                .filter(h -> isVisibleToFiliere(h, allowedOffres, allowedConventions, allowedAvenants,
                        allowedSoutenances, allowedDemandes, allowedEtudiants))
                .toList();
    }

    private Set<Long> collectIds(List<HistoriqueValidation> entries, String entiteType) {
        return entries.stream()
                .filter(h -> entiteType.equals(h.getEntiteType()) && h.getEntiteId() != null)
                .map(HistoriqueValidation::getEntiteId)
                .collect(Collectors.toSet());
    }

    private boolean isVisibleToFiliere(
            HistoriqueValidation h,
            Set<Long> allowedOffres,
            Set<Long> allowedConventions,
            Set<Long> allowedAvenants,
            Set<Long> allowedSoutenances,
            Set<Long> allowedDemandes,
            Set<Long> allowedEtudiants) {
        String type = h.getEntiteType();
        if (type == null) {
            return false;
        }
        return switch (type) {
            case "OFFRE" -> allowedOffres.contains(h.getEntiteId());
            case "CONVENTION" -> allowedConventions.contains(h.getEntiteId());
            case "AVENANT" -> allowedAvenants.contains(h.getEntiteId());
            case "SOUTENANCE_PV" -> allowedSoutenances.contains(h.getEntiteId());
            case "DEMANDE_MODIFICATION_NOTE" -> allowedDemandes.contains(h.getEntiteId());
            case "ETUDIANT" -> allowedEtudiants.contains(h.getEntiteId());
            // Company account validation and academic year closure are global operations
            case "ENTREPRISE", "ANNEE_UNIVERSITAIRE" -> true;
            // Fail closed for any unknown entity type
            default -> false;
        };
    }
}
