package com.mmr.controller;

import com.mmr.domain.Rolle;
import com.mmr.dto.*;
import com.mmr.exception.MitarbeiterNotFoundException;
import com.mmr.repository.MitarbeiterRepository;
import com.mmr.service.FuehrungskraftEinladungService;
import com.mmr.service.MitarbeiterService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final MitarbeiterRepository repository;
    private final MitarbeiterService mitarbeiterService;
    private final FuehrungskraftEinladungService einladungService;

    @PostMapping("/login")
    public MitarbeiterResponse login(@Valid @RequestBody LoginRequest request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.email(), request.passwort()));
        } catch (AuthenticationException ex) {
            throw new BadCredentialsException("Ungueltige Anmeldedaten");
        }
        return repository.findByEmail(request.email())
                .map(MitarbeiterResponse::from)
                .orElseThrow(() -> new MitarbeiterNotFoundException(request.email()));
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public MitarbeiterResponse register(@Valid @RequestBody RegisterFuehrungskraftRequest request) {
        if (request.inviteCode() == null || request.inviteCode().isBlank()) {
            throw new AccessDeniedException("Registrierung als Fuehrungskraft ist nur mit Einladungscode moeglich.");
        }
        var einladung = einladungService.consumeEinladung(request.inviteCode());
        // einladender FK ist der Vorgesetzte der neuen FK
        String vorgesetzterId = einladung.getEinladenderMitarbeiterId();
        return mitarbeiterService.registriereFuehrungskraft(request, vorgesetzterId);
    }

    @PostMapping("/change-password")
    public MitarbeiterResponse changePassword(@Valid @RequestBody PasswortAenderungRequest request,
                                              Authentication authentication) {
        UserDetails principal = (UserDetails) authentication.getPrincipal();
        String email = principal.getUsername();
        var mitarbeiter = repository.findByEmail(email)
                .orElseThrow(() -> new MitarbeiterNotFoundException(email));
        mitarbeiterService.aenderePasswort(mitarbeiter.getId(), request.altesPasswort(), request.neuesPasswort());
        return MitarbeiterResponse.from(repository.findByEmail(email).orElseThrow());
    }

    @PostMapping("/invite-fuehrungskraft")
    public InviteCodeResponse inviteFuehrungskraft(Authentication authentication) {
        UserDetails principal = (UserDetails) authentication.getPrincipal();
        String email = principal.getUsername();

        var einladender = repository.findByEmail(email)
                .orElseThrow(() -> new MitarbeiterNotFoundException(email));

        if (einladender.getRolle() != Rolle.FUEHRUNGSKRAFT) {
            throw new AccessDeniedException("Nur Fuehrungskraefte koennen Einladungscodes erzeugen.");
        }

        var einladung = einladungService.createEinladung(einladender.getId());
        return new InviteCodeResponse(einladung.getCode());
    }
}
