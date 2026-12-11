package com.example.demo.service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.demo.dto.PlayerDto;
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
/**
 * Zentrale Geschäftslogik: Registrierung/Login, Lobby-Verwaltung (Matching), Spielablauf,
 * Punkteberechnung und Highscores. Laufende Partien liegen im RAM ({@link ActiveGameState}),
 * nur Spieler, Lobbys und Fragen sind persistent.
 */
public class GameService {

    public static final long EMPTY_LOBBY_TTL_SECONDS = 300L; // 5 Minuten
    public static final long PLAYER_INACTIVITY_TTL_SECONDS = 300L; // 5 Minuten

    private final LobbyRepository lobbyRepository;
    private final PlayerRepository playerRepository;
    private final FrageRepository frageRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    private final Map<String, ActiveGameState> activeGames = new ConcurrentHashMap<>();
    private final Map<String, String> lobbyHosts = new ConcurrentHashMap<>();
    private final Map<String, Instant> emptySinceByLobby = new ConcurrentHashMap<>();
    private final Map<String, Instant> lastSeenByPlayer = new ConcurrentHashMap<>();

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

    private String normalizePlayerKey(String username) {
        return username != null ? username.trim().toLowerCase() : "";
    }

    /** Merkt sich den Zeitpunkt der letzten Aktivität (Heartbeat) eines Spielers. */
    public void touchPlayerActivity(String username) {
        String key = normalizePlayerKey(username);
        if (!key.isEmpty()) {
            lastSeenByPlayer.put(key, Instant.now());
        }
    }

    /**
     * Registriert einen neuen Spieler (Passwort wird mit BCrypt gehasht).
     * @throws RuntimeException wenn E-Mail oder Benutzername bereits vergeben sind
     */
    @Transactional
    public Player registerPlayer(String username, String email, String rawPassword) {
        String cleanUsername = username != null ? username.trim() : "";
        String cleanEmail = email != null ? email.trim() : "";

        if (playerRepository.findByEmail(cleanEmail).isPresent()) {
            throw new RuntimeException("E-Mail wird bereits verwendet!");
        }
        if (playerRepository.findByUsername(cleanUsername).isPresent()) {
            throw new RuntimeException("Benutzername wird bereits verwendet!");
        }

        String encodedPassword = passwordEncoder.encode(rawPassword);
        Player player = new Player(cleanUsername, cleanEmail, encodedPassword);
        return playerRepository.save(player);
    }

    /**
     * Prüft E-Mail und Passwort und liefert bei Erfolg ein JWT.
     * @throws RuntimeException bei unbekannter E-Mail oder falschem Passwort
     */
    public String loginPlayer(String email, String rawPassword) {
        String cleanEmail = email != null ? email.trim() : "";
        Player player = playerRepository.findByEmail(cleanEmail)
                .orElseThrow(() -> new RuntimeException("Spieler mit dieser E-Mail wurde nicht gefunden!"));

        if (!passwordEncoder.matches(rawPassword, player.getPassword())) {
            throw new RuntimeException("Falsches Passwort!");
        }

        return jwtUtil.generateToken(player.getEmail());
    }

    /** Meldet den Spieler ab: entfernt ihn aus seiner Lobby und löscht seinen Aktivitätsstempel. */
    @Transactional
    public void logoutPlayer(String username, String lobbyCode) {
        if (lobbyCode != null && !lobbyCode.isBlank()) {
            leaveLobby(username, lobbyCode);
        } else if (username != null && !username.isBlank()) {
            String targetName = username.trim();
            playerRepository.findByUsername(targetName).ifPresent(player -> {
                Lobby currentLobby = player.getLobby();
                if (currentLobby != null) {
                    leaveLobby(targetName, currentLobby.getLobbyCode());
                }
            });
        }
        String key = normalizePlayerKey(username);
        if (!key.isEmpty()) {
            lastSeenByPlayer.remove(key);
        }
    }

    /** Startet den Ablauf-Timer einer neu erstellten, noch leeren Lobby. */
    public void markLobbyCreated(String lobbyCode) {
        if (lobbyCode == null || lobbyCode.isBlank()) return;
        emptySinceByLobby.putIfAbsent(lobbyCode.trim().toUpperCase(), Instant.now());
    }

