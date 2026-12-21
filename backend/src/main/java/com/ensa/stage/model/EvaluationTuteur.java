package com.ensa.stage.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "evaluations_tuteur")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EvaluationTuteur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "convention_id", nullable = false, unique = true)
    private Convention convention;

    @Column(nullable = false)
    private Double noteTechnique;

    @Column(nullable = false)
    private Double noteAutonomie;

    @Column(nullable = false)
    private Double noteCommunication;

    @Column(nullable = false)
    private Double noteIntegration;

    @Column(nullable = false)
    private Double noteGlobale;

    @Column(columnDefinition = "TEXT")
    private String appreciation;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime dateEvaluation;
}
