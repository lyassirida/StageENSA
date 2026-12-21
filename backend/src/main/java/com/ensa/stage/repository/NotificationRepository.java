package com.ensa.stage.repository;

import com.ensa.stage.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByDestinataireIdOrderByDateCreationDesc(Long destinataireId);
    long countByDestinataireIdAndLueFalse(Long destinataireId);
    boolean existsByDestinataireIdAndTitreAndMessageAndDateCreationGreaterThanEqual(
            Long destinataireId, String titre, String message, LocalDateTime since);
}
