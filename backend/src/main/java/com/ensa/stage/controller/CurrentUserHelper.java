package com.ensa.stage.controller;

import com.ensa.stage.exception.ResourceNotFoundException;
import com.ensa.stage.model.Compte;
import com.ensa.stage.repository.CompteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CurrentUserHelper {

    private final CompteRepository compteRepository;

    public Compte getCompte(Authentication auth) {
        return compteRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable"));
    }
}
