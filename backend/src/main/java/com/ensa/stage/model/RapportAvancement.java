package com.ensa.stage.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "rapports_avancement")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class RapportAvancement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "convention_id", nullable = false)
    private Convention convention;

    @Column(nullable = false, length = 180)
    private String titre;

    @Column(columnDefinition = "TEXT")
    private String resume;

    @Column(nullable = false)
    private String fichierPath;

    @Column(nullable = false)
    @Builder.Default
    private boolean estFinal = false;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime dateDepot;

    @OneToMany(mappedBy = "rapport", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    @OrderBy("dateCommentaire ASC")
    @Builder.Default
    private List<CommentaireRapport> commentaires = new ArrayList<>();
}
