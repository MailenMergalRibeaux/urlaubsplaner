package com.mmr.controller;

import com.mmr.dto.FuehrungskraftEinladungResponse;
import com.mmr.service.FuehrungskraftEinladungService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/fuehrungskraft")
@RequiredArgsConstructor
public class FuehrungskraftEinladungController {
    private final FuehrungskraftEinladungService service;

    @GetMapping("/einladungen-offen")
    @PreAuthorize("hasRole('FUEHRUNGSKRAFT')")
    public ResponseEntity<List<FuehrungskraftEinladungResponse>> getOffeneEinladungen() {
        return ResponseEntity.ok(service.getOffeneEinladungen());
    }
}
