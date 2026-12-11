package com.example.demo.controller;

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

import com.example.demo.dto.LobbySummaryDto;
import com.example.demo.dto.PlayerDto;
import com.example.demo.dto.PlayerJoinDto;
import com.example.demo.model.Lobby;
import com.example.demo.model.Player;
import com.example.demo.repository.LobbyRepository;
import com.example.demo.service.GameService;

/**
 * Alle lobbybezogenen Endpunkte: erstellen, auflisten, beitreten, verlassen.
 */
@RestController
@RequestMapping("/api/lobbies")
public class LobbyController {

    private final LobbyRepository lobbyRepository;
    private final GameService gameService;

    public LobbyController(LobbyRepository lobbyRepository, GameService gameService) {
        this.lobbyRepository = lobbyRepository;
        this.gameService = gameService;
    }

    /** Alle Lobbys im Status WAITING (offene Lobbys). */
    @GetMapping
    public ResponseEntity<List<LobbySummaryDto>> getOpenLobbies() {
        List<LobbySummaryDto> openLobbies = lobbyRepository.findAll().stream()
                .filter(l -> l.getStatus() == Lobby.LobbyStatus.WAITING)
                .map(this::toSummary)
                .toList();
        return ResponseEntity.ok(openLobbies);
    }

    /** Erstellt eine Lobby mit zufälligem 6-stelligem Code. */
    @PostMapping("/create")
    public ResponseEntity<LobbySummaryDto> createLobby(@RequestParam(defaultValue = "4") int maxPlayers) {
        String code = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        Lobby lobby = new Lobby(code);
        lobby.setMaxPlayers(maxPlayers);
        Lobby saved = lobbyRepository.save(lobby);
        gameService.markLobbyCreated(saved.getLobbyCode());
        return ResponseEntity.ok(toSummary(saved));
    }

    @GetMapping("/{lobbyCode}")
    public ResponseEntity<LobbySummaryDto> getLobby(@PathVariable("lobbyCode") String lobbyCode) {
        return lobbyRepository.findByLobbyCode(lobbyCode)
                .map(l -> ResponseEntity.ok(toSummary(l)))
                .orElse(ResponseEntity.notFound().build());
    }

    /** Spieler tritt einer Lobby bei (Matching). */
    @PostMapping("/join")
    public ResponseEntity<?> joinLobby(@RequestBody PlayerJoinDto request) {
        try {
            Player player = gameService.joinLobby(request.getUsername(), request.getLobbyCode());
            return ResponseEntity.ok(PlayerDto.from(player));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /** Spieler verlässt eine Lobby. */
    @PostMapping("/leave")
    public ResponseEntity<?> leaveLobby(@RequestBody PlayerJoinDto request) {
        try {
            gameService.leaveLobby(request.getUsername(), request.getLobbyCode());
            return ResponseEntity.ok(Map.of("status", "LEFT"));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    private LobbySummaryDto toSummary(Lobby l) {
        List<String> playerNames = l.getPlayers().stream()
                .map(Player::getUsername)
                .toList();
        Long secondsUntilExpiry = gameService.getSecondsUntilExpiry(l.getLobbyCode(), playerNames.size());
        return new LobbySummaryDto(
                l.getLobbyCode(),
                l.getStatus().name(),
                l.getMaxPlayers(),
                playerNames,
                secondsUntilExpiry);
    }
}
