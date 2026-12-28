package com.ensa.stage.repository;

import com.ensa.stage.model.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {

    @Query("SELECT m FROM Message m WHERE " +
           "(m.expediteur.id = :u1 AND m.destinataire.id = :u2) OR " +
           "(m.expediteur.id = :u2 AND m.destinataire.id = :u1) " +
           "ORDER BY m.dateEnvoi ASC, m.id ASC")
    List<Message> findConversation(@Param("u1") Long userId1, @Param("u2") Long userId2);

    @Query("SELECT COUNT(m) FROM Message m WHERE m.destinataire.id = :userId AND m.lu = false")
    long countNonLus(@Param("userId") Long userId);

    @Query("SELECT COUNT(m) FROM Message m WHERE m.expediteur.id = :senderId AND m.destinataire.id = :userId AND m.lu = false")
    long countNonLusFrom(@Param("senderId") Long senderId, @Param("userId") Long userId);

    @Modifying
    @Query("UPDATE Message m SET m.lu = true WHERE m.expediteur.id = :senderId AND m.destinataire.id = :userId AND m.lu = false")
    int markConversationRead(@Param("senderId") Long senderId, @Param("userId") Long userId);

    @Query("SELECT m FROM Message m WHERE m.expediteur.id = :userId OR m.destinataire.id = :userId ORDER BY m.dateEnvoi DESC, m.id DESC")
    List<Message> findAllForUser(@Param("userId") Long userId);
}
