package com.mmr.controller;

import com.mmr.dto.*;
import com.mmr.service.FuehrungskraftService;
import com.mmr.service.MitarbeiterService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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
    private final MitarbeiterService mitarbeiterService;
    private final FuehrungskraftService fuehrungskraftService;

    @PostMapping("/login")
    public MitarbeiterResponse login(@Valid @RequestBody LoginRequest request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.email(), request.passwort()));
        } catch (AuthenticationException ex) {
            throw new BadCredentialsException("Ungueltige Anmeldedaten");
        }
        return mitarbeiterService.findByEmail(request.email());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public MitarbeiterResponse register(@Valid @RequestBody RegisterFuehrungskraftRequest request) {
        if (request.inviteCode() == null || request.inviteCode().isBlank()) {
            throw new AccessDeniedException("Registrierung als Führungskraft ist nur mit Einladungscode möglich.");
        }
        return fuehrungskraftService.registriereFuehrungskraftMitEinladung(request);
    }

    @PostMapping("/change-password")
    public MitarbeiterResponse changePassword(@Valid @RequestBody PasswortAenderungRequest request,
                                              Authentication authentication) {
        UserDetails principal = (UserDetails) authentication.getPrincipal();
        String email = principal.getUsername();
        var mitarbeiter = mitarbeiterService.findByEmail(email);
        mitarbeiterService.aenderePasswort(mitarbeiter.id(), request.altesPasswort(), request.neuesPasswort());

        return mitarbeiterService.findByEmail(email);
    }
}
