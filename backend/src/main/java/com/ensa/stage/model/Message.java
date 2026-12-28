package com.ensa.stage.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "messages",
    indexes = {
        @Index(name = "idx_messages_expediteur_dest", columnList = "expediteur_id,destinataire_id,date_envoi"),
        @Index(name = "idx_messages_dest_lu", columnList = "destinataire_id,lu")
    }
)
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Message {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "expediteur_id", nullable = false)
    private Compte expediteur;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "destinataire_id", nullable = false)
    private Compte destinataire;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String contenu;

    @Column(length = 500)
    private String pieceJointePath;

    @Column(length = 255)
    private String pieceJointeNom;

    @Column(length = 120)
    private String pieceJointeType;

    private Long pieceJointeTaille;

    @Column(nullable = false)
    @Builder.Default
    private boolean lu = false;

    @CreationTimestamp
    @Column(name = "date_envoi", updatable = false)
    private LocalDateTime dateEnvoi;
}
