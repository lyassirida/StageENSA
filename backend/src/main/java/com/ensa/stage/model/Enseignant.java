package com.ensa.stage.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "enseignants")
@PrimaryKeyJoinColumn(name = "compte_id")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class Enseignant extends Compte {

    @Column(length = 120)
    private String departement;

    @Column(length = 150)
    private String specialite;

    @JsonIgnore
    @Column(name = "nom", length = 80)
    private String enseignantNom;

    @JsonIgnore
    @Column(name = "prenom", length = 80)
    private String enseignantPrenom;

    @PrePersist
    @PreUpdate
    private void syncIdentity() {
        this.enseignantNom = getNom();
        this.enseignantPrenom = getPrenom();
    }
}
