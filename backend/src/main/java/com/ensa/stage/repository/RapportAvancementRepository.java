package com.ensa.stage.repository;

import com.ensa.stage.model.RapportAvancement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RapportAvancementRepository extends JpaRepository<RapportAvancement, Long> {
    List<RapportAvancement> findByConventionIdOrderByDateDepotDesc(Long conventionId);
    boolean existsByConventionIdAndEstFinalTrue(Long conventionId);
}
