package com.ensa.stage.controller;

import com.ensa.stage.repository.AnneeUniversitaireRepository;
import com.ensa.stage.repository.EtudiantRepository;
import com.ensa.stage.repository.FiliereRepository;
import com.ensa.stage.repository.OffreStageRepository;
import com.ensa.stage.repository.SalleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class PublicController {

    private final FiliereRepository filiereRepository;
    private final AnneeUniversitaireRepository anneeRepository;
    private final SalleRepository salleRepository;
    private final EtudiantRepository etudiantRepository;
    private final OffreStageRepository offreRepository;

    @GetMapping("/referentiels")
    public ResponseEntity<Map<String, Object>> getReferentiels() {
        return ResponseEntity.ok(Map.of(
                "filieres", filiereRepository.findAll(),
                "annees", anneeRepository.findAll(),
                "salles", salleRepository.findAll(),
                "etudiantsCount", etudiantRepository.count(),
                "offresCount", offreRepository.count()
        ));
    }
}
