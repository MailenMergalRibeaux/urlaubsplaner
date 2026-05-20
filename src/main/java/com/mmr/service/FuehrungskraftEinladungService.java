package com.mmr.service;

import com.mmr.domain.FuehrungskraftEinladung;
import com.mmr.exception.EinladungAbgelaufenException;
import com.mmr.exception.EinladungUngueltigException;
import com.mmr.exception.EinladungVerwendetException;
import com.mmr.repository.FuehrungskraftEinladungRepository;
import lombok.RequiredArgsConstructor;
import org.apache.coyote.BadRequestException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@Transactional
@RequiredArgsConstructor
public class FuehrungskraftEinladungService {
    private final FuehrungskraftEinladungRepository repository;

    public FuehrungskraftEinladung createEinladung(String einladenderMitarbeiterId) {
        FuehrungskraftEinladung einladung = FuehrungskraftEinladung.neu(einladenderMitarbeiterId);
        return repository.save(einladung);
    }

    public FuehrungskraftEinladung consumeEinladung(String code) throws BadRequestException {
        FuehrungskraftEinladung einladung = getOrThrow(code);
        einladung.setEingeloest(true);
        einladung.setEingeloestAm(LocalDateTime.now());
        return repository.save(einladung);
    }

    private FuehrungskraftEinladung getOrThrow(String code) {
        FuehrungskraftEinladung einladung = repository.findByCode(code)
                .orElseThrow(() -> new EinladungUngueltigException(code));
        if (einladung.isEingeloest()) {
            throw new EinladungVerwendetException(code);
        }
        if (einladung.getGueltigBis() != null && einladung.getGueltigBis().isBefore(LocalDateTime.now())) {
            throw new EinladungAbgelaufenException(code);
        }
        return einladung;
    }
}
