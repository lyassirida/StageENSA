package com.ensa.stage.service;

import com.ensa.stage.exception.BusinessException;
import com.ensa.stage.exception.ResourceNotFoundException;
import com.ensa.stage.model.AnneeUniversitaire;
import com.ensa.stage.repository.AnneeUniversitaireRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class AnneeUniversitaireService {

    private static final Pattern YEAR_PATTERN = Pattern.compile("(\\d{4})");
    private final AnneeUniversitaireRepository anneeRepository;

    public AnneeUniversitaire getActiveOpenYear() {
        AnneeUniversitaire annee = anneeRepository.findByActiveTrue()
                .orElseThrow(() -> new BusinessException("Aucune année universitaire active."));
        assertNotClosed(annee);
        return annee;
    }

    public AnneeUniversitaire resolveYearForRead(Long anneeId) {
        if (anneeId != null) {
            return anneeRepository.findById(anneeId)
                    .orElseThrow(() -> new ResourceNotFoundException("Année universitaire introuvable."));
        }
        return anneeRepository.findByActiveTrue()
                .or(() -> anneeRepository.findAll().stream()
                        .max(Comparator.comparingInt(AnneeUniversitaireService::extractStartYear)
                                .thenComparing(AnneeUniversitaire::getLibelle, Comparator.nullsFirst(String::compareTo))
                                .thenComparing(AnneeUniversitaire::getId, Comparator.nullsFirst(Long::compareTo))))
                .orElseThrow(() -> new BusinessException("Aucune année universitaire enregistrée."));
    }

    private static int extractStartYear(AnneeUniversitaire annee) {
        if (annee.getLibelle() == null) return Integer.MIN_VALUE;
        Matcher m = YEAR_PATTERN.matcher(annee.getLibelle());
        return m.find() ? Integer.parseInt(m.group(1)) : Integer.MIN_VALUE;
    }

    public void assertNotClosed(AnneeUniversitaire annee) {
        if (annee != null && annee.isCloturee()) {
            throw new BusinessException("Cette année universitaire est clôturée et archivée en lecture seule (RG48).");
        }
    }
}
