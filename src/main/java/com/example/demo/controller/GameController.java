package com.example.demo.controller;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.dto.LoginDto;
import com.example.demo.dto.PlayerJoinDto;
import com.example.demo.dto.RegisterDto;
import com.example.demo.model.Frage;
import com.example.demo.model.Lobby;
import com.example.demo.model.Player;
import com.example.demo.repository.FrageRepository;
import com.example.demo.repository.LobbyRepository;
import com.example.demo.service.ActiveGameState;
import com.example.demo.service.GameService;

@RestController
@RequestMapping("/api/game")
public class GameController {

    private final GameService gameService;
    private final LobbyRepository lobbyRepository;
    private final FrageRepository frageRepository;

    public GameController(GameService gameService,
                          LobbyRepository lobbyRepository,
                          FrageRepository frageRepository) {
        this.gameService = gameService;
        this.lobbyRepository = lobbyRepository;
        this.frageRepository = frageRepository;
    }

    @GetMapping("/status")
    public String getGameStatus() {
        return "Quiz-Backend läuft erfolgreich mit Java 25 und MySQL!";
    }

    @PostMapping("/lobby/create")
    public ResponseEntity<Lobby> createLobby(@RequestParam(defaultValue = "4") int maxPlayers) {
        String code = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        Lobby lobby = new Lobby(code);
        lobby.setMaxPlayers(maxPlayers);
        return ResponseEntity.ok(lobbyRepository.save(lobby));
    }

    @PostMapping("/join")
    public ResponseEntity<Player> joinLobby(@RequestBody PlayerJoinDto request) {
        Player player = gameService.joinLobby(request.getUsername(), request.getLobbyCode());
        return ResponseEntity.ok(player);
    }

    @GetMapping("/lobby/{lobbyCode}")
    public ResponseEntity<Lobby> getLobby(@PathVariable("lobbyCode") String lobbyCode) {
        return lobbyRepository.findByLobbyCode(lobbyCode)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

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

    @GetMapping("/questions")
    public ResponseEntity<List<Frage>> getQuestions() {
        return ResponseEntity.ok(frageRepository.findAll());
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody RegisterDto dto) {
        try {
            Player player = gameService.registerPlayer(dto.getUsername(), dto.getEmail(), dto.getPassword());
            return ResponseEntity.ok(player);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginDto dto) {
        try {
            String token = gameService.loginPlayer(dto.getEmail(), dto.getPassword());
            return ResponseEntity.ok(Collections.singletonMap("token", token));
        } catch (RuntimeException e) {
            return ResponseEntity.status(401).body(e.getMessage());
        }
    }
}