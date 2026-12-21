package com.ensa.stage.repository;

import com.ensa.stage.model.EvaluationTuteur;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EvaluationTuteurRepository extends JpaRepository<EvaluationTuteur, Long> {
    Optional<EvaluationTuteur> findByConventionId(Long conventionId);
    boolean existsByConventionId(Long conventionId);
}
