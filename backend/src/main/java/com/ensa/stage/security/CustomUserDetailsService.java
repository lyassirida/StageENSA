package com.ensa.stage.security;

import com.ensa.stage.model.Compte;
import com.ensa.stage.model.Etudiant;
import com.ensa.stage.repository.CompteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final CompteRepository compteRepository;

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        Compte compte = compteRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("Compte introuvable : " + email));

        return User.builder()
                .username(compte.getEmail())
                .password(compte.getMotDePasseHash())
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + compte.getRole().name())))
                .disabled(!compte.isActif())
                .build();
    }

    public boolean isAccountAuthorizedForSession(String email) {
        return compteRepository.findByEmail(email)
                .map(compte -> compte.isActif() && (!(compte instanceof Etudiant etu) || etu.isValidee()))
                .orElse(false);
    }
}
