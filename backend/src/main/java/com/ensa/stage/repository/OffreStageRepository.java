package com.ensa.stage.repository;

import com.ensa.stage.model.OffreStage;
import com.ensa.stage.model.enums.StatutOffre;
import com.ensa.stage.model.enums.TypeOffre;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface OffreStageRepository extends JpaRepository<OffreStage, Long> {
    List<OffreStage> findByEntrepriseId(Long entrepriseId);
    List<OffreStage> findByStatut(StatutOffre statut);
    List<OffreStage> findByStatutAndDateLimiteBefore(StatutOffre statut, LocalDate date);

    @Query("SELECT DISTINCT o FROM OffreStage o JOIN o.filieresConcernees f " +
           "WHERE o.statut = com.ensa.stage.model.enums.StatutOffre.PUBLIEE " +
           "AND o.dateLimite >= :today " +
           "AND (:filiereId IS NULL OR f.id = :filiereId) " +
           "AND (:type IS NULL OR o.type = :type) " +
           "AND (:ville IS NULL OR LOWER(o.lieu) LIKE LOWER(CONCAT('%', :ville, '%'))) " +
           "AND (:entreprise IS NULL OR LOWER(o.entreprise.raisonSociale) LIKE LOWER(CONCAT('%', :entreprise, '%'))) " +
           "AND (:competence IS NULL OR LOWER(o.competencesDemandees) LIKE LOWER(CONCAT('%', :competence, '%'))) " +
           "AND (:q IS NULL OR LOWER(o.titre) LIKE LOWER(CONCAT('%', :q, '%')) OR LOWER(o.description) LIKE LOWER(CONCAT('%', :q, '%')))")
    Page<OffreStage> searchCatalogue(
            @Param("today") LocalDate today,
            @Param("filiereId") Long filiereId,
            @Param("type") TypeOffre type,
            @Param("ville") String ville,
            @Param("entreprise") String entreprise,
            @Param("competence") String competence,
            @Param("q") String q,
            Pageable pageable);

    @Query("SELECT DISTINCT o FROM OffreStage o JOIN o.filieresConcernees f WHERE f.id = :filiereId")
    List<OffreStage> findByFiliereId(@Param("filiereId") Long filiereId);

    @Query("SELECT DISTINCT o FROM OffreStage o JOIN o.filieresConcernees f WHERE f.id = :filiereId AND o.statut = :statut")
    List<OffreStage> findByFiliereIdAndStatut(@Param("filiereId") Long filiereId, @Param("statut") StatutOffre statut);

    @Query("SELECT o.entreprise.secteur, COUNT(DISTINCT o) FROM OffreStage o JOIN o.filieresConcernees f WHERE o.anneeUniversitaire.id = :anneeId AND f.id = :filiereId GROUP BY o.entreprise.secteur")
    List<Object[]> countOffresBySecteurAndFiliere(@Param("anneeId") Long anneeId, @Param("filiereId") Long filiereId);

    @Query("SELECT o.lieu, COUNT(DISTINCT o) FROM OffreStage o JOIN o.filieresConcernees f WHERE o.anneeUniversitaire.id = :anneeId AND f.id = :filiereId GROUP BY o.lieu")
    List<Object[]> countOffresByVilleAndFiliere(@Param("anneeId") Long anneeId, @Param("filiereId") Long filiereId);

    @Query("SELECT COUNT(DISTINCT o) FROM OffreStage o JOIN o.filieresConcernees f WHERE o.anneeUniversitaire.id = :anneeId AND f.id = :filiereId")
    long countByAnneeUniversitaireIdAndFiliereId(@Param("anneeId") Long anneeId, @Param("filiereId") Long filiereId);

    @Query("SELECT DISTINCT o.entreprise.id FROM OffreStage o JOIN o.filieresConcernees f WHERE f.id = :filiereId")
    List<Long> findEntrepriseIdsByFiliereId(@Param("filiereId") Long filiereId);
}
