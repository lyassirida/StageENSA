package com.ensa.stage.repository;

import com.ensa.stage.model.Coordinateur;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CoordinateurRepository extends JpaRepository<Coordinateur, Long> {
    List<Coordinateur> findByFiliereId(Long filiereId);
}
