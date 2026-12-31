package com.example.demo.controller;

import java.security.Principal;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.stereotype.Controller;

import com.example.demo.config.PresenceEvents;
import com.example.demo.dto.GameEventMessage;
import com.example.demo.model.GegebeneAntwort;
import com.example.demo.model.Runde;
import com.example.demo.service.ActiveGameState;
import com.example.demo.service.GameService;

/**
 * STOMP-Controller für Echtzeit-Kommunikation. Lobby-Events laufen über
 * {@code /app/lobby/{code}}, Spielzüge (START_GAME, SUBMIT_ANSWER, NEXT_ROUND) über
 * {@code /app/game/{code}/move}; Antworten werden per Broadcast an {@code /topic/...} verteilt.
 *
 * <p>Der Absender wird – wenn möglich – aus der angemeldeten Session bestimmt und nicht aus der
 * Nachricht übernommen, damit sich niemand als anderer Spieler ausgeben kann. Schlägt ein Spielzug
 * fachlich fehl (z. B. doppelte Antwort, bereits beendetes Spiel), wird er verworfen und nur protokolliert.
 */
@Controller
public class GameSocketController {

    private static final Logger log = LoggerFactory.getLogger(GameSocketController.class);
    private static final int MIN_PLAYERS_TO_START = 2;

    private final GameService gameService;
    private final PresenceEvents presenceEvents;

    public GameSocketController(GameService gameService, PresenceEvents presenceEvents) {
        this.gameService = gameService;
        this.presenceEvents = presenceEvents;
    }

    /** Benutzername der angemeldeten Session; ohne Session der in der Nachricht genannte Name. */
    private String resolveSender(Principal principal, GameEventMessage message) {
        if (principal != null && principal.getName() != null) {
            String username = gameService.findUsernameByEmail(principal.getName());
            if (username != null) {
                return username;
            }
        }
        return message.getSender();
    }

    @MessageMapping("/lobby/{lobbyCode}")
    @SendTo("/topic/lobby/{lobbyCode}")
    public GameEventMessage handleLobbyEvent(
            @DestinationVariable("lobbyCode") String lobbyCode,
            @Payload GameEventMessage message,
            Principal principal,
            @Header("simpSessionId") String sessionId) {
        String sender = resolveSender(principal, message);
        message.setSender(sender);

        if ("PLAYER_JOINED".equals(message.getType())) {
            presenceEvents.register(sessionId, sender, lobbyCode);
        }

        String host = gameService.getOrResolveHost(lobbyCode, sender);
        List<String> players = gameService.getLobbyPlayerNames(lobbyCode);
        message.setHost(host);
        message.setPlayers(players);
        message.setTotalPlayers(players.size());
        return message;
    }

    @MessageMapping("/game/{lobbyCode}/move")
    @SendTo("/topic/game/{lobbyCode}")
    public GameEventMessage handleGameMove(
            @DestinationVariable("lobbyCode") String lobbyCode,
            @Payload GameEventMessage move,
            Principal principal) {
        try {
            return processMove(lobbyCode, move, resolveSender(principal, move));
        } catch (RuntimeException e) {
            log.info("Spielzug in Lobby {} verworfen: {}", lobbyCode, e.getMessage());
            return null; // null = keine Antwort an die Clients
        }
    }

