package com.ensa.stage.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "soutenances")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Soutenance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "convention_id", nullable = false, unique = true)
    private Convention convention;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "salle_id", nullable = false)
    private Salle salle;

    @Column(nullable = false)
    private LocalDate dateSoutenance;

    @Column(nullable = false)
    private LocalTime heureDebut;

    @Column(nullable = false)
    private Integer dureeMinutes = 45;

    private Double noteFinale;

    @Column(length = 30)
    private String mention;

    private Boolean admis;

    @Column(nullable = false)
    @Builder.Default
    private boolean pvValide = false;

    @Column(nullable = false)
    @Builder.Default
    private boolean notesVerrouillees = false;

    private String pvPdfPath;

    @OneToMany(mappedBy = "soutenance", cascade = CascadeType.ALL, fetch = FetchType.EAGER, orphanRemoval = true)
    @Builder.Default
    private List<JuryMembre> jury = new ArrayList<>();
}
