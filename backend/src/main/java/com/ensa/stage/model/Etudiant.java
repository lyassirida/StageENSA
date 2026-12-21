package com.ensa.stage.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "etudiants")
@PrimaryKeyJoinColumn(name = "compte_id")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class Etudiant extends Compte {

    @Column(nullable = false, unique = true, length = 40)
    private String numeroEtudiant;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "filiere_id", nullable = false)
    private Filiere filiere;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "annee_universitaire_id", nullable = false)
    private AnneeUniversitaire anneeUniversitaire;

    @Column(nullable = false)
    private Integer anneeEtude;

    private String cvPath;

    @Column(length = 500)
    private String competences;

    @Column(length = 500)
    private String liensProfessionnels;

    @Column(nullable = false)
    private boolean validee = false;

    @Column(length = 500)
    private String motifRefus;

    @JsonIgnore
    @Column(name = "nom", length = 80)
    private String etudiantNom;

    @JsonIgnore
    @Column(name = "prenom", length = 80)
    private String etudiantPrenom;

    @PrePersist
    @PreUpdate
    private void syncIdentity() {
        this.etudiantNom = getNom();
        this.etudiantPrenom = getPrenom();
    }
}
