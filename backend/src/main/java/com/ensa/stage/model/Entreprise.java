package com.ensa.stage.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "entreprises")
@PrimaryKeyJoinColumn(name = "compte_id")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class Entreprise extends Compte {

    @Column(nullable = false, length = 150)
    private String raisonSociale;

    @Column(nullable = false, length = 100)
    private String secteur;

    @Column(nullable = false, length = 80)
    private String ville;

    @Column(nullable = false, length = 120)
    private String responsable;

    @Column(length = 250)
    private String adresse;

    @Column(length = 250)
    private String siteWeb;

    @Column(nullable = false)
    private boolean validee = false;

    @Column(length = 500)
    private String motifRefus;

    @JsonIgnore
    @Column(name = "nom", length = 150)
    private String entrepriseNom;

    @PrePersist
    @PreUpdate
    private void syncIdentity() {
        this.entrepriseNom = (getNom() != null && !getNom().isBlank()) ? getNom() : raisonSociale;
    }
}
