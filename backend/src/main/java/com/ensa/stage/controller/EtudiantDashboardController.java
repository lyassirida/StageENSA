package com.ensa.stage.controller;

import com.ensa.stage.model.Compte;
import com.ensa.stage.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/etudiant")
@PreAuthorize("hasRole('ETUDIANT')")
@RequiredArgsConstructor
public class EtudiantDashboardController {

    private final DashboardService dashboardService;
    private final CurrentUserHelper currentUserHelper;

    @GetMapping("/echeances")
    public ResponseEntity<DashboardService.EtudiantEcheancesView> getEcheances(Authentication auth) {
        Compte student = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(dashboardService.getEtudiantEcheances(student.getId()));
    }
}
