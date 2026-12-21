package com.ensa.stage.repository;

import com.ensa.stage.model.DemandeModificationNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DemandeModificationNoteRepository extends JpaRepository<DemandeModificationNote, Long> {
    List<DemandeModificationNote> findByStatut(String statut);
    List<DemandeModificationNote> findBySoutenanceConventionEtudiantFiliereIdOrderByDateDemandeDesc(Long filiereId);
    List<DemandeModificationNote> findByDemandeurIdOrderByDateDemandeDesc(Long demandeurId);
}
