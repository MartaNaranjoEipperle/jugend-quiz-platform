package com.example.demo.service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.example.demo.dto.GameEventMessage;
import com.example.demo.dto.PlayerDto;
import com.example.demo.model.Antwortoption;
import com.example.demo.model.Frage;
import com.example.demo.model.GegebeneAntwort;
import com.example.demo.model.Lobby;
import com.example.demo.model.Player;
import com.example.demo.model.Runde;
import com.example.demo.model.SpielErgebnis;
import com.example.demo.repository.FrageRepository;
import com.example.demo.repository.LobbyRepository;
import com.example.demo.repository.PlayerRepository;
import com.example.demo.repository.SpielErgebnisRepository;
import com.example.demo.security.JwtUtil;

import jakarta.annotation.PreDestroy;

/**
 * Zentrale Geschäftslogik: Registrierung/Login, Lobby-Verwaltung (Matching), Spielablauf,
 * Punkteberechnung, Spielhistorie und Highscores. Laufende Partien liegen im RAM
 * ({@link ActiveGameState}), Spieler, Lobbys, Fragen und Ergebnisse sind persistent.
 *
 * <p><b>Nebenläufigkeit (Race Conditions):</b>
 * <ul>
 *   <li>Lobby-Änderungen (beitreten, verlassen, Spiel starten) sperren die Lobby-Zeile mit
 *       {@code SELECT ... FOR UPDATE} ({@link LobbyRepository#findByLobbyCodeForUpdate}).
 *       Gleichzeitige Anfragen werden dadurch nacheinander verarbeitet.</li>
 *   <li>Der Spielzustand im RAM ist durch {@code synchronized} in {@link ActiveGameState}
 *       geschützt; Antworten, Rundenwechsel und das Spielende laufen atomar ab.</li>
 *   <li>Ein Server-Timer (ScheduledExecutorService) beendet jede Runde nach Ablauf des Zeitlimits,
 *       damit ein Spieler ohne Antwort das Spiel nicht blockieren kann.</li>
 *   <li>Lock-Reihenfolge: erst Spielzustand-Monitor, danach Datenbank-Sperre. Kein Code hält die
 *       Datenbank-Sperre und fordert danach einen Spielzustand-Monitor an (kein Deadlock).</li>
 * </ul>
 */
@Service
public class GameService {

    private static final Logger log = LoggerFactory.getLogger(GameService.class);

    public static final long EMPTY_LOBBY_TTL_SECONDS = 300L; // 5 Minuten
    public static final long PLAYER_INACTIVITY_TTL_SECONDS = 300L; // 5 Minuten
    /** Mit weniger Spielern wird eine laufende Partie beendet. */
    public static final int MIN_PLAYERS_TO_CONTINUE = 2;
    /** Toleranz für Netzwerklaufzeit, bevor eine Antwort als zu spät gilt bzw. der Timer auslöst. */
    private static final long ANSWER_GRACE_MS = 3000L;

    private final LobbyRepository lobbyRepository;
    private final PlayerRepository playerRepository;
    private final FrageRepository frageRepository;
    private final SpielErgebnisRepository ergebnisRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final SimpMessagingTemplate messagingTemplate;

    private final Map<String, ActiveGameState> activeGames = new ConcurrentHashMap<>();
    private final Map<String, String> lobbyHosts = new ConcurrentHashMap<>();
    private final Map<String, Instant> emptySinceByLobby = new ConcurrentHashMap<>();
    private final Map<String, Instant> lastSeenByPlayer = new ConcurrentHashMap<>();

