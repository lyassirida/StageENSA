package com.ensa.stage.service;

import com.ensa.stage.exception.BusinessException;
import com.ensa.stage.exception.ResourceNotFoundException;
import com.ensa.stage.model.ParametreConfig;
import com.ensa.stage.repository.ParametreConfigRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class ParametreService {

    private static final int MAX_VALUE_LENGTH = 120;
    private static final Pattern INTEGER_PATTERN = Pattern.compile("^-?\\d+$");

    private static final Set<String> STRICTLY_POSITIVE_INT_KEYS = Set.of(
            "DUREE_MIN_INITIATION",
            "DUREE_MAX_INITIATION",
            "DUREE_MIN_ETE",
            "DUREE_MAX_ETE",
            "DUREE_MIN_PFE",
            "DUREE_MAX_PFE",
            "MAX_CANDIDATURES_ACTIVES",
            "DELAI_CONFIRMATION_JOURS",
            "MAX_ENCADREMENTS_PAR_ENSEIGNANT",
            "FREQUENCE_RAPPORT_JOURS",
            "DUREE_SOUTENANCE_MINUTES"
    );

    private static final Set<String> NON_NEGATIVE_INT_KEYS = Set.of(
            "ALERTE_CONVENTION_JOURS",
            "DELAI_APRES_FIN_RAPPORT_JOURS"
    );

    // RG41: PFE final grade weights are fixed by specification (60% jury average / 40% tutor evaluation)
    private static final Set<String> LOCKED_RG41_WEIGHT_KEYS = Set.of(
            "POIDS_JURY_PFE",
            "POIDS_TUTEUR_PFE"
    );

    private static final Map<String, String> MIN_TO_MAX_DURATION_PAIRS = Map.of(
            "DUREE_MIN_INITIATION", "DUREE_MAX_INITIATION",
            "DUREE_MIN_ETE", "DUREE_MAX_ETE",
            "DUREE_MIN_PFE", "DUREE_MAX_PFE"
    );

    private static final Map<String, String> MAX_TO_MIN_DURATION_PAIRS = Map.of(
            "DUREE_MAX_INITIATION", "DUREE_MIN_INITIATION",
            "DUREE_MAX_ETE", "DUREE_MIN_ETE",
            "DUREE_MAX_PFE", "DUREE_MIN_PFE"
    );

    private final ParametreConfigRepository repository;

    public int getInt(String cle, int defaultVal) {
        return repository.findById(cle)
                .map(p -> parseStoredInt(cle, p.getValeur()))
                .orElse(defaultVal);
    }

    public double getDouble(String cle, double defaultVal) {
        return repository.findById(cle)
                .map(p -> parseStoredFiniteDouble(cle, p.getValeur()))
                .orElse(defaultVal);
    }

    public Optional<Integer> findInt(String cle) {
        return repository.findById(cle)
                .map(ParametreConfig::getValeur)
                .flatMap(val -> {
                    if (val == null || val.isBlank()) return Optional.empty();
                    String trimmed = val.trim();
                    if (!INTEGER_PATTERN.matcher(trimmed).matches()) return Optional.empty();
                    try {
                        return Optional.of(Integer.parseInt(trimmed));
                    } catch (NumberFormatException e) {
                        return Optional.empty();
                    }
                });
    }

    public List<ParametreConfig> findAll() {
        return repository.findAll();
    }

    @Transactional
    public ParametreConfig update(String cle, String valeur) {
        ParametreConfig param = repository.findById(cle)
                .orElseThrow(() -> new ResourceNotFoundException("Paramètre introuvable : " + cle));

        if (valeur == null || valeur.isBlank()) {
            throw new BusinessException("La valeur du paramètre '" + cle + "' est obligatoire et ne peut pas être vide.");
        }

        String trimmed = valeur.trim();
        if (trimmed.length() > MAX_VALUE_LENGTH) {
            throw new BusinessException("La valeur du paramètre '" + cle + "' dépasse la longueur maximale autorisée (" + MAX_VALUE_LENGTH + " caractères).");
        }

        if (LOCKED_RG41_WEIGHT_KEYS.contains(cle)) {
            // Validate numeric finiteness first so invalid values get explicit feedback, then block modification per RG41
            parseFiniteDoubleOrThrow(cle, trimmed);
            throw new BusinessException("Les pondérations PFE ('" + cle + "') sont fixées par la règle RG41 (60 % jury / 40 % tuteur) et ne peuvent pas être modifiées.");
        }

        if (STRICTLY_POSITIVE_INT_KEYS.contains(cle) || NON_NEGATIVE_INT_KEYS.contains(cle)) {
            int parsed = parseIntegerInputOrThrow(cle, trimmed);
            if (parsed < 0) {
                throw new BusinessException("Le paramètre '" + cle + "' ne peut pas être négatif.");
            }
            if (STRICTLY_POSITIVE_INT_KEYS.contains(cle) && parsed < 1) {
                throw new BusinessException("Le paramètre '" + cle + "' doit être strictement positif (>= 1).");
            }
            validateDurationPairConsistency(cle, parsed);
            param.setValeur(trimmed);
            return repository.save(param);
        }

        throw new BusinessException("Modification non prise en charge pour le paramètre '" + cle + "'.");
    }

    private int parseStoredInt(String cle, String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessException("Paramètre '" + cle + "' invalide en base de données.");
        }
        String trimmed = raw.trim();
        if (!INTEGER_PATTERN.matcher(trimmed).matches()) {
            throw new BusinessException("Paramètre '" + cle + "' invalide en base de données.");
        }
        try {
            return Integer.parseInt(trimmed);
        } catch (NumberFormatException e) {
            throw new BusinessException("Paramètre '" + cle + "' invalide en base de données.");
        }
    }

    private double parseStoredFiniteDouble(String cle, String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessException("Paramètre '" + cle + "' invalide en base de données.");
        }
        String trimmed = raw.trim();
        try {
            double val = Double.parseDouble(trimmed);
            if (!Double.isFinite(val)) {
                throw new BusinessException("Paramètre '" + cle + "' invalide en base de données.");
            }
            return val;
        } catch (NumberFormatException e) {
            throw new BusinessException("Paramètre '" + cle + "' invalide en base de données.");
        }
    }

    private int parseIntegerInputOrThrow(String cle, String trimmed) {
        if (trimmed.contains(".") || trimmed.contains(",")) {
            throw new BusinessException("Le paramètre '" + cle + "' doit être un nombre entier (valeurs décimales interdites).");
        }
        if (!INTEGER_PATTERN.matcher(trimmed).matches()) {
            throw new BusinessException("Le paramètre '" + cle + "' doit être un nombre entier valide.");
        }
        try {
            return Integer.parseInt(trimmed);
        } catch (NumberFormatException e) {
            throw new BusinessException("Le paramètre '" + cle + "' dépasse la plage d'un entier valide.");
        }
    }

    private double parseFiniteDoubleOrThrow(String cle, String trimmed) {
        double val;
        try {
            val = Double.parseDouble(trimmed);
        } catch (NumberFormatException e) {
            throw new BusinessException("La valeur du paramètre '" + cle + "' doit être un nombre décimal valide.");
        }
        if (!Double.isFinite(val)) {
            throw new BusinessException("La valeur du paramètre '" + cle + "' doit être un nombre fini.");
        }
        return val;
    }

    private void validateDurationPairConsistency(String cle, int candidateValue) {
        if (MIN_TO_MAX_DURATION_PAIRS.containsKey(cle)) {
            String maxKey = MIN_TO_MAX_DURATION_PAIRS.get(cle);
            findInt(maxKey).ifPresent(maxVal -> {
                if (candidateValue > maxVal) {
                    throw new BusinessException(
                            "Incohérence de durée : '" + cle + "' (" + candidateValue + ") ne peut pas dépasser '" + maxKey + "' (" + maxVal + ") (RG8).");
                }
            });
        } else if (MAX_TO_MIN_DURATION_PAIRS.containsKey(cle)) {
            String minKey = MAX_TO_MIN_DURATION_PAIRS.get(cle);
            findInt(minKey).ifPresent(minVal -> {
                if (candidateValue < minVal) {
                    throw new BusinessException(
                            "Incohérence de durée : '" + cle + "' (" + candidateValue + ") ne peut pas être inférieur à '" + minKey + "' (" + minVal + ") (RG8).");
                }
            });
        }
    }
}
