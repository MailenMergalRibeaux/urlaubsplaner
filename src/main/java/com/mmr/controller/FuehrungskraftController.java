package com.mmr.controller;

import com.mmr.domain.Rolle;
import com.mmr.dto.FuehrungskraftEinladungResponse;
import com.mmr.dto.InviteCodeResponse;
import com.mmr.service.FuehrungskraftService;
import com.mmr.service.MitarbeiterService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/fuehrungskraft")
@RequiredArgsConstructor
public class FuehrungskraftController {
    private final FuehrungskraftService fuehrungskraftService;
    private final MitarbeiterService mitarbeiterService;

    @GetMapping("/einladungen")
    @PreAuthorize("hasRole('FUEHRUNGSKRAFT')")
    public List<FuehrungskraftEinladungResponse> getOffeneEinladungen() {
        return fuehrungskraftService.getOffeneEinladungen();
    }

    @PostMapping("/invite")
    public InviteCodeResponse inviteFuehrungskraft(Authentication authentication) {
        UserDetails principal = (UserDetails) authentication.getPrincipal();
        var einladender = mitarbeiterService.findByEmail(principal.getUsername());

        if (einladender.rolle() != Rolle.FUEHRUNGSKRAFT) {
            throw new AccessDeniedException("Nur Führungskräfte können andere Führungskräfte erzeugen.");
        }

        var einladung = fuehrungskraftService.createEinladung(einladender.id());
        return new InviteCodeResponse(einladung.getCode());
    }
}
