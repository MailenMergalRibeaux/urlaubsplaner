package com.mmr.repository;

import com.mmr.domain.FuehrungskraftEinladung;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FuehrungskraftEinladungRepository extends JpaRepository<FuehrungskraftEinladung, Long> {
    Optional<FuehrungskraftEinladung> findByCode(String code);
}
