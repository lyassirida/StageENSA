package com.ensa.stage.repository;

import com.ensa.stage.model.HistoriqueValidation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HistoriqueValidationRepository extends JpaRepository<HistoriqueValidation, Long> {
    List<HistoriqueValidation> findAllByOrderByDateActionDesc();
}
