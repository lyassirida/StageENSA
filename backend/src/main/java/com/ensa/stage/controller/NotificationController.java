package com.ensa.stage.controller;

import com.ensa.stage.model.Compte;
import com.ensa.stage.model.Notification;
import com.ensa.stage.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final CurrentUserHelper currentUserHelper;

    @GetMapping
    public ResponseEntity<List<NotificationView>> mesNotifications(Authentication auth) {
        Compte c = currentUserHelper.getCompte(auth);
        List<NotificationView> views = notificationService.getMesNotifications(c.getId())
                .stream()
                .map(n -> new NotificationView(n.getId(), n.getTitre(), n.getMessage(), n.isLue(), n.getDateCreation()))
                .toList();
        return ResponseEntity.ok(views);
    }

    public record NotificationView(Long id, String titre, String message, boolean lue, LocalDateTime dateCreation) {}

    @GetMapping("/non-lues")
    public ResponseEntity<Map<String, Long>> nonLues(Authentication auth) {
        Compte c = currentUserHelper.getCompte(auth);
        return ResponseEntity.ok(Map.of("count", notificationService.countNonLues(c.getId())));
    }

    @PostMapping("/{id}/lire")
    public ResponseEntity<?> marquerLue(@PathVariable Long id, Authentication auth) {
        Compte c = currentUserHelper.getCompte(auth);
        notificationService.marquerCommeLue(id, c.getId());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/lire-tout")
    public ResponseEntity<?> marquerToutesLues(Authentication auth) {
        Compte c = currentUserHelper.getCompte(auth);
        notificationService.marquerToutesLues(c.getId());
        return ResponseEntity.ok().build();
    }
}
