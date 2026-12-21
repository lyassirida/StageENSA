package com.ensa.stage.model;

import com.ensa.stage.model.enums.StatutConvention;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "conventions")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Convention {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, length = 30)
    private String numeroUnique;

    @OneToOne
    @JoinColumn(name = "candidature_id", nullable = false, unique = true)
    private Candidature candidature;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "etudiant_id", nullable = false)
    private Etudiant etudiant;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "entreprise_id", nullable = false)
    private Entreprise entreprise;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "encadrant_id")
    private Enseignant encadrant;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "annee_universitaire_id", nullable = false)
    private AnneeUniversitaire anneeUniversitaire;

    @Column(length = 120)
    private String tuteurEntreprise;

    @Column(length = 150)
    private String tuteurEmail;

    @Column(length = 30)
    private String tuteurTelephone;

    @Column(length = 250)
    private String sujet;

    @Column(columnDefinition = "TEXT")
    private String missions;

    @Column(nullable = false)
    @Builder.Default
    private boolean gratificationPrevue = false;

    private BigDecimal montantGratification;

    @Column(nullable = false)
    private LocalDate dateDebut;

    @Column(nullable = false)
    private LocalDate dateFin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private StatutConvention statut = StatutConvention.BROUILLON;

    @Column(length = 500)
    private String motifRefus;

    private String pdfPath;
    private String signedPdfPath;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime dateCreation;

    private LocalDateTime dateValidation;
    private LocalDateTime dateSignature;
}
