package com.example.demo.service;

import com.example.demo.model.Lobby;
import com.example.demo.model.Player;
import com.example.demo.repository.LobbyRepository;
import com.example.demo.repository.PlayerRepository;
import com.example.demo.security.JwtUtil;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GameService {

    private final LobbyRepository lobbyRepository;
    private final PlayerRepository playerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil; // Neu: JWT Utility injizieren

    public GameService(LobbyRepository lobbyRepository, 
                       PlayerRepository playerRepository, 
                       PasswordEncoder passwordEncoder,
                       JwtUtil jwtUtil) {
        this.lobbyRepository = lobbyRepository;
        this.playerRepository = playerRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    // Spieler registrieren mit verschlüsseltem Passwort
    @Transactional
    public Player registerPlayer(String username, String email, String rawPassword) {
        if (playerRepository.findByEmail(email).isPresent()) {
            throw new RuntimeException("E-Mail wird bereits verwendet!");
        }

        String encodedPassword = passwordEncoder.encode(rawPassword);
        Player player = new Player(username, email, encodedPassword);
        return playerRepository.save(player);
    }

    // Neu: Spieler einloggen und JWT-Token zurückgeben
    public String loginPlayer(String email, String rawPassword) {
        Player player = playerRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Spieler mit dieser E-Mail wurde nicht gefunden!"));

        if (!passwordEncoder.matches(rawPassword, player.getPassword())) {
            throw new RuntimeException("Falsches Passwort!");
        }

        // Token generieren und zurückgeben
        return jwtUtil.generateToken(player.getEmail());
    }

    // Bestehender Join-Lobby-Endpunkt
    @Transactional
    public Player joinLobby(String username, String lobbyCode) {
        Lobby lobby = lobbyRepository.findByLobbyCode(lobbyCode)
                .orElseGet(() -> lobbyRepository.save(new Lobby(lobbyCode)));

        Player player = playerRepository.findByUsername(username)
                .orElseGet(() -> playerRepository.save(new Player(username, username + "@quiz.com", passwordEncoder.encode("default123"))));

        lobby.addPlayer(player);
        return playerRepository.save(player);
    }
}