package com.ensa.stage.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "parametres_config")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ParametreConfig {

    @Id
    @Column(length = 80)
    private String cle;

    @Column(nullable = false, length = 120)
    private String valeur;

    @Column(length = 255)
    private String description;
}
