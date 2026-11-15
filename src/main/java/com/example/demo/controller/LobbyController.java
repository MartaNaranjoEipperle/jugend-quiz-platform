package com.example.demo.controller;

import com.example.demo.model.Lobby;
import com.example.demo.repository.LobbyRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/lobbies")
public class LobbyController {

    private final LobbyRepository lobbyRepository;

    public LobbyController(LobbyRepository lobbyRepository) {
        this.lobbyRepository = lobbyRepository;
    }

    // 1. Neue Lobby erstellen (generiert einen zufälligen Code)
    @PostMapping("/create")
    public ResponseEntity<Lobby> createLobby() {
        String code = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        Lobby lobby = new Lobby(code);
        lobby.setMaxPlayers(10);
        lobbyRepository.save(lobby);
        return ResponseEntity.ok(lobby);
    }
}