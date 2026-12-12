package com.example.demo.config;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import com.example.demo.service.GameService;

/**
 * Erkennt abgebrochene Verbindungen (Tab geschlossen, Netzwerk weg, Browser-Absturz).
 *
 * <p>Der Client meldet beim Beitritt über STOMP, wer er ist und in welcher Lobby er sitzt; hier wird
 * diese Zuordnung zur WebSocket-Session gemerkt. Bricht die Session ab, wird der Spieler aus Lobby und
 * laufender Partie entfernt, sodass die Mitspieler nicht endlos auf ihn warten.
 *
 * <p>Öffnet derselbe Spieler dieselbe Lobby erneut (z. B. nach einem Seiten-Reload), gilt nur die
 * neueste Session. Ein verspäteter Abbruch-Event der alten Session entfernt ihn dann nicht.
 */
@Component
public class PresenceEvents {

    private static final Logger log = LoggerFactory.getLogger(PresenceEvents.class);

    /** WebSocket-Session-ID → {Benutzername, Lobby-Code}. */
    private final Map<String, String[]> sessions = new ConcurrentHashMap<>();
    /** "benutzername|LOBBY" → ID der neuesten Session dieses Spielers in dieser Lobby. */
    private final Map<String, String> latestSession = new ConcurrentHashMap<>();

    private final GameService gameService;

    public PresenceEvents(GameService gameService) {
        this.gameService = gameService;
    }

    private static String key(String username, String lobbyCode) {
        return (username == null ? "" : username.trim().toLowerCase()) + "|"
                + (lobbyCode == null ? "" : lobbyCode.trim().toUpperCase());
    }

    /** Merkt sich, welcher Spieler zu welcher WebSocket-Session in welcher Lobby gehört. */
    public void register(String sessionId, String username, String lobbyCode) {
        if (sessionId == null || username == null || username.isBlank() || lobbyCode == null || lobbyCode.isBlank()) {
            return;
        }
        sessions.put(sessionId, new String[] { username.trim(), lobbyCode.trim().toUpperCase() });
        latestSession.put(key(username, lobbyCode), sessionId);
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        String sessionId = event.getSessionId();
        String[] info = sessions.remove(sessionId);
        if (info == null) {
            return;
        }
        String username = info[0];
        String lobbyCode = info[1];
        String key = key(username, lobbyCode);

        // Es gibt bereits eine neuere Session desselben Spielers in dieser Lobby: nichts tun
        if (!sessionId.equals(latestSession.get(key))) {
            return;
        }
        latestSession.remove(key, sessionId);

        try {
            boolean removed = gameService.leaveLobby(username, lobbyCode);
            if (removed) {
                String host = gameService.getOrResolveHost(lobbyCode, null);
                List<String> players = gameService.getLobbyPlayerNames(lobbyCode);
                gameService.broadcastPlayerLeft(lobbyCode, username,
                        username + " hat die Verbindung verloren und den Raum verlassen", host, players);
            }
        } catch (RuntimeException e) {
            log.warn("Verbindungsabbruch von {} in Lobby {} konnte nicht verarbeitet werden: {}",
                    username, lobbyCode, e.getMessage());
        }
    }
}
