package com.example.demo.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.dto.StatistikDto;
import com.example.demo.security.CustomUserDetails;
import com.example.demo.service.StatistikService;

/** Persönliche Statistik und Spielhistorie des angemeldeten Spielers. */
@RestController
@RequestMapping("/api/stats")
public class StatsController {

    private final StatistikService statistikService;

    public StatsController(StatistikService statistikService) {
        this.statistikService = statistikService;
    }

    /** Eigene Statistik inklusive der letzten 10 Partien. */
    @GetMapping("/me")
    public ResponseEntity<StatistikDto> me(@AuthenticationPrincipal CustomUserDetails user) {
        return ResponseEntity.ok(statistikService.getStatistik(user.getPlayer().getId(), 10));
    }
}
