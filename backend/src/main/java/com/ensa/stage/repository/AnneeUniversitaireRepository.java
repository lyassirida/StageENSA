package com.ensa.stage.repository;

import com.ensa.stage.model.AnneeUniversitaire;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AnneeUniversitaireRepository extends JpaRepository<AnneeUniversitaire, Long> {
    Optional<AnneeUniversitaire> findByActiveTrue();
    Optional<AnneeUniversitaire> findFirstByOrderByIdDesc();
}
