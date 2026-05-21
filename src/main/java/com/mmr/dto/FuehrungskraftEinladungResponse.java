package com.mmr.dto;

import java.time.LocalDateTime;

public record FuehrungskraftEinladungResponse(
        Long id,
        String code,
        String einladenderMitarbeiterId,
        LocalDateTime erstelltAm,
        LocalDateTime gueltigBis,
        boolean eingeloest,
        LocalDateTime eingeloestAm
) {
}
