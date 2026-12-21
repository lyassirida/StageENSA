package com.ensa.stage.repository;

import com.ensa.stage.model.Avenant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AvenantRepository extends JpaRepository<Avenant, Long> {
    List<Avenant> findByConventionId(Long conventionId);
    List<Avenant> findByConventionIdOrderByDateDemandeDesc(Long conventionId);
    List<Avenant> findByConventionEtudiantFiliereIdAndConventionAnneeUniversitaireIdOrderByDateDemandeDesc(Long filiereId, Long anneeId);
}
