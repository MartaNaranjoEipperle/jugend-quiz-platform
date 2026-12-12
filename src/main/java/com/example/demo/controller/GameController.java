package com.example.demo.controller;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.dto.PlayerDto;
import com.example.demo.model.Frage;
import com.example.demo.repository.FrageRepository;
import com.example.demo.service.ActiveGameState;
import com.example.demo.service.GameService;

/**
 * Spielbezogene Endpunkte: Status, Spielstand, Fragen, Bilder, Highscores.
 * (Lobby- und Benutzer-Endpunkte liegen in LobbyController bzw. UserController.)
 */
@RestController
@RequestMapping("/api/game")
public class GameController {

    private static final String IMAGE_DIR = "static/images/";

    private final GameService gameService;
    private final FrageRepository frageRepository;

    public GameController(GameService gameService, FrageRepository frageRepository) {
        this.gameService = gameService;
        this.frageRepository = frageRepository;
    }

    @GetMapping("/status")
    public String getGameStatus() {
        return "Quiz-Backend läuft erfolgreich mit Java 25 und MySQL!";
    }

    /** Aktueller Spielstand (Runde, Punktestand) einer laufenden Partie. */
    @GetMapping("/{lobbyCode}/state")
    public ResponseEntity<?> getGameState(@PathVariable("lobbyCode") String lobbyCode) {
        ActiveGameState state = gameService.getActiveGameState(lobbyCode);
        if (state == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(Map.of(
                "lobbyCode", state.getLobbyCode(),
                "aktuelleRunde", state.getAktuelleRundenIndex() + 1,
                "gesamtRunden", state.getGesamtRunden(),
                "punktestand", state.getPunktestand()
        ));
    }

    /** Alle Fragen (wird vom Client vorab geladen). */
    @GetMapping("/questions")
    public ResponseEntity<List<Frage>> getQuestions() {
        return ResponseEntity.ok(frageRepository.findAll());
    }

    /** Highscore-Liste: die 10 Spieler mit dem höchsten Gesamtscore (ohne vertrauliche Daten). */
    @GetMapping("/highscores")
    public ResponseEntity<List<PlayerDto>> getHighscores() {
        return ResponseEntity.ok(gameService.getHighscores());
    }

    /** Liefert das Bild zu einer Frage (Dateiname aus {@link Frage#getBilddatei()}). */
    @GetMapping("/images/{filename:.+}")
    public ResponseEntity<Resource> getImage(@PathVariable("filename") String filename) throws IOException {
        if (filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            return ResponseEntity.badRequest().build();
        }
        Resource image = new ClassPathResource(IMAGE_DIR + filename);
        if (!image.exists()) {
            return ResponseEntity.notFound().build();
        }
        MediaType type = MediaTypeFactory.getMediaType(image).orElse(MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok().contentType(type).body(image);
    }
}
