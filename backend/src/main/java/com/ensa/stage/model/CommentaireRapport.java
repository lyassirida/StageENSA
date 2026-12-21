package com.ensa.stage.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "commentaires_rapport")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class CommentaireRapport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rapport_id", nullable = false, updatable = false)
    private RapportAvancement rapport;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "auteur_id", nullable = false, updatable = false)
    private Compte auteur;

    @Column(nullable = false, updatable = false, columnDefinition = "TEXT")
    private String contenu;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime dateCommentaire;
}