    /** Server-Timer für das Zeitlimit der Runden (Parallelisierung über einen eigenen Thread-Pool). */
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2, runnable -> {
        Thread thread = new Thread(runnable, "round-timer");
        thread.setDaemon(true);
        return thread;
    });
    private final Map<String, ScheduledFuture<?>> roundTimers = new ConcurrentHashMap<>();

    public GameService(LobbyRepository lobbyRepository,
                       PlayerRepository playerRepository,
                       FrageRepository frageRepository,
                       SpielErgebnisRepository ergebnisRepository,
                       PasswordEncoder passwordEncoder,
                       JwtUtil jwtUtil,
                       SimpMessagingTemplate messagingTemplate) {
        this.lobbyRepository = lobbyRepository;
        this.playerRepository = playerRepository;
        this.frageRepository = frageRepository;
        this.ergebnisRepository = ergebnisRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.messagingTemplate = messagingTemplate;
    }

    @PreDestroy
    void shutdownScheduler() {
        scheduler.shutdownNow();
    }

    private String normalizePlayerKey(String username) {
        return username != null ? username.trim().toLowerCase() : "";
    }

    private static String code(String lobbyCode) {
        return lobbyCode != null ? lobbyCode.trim().toUpperCase() : "";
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
        if (playerRepository.findByUsernameIgnoreCase(cleanUsername).isPresent()) {
            throw new RuntimeException("Benutzername wird bereits verwendet!");
        }

        String encodedPassword = passwordEncoder.encode(rawPassword);
        Player player = new Player(cleanUsername, cleanEmail, encodedPassword);
        return playerRepository.save(player);
    }

    /**
     * Prüft Benutzername oder E-Mail plus Passwort und liefert bei Erfolg ein JWT.
     * @throws RuntimeException bei unbekanntem Benutzer oder falschem Passwort
     */
    public String loginPlayer(String login, String rawPassword) {
        String clean = login != null ? login.trim() : "";
        Player player = playerRepository.findByEmail(clean)
                .or(() -> playerRepository.findByUsernameIgnoreCase(clean))
                .orElseThrow(() -> new RuntimeException("Spieler wurde nicht gefunden!"));

        if (!passwordEncoder.matches(rawPassword, player.getPassword())) {
            throw new RuntimeException("Falsches Passwort!");
        }

        return jwtUtil.generateToken(player.getEmail());
    }

    /** Benutzername zur E-Mail der angemeldeten Session (Spring Security nutzt die E-Mail als Principal-Name). */
    @Transactional(readOnly = true)
    public String findUsernameByEmail(String email) {
        if (email == null) {
            return null;
        }
        return playerRepository.findByEmail(email).map(Player::getUsername).orElse(null);
    }

    /** Meldet den Spieler ab: entfernt ihn aus seiner Lobby und löscht seinen Aktivitätsstempel. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void logoutPlayer(String username, String lobbyCode) {
        if (lobbyCode != null && !lobbyCode.isBlank()) {
            leaveLobby(username, lobbyCode);
        } else if (username != null && !username.isBlank()) {
            String targetName = username.trim();
            playerRepository.findByUsernameIgnoreCase(targetName).ifPresent(player -> {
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
        emptySinceByLobby.putIfAbsent(code(lobbyCode), Instant.now());
    }

    /** Restsekunden, bis eine leere Lobby gelöscht wird; {@code null}, wenn Spieler anwesend sind. */
    public Long getSecondsUntilExpiry(String lobbyCode, int currentPlayerCount) {
        if (lobbyCode == null || currentPlayerCount > 0) {
            return null;
        }
        String code = code(lobbyCode);
        Instant since = emptySinceByLobby.computeIfAbsent(code, k -> Instant.now());
        long elapsed = Duration.between(since, Instant.now()).getSeconds();
        return Math.max(0L, EMPTY_LOBBY_TTL_SECONDS - elapsed);
    }

    /**
     * Spieler-Matching: Spieler tritt einer Lobby bei (nur im Status WAITING und solange
     * Plätze frei sind). Der erste Spieler wird zum Host. Die Lobby-Zeile wird gesperrt,
     * damit zwei gleichzeitige Beitritte nicht beide den letzten freien Platz belegen.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Player joinLobby(String username, String lobbyCode) {
        String normalizedCode = code(lobbyCode);

        // Zuerst die Ziel-Lobby sperren: Alle weiteren Lesezugriffe sehen dann den aktuellen Stand
        Lobby lobby = lobbyRepository.findByLobbyCodeForUpdate(normalizedCode)
                .orElseThrow(() -> new RuntimeException("Lobby nicht gefunden. Suche dir eine andere Lobby oder eröffne dein eigenes."));
        Player player = playerRepository.findByUsernameIgnoreCase(username != null ? username.trim() : "")
                .orElseThrow(() -> new RuntimeException("Spieler nicht gefunden. Bitte zuerst anmelden."));

        // Wechsel in eine andere Lobby: zuerst die alte verlassen
        Lobby previous = player.getLobby();
        if (previous != null && previous.getLobbyCode() != null
                && !previous.getLobbyCode().equalsIgnoreCase(normalizedCode)) {
            leaveLobby(player.getUsername(), previous.getLobbyCode());
        }

        if (lobby.getStatus() == Lobby.LobbyStatus.IN_GAME) {
            throw new RuntimeException("Das Spiel wurde gestartet. Suche dir eine andere Lobby oder eröffne dein eigenes.");
        }
        if (lobby.getStatus() != Lobby.LobbyStatus.WAITING) {
            throw new RuntimeException("Lobby nimmt aktuell keine neuen Spieler an.");
        }

        boolean schonDrin = lobby.getPlayers().contains(player);
        if (!schonDrin && lobby.getPlayers().size() >= lobby.getMaxPlayers()) {
            throw new RuntimeException("Lobby ist bereits voll.");
        }
        if (!schonDrin) {
            lobby.addPlayer(player);
        }

        touchPlayerActivity(player.getUsername());
        emptySinceByLobby.remove(normalizedCode);

        if (lobby.getPlayers().size() == 1 || !lobbyHosts.containsKey(normalizedCode)) {
            lobbyHosts.putIfAbsent(normalizedCode, player.getUsername());
        }

        lobbyRepository.save(lobby);
        return playerRepository.save(player);
    }

    /**
     * Entfernt einen Spieler aus der Lobby und aus einer laufenden Partie und bestimmt bei Bedarf
     * einen neuen Host. Bleiben weniger als {@value #MIN_PLAYERS_TO_CONTINUE} Spieler übrig,
     * wird die Partie beendet und gewertet; sonst läuft sie für die anderen weiter.
     *
     * @return {@code true}, wenn der Spieler tatsächlich in der Lobby war und entfernt wurde
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean leaveLobby(String username, String lobbyCode) {
        if (lobbyCode == null || lobbyCode.isBlank()) return false;
        final String normalizedCode = code(lobbyCode);
        final String target = username != null ? username.trim() : "";

        // Schritt 1: laufende Partie (nur RAM, Spielzustand-Monitor). Bewusst VOR der Lobby-Sperre.
        boolean gameFinished = false;
        List<String> gamePlayers = null;
        int answered = 0;
        int total = 0;
        Map<String, Integer> finalScores = null;
        ActiveGameState state = activeGames.get(normalizedCode);
        if (state != null && !target.isEmpty()) {
            synchronized (state) {
                if (!state.isFinished() && state.removePlayer(target)) {
                    if (state.getAnzahlSpieler() < MIN_PLAYERS_TO_CONTINUE) {
                        finishGame(normalizedCode, state);
                        gameFinished = true;
                    }
                    gamePlayers = state.getSpielerNamen();
                    answered = state.getAnzahlAntwortenInAktuellerRunde();
                    total = state.getAnzahlSpieler();
                    finalScores = state.getPunktestand();
                }
            }
        }

        // Schritt 2: Datenbank (Lobby-Zeile gesperrt)
        Lobby lobby = lobbyRepository.findByLobbyCodeForUpdate(normalizedCode).orElse(null);
        if (lobby == null) return false;

        boolean removed = false;
        if (!target.isEmpty()) {
            List<Player> toRemove = lobby.getPlayers().stream()
                    .filter(p -> p.getUsername() != null && p.getUsername().equalsIgnoreCase(target))
                    .toList();
            for (Player p : toRemove) {
                lobby.removePlayer(p);
                playerRepository.save(p);
                removed = true;
            }
        }

        lobbyRepository.save(lobby);

        String currentHost = lobbyHosts.get(normalizedCode);
        if (lobby.getPlayers().isEmpty()) {
            lobbyHosts.remove(normalizedCode);
            emptySinceByLobby.putIfAbsent(normalizedCode, Instant.now());
        } else if (currentHost == null
                || currentHost.equalsIgnoreCase(target)
                || lobby.getPlayers().stream().noneMatch(p -> p.getUsername().equalsIgnoreCase(currentHost))) {
            lobbyHosts.put(normalizedCode, lobby.getPlayers().get(0).getUsername());
        }

        // Schritt 3: Mitspieler informieren (erst nach dem Commit, damit Clients konsistente Daten sehen)
        if (gamePlayers != null) {
            final boolean fin = gameFinished;
            final List<String> activePlayers = gamePlayers;
            final int answeredNow = answered;
            final int totalNow = total;
            final Map<String, Integer> scores = finalScores;
            final List<String> lobbyPlayers = lobby.getPlayers().stream().map(Player::getUsername).toList();
            sendAfterCommit(() -> {
                if (fin) {
                    broadcastGameFinished(normalizedCode, lobbyPlayers.isEmpty() ? activePlayers : lobbyPlayers, scores);
                } else {
                    broadcastAnswerProgress(normalizedCode, activePlayers, answeredNow, totalNow);
                }
            });
        }
        return removed;
    }

    /**
     * Wird alle 10 s ausgeführt: entfernt inaktive Spieler (5 min ohne Heartbeat) und
     * löscht Lobbys, die länger als 5 min leer waren.
     */
    @Scheduled(fixedRate = 10000)
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cleanupExpiredEmptyLobbies() {
        Instant now = Instant.now();
        List<Lobby> allLobbies = lobbyRepository.findAll();

        for (Lobby lobby : allLobbies) {
            String lobbyCode = lobby.getLobbyCode();
            if (lobbyCode == null) continue;
            String normalizedCode = code(lobbyCode);

            List<String> inactive = lobby.getPlayers().stream()
                    .filter(p -> {
                        String key = normalizePlayerKey(p.getUsername());
                        if (key.isEmpty()) return false;
                        Instant lastSeen = lastSeenByPlayer.get(key);
                        if (lastSeen == null) return false;
                        return Duration.between(lastSeen, now).getSeconds() >= PLAYER_INACTIVITY_TTL_SECONDS;
                    })
                    .map(Player::getUsername)
                    .toList();

            for (String name : inactive) {
                leaveLobby(name, normalizedCode);
                lastSeenByPlayer.remove(normalizePlayerKey(name));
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
                // Erneut mit Sperre laden und prüfen: In der Zwischenzeit kann jemand beigetreten sein
                Optional<Lobby> locked = lobbyRepository.findByLobbyCodeForUpdate(normalizedCode);
                if (locked.isPresent() && locked.get().getPlayers().isEmpty()) {
                    emptySinceByLobby.remove(normalizedCode);
                    lobbyHosts.remove(normalizedCode);
                    activeGames.remove(normalizedCode);
                    lobbyRepository.delete(locked.get());
                }
            }
        }
    }

    /** Liefert den Host einer Lobby; ist keiner bekannt, wird der erste Spieler Host. */
    @Transactional(readOnly = true)
    public String getOrResolveHost(String lobbyCode, String fallbackUsername) {
        String key = code(lobbyCode);
        String existing = lobbyHosts.get(key);
        if (existing != null && !existing.isBlank()) {
            return existing;
        }
        Lobby lobby = lobbyRepository.findByLobbyCode(key).orElse(null);
        if (lobby != null && !lobby.getPlayers().isEmpty()) {
            String firstPlayer = lobby.getPlayers().get(0).getUsername();
            lobbyHosts.put(key, firstPlayer);
            return firstPlayer;
        }
        if (fallbackUsername != null && !fallbackUsername.isBlank()) {
            lobbyHosts.put(key, fallbackUsername);
            return fallbackUsername;
        }
        return null;
    }

    /** Benutzernamen aller Spieler einer Lobby. */
    @Transactional(readOnly = true)
    public List<String> getLobbyPlayerNames(String lobbyCode) {
        Lobby lobby = lobbyRepository.findByLobbyCode(code(lobbyCode)).orElse(null);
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
     * legt den Spielzustand im RAM an, setzt die Lobby auf IN_GAME und startet den Rundentimer.
     * Die Lobby wird gesperrt; ein zweiter gleichzeitiger Start scheitert am Status IN_GAME.
     * @return die erste Runde
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Runde startGame(String lobbyCode, String category, int maxFragen) {
        final String normalizedCode = code(lobbyCode);
        Lobby lobby = lobbyRepository.findByLobbyCodeForUpdate(normalizedCode)
                .orElseThrow(() -> new RuntimeException("Lobby nicht gefunden: " + lobbyCode));

        if (lobby.getStatus() != Lobby.LobbyStatus.WAITING || activeGames.containsKey(normalizedCode)) {
            throw new IllegalStateException("Das Spiel läuft bereits.");
        }

        List<Frage> alleFragen = frageRepository.findAll();
        if (alleFragen.isEmpty()) {
            throw new RuntimeException("Keine Fragen in der Datenbank vorhanden.");
        }

        String normalizedCategory = category != null ? category.trim() : "";
        boolean isMini = "MINI".equalsIgnoreCase(normalizedCategory);
        boolean isProfi = isMini // "Mini" mischt wie "Profi" alle Kategorien, nur mit 5 statt 20 Fragen
                || normalizedCategory.isEmpty()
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
        int defaultLimit = isMini ? 5 : (isProfi ? 20 : 10);
        int requestedLimit = maxFragen > 0 ? maxFragen : defaultLimit;
        int anzahl = Math.min(requestedLimit, pool.size());
        List<Frage> ausgewaehlteFragen = pool.subList(0, anzahl);

        List<String> usernames = lobby.getPlayers().stream()
                .map(Player::getUsername)
                .toList();

        String host = getOrResolveHost(normalizedCode, usernames.isEmpty() ? null : usernames.get(0));
        String kategorieLabel = isMini ? "Mini" : (isProfi ? "Profi" : normalizedCategory);
        ActiveGameState gameState = new ActiveGameState(normalizedCode, host, kategorieLabel, ausgewaehlteFragen, usernames);
        Runde ersteRunde = gameState.naechsteRunde();
        activeGames.put(normalizedCode, gameState);

        lobby.setStatus(Lobby.LobbyStatus.IN_GAME);
        lobbyRepository.save(lobby);

        scheduleRoundTimeout(normalizedCode, ersteRunde);
        return ersteRunde;
    }

    /**
     * Wertet die Antwort eines Spielers in der aktuellen Runde aus und vergibt Punkte.
     * Die Antwortzeit misst der <b>Server</b> (Rundenstart bis Eingang der Antwort), damit der Client
     * sie nicht fälschen kann. Antworten nach Ablauf des Zeitlimits geben 0 Punkte. Pro Spieler und
     * Runde ist nur eine Antwort erlaubt; Prüfung und Eintrag erfolgen atomar. Serienbonus und der
     * Joker "Doppelte Punkte" werden beim Eintragen im Spielzustand berücksichtigt.
     *
     * @param questionId Frage, auf die sich die Antwort bezieht (verhindert Antworten auf eine schon beendete Runde)
     * @throws IllegalStateException bei ungültigem Zustand (kein Spiel, falsche Runde, doppelte Antwort, kein Teilnehmer)
     */
    public GegebeneAntwort submitAnswer(String lobbyCode, String username, Long questionId, Long answerOptionId) {
        ActiveGameState gameState = activeGames.get(code(lobbyCode));
        if (gameState == null) {
            throw new IllegalStateException("Kein aktives Spiel für Lobby: " + lobbyCode);
        }

        synchronized (gameState) {
            Runde runde = gameState.getAktuelleRunde();
            if (gameState.isFinished() || runde == null) {
                throw new IllegalStateException("Keine laufende Runde für Lobby: " + lobbyCode);
            }
            Frage frage = runde.getFrage();
            if (questionId != null && !questionId.equals(frage.getId())) {
                throw new IllegalStateException("Antwort gehört zu einer bereits beendeten Runde.");
            }
            if (!gameState.hatSpieler(username)) {
                throw new IllegalStateException("Spieler nimmt an diesem Spiel nicht teil: " + username);
            }
            if (gameState.istOptionAusgeblendet(username, answerOptionId)) {
                throw new IllegalStateException("Diese Antwortoption wurde per 50:50 ausgeblendet.");
            }

            Antwortoption gewaehlteOption = frage.getOptionen().stream()
                    .filter(opt -> opt.getId().equals(answerOptionId))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException("Antwortoption nicht gefunden: " + answerOptionId));

            long serverMs = Math.max(0L, System.currentTimeMillis() - runde.getGestartetAm().getTime());
            boolean rechtzeitig = serverMs <= frage.getZeitlimit() * 1000L + ANSWER_GRACE_MS;
            boolean richtig = gewaehlteOption.isRichtig() && rechtzeitig;
            int punkte = berechnePunkte(richtig, serverMs);

            GegebeneAntwort antwort = new GegebeneAntwort();
            antwort.setUsername(username);
            antwort.setAnswerOptionId(answerOptionId);
            antwort.setAntwortzeitMs(serverMs);
            antwort.setRichtig(richtig);
            antwort.setPunkte(punkte);

            if (!gameState.registerAnswer(antwort)) {
                throw new IllegalStateException("Spieler hat in dieser Runde bereits geantwortet.");
            }
            return antwort;
        }
    }

    /**
     * Setzt einen Joker für den Spieler ein ({@code FIFTY_FIFTY} oder {@code DOUBLE}).
     *
     * @return Antworttext für die Clients: {@code FIFTY_FIFTY:<id>,<id>} bzw. {@code DOUBLE}
     * @throws IllegalStateException wenn der Joker nicht einsetzbar ist (verbraucht, schon geantwortet, ...)
     */
    public String useJoker(String lobbyCode, String username, String jokerType) {
        ActiveGameState gameState = activeGames.get(code(lobbyCode));
        if (gameState == null) {
            throw new IllegalStateException("Kein aktives Spiel für Lobby: " + lobbyCode);
        }
        if ("FIFTY_FIFTY".equals(jokerType)) {
            List<Long> ids = gameState.useFiftyFifty(username);
            return "FIFTY_FIFTY:" + ids.stream().map(String::valueOf).collect(Collectors.joining(","));
        }
        if ("DOUBLE".equals(jokerType)) {
            gameState.useDouble(username);
            return "DOUBLE";
        }
        throw new IllegalStateException("Unbekannter Joker: " + jokerType);
    }

    /**
     * Wechselt zur nächsten Runde; nach der letzten Runde wird die Partie beendet, gewertet und in
     * der Historie gespeichert. Läuft atomar: ein paralleler zweiter Aufruf (z. B. Doppelklick auf
     * "Nächste Runde") scheitert mit einer {@link IllegalStateException}, statt eine Frage zu überspringen.
     *
     * @return nächste Runde oder {@code null}, wenn das Spiel beendet ist
     */
    @Transactional
    public Runde nextRoundOrFinish(String lobbyCode) {
        final String normalizedCode = code(lobbyCode);
        ActiveGameState gameState = activeGames.get(normalizedCode);
        if (gameState == null) {
            throw new IllegalStateException("Kein aktives Spiel für Lobby: " + lobbyCode);
        }
        synchronized (gameState) {
            if (gameState.isFinished()) {
                throw new IllegalStateException("Das Spiel ist bereits beendet.");
            }
            Runde naechste = gameState.naechsteRunde();
            if (naechste == null) {
                finishGame(normalizedCode, gameState);
            } else {
                scheduleRoundTimeout(normalizedCode, naechste);
            }
            return naechste;
        }
    }

    /**
     * Beendet eine Partie genau einmal: markiert sie als beendet, stoppt den Timer, speichert Ergebnisse
     * und entfernt den Spielzustand. Muss in einer Transaktion und unter dem Monitor des Spielzustands laufen.
     */
    private void finishGame(String lobbyCode, ActiveGameState state) {
        if (state.isFinished()) {
            return;
        }
        state.markFinished();
        cancelRoundTimer(lobbyCode);
        persistEndScores(lobbyCode, state);
        activeGames.remove(lobbyCode, state);
    }

    /**
     * Addiert die Partiepunkte zum Gesamtscore jedes Spielers (Highscore), legt je Spieler einen
     * Eintrag in der Spielhistorie an (Rang, gewonnen/verloren) und öffnet die Lobby wieder.
     */
    private void persistEndScores(String lobbyCode, ActiveGameState state) {
        Map<String, Integer> scores = state.getPunktestand();
        int max = scores.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        int anzahlSpieler = scores.size();
        LocalDateTime jetzt = LocalDateTime.now();

        for (Map.Entry<String, Integer> eintrag : scores.entrySet()) {
            Player player = playerRepository.findByUsernameIgnoreCase(eintrag.getKey()).orElse(null);
            if (player == null) {
                continue; // Konto wurde inzwischen gelöscht
            }
            int punkte = eintrag.getValue();
            int rang = 1 + (int) scores.values().stream().filter(v -> v > punkte).count();
            boolean gewonnen = max > 0 && punkte == max;

            player.setScore(player.getScore() + punkte);
            playerRepository.save(player);
            ergebnisRepository.save(new SpielErgebnis(player, lobbyCode, state.getKategorie(), jetzt,
                    punkte, rang, anzahlSpieler, gewonnen,
                    state.richtigeAntworten(eintrag.getKey()), state.getGesamtRunden(),
                    state.getBesteSerie(eintrag.getKey()), state.getJokerGenutzt(eintrag.getKey())));
        }

        lobbyRepository.findByLobbyCode(lobbyCode).ifPresent(lobby -> {
            lobby.setStatus(Lobby.LobbyStatus.WAITING);
            lobbyRepository.save(lobby);
        });
    }

    /** Entfernt den Spielzustand einer beendeten Partie aus dem RAM (Aufräumen, idempotent). */
    public void cleanupFinishedGame(String lobbyCode) {
        String key = code(lobbyCode);
        cancelRoundTimer(key);
        activeGames.remove(key);
    }

    public ActiveGameState getActiveGameState(String lobbyCode) {
        return activeGames.get(code(lobbyCode));
    }

    /** Top-10-Spieler nach Gesamtscore (ohne vertrauliche Daten). */
    public List<PlayerDto> getHighscores() {
        return playerRepository.findTop10ByOrderByScoreDesc().stream()
                .map(PlayerDto::from)
                .toList();
    }

    // ------------------------------------------------------------------ Rundentimer

    private void scheduleRoundTimeout(String lobbyCode, Runde runde) {
        cancelRoundTimer(lobbyCode);
        final Long roundId = runde.getId();
        long delayMs = runde.getFrage().getZeitlimit() * 1000L + ANSWER_GRACE_MS;
        ScheduledFuture<?> future = scheduler.schedule(
                () -> onRoundTimeout(lobbyCode, roundId), delayMs, TimeUnit.MILLISECONDS);
        roundTimers.put(lobbyCode, future);
    }

    private void cancelRoundTimer(String lobbyCode) {
        ScheduledFuture<?> old = roundTimers.remove(lobbyCode);
        if (old != null) {
            old.cancel(false);
        }
    }

    /**
     * Läuft im Timer-Thread, wenn das Zeitlimit einer Runde abgelaufen ist: Alle Spieler ohne Antwort
     * erhalten 0 Punkte, danach dürfen alle zur nächsten Runde (das Spiel bleibt nie hängen).
     * Arbeitet nur im RAM (keine Datenbank-Sperre) und verwirft veraltete Timer anhand der Runden-ID.
     */
    private void onRoundTimeout(String lobbyCode, Long roundId) {
        try {
            ActiveGameState state = activeGames.get(lobbyCode);
            if (state == null) {
                return;
            }
            List<String> missing;
            List<String> players;
            int answered;
            int total;
            synchronized (state) {
                Runde aktuelle = state.getAktuelleRunde();
                if (state.isFinished() || aktuelle == null || !roundId.equals(aktuelle.getId())) {
                    return; // Runde ist schon weiter oder Spiel beendet
                }
                missing = state.registerTimeouts(aktuelle.getFrage().getZeitlimit() * 1000L);
                players = state.getSpielerNamen();
                answered = state.getAnzahlAntwortenInAktuellerRunde();
                total = state.getAnzahlSpieler();
            }
            if (!missing.isEmpty()) {
                broadcastAnswerProgress(lobbyCode, players, answered, total);
            }
        } catch (RuntimeException e) {
            log.warn("Fehler im Rundentimer für Lobby {}: {}", lobbyCode, e.getMessage());
        }
    }

    // ------------------------------------------------------------------ Broadcasts

    /** Führt die Aktion nach erfolgreichem Commit aus (oder sofort, wenn keine Transaktion läuft). */
    private void sendAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    /** Meldet den aktuellen Antwortstand (x von y), z. B. nach Zeitablauf oder wenn ein Spieler geht. */
    private void broadcastAnswerProgress(String lobbyCode, List<String> players, int answered, int total) {
        GameEventMessage event = new GameEventMessage();
        event.setType("ANSWER_SUBMITTED");
        event.setPlayers(players);
        event.setAnsweredCount(answered);
        event.setTotalPlayers(total);
        messagingTemplate.convertAndSend("/topic/game/" + lobbyCode, event);
    }

    private void broadcastGameFinished(String lobbyCode, List<String> players, Map<String, Integer> scores) {
        GameEventMessage event = new GameEventMessage();
        event.setType("GAME_FINISHED");
        event.setPlayers(players);
        event.setTotalPlayers(players.size());
        event.setPayload(formatScoresJson(scores));
        messagingTemplate.convertAndSend("/topic/game/" + lobbyCode, event);
    }

    /** Informiert die Lobby, dass ein Spieler gegangen ist (z. B. Verbindungsabbruch). */
    public void broadcastPlayerLeft(String lobbyCode, String username, String message,
                                    String host, List<String> players) {
        String key = code(lobbyCode);
        GameEventMessage event = new GameEventMessage();
        event.setType("PLAYER_LEFT");
        event.setSender(username);
        event.setPayload(message);
        event.setHost(host);
        event.setPlayers(players);
        event.setTotalPlayers(players.size());
        messagingTemplate.convertAndSend("/topic/lobby/" + key, event);
    }

    /** Punktestand als JSON-Objekt für das Abschluss-Ranking im Client. */
    public static String formatScoresJson(Map<String, Integer> scores) {
        if (scores == null || scores.isEmpty()) {
            return "{}";
        }
        return scores.entrySet().stream()
                .map(e -> "\"" + escapeJson(e.getKey()) + "\":" + e.getValue())
                .collect(Collectors.joining(",", "{", "}"));
    }

    private static String escapeJson(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    /** Punkte: falsch = 0; richtig = 100 minus Antwortsekunden, mindestens 10 (schnell = mehr Punkte). */
    static int berechnePunkte(boolean richtig, long antwortzeitMs) {
        if (!richtig) {
            return 0;
        }
        int sekunden = (int) Math.max(0L, Math.round(antwortzeitMs / 1000.0));
        return Math.max(10, 100 - sekunden);
    }
}
