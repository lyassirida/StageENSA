package com.ensa.stage.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "annees_universitaires")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AnneeUniversitaire {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String libelle;

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false)
    private boolean cloturee = false;

    private LocalDateTime dateCloture;
}
