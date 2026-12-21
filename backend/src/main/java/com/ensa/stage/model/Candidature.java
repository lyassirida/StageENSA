package com.ensa.stage.model;

import com.ensa.stage.model.enums.StatutCandidature;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "candidatures", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"etudiant_id", "offre_id"})
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Candidature {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "etudiant_id", nullable = false)
    private Etudiant etudiant;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "offre_id", nullable = false)
    private OffreStage offre;

    private String cvPath;

    @Column(columnDefinition = "TEXT")
    private String lettreMotivation;

    @Column(columnDefinition = "TEXT")
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private StatutCandidature statut = StatutCandidature.SOUMISE;

    @Column(length = 500)
    private String motifRefus;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime dateCandidature;

    private LocalDateTime dateAcceptation;
    private LocalDateTime dateConfirmation;

    @OneToOne(mappedBy = "candidature", cascade = CascadeType.ALL)
    private Entretien entretien;
}
