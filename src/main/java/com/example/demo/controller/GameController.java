package com.example.demo.controller;

import java.util.Collections;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.dto.LoginDto;
import com.example.demo.dto.PlayerJoinDto;
import com.example.demo.dto.RegisterDto;
import com.example.demo.model.Player;
import com.example.demo.service.GameService;

/**
 * REST-Controller zur Bereitstellung der Spiel-Schnittstellen (API).
 * Behandelt HTTP-Anfragen für Statusprüfungen, Lobby-Beitritte, Registrierungen und Logins.
 */
@RestController
@RequestMapping("/api/game")
public class GameController {

    private final GameService gameService;

    public GameController(GameService gameService) {
        this.gameService = gameService;
    }

    /**
     * Überprüft, ob das Quiz-Backend aktiv ist und ordnungsgemäß läuft.
     * 
     * @return Eine Bestätigungsmeldung als String, dass das Backend online ist.
     */
    @GetMapping("/status")
    public String getGameStatus() {
        return "Quiz-Backend läuft erfolgreich mit Java 25 und MySQL!";
    }

    /**
     * Ermöglicht einem Spieler das Beitreten zu einer Spiel-Lobby.
     * 
     * @param request Ein DTO-Objekt, das den Benutzernamen und den Lobby-Code enthält.
     * @return Ein ResponseEntity mit dem zugeordneten Player-Objekt.
     */
    @PostMapping("/join")
    public ResponseEntity<Player> joinLobby(@RequestBody PlayerJoinDto request) {
        Player player = gameService.joinLobby(request.getUsername(), request.getLobbyCode());
        return ResponseEntity.ok(player);
    }

    /**
     * Registriert einen neuen Spieler im System.
     * 
     * @param dto Ein RegisterDto mit Benutzername, E-Mail und Passwort.
     * @return Ein ResponseEntity mit dem gespeicherten Player-Objekt oder einer Fehlermeldung bei ungültigen Daten.
     */
    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody RegisterDto dto) {
        try {
            Player player = gameService.registerPlayer(dto.getUsername(), dto.getEmail(), dto.getPassword());
            return ResponseEntity.ok(player);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /**
     * Führt die Authentifizierung eines Spielers durch und generiert einen Zugriffstoken.
     * 
     * @param dto Ein LoginDto mit E-Mail-Adresse und Passwort.
     * @return Ein ResponseEntity mit einer JSON-Map, die das Token enthält, oder Status 401 bei Fehlschlag.
     */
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