package com.ensa.stage.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "entretiens")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Entretien {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @OneToOne
    @JoinColumn(name = "candidature_id", nullable = false, unique = true)
    private Candidature candidature;

    @Column(nullable = false)
    private LocalDateTime dateHeure;

    @Column(nullable = false, length = 250)
    private String lieuOuLien;

    @Column(length = 500)
    private String notes;
}
