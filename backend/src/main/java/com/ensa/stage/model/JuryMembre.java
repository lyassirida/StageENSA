package com.ensa.stage.model;

import com.ensa.stage.model.enums.RoleJury;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "jury_membres", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"soutenance_id", "enseignant_id"})
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class JuryMembre {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "soutenance_id", nullable = false)
    private Soutenance soutenance;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "enseignant_id", nullable = false)
    private Enseignant enseignant;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RoleJury roleJury;

    private Double note;
}
