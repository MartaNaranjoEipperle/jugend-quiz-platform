package com.example.demo.service;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.demo.model.Antwortoption;
import com.example.demo.model.Frage;
import com.example.demo.model.GegebeneAntwort;
import com.example.demo.model.Lobby;
import com.example.demo.model.Player;
import com.example.demo.model.Runde;
import com.example.demo.repository.FrageRepository;
import com.example.demo.repository.LobbyRepository;
import com.example.demo.repository.PlayerRepository;
import com.example.demo.security.JwtUtil;

@Service
public class GameService {

    private final LobbyRepository lobbyRepository;
    private final PlayerRepository playerRepository;
    private final FrageRepository frageRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    // Aktive Spiele im RAM, Schlüssel = lobbyCode
    private final Map<String, ActiveGameState> activeGames = new ConcurrentHashMap<>();
    // Host pro Lobby, Schlüssel = lobbyCode, Wert = username des Hosts
    private final Map<String, String> lobbyHosts = new ConcurrentHashMap<>();

    public GameService(LobbyRepository lobbyRepository,
                       PlayerRepository playerRepository,
                       FrageRepository frageRepository,
                       PasswordEncoder passwordEncoder,
                       JwtUtil jwtUtil) {
        this.lobbyRepository = lobbyRepository;
        this.playerRepository = playerRepository;
        this.frageRepository = frageRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    @Transactional
    public Player registerPlayer(String username, String email, String rawPassword) {
        if (playerRepository.findByEmail(email).isPresent()) {
            throw new RuntimeException("E-Mail wird bereits verwendet!");
        }
        if (playerRepository.findByUsername(username).isPresent()) {
            throw new RuntimeException("Benutzername wird bereits verwendet!");
        }

        String encodedPassword = passwordEncoder.encode(rawPassword);
        Player player = new Player(username, email, encodedPassword);
        return playerRepository.save(player);
    }

    public String loginPlayer(String email, String rawPassword) {
        Player player = playerRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Spieler mit dieser E-Mail wurde nicht gefunden!"));

        if (!passwordEncoder.matches(rawPassword, player.getPassword())) {
            throw new RuntimeException("Falsches Passwort!");
        }

        return jwtUtil.generateToken(player.getEmail());
    }

    @Transactional
    public Player joinLobby(String username, String lobbyCode) {
        Lobby lobby = lobbyRepository.findByLobbyCode(lobbyCode)
                .orElseGet(() -> lobbyRepository.save(new Lobby(lobbyCode)));

        if (lobby.getStatus() != Lobby.LobbyStatus.WAITING) {
            throw new RuntimeException("Lobby nimmt aktuell keine neuen Spieler an.");
        }
        if (lobby.getPlayers().size() >= lobby.getMaxPlayers()) {
            throw new RuntimeException("Lobby ist bereits voll.");
        }

        Player player = playerRepository.findByUsername(username)
                .orElseGet(() -> playerRepository.save(
                        new Player(username, username + "@quiz.com", passwordEncoder.encode("default123"))
                ));

        if (!lobby.getPlayers().contains(player)) {
            lobby.addPlayer(player);
        }

        // Der erste Spieler in der Lobby wird automatisch Host
        if (lobby.getPlayers().size() == 1 || !lobbyHosts.containsKey(lobbyCode)) {
            lobbyHosts.putIfAbsent(lobbyCode, username);
        }

        return playerRepository.save(player);
    }

    @Transactional(readOnly = true)
    public String getOrResolveHost(String lobbyCode, String fallbackUsername) {
        String existing = lobbyHosts.get(lobbyCode);
        if (existing != null && !existing.isBlank()) {
            return existing;
        }
        Lobby lobby = lobbyRepository.findByLobbyCode(lobbyCode).orElse(null);
        if (lobby != null && !lobby.getPlayers().isEmpty()) {
            String firstPlayer = lobby.getPlayers().get(0).getUsername();
            lobbyHosts.put(lobbyCode, firstPlayer);
            return firstPlayer;
        }
        if (fallbackUsername != null && !fallbackUsername.isBlank()) {
            lobbyHosts.put(lobbyCode, fallbackUsername);
            return fallbackUsername;
        }
        return null;
    }

    @Transactional(readOnly = true)
    public List<String> getLobbyPlayerNames(String lobbyCode) {
        Lobby lobby = lobbyRepository.findByLobbyCode(lobbyCode).orElse(null);
        if (lobby == null) {
            return List.of();
        }
        return lobby.getPlayers().stream()
                .map(Player::getUsername)
                .toList();
    }

    public boolean isHost(String lobbyCode, String username) {
        if (username == null || username.isBlank()) return false;
        String host = getOrResolveHost(lobbyCode, username);
        return host != null && host.equalsIgnoreCase(username.trim());
    }

    /**
     * Startet ein Spiel mit Standard-Anzahl (5 Fragen) über alle Kategorien.
     */
    @Transactional
    public Runde startGame(String lobbyCode, int maxFragen) {
        return startGame(lobbyCode, "PROFI", maxFragen);
    }

    /**
     * Startet ein Spiel für die Lobby im RAM – entweder als "PROFI" (gemischt über alle Kategorien)
     * oder gefiltert nach einer bestimmten Kategorie.
     */
    @Transactional
    public Runde startGame(String lobbyCode, String category, int maxFragen) {
        Lobby lobby = lobbyRepository.findByLobbyCode(lobbyCode)
                .orElseThrow(() -> new RuntimeException("Lobby nicht gefunden: " + lobbyCode));

        List<Frage> alleFragen = frageRepository.findAll();
        if (alleFragen.isEmpty()) {
            throw new RuntimeException("Keine Fragen in der Datenbank vorhanden.");
        }

        String normalizedCategory = category != null ? category.trim() : "";
        boolean isProfi = normalizedCategory.isEmpty()
                || "PROFI".equalsIgnoreCase(normalizedCategory)
                || "MASTER".equalsIgnoreCase(normalizedCategory)
                || "ALLE".equalsIgnoreCase(normalizedCategory);

        List<Frage> pool = isProfi
                ? new java.util.ArrayList<>(alleFragen)
                : alleFragen.stream()
                        .filter(f -> f.getKategorie() != null
                                && f.getKategorie().getName() != null
                                && f.getKategorie().getName().equalsIgnoreCase(normalizedCategory))
                        .toList();

        if (pool.isEmpty()) {
            pool = new java.util.ArrayList<>(alleFragen);
        } else {
            pool = new java.util.ArrayList<>(pool);
        }

        Collections.shuffle(pool);
        int defaultLimit = isProfi ? 20 : 10;
        int requestedLimit = maxFragen > 0 ? maxFragen : defaultLimit;
        int anzahl = Math.min(requestedLimit, pool.size());
        List<Frage> ausgewaehlteFragen = pool.subList(0, anzahl);

        List<String> usernames = lobby.getPlayers().stream()
                .map(Player::getUsername)
                .toList();

        String host = getOrResolveHost(lobbyCode, usernames.isEmpty() ? null : usernames.get(0));
        ActiveGameState gameState = new ActiveGameState(lobbyCode, host, ausgewaehlteFragen, usernames);
        Runde ersteRunde = gameState.naechsteRunde();
        activeGames.put(lobbyCode, gameState);

        lobby.setStatus(Lobby.LobbyStatus.IN_GAME);
        lobbyRepository.save(lobby);

        return ersteRunde;
    }

    /**
     * Wertet eine gegebene Antwort in der aktuellen Runde aus und aktualisiert den RAM-Punktestand.
     */
    public GegebeneAntwort submitAnswer(String lobbyCode, String username, Long answerOptionId, long responseTimeMs) {
        ActiveGameState gameState = activeGames.get(lobbyCode);
        if (gameState == null || gameState.getAktuelleRunde() == null) {
            throw new RuntimeException("Kein aktives Spiel oder keine laufende Runde für Lobby: " + lobbyCode);
        }

        Runde runde = gameState.getAktuelleRunde();

        boolean schonGeantwortet = runde.getAntworten().stream()
                .anyMatch(a -> username.equals(a.getUsername()));
        if (schonGeantwortet) {
            throw new RuntimeException("Spieler hat in dieser Runde bereits geantwortet.");
        }

        Frage frage = runde.getFrage();
        Antwortoption gewaehlteOption = frage.getOptionen().stream()
                .filter(opt -> opt.getId().equals(answerOptionId))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Antwortoption nicht gefunden: " + answerOptionId));

        boolean richtig = gewaehlteOption.isRichtig();
        int punkte = berechnePunkte(richtig, frage.getZeitlimit(), responseTimeMs);

        GegebeneAntwort antwort = new GegebeneAntwort();
        antwort.setUsername(username);
        antwort.setAnswerOptionId(answerOptionId);
        antwort.setAntwortzeitMs(responseTimeMs);
        antwort.setRichtig(richtig);
        antwort.setPunkte(punkte);

        runde.addAntwort(antwort);
        gameState.addPunkte(username, punkte);

        return antwort;
    }

    /**
     * Wechselt zur nächsten Runde oder beendet das Spiel und persistiert die Endpunkte.
     */
    @Transactional
    public Runde nextRoundOrFinish(String lobbyCode) {
        ActiveGameState gameState = activeGames.get(lobbyCode);
        if (gameState == null) {
            throw new RuntimeException("Kein aktives Spiel für Lobby: " + lobbyCode);
        }

        Runde naechste = gameState.naechsteRunde();
        if (naechste == null) {
            persistEndScores(lobbyCode, gameState);
        }
        return naechste;
    }

    @Transactional
    protected void persistEndScores(String lobbyCode, ActiveGameState gameState) {
        Lobby lobby = lobbyRepository.findByLobbyCode(lobbyCode).orElse(null);
        if (lobby != null) {
            for (Player player : lobby.getPlayers()) {
                int rundenscore = gameState.getPunktestand().getOrDefault(player.getUsername(), 0);
                player.setScore(player.getScore() + rundenscore);
                playerRepository.save(player);
            }
            lobby.setStatus(Lobby.LobbyStatus.FINISHED);
            lobbyRepository.save(lobby);
        }
    }

    public void cleanupFinishedGame(String lobbyCode) {
        activeGames.remove(lobbyCode);
        lobbyHosts.remove(lobbyCode);
    }

    public ActiveGameState getActiveGameState(String lobbyCode) {
        return activeGames.get(lobbyCode);
    }

    private int berechnePunkte(boolean richtig, int zeitlimitSekunden, long antwortzeitMs) {
        if (!richtig) {
            return 0;
        }
        int sekunden = (int) Math.max(0L, Math.round(antwortzeitMs / 1000.0));
        return Math.max(10, 100 - sekunden);
    }
}