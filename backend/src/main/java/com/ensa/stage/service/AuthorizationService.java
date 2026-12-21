package com.ensa.stage.service;

import com.ensa.stage.exception.ResourceNotFoundException;
import com.ensa.stage.model.*;
import com.ensa.stage.repository.CandidatureRepository;
import com.ensa.stage.repository.ConventionRepository;
import com.ensa.stage.repository.SoutenanceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthorizationService {

    private final ConventionRepository conventionRepository;
    private final SoutenanceRepository soutenanceRepository;
    private final CandidatureRepository candidatureRepository;

    public Convention getAuthorizedConventionForRead(Long conventionId, Compte user) {
        Convention conv = conventionRepository.findById(conventionId)
                .orElseThrow(() -> new ResourceNotFoundException("Ressource introuvable."));
        if (!canReadConvention(conv, user)) {
            throw new AccessDeniedException("Accès refusé pour ce rôle ou cette ressource (RG6).");
        }
        return conv;
    }

    public Convention getAuthorizedConventionForSoutenanceRead(Long conventionId, Compte user) {
        Convention conv = conventionRepository.findById(conventionId)
                .orElseThrow(() -> new ResourceNotFoundException("Ressource introuvable."));
        boolean allowed = canReadConvention(conv, user) || isJuryMemberForConvention(conv.getId(), user);
        if (!allowed) {
            throw new AccessDeniedException("Accès refusé pour ce rôle ou cette ressource (RG6).");
        }
        return conv;
    }

    public Convention getAuthorizedConventionForAvenantCreate(Long conventionId, Compte user) {
        Convention conv = conventionRepository.findById(conventionId)
                .orElseThrow(() -> new ResourceNotFoundException("Ressource introuvable."));
        // F4.2 & RG29: Only the owning company modifies convention details (via avenant once SIGNEE)
        boolean allowed = user.getRole() == com.ensa.stage.model.enums.Role.ENTREPRISE
                && conv.getEntreprise().getId().equals(user.getId());
        if (!allowed) {
            throw new AccessDeniedException("Accès refusé pour ce rôle ou cette ressource (RG6).");
        }
        return conv;
    }

    public Soutenance getAuthorizedSoutenanceForPv(Long soutenanceId, Compte user) {
        Soutenance s = soutenanceRepository.findById(soutenanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Ressource introuvable."));
        Convention conv = s.getConvention();
        boolean allowed = switch (user.getRole()) {
            case ETUDIANT -> conv.getEtudiant().getId().equals(user.getId());
            case ENSEIGNANT -> isSupervisor(conv, user) || isJuryMember(s, user);
            case COORDINATEUR -> isSameFiliere(conv, user);
            case ENTREPRISE -> false;
        };
        if (!allowed) {
            throw new AccessDeniedException("Accès refusé pour ce rôle ou cette ressource (RG6).");
        }
        return s;
    }

    public void assertCanCommentRapport(Convention conv, Compte user) {
        boolean allowed = switch (user.getRole()) {
            case ENSEIGNANT -> isSupervisor(conv, user);
            case ENTREPRISE -> conv.getEntreprise().getId().equals(user.getId());
            case ETUDIANT, COORDINATEUR -> false;
        };
        if (!allowed) {
            throw new AccessDeniedException("Accès refusé pour ce rôle ou cette ressource (RG6).");
        }
    }

    public Candidature getOwnedCandidatureForEntrepriseRead(Long candidatureId, Compte user) {
        Candidature c = candidatureRepository.findById(candidatureId)
                .orElseThrow(() -> new ResourceNotFoundException("Candidature introuvable."));
        boolean allowed = user.getRole() == com.ensa.stage.model.enums.Role.ENTREPRISE
                && c.getOffre().getEntreprise().getId().equals(user.getId());
        if (!allowed) {
            throw new AccessDeniedException("Accès refusé pour ce rôle ou cette ressource (RG6).");
        }
        return c;
    }

    private boolean canReadConvention(Convention conv, Compte user) {
        return switch (user.getRole()) {
            case ETUDIANT -> conv.getEtudiant().getId().equals(user.getId());
            case ENTREPRISE -> conv.getEntreprise().getId().equals(user.getId());
            case ENSEIGNANT -> isSupervisor(conv, user);
            case COORDINATEUR -> isSameFiliere(conv, user);
        };
    }

    private boolean isSupervisor(Convention conv, Compte user) {
        return conv.getEncadrant() != null && conv.getEncadrant().getId().equals(user.getId());
    }

    private boolean isJuryMemberForConvention(Long conventionId, Compte user) {
        if (user.getRole() != com.ensa.stage.model.enums.Role.ENSEIGNANT) {
            return false;
        }
        return soutenanceRepository.findByConventionId(conventionId)
                .map(s -> isJuryMember(s, user))
                .orElse(false);
    }

    private boolean isJuryMember(Soutenance s, Compte user) {
        return s.getJury().stream()
                .anyMatch(jm -> jm.getEnseignant().getId().equals(user.getId()));
    }

    private boolean isSameFiliere(Convention conv, Compte user) {
        if (!(user instanceof Coordinateur coord)) {
            return false;
        }
        return conv.getEtudiant().getFiliere().getId().equals(coord.getFiliere().getId());
    }
}