    /** Restsekunden, bis eine leere Lobby gelöscht wird; {@code null}, wenn Spieler anwesend sind. */
    public Long getSecondsUntilExpiry(String lobbyCode, int currentPlayerCount) {
        if (lobbyCode == null || currentPlayerCount > 0) {
            return null;
        }
        String code = lobbyCode.trim().toUpperCase();
        Instant since = emptySinceByLobby.computeIfAbsent(code, k -> Instant.now());
        long elapsed = Duration.between(since, Instant.now()).getSeconds();
        return Math.max(0L, EMPTY_LOBBY_TTL_SECONDS - elapsed);
    }

    /**
     * Spieler-Matching: Spieler tritt einer Lobby bei (nur im Status WAITING und solange
     * Plätze frei sind). Der erste Spieler wird zum Host.
     */
    @Transactional
    public Player joinLobby(String username, String lobbyCode) {
        String normalizedCode = lobbyCode != null ? lobbyCode.trim().toUpperCase() : "";
        Lobby lobby = lobbyRepository.findByLobbyCode(normalizedCode)
                .orElseThrow(() -> new RuntimeException("Lobby nicht gefunden. Suche dir eine andere Lobby oder eröffne dein eigenes."));

        if (lobby.getStatus() == Lobby.LobbyStatus.IN_GAME) {
            throw new RuntimeException("Das Spiel wurde gestartet. Suche dir eine andere Lobby oder eröffne dein eigenes.");
        }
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

        touchPlayerActivity(username);
        emptySinceByLobby.remove(normalizedCode);

        if (lobby.getPlayers().size() == 1 || !lobbyHosts.containsKey(normalizedCode)) {
            lobbyHosts.putIfAbsent(normalizedCode, username);
        }

        return playerRepository.save(player);
    }

    /** Entfernt einen Spieler aus der Lobby und bestimmt bei Bedarf einen neuen Host. */
    @Transactional
    public void leaveLobby(String username, String lobbyCode) {
        if (lobbyCode == null || lobbyCode.isBlank()) return;
        String normalizedCode = lobbyCode.trim().toUpperCase();

        Lobby lobby = lobbyRepository.findByLobbyCode(normalizedCode).orElse(null);
        if (lobby == null) return;

        if (username != null && !username.isBlank()) {
            String targetName = username.trim();
            lobby.getPlayers().stream()
                    .filter(p -> p.getUsername() != null && p.getUsername().equalsIgnoreCase(targetName))
                    .toList()
                    .forEach(p -> {
                        lobby.removePlayer(p);
                        playerRepository.save(p);
                    });
        }

        lobbyRepository.save(lobby);

        String currentHost = lobbyHosts.get(normalizedCode);
        if (lobby.getPlayers().isEmpty()) {
            lobbyHosts.remove(normalizedCode);
            emptySinceByLobby.putIfAbsent(normalizedCode, Instant.now());
        } else if (currentHost == null
                || (username != null && currentHost.equalsIgnoreCase(username.trim()))
                || lobby.getPlayers().stream().noneMatch(p -> p.getUsername().equalsIgnoreCase(currentHost))) {
            lobbyHosts.put(normalizedCode, lobby.getPlayers().get(0).getUsername());
        }
    }

    /**
     * Wird alle 10 s ausgeführt: entfernt inaktive Spieler (5 min ohne Heartbeat) und
     * löscht Lobbys, die länger als 5 min leer waren.
     */
    @Scheduled(fixedRate = 10000)
    @Transactional
    public void cleanupExpiredEmptyLobbies() {
        Instant now = Instant.now();
        List<Lobby> allLobbies = lobbyRepository.findAll();

        for (Lobby lobby : allLobbies) {
            String code = lobby.getLobbyCode();
            if (code == null) continue;
            String normalizedCode = code.trim().toUpperCase();

            List<Player> inactivePlayers = lobby.getPlayers().stream()
                    .filter(p -> {
                        String key = normalizePlayerKey(p.getUsername());
                        if (key.isEmpty()) return false;
                        Instant lastSeen = lastSeenByPlayer.get(key);
                        if (lastSeen == null) return false;
                        return Duration.between(lastSeen, now).getSeconds() >= PLAYER_INACTIVITY_TTL_SECONDS;
                    })
                    .toList();

            if (!inactivePlayers.isEmpty()) {
                for (Player inactive : inactivePlayers) {
                    lobby.removePlayer(inactive);
                    playerRepository.save(inactive);
                    lastSeenByPlayer.remove(normalizePlayerKey(inactive.getUsername()));
                }
                lobbyRepository.save(lobby);

                if (lobby.getPlayers().isEmpty()) {
                    lobbyHosts.remove(normalizedCode);
                    emptySinceByLobby.putIfAbsent(normalizedCode, now);
                } else {
                    String currentHost = lobbyHosts.get(normalizedCode);
                    if (currentHost == null || lobby.getPlayers().stream()
                            .noneMatch(p -> p.getUsername().equalsIgnoreCase(currentHost))) {
                        lobbyHosts.put(normalizedCode, lobby.getPlayers().get(0).getUsername());
                    }
                }
            }

            if (!lobby.getPlayers().isEmpty()) {
                emptySinceByLobby.remove(normalizedCode);
                continue;
            }

            if (lobby.getStatus() == Lobby.LobbyStatus.IN_GAME) {
                continue;
            }

            Instant since = emptySinceByLobby.computeIfAbsent(normalizedCode, k -> now);
            long secondsEmpty = Duration.between(since, now).getSeconds();

            if (secondsEmpty >= EMPTY_LOBBY_TTL_SECONDS) {
                emptySinceByLobby.remove(normalizedCode);
                lobbyHosts.remove(normalizedCode);
                activeGames.remove(normalizedCode);
                lobbyRepository.delete(lobby);
            }
        }
    }

