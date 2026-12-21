package com.ensa.stage.repository;

import com.ensa.stage.model.Compte;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CompteRepository extends JpaRepository<Compte, Long> {
    Optional<Compte> findByEmail(String email);
    boolean existsByEmail(String email);
}
