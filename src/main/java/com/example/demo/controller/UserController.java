package com.example.demo.controller;

import java.util.Collections;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.dto.LoginDto;
import com.example.demo.dto.PlayerDto;
import com.example.demo.dto.PlayerJoinDto;
import com.example.demo.dto.RegisterDto;
import com.example.demo.model.Player;
import com.example.demo.security.CustomUserDetails;
import com.example.demo.service.GameService;

/**
 * Benutzerbezogene REST-Endpunkte (JSON) für API-Clients.
 * <p>
 * Abgrenzung zu {@link ViewController}: Der ViewController bedient die
 * Thymeleaf-Formulare im Browser (HTML bzw. Redirect, Session-Login über
 * Spring Security). Dieser Controller liefert JSON und ein JWT. Beide nutzen
 * dieselbe Logik in {@link GameService#registerPlayer}.
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final GameService gameService;

    public UserController(GameService gameService) {
        this.gameService = gameService;
    }

    /** Registrierung per JSON. */
    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody RegisterDto dto) {
        try {
            Player player = gameService.registerPlayer(dto.getUsername(), dto.getEmail(), dto.getPassword());
            return ResponseEntity.ok(PlayerDto.from(player));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /** Login per JSON; liefert ein JWT oder HTTP 401. */
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginDto dto) {
        try {
            String token = gameService.loginPlayer(dto.getEmail(), dto.getPassword());
            return ResponseEntity.ok(Collections.singletonMap("token", token));
        } catch (RuntimeException e) {
            return ResponseEntity.status(401).body(e.getMessage());
        }
    }

    /** Logout: entfernt den Spieler aus seiner Lobby. */
    @PostMapping("/logout")
    public ResponseEntity<?> logout(@RequestBody(required = false) PlayerJoinDto request,
                                    Authentication authentication) {
        try {
            String username = request != null ? request.getUsername() : null;
            if (authentication != null && authentication.getPrincipal() instanceof CustomUserDetails details) {
                username = details.getPlayer().getUsername(); // angemeldet: nur den eigenen Account abmelden
            }
            String lobbyCode = request != null ? request.getLobbyCode() : null;
            gameService.logoutPlayer(username, lobbyCode);
            return ResponseEntity.ok(Map.of("status", "LOGGED_OUT"));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /** Lebenszeichen des Clients (verhindert Inaktivitäts-Abmeldung) und Prüfung, ob die Session noch gültig ist. */
    @PostMapping("/heartbeat")
    public ResponseEntity<?> heartbeat(@RequestBody PlayerJoinDto request, Authentication authentication) {
        if (request != null && request.getUsername() != null && !request.getUsername().isBlank()) {
            gameService.touchPlayerActivity(request.getUsername());
        }
        boolean authenticated = authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
        return ResponseEntity.ok(Map.of("status", "OK", "authenticated", authenticated));
    }
}
