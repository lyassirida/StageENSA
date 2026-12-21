package com.ensa.stage.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "historique_validations")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class HistoriqueValidation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String entiteType;

    @Column(nullable = false)
    private Long entiteId;

    @Column(nullable = false, length = 50)
    private String action;

    @Column(length = 500)
    private String motif;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "acteur_id", nullable = false)
    private Compte acteur;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime dateAction;
}