    private GameEventMessage processMove(String lobbyCode, GameEventMessage move, String sender) {
        move.setSender(sender);

        String host = gameService.getOrResolveHost(lobbyCode, sender);
        move.setHost(host);

        String type = move.getType() != null ? move.getType() : "";

        switch (type) {
            case "START_GAME" -> {
                if (!gameService.isHost(lobbyCode, sender)) {
                    move.setType("NOT_HOST");
                    move.setPayload("Nur Host " + host + " darf die Kategorie wählen und das Spiel starten.");
                    return move;
                }

                List<String> lobbyPlayers = gameService.getLobbyPlayerNames(lobbyCode);
                if (lobbyPlayers.size() < MIN_PLAYERS_TO_START) {
                    move.setType("NOT_ENOUGH_PLAYERS");
                    move.setPlayers(lobbyPlayers);
                    move.setTotalPlayers(lobbyPlayers.size());
                    move.setPayload("Du bist noch alleine im Raum – warte auf mindestens einen weiteren Spieler (mind. 2 Spieler erforderlich).");
                    return move;
                }

                String requestedCategory = move.getPayload() != null && !move.getPayload().isBlank()
                        ? move.getPayload().trim()
                        : "PROFI";

                boolean isProfi = "PROFI".equalsIgnoreCase(requestedCategory)
                        || "MASTER".equalsIgnoreCase(requestedCategory);
                boolean isMini = "MINI".equalsIgnoreCase(requestedCategory);
                int rundenAnzahl = isMini ? 5 : (isProfi ? 20 : 10);
                if (!isMini && move.getRounds() >= 3 && move.getRounds() <= 20) {
                    rundenAnzahl = move.getRounds(); // Wunsch des Hosts (3 bis 20 Runden)
                }

                Runde ersteRunde = gameService.startGame(lobbyCode, requestedCategory, rundenAnzahl);
                ActiveGameState state = gameService.getActiveGameState(lobbyCode);

                move.setType("GAME_STARTED");
                move.setQuestionId(ersteRunde.getFrage().getId());
                move.setPayload(ersteRunde.getFrage().getFragetext());
                if (state != null) {
                    List<String> names = state.getSpielerNamen();
                    move.setPlayers(names);
                    move.setAnsweredCount(0);
                    move.setTotalPlayers(names.size());
                }
            }
            case "SUBMIT_ANSWER" -> {
                GegebeneAntwort bewertet = gameService.submitAnswer(
                        lobbyCode,
                        sender,
                        move.getQuestionId(),
                        move.getAnswerOptionId()
                );
                ActiveGameState state = gameService.getActiveGameState(lobbyCode);
                move.setType("ANSWER_SUBMITTED");
                move.setPayload("richtig=" + bewertet.isRichtig()
                        + ", punkte=" + bewertet.getPunkte()
                        + ", bonus=" + bewertet.getStreakBonus()
                        + ", doppelt=" + bewertet.isVerdoppelt()
                        + ", serie=" + bewertet.getSerie()
                        + ", gesamt=" + bewertet.getGesamtPunkte());
                if (state != null) {
                    List<String> names = state.getSpielerNamen();
                    move.setPlayers(names);
                    move.setAnsweredCount(state.getAnzahlAntwortenInAktuellerRunde());
                    move.setTotalPlayers(names.size());
                }
            }
            case "USE_JOKER" -> {
                // Antwort: JOKER_USED mit FIFTY_FIFTY:<ids> bzw. DOUBLE; ungültige Joker-Wünsche werden verworfen
                String result = gameService.useJoker(lobbyCode, sender, move.getPayload());
                move.setType("JOKER_USED");
                move.setPayload(result);
            }
            case "NEXT_ROUND" -> {
                ActiveGameState currentState = gameService.getActiveGameState(lobbyCode);
                if (currentState == null) {
                    return null; // Spiel ist bereits beendet (z. B. paralleler Klick eines Mitspielers)
                }

                Runde naechste;
                // Prüfen und Weiterschalten müssen zusammen atomar sein (gleichzeitige Klicks mehrerer Spieler)
                synchronized (currentState) {
                    if (!currentState.habenAlleGeantwortet()) {
                        int beantwortet = currentState.getAnzahlAntwortenInAktuellerRunde();
                        int gesamt = currentState.getAnzahlSpieler();
                        move.setType("WAITING_FOR_ANSWERS");
                        move.setAnsweredCount(beantwortet);
                        move.setTotalPlayers(gesamt);
                        move.setPayload("In die nächste Runde kommst du erst, wenn alle eine Antwort gedrückt haben ("
                                + beantwortet + "/" + gesamt + " haben geantwortet).");
                        return move;
                    }
                    naechste = gameService.nextRoundOrFinish(lobbyCode);
                }

                if (naechste != null) {
                    List<String> names = currentState.getSpielerNamen();
                    move.setType("NEXT_ROUND");
                    move.setQuestionId(naechste.getFrage().getId());
                    move.setPayload(naechste.getFrage().getFragetext());
                    move.setPlayers(names);
                    move.setAnsweredCount(0);
                    move.setTotalPlayers(names.size());
                } else {
                    List<String> currentLobbyPlayers = gameService.getLobbyPlayerNames(lobbyCode);
                    move.setType("GAME_FINISHED");
                    move.setPlayers(currentLobbyPlayers.isEmpty() ? currentState.getSpielerNamen() : currentLobbyPlayers);
                    move.setTotalPlayers(move.getPlayers().size());
                    move.setPayload(GameService.formatScoresJson(currentState.getPunktestand()));
                }
            }
            default -> {
                // Reine Info-/Chat-Events direkt durchreichen
            }
        }

        return move;
    }
}
