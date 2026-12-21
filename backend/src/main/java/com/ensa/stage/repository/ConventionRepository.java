package com.ensa.stage.repository;

import com.ensa.stage.model.Convention;
import com.ensa.stage.model.enums.StatutConvention;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ConventionRepository extends JpaRepository<Convention, Long> {
    Optional<Convention> findByCandidatureId(Long candidatureId);
    List<Convention> findByEtudiantId(Long etudiantId);
    List<Convention> findByEntrepriseId(Long entrepriseId);
    List<Convention> findByEncadrantId(Long encadrantId);
    List<Convention> findByEtudiantFiliereIdAndAnneeUniversitaireId(Long filiereId, Long anneeId);
    List<Convention> findByAnneeUniversitaireId(Long anneeId);
    long countByEncadrantIdAndAnneeUniversitaireId(Long encadrantId, Long anneeId);
    long countByEtudiantFiliereIdAndAnneeUniversitaireId(Long filiereId, Long anneeId);

    @Query("SELECT DISTINCT c.entreprise.id FROM Convention c WHERE c.etudiant.filiere.id = :filiereId")
    List<Long> findEntrepriseIdsByFiliereId(@Param("filiereId") Long filiereId);

    @Query("SELECT COUNT(c) FROM Convention c WHERE c.etudiant.filiere.id = :filiereId AND c.anneeUniversitaire.id = :anneeId AND c.statut = com.ensa.stage.model.enums.StatutConvention.SIGNEE")
    long countSigneesByFiliereAndAnnee(@Param("filiereId") Long filiereId, @Param("anneeId") Long anneeId);

    @Query("SELECT c.etudiant.filiere.code, COUNT(c) FROM Convention c WHERE c.anneeUniversitaire.id = :anneeId AND c.statut = com.ensa.stage.model.enums.StatutConvention.SIGNEE GROUP BY c.etudiant.filiere.code")
    List<Object[]> countSigneesByFiliere(@Param("anneeId") Long anneeId);

    @Query("SELECT e.id, CONCAT(e.prenom, ' ', e.nom), COUNT(c) FROM Enseignant e LEFT JOIN Convention c ON c.encadrant.id = e.id AND c.anneeUniversitaire.id = :anneeId GROUP BY e.id, e.prenom, e.nom")
    List<Object[]> countChargeEncadrants(@Param("anneeId") Long anneeId);

    List<Convention> findByStatutInAndDateDebutBetween(List<StatutConvention> statuts, LocalDate start, LocalDate end);
    List<Convention> findByStatut(StatutConvention statut);
}
