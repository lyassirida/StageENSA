package com.ensa.stage.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "coordinateurs")
@PrimaryKeyJoinColumn(name = "compte_id")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class Coordinateur extends Compte {

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "filiere_id", nullable = false)
    private Filiere filiere;

    @JsonIgnore
    @Column(name = "nom", length = 80)
    private String coordinateurNom;

    @JsonIgnore
    @Column(name = "prenom", length = 80)
    private String coordinateurPrenom;

    @PrePersist
    @PreUpdate
    private void syncIdentity() {
        this.coordinateurNom = getNom();
        this.coordinateurPrenom = getPrenom();
    }
}
