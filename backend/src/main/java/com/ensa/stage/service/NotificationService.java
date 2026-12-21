package com.ensa.stage.service;

import com.ensa.stage.model.Compte;
import com.ensa.stage.model.Notification;
import com.ensa.stage.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final JavaMailSender mailSender;

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    @Value("${app.mail.from:noreply@stage-ensa.ma}")
    private String mailFrom;

    public void notifier(Compte destinataire, String titre, String message) {
        if (destinataire == null) return;

        Notification notif = Notification.builder()
                .destinataire(destinataire)
                .titre(titre)
                .message(message)
                .lue(false)
                .build();
        notificationRepository.save(notif);

        if (mailEnabled) {
            try {
                SimpleMailMessage mail = new SimpleMailMessage();
                mail.setFrom(mailFrom);
                mail.setTo(destinataire.getEmail());
                mail.setSubject("[StageENSA] " + titre);
                mail.setText(message);
                mailSender.send(mail);
            } catch (Exception e) {
                log.warn("Échec d'envoi e-mail à {}: {}", destinataire.getEmail(), e.getMessage());
            }
        }
    }

    public boolean notifierSiNonDupliqueDepuis(Compte destinataire, String titre, String message, LocalDateTime since) {
        if (destinataire == null || destinataire.getId() == null) {
            return false;
        }
        boolean alreadySent = notificationRepository
                .existsByDestinataireIdAndTitreAndMessageAndDateCreationGreaterThanEqual(
                        destinataire.getId(), titre, message, since);
        if (alreadySent) {
            return false;
        }
        notifier(destinataire, titre, message);
        return true;
    }

    public List<Notification> getMesNotifications(Long compteId) {
        return notificationRepository.findByDestinataireIdOrderByDateCreationDesc(compteId);
    }

    public long countNonLues(Long compteId) {
        return notificationRepository.countByDestinataireIdAndLueFalse(compteId);
    }

    public void marquerCommeLue(Long notificationId, Long compteId) {
        notificationRepository.findById(notificationId).ifPresent(n -> {
            if (n.getDestinataire().getId().equals(compteId)) {
                n.setLue(true);
                notificationRepository.save(n);
            }
        });
    }

    public void marquerToutesLues(Long compteId) {
        List<Notification> list = notificationRepository.findByDestinataireIdOrderByDateCreationDesc(compteId);
        list.forEach(n -> n.setLue(true));
        notificationRepository.saveAll(list);
    }
}
