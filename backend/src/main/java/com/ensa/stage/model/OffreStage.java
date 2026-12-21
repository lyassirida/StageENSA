package com.ensa.stage.model;

import com.ensa.stage.model.enums.StatutOffre;
import com.ensa.stage.model.enums.TypeOffre;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "offres_stage")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class OffreStage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 180)
    private String titre;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(columnDefinition = "TEXT")
    private String descriptionComplementaire;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private TypeOffre type;

    @Column(nullable = false)
    private Integer dureeMois;

    @Column(nullable = false)
    private LocalDate dateDebut;

    @Column(nullable = false)
    private LocalDate dateFin;

    @Column(nullable = false, length = 120)
    private String lieu;

    @Column(length = 500)
    private String competencesDemandees;

    @Column(nullable = false)
    private Integer nombrePlaces;

    @Column(nullable = false)
    private LocalDate dateLimite;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private StatutOffre statut = StatutOffre.BROUILLON;

    @Column(length = 500)
    private String motifRefus;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "entreprise_id", nullable = false)
    private Entreprise entreprise;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "annee_universitaire_id", nullable = false)
    private AnneeUniversitaire anneeUniversitaire;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
        name = "offre_filieres",
        joinColumns = @JoinColumn(name = "offre_id"),
        inverseJoinColumns = @JoinColumn(name = "filiere_id")
    )
    @Builder.Default
    private Set<Filiere> filieresConcernees = new HashSet<>();

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime dateCreation;
}
