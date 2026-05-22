package com.mmr.repository;

import com.mmr.domain.AntragStatus;
import com.mmr.domain.UrlaubsAntrag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public interface UrlaubsAntragRepository extends JpaRepository<UrlaubsAntrag, Long> {

    List<UrlaubsAntrag> findByMitarbeiterId(String mitarbeiterId);

    List<UrlaubsAntrag> findByStatus(AntragStatus status);

    // Überschneidung prüfen für neuen Antrag
    @Query("""
           SELECT CASE WHEN COUNT(a) > 0 THEN true ELSE false END
           FROM UrlaubsAntrag a
           WHERE a.mitarbeiterId = :mitarbeiterId
             AND a.status IN :status
             AND a.startdatum <= :enddatum
             AND a.enddatum >= :startdatum
           """)
    boolean existsOverlappingForMitarbeiterAndStatusIn(String mitarbeiterId,
                                                       LocalDate startdatum,
                                                       LocalDate enddatum,
                                                       Set<AntragStatus> status);

    // Überschneidung prüfen, eigenen Antrag ausschließen (für Updates)
    @Query("""
           SELECT CASE WHEN COUNT(a) > 0 THEN true ELSE false END
           FROM UrlaubsAntrag a
           WHERE a.mitarbeiterId = :mitarbeiterId
             AND a.id <> :antragId
             AND a.status IN :status
             AND a.startdatum <= :enddatum
             AND a.enddatum >= :startdatum
           """)
    boolean existsOverlappingOtherAntraege(
            String mitarbeiterId,
            Long antragId,
            LocalDate startdatum,
            LocalDate enddatum,
            Set<AntragStatus> status
    );
}

