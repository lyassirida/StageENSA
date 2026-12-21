package com.ensa.stage.service;

import com.ensa.stage.exception.BusinessException;
import com.ensa.stage.exception.ResourceNotFoundException;
import com.ensa.stage.model.*;
import com.ensa.stage.model.enums.Role;
import com.ensa.stage.repository.*;
import com.ensa.stage.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final CompteRepository compteRepository;
    private final EtudiantRepository etudiantRepository;
    private final EntrepriseRepository entrepriseRepository;
    private final EnseignantRepository enseignantRepository;
    private final CoordinateurRepository coordinateurRepository;
    private final FiliereRepository filiereRepository;
    private final AnneeUniversitaireRepository anneeRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final HistoriqueService historiqueService;
    private final NotificationService notificationService;

    public Map<String, Object> login(String email, String password, Role expectedRole) {
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, password));
        Compte compte = compteRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Compte introuvable"));
        if (!compte.isActif()) {
            throw new BusinessException("Ce compte est désactivé (RG5).");
        }
        if (expectedRole != null && compte.getRole() != expectedRole) {
            throw new BusinessException("Ce compte appartient au profil " + compte.getRole().name()
                    + " et non à " + expectedRole.name() + ". Veuillez choisir le bon onglet.");
        }
        if (compte instanceof Etudiant etu && !etu.isValidee()) {
            if (etu.getMotifRefus() != null && !etu.getMotifRefus().isBlank()) {
                throw new LockedException("Votre compte étudiant a été refusé. Motif : " + etu.getMotifRefus());
            }
            throw new LockedException("Votre compte étudiant est en attente de validation par le coordinateur de votre filière.");
        }
        String token = jwtService.generateToken(compte.getEmail(), compte.getRole().name(), compte.getId());
        Map<String, Object> res = new HashMap<>();
        res.put("token", token);
        res.put("id", compte.getId());
        res.put("email", compte.getEmail());
        res.put("nom", compte.getNom());
        res.put("prenom", compte.getPrenom());
        res.put("role", compte.getRole().name());
        if (compte instanceof Entreprise ent) {
            res.put("validee", ent.isValidee());
            res.put("raisonSociale", ent.getRaisonSociale());
        } else if (compte instanceof Etudiant etu) {
            res.put("validee", etu.isValidee());
            res.put("filiereId", etu.getFiliere().getId());
            res.put("filiereCode", etu.getFiliere().getCode());
            res.put("anneeEtude", etu.getAnneeEtude());
        } else if (compte instanceof Coordinateur coord) {
            res.put("filiereId", coord.getFiliere().getId());
            res.put("filiereCode", coord.getFiliere().getCode());
        }
        return res;
    }

    @Transactional
    public Etudiant registerEtudiant(String email, String password, String nom, String prenom,
                                     String telephone, String numeroEtudiant, Long filiereId, Integer anneeEtude) {
        if (compteRepository.existsByEmail(email)) {
            throw new BusinessException("Un compte existe déjà avec cet e-mail (RG1).");
        }
        if (etudiantRepository.existsByNumeroEtudiant(numeroEtudiant)) {
            throw new BusinessException("Ce numéro d'étudiant est déjà utilisé (RG4).");
        }
        Filiere filiere = filiereRepository.findById(filiereId)
                .orElseThrow(() -> new ResourceNotFoundException("Filière introuvable"));
        AnneeUniversitaire annee = anneeRepository.findByActiveTrue()
                .orElseThrow(() -> new BusinessException("Aucune année universitaire active."));
        if (annee.isCloturee()) {
            throw new BusinessException("L'année universitaire est clôturée (RG48).");
        }

        Etudiant e = new Etudiant();
        e.setEmail(email);
        e.setMotDePasseHash(passwordEncoder.encode(password));
        e.setNom(nom);
        e.setPrenom(prenom);
        e.setTelephone(telephone);
        e.setRole(Role.ETUDIANT);
        e.setActif(true);
        e.setNumeroEtudiant(numeroEtudiant);
        e.setFiliere(filiere);
        e.setAnneeUniversitaire(annee);
        e.setAnneeEtude(anneeEtude);
        e.setValidee(false);
        e.setMotifRefus(null);
        Etudiant saved = etudiantRepository.save(e);
        for (Coordinateur coord : coordinateurRepository.findByFiliereId(filiere.getId())) {
            notificationService.notifier(coord,
                    "Nouveau compte étudiant à valider",
                    "L'étudiant " + saved.getPrenom() + " " + saved.getNom()
                            + " (" + saved.getNumeroEtudiant() + ", filière " + filiere.getCode()
                            + ") attend votre validation.");
        }
        return saved;
    }

    @Transactional
    public Entreprise registerEntreprise(String email, String password, String nom, String prenom,
                                         String telephone, String raisonSociale, String secteur,
                                         String ville, String responsable, String adresse, String siteWeb) {
        if (compteRepository.existsByEmail(email)) {
            throw new BusinessException("Un compte existe déjà avec cet e-mail (RG1).");
        }
        Entreprise ent = new Entreprise();
        ent.setEmail(email);
        ent.setMotDePasseHash(passwordEncoder.encode(password));
        ent.setNom((nom != null && !nom.isBlank()) ? nom : raisonSociale);
        ent.setPrenom(prenom != null ? prenom : "");
        ent.setTelephone(telephone);
        ent.setRole(Role.ENTREPRISE);
        ent.setActif(true);
        ent.setRaisonSociale(raisonSociale);
        ent.setSecteur(secteur);
        ent.setVille(ville);
        ent.setResponsable(responsable);
        ent.setAdresse(adresse);
        ent.setSiteWeb(siteWeb);
        ent.setValidee(false); // RG3: en attente de validation
        return entrepriseRepository.save(ent);
    }

    @Transactional
    public Enseignant createEnseignant(String email, String password, String nom, String prenom,
                                       String telephone, String departement, String specialite) {
        if (compteRepository.existsByEmail(email)) {
            throw new BusinessException("Un compte existe déjà avec cet e-mail (RG1).");
        }
        Enseignant ens = new Enseignant();
        ens.setEmail(email);
        ens.setMotDePasseHash(passwordEncoder.encode(password));
        ens.setNom(nom);
        ens.setPrenom(prenom);
        ens.setTelephone(telephone);
        ens.setRole(Role.ENSEIGNANT);
        ens.setActif(true);
        ens.setDepartement(departement);
        ens.setSpecialite(specialite);
        return enseignantRepository.save(ens);
    }

    @Transactional
    public Entreprise validerEntreprise(Long entrepriseId, boolean approuver, String motif, Compte coordinateur) {
        Entreprise ent = entrepriseRepository.findById(entrepriseId)
                .orElseThrow(() -> new ResourceNotFoundException("Entreprise introuvable"));
        if (!approuver && (motif == null || motif.isBlank())) {
            throw new BusinessException("Le motif de refus est obligatoire (RG45).");
        }
        ent.setValidee(approuver);
        ent.setMotifRefus(approuver ? null : motif);
        Entreprise saved = entrepriseRepository.save(ent);
        historiqueService.enregistrer("ENTREPRISE", entrepriseId, approuver ? "VALIDEE" : "REFUSEE", motif, coordinateur);
        notificationService.notifier(ent,
                approuver ? "Compte entreprise validé" : "Compte entreprise refusé",
                approuver ? "Votre compte entreprise a été validé. Vous pouvez désormais publier des offres."
                          : "Votre compte entreprise a été refusé. Motif : " + motif);
        return saved;
    }

    @Transactional
    public Etudiant validerEtudiant(Long etudiantId, boolean approuver, String motif, Compte coordinateur) {
        if (!(coordinateur instanceof Coordinateur coord) || coord.getFiliere() == null) {
            throw new AccessDeniedException("Accès réservé aux coordinateurs (RG6).");
        }
        Etudiant etu = etudiantRepository.findById(etudiantId)
                .orElseThrow(() -> new ResourceNotFoundException("Étudiant introuvable"));
        if (etu.getFiliere() == null || !etu.getFiliere().getId().equals(coord.getFiliere().getId())) {
            throw new AccessDeniedException("Accès refusé : cet étudiant n'appartient pas à votre filière (RG6).");
        }
        if (!approuver && (motif == null || motif.isBlank())) {
            throw new BusinessException("Le motif de refus est obligatoire (RG45).");
        }
        String trimmedMotif = approuver ? null : motif.trim();
        etu.setValidee(approuver);
        etu.setMotifRefus(trimmedMotif);
        Etudiant saved = etudiantRepository.save(etu);
        historiqueService.enregistrer("ETUDIANT", etudiantId, approuver ? "VALIDEE" : "REFUSEE", trimmedMotif, coordinateur);
        notificationService.notifier(etu,
                approuver ? "Compte étudiant validé" : "Compte étudiant refusé",
                approuver ? "Votre compte étudiant a été validé par le coordinateur de votre filière. Vous pouvez désormais vous connecter."
                          : "Votre compte étudiant a été refusé. Motif : " + trimmedMotif);
        return saved;
    }

    @Transactional
    public Compte toggleActif(Long compteId, boolean actif, Compte actor) {
        Compte compte = compteRepository.findById(compteId)
                .orElseThrow(() -> new ResourceNotFoundException("Compte introuvable"));
        if (compte.getRole() == Role.COORDINATEUR) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Un coordinateur n'est pas autorisé à activer ou désactiver un compte coordinateur (RG6).");
        }
        if (compte instanceof Etudiant etu && actor instanceof Coordinateur coord
                && !etu.getFiliere().getId().equals(coord.getFiliere().getId())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Accès refusé : cet étudiant n'appartient pas à votre filière (RG6).");
        }
        compte.setActif(actif);
        return compteRepository.save(compte);
    }
}
