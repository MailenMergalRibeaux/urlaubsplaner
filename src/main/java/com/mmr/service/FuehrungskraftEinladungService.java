package com.mmr.service;

import com.mmr.domain.FuehrungskraftEinladung;
import com.mmr.dto.FuehrungskraftEinladungResponse;
import com.mmr.exception.EinladungAbgelaufenException;
import com.mmr.exception.EinladungUngueltigException;
import com.mmr.exception.EinladungVerwendetException;
import com.mmr.repository.FuehrungskraftEinladungRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional
@RequiredArgsConstructor
public class FuehrungskraftEinladungService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 5;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final FuehrungskraftEinladungRepository repository;

    public FuehrungskraftEinladung createEinladung(String einladenderMitarbeiterId) {
        FuehrungskraftEinladung einladung = new FuehrungskraftEinladung();
        einladung.setEinladenderMitarbeiterId(einladenderMitarbeiterId);
        einladung.setCode(this.generateCode());
        return repository.save(einladung);
    }

    public FuehrungskraftEinladung consumeEinladung(String code) {
        FuehrungskraftEinladung einladung = getOrThrow(code);
        einladung.setEingeloest(true);
        einladung.setEingeloestAm(LocalDateTime.now());
        return repository.save(einladung);
    }

    @Transactional(readOnly = true)
    public List<FuehrungskraftEinladungResponse> getOffeneEinladungen() {
        return repository.findAllByEingeloestFalseAndGueltigBisAfter(LocalDateTime.now())
                .stream()
                .map(e -> new FuehrungskraftEinladungResponse(
                        e.getId(),
                        e.getCode(),
                        e.getEinladenderMitarbeiterId(),
                        e.getErstelltAm(),
                        e.getGueltigBis(),
                        e.isEingeloest(),
                        e.getEingeloestAm()
                ))
                .toList();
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

    private String generateCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            int idx = RANDOM.nextInt(ALPHABET.length());
            sb.append(ALPHABET.charAt(idx));
        }
        return sb.toString();
    }
}