    /** Liefert den Host einer Lobby; ist keiner bekannt, wird der erste Spieler Host. */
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

    /** Benutzernamen aller Spieler einer Lobby. */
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

    /** Prüft, ob der Benutzer Host der Lobby ist (ohne Beachtung der Groß-/Kleinschreibung). */
    public boolean isHost(String lobbyCode, String username) {
        if (username == null || username.isBlank()) return false;
        String host = getOrResolveHost(lobbyCode, username);
        return host != null && host.equalsIgnoreCase(username.trim());
    }

    @Transactional
    public Runde startGame(String lobbyCode, int maxFragen) {
        return startGame(lobbyCode, "PROFI", maxFragen);
    }

    /**
     * Startet eine Partie: wählt zufällig Fragen der Kategorie ("PROFI" = alle Kategorien),
     * legt den Spielzustand im RAM an und setzt die Lobby auf IN_GAME.
     * @return die erste Runde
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
                ? new ArrayList<>(alleFragen)
                : alleFragen.stream()
                        .filter(f -> f.getKategorie() != null
                                && f.getKategorie().getName() != null
                                && f.getKategorie().getName().equalsIgnoreCase(normalizedCategory))
                        .toList();

        if (pool.isEmpty()) {
            pool = new ArrayList<>(alleFragen);
        } else {
            pool = new ArrayList<>(pool);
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
     * Wertet die Antwort eines Spielers in der aktuellen Runde aus und vergibt Punkte.
     * Pro Spieler und Runde ist nur eine Antwort erlaubt.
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
     * Wechselt zur nächsten Runde; nach der letzten Runde werden die Endpunkte gespeichert.
     * @return nächste Runde oder {@code null}, wenn das Spiel beendet ist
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

    /** Addiert die Partiepunkte zum Gesamtscore jedes Spielers (Highscore) und öffnet die Lobby wieder. */
    @Transactional
    protected void persistEndScores(String lobbyCode, ActiveGameState gameState) {
        Lobby lobby = lobbyRepository.findByLobbyCode(lobbyCode).orElse(null);
        if (lobby != null) {
            for (Player player : lobby.getPlayers()) {
                int rundenscore = gameState.getPunktestand().getOrDefault(player.getUsername(), 0);
                player.setScore(player.getScore() + rundenscore);
                playerRepository.save(player);
            }
            lobby.setStatus(Lobby.LobbyStatus.WAITING);
            lobbyRepository.save(lobby);
        }
    }

    /** Entfernt den Spielzustand einer beendeten Partie aus dem RAM. */
    public void cleanupFinishedGame(String lobbyCode) {
        activeGames.remove(lobbyCode);
    }

    public ActiveGameState getActiveGameState(String lobbyCode) {
        return activeGames.get(lobbyCode);
    }

    /** Top-10-Spieler nach Gesamtscore (ohne vertrauliche Daten). */
    public List<PlayerDto> getHighscores() {
        return playerRepository.findTop10ByOrderByScoreDesc().stream()
                .map(PlayerDto::from)
                .toList();
    }

    /** Punkte: falsch = 0; richtig = 100 minus Antwortsekunden, mindestens 10 (schnell = mehr Punkte). */
    private int berechnePunkte(boolean richtig, int zeitlimitSekunden, long antwortzeitMs) {
        if (!richtig) {
            return 0;
        }
        int sekunden = (int) Math.max(0L, Math.round(antwortzeitMs / 1000.0));
        return Math.max(10, 100 - sekunden);
    }
}
