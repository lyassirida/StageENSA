package com.ensa.stage.repository;

import com.ensa.stage.model.Soutenance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface SoutenanceRepository extends JpaRepository<Soutenance, Long> {
    Optional<Soutenance> findByConventionId(Long conventionId);
    boolean existsByConventionId(Long conventionId);
    List<Soutenance> findByDateSoutenanceAndSalleId(LocalDate date, Long salleId);
    List<Soutenance> findByDateSoutenance(LocalDate date);
    List<Soutenance> findByConventionAnneeUniversitaireId(Long anneeId);
    List<Soutenance> findByConventionEtudiantFiliereIdAndConventionAnneeUniversitaireId(Long filiereId, Long anneeId);

    @Query("SELECT DISTINCT s FROM Soutenance s JOIN s.jury j WHERE j.enseignant.id = :enseignantId")
    List<Soutenance> findByJuryEnseignantId(@Param("enseignantId") Long enseignantId);
}
