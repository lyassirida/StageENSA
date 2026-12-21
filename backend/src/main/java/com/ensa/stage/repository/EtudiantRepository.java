package com.ensa.stage.repository;

import com.ensa.stage.model.Etudiant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface EtudiantRepository extends JpaRepository<Etudiant, Long> {
    boolean existsByNumeroEtudiant(String numeroEtudiant);
    List<Etudiant> findByFiliereId(Long filiereId);
    List<Etudiant> findByFiliereIdAndAnneeUniversitaireId(Long filiereId, Long anneeId);
    long countByFiliereIdAndAnneeUniversitaireId(Long filiereId, Long anneeId);

    @Query("SELECT e FROM Etudiant e WHERE e.filiere.id = :filiereId AND e.anneeUniversitaire.id = :anneeId " +
           "AND e.id NOT IN (SELECT c.etudiant.id FROM Convention c WHERE c.anneeUniversitaire.id = :anneeId AND c.statut IN ('VALIDEE', 'SIGNEE'))")
    List<Etudiant> findEtudiantsSansStage(Long filiereId, Long anneeId);
}
