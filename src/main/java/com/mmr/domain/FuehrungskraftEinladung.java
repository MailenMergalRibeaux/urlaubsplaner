package com.mmr.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Getter
@Setter
public class FuehrungskraftEinladung {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String code;

    @Column(nullable = false)
    private String einladenderMitarbeiterId;

    @Column(nullable = false, updatable = false)
    @Setter(AccessLevel.NONE)
    private LocalDateTime erstelltAm;

    @Column(nullable = false)
    @Setter(AccessLevel.NONE)
    private LocalDateTime geaendertAm;

    @Column
    private LocalDateTime gueltigBis; // optional

    @Column(nullable = false)
    private boolean eingeloest = false;

    @Column
    private LocalDateTime eingeloestAm;

    @PrePersist
    void prePersist() {
        erstelltAm = LocalDateTime.now();
        geaendertAm = LocalDateTime.now();
        // Wenn noch nicht explizit gesetzt, Standard: 24 Stunden gültig
        if (gueltigBis == null) {
            gueltigBis = erstelltAm.plusHours(24);
        }
    }

    @PreUpdate
    void preUpdate() {
        geaendertAm = LocalDateTime.now();
    }
}
