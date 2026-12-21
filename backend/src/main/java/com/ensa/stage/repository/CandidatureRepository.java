package com.ensa.stage.repository;

import com.ensa.stage.model.Candidature;
import com.ensa.stage.model.enums.StatutCandidature;
import com.ensa.stage.model.enums.TypeOffre;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface CandidatureRepository extends JpaRepository<Candidature, Long> {
    boolean existsByEtudiantIdAndOffreId(Long etudiantId, Long offreId);
    List<Candidature> findByEtudiantIdOrderByDateCandidatureDesc(Long etudiantId);
    List<Candidature> findByOffreIdOrderByDateCandidatureDesc(Long offreId);
    List<Candidature> findByOffreEntrepriseIdOrderByDateCandidatureDesc(Long entrepriseId);
    long countByOffreId(Long offreId);

    @Query("SELECT COUNT(c) FROM Candidature c WHERE c.etudiant.id = :etudiantId AND c.statut IN :statuts")
    long countByEtudiantIdAndStatutIn(@Param("etudiantId") Long etudiantId, @Param("statuts") List<StatutCandidature> statuts);

    @Query("SELECT COUNT(c) FROM Candidature c WHERE c.offre.id = :offreId AND c.statut IN :statuts")
    long countByOffreIdAndStatutIn(@Param("offreId") Long offreId, @Param("statuts") List<StatutCandidature> statuts);

    @Query("SELECT COUNT(c) > 0 FROM Candidature c WHERE c.etudiant.id = :etudiantId AND c.statut = com.ensa.stage.model.enums.StatutCandidature.CONFIRMEE " +
           "AND c.offre.type = :type AND c.offre.anneeUniversitaire.id = :anneeId")
    boolean existsConfirmedForTypeAndAnnee(@Param("etudiantId") Long etudiantId, @Param("type") TypeOffre type, @Param("anneeId") Long anneeId);

    List<Candidature> findByEtudiantIdAndStatutAndIdNot(Long etudiantId, StatutCandidature statut, Long excludeId);

    List<Candidature> findByStatutAndDateAcceptationBefore(StatutCandidature statut, LocalDateTime date);
}
