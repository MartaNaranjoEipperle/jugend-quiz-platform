package com.example.demo.controller;

import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.stereotype.Controller;

import com.example.demo.dto.GameEventMessage;
import com.example.demo.model.GegebeneAntwort;
import com.example.demo.model.Runde;
import com.example.demo.service.ActiveGameState;
import com.example.demo.service.GameService;

@Controller
/**
 * STOMP-Controller für Echtzeit-Kommunikation. Lobby-Events laufen über
 * {@code /app/lobby/{code}}, Spielzüge (START_GAME, SUBMIT_ANSWER, NEXT_ROUND) über
 * {@code /app/game/{code}/move}; Antworten werden per Broadcast an {@code /topic/...} verteilt.
 */
public class GameSocketController {

    private static final int MIN_PLAYERS_TO_START = 2;
    private final GameService gameService;

    public GameSocketController(GameService gameService) {
        this.gameService = gameService;
    }

    @MessageMapping("/lobby/{lobbyCode}")
    @SendTo("/topic/lobby/{lobbyCode}")
    public GameEventMessage handleLobbyEvent(
            @DestinationVariable("lobbyCode") String lobbyCode,
            @Payload GameEventMessage message,
            Principal principal) {
        String sender = (principal != null && (message.getSender() == null || message.getSender().isBlank()))
                ? principal.getName()
                : message.getSender();
        message.setSender(sender);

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
        String sender = (principal != null && (move.getSender() == null || move.getSender().isBlank()))
                ? principal.getName()
                : move.getSender();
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
                int rundenAnzahl = isProfi ? 20 : 10;

                Runde ersteRunde = gameService.startGame(lobbyCode, requestedCategory, rundenAnzahl);
                ActiveGameState state = gameService.getActiveGameState(lobbyCode);

                move.setType("GAME_STARTED");
                move.setQuestionId(ersteRunde.getFrage().getId());
                move.setPayload(ersteRunde.getFrage().getFragetext());
                if (state != null) {
                    move.setPlayers(state.getSpielerNamen());
                    move.setAnsweredCount(0);
                    move.setTotalPlayers(state.getSpielerNamen().size());
                }
            }
            case "SUBMIT_ANSWER" -> {
                GegebeneAntwort bewertet = gameService.submitAnswer(
                        lobbyCode,
                        sender,
                        move.getAnswerOptionId(),
                        move.getResponseTimeMs()
                );
                ActiveGameState state = gameService.getActiveGameState(lobbyCode);
                move.setType("ANSWER_SUBMITTED");
                move.setPayload("richtig=" + bewertet.isRichtig() + ", punkte=" + bewertet.getPunkte());
                if (state != null) {
                    move.setPlayers(state.getSpielerNamen());
                    move.setAnsweredCount(state.getAnzahlAntwortenInAktuellerRunde());
                    move.setTotalPlayers(state.getSpielerNamen().size());
                }
            }
            case "NEXT_ROUND" -> {
                ActiveGameState currentState = gameService.getActiveGameState(lobbyCode);
                if (currentState != null && !currentState.habenAlleGeantwortet()) {
                    int beantwortet = currentState.getAnzahlAntwortenInAktuellerRunde();
                    int gesamt = currentState.getSpielerNamen().size();
                    move.setType("WAITING_FOR_ANSWERS");
                    move.setAnsweredCount(beantwortet);
                    move.setTotalPlayers(gesamt);
                    move.setPayload("In die nächste Runde kommst du erst, wenn alle eine Antwort gedrückt haben ("
                            + beantwortet + "/" + gesamt + " haben geantwortet).");
                    return move;
                }

                Runde naechste = gameService.nextRoundOrFinish(lobbyCode);
                ActiveGameState updatedState = gameService.getActiveGameState(lobbyCode);

                if (naechste != null) {
                    move.setType("NEXT_ROUND");
                    move.setQuestionId(naechste.getFrage().getId());
                    move.setPayload(naechste.getFrage().getFragetext());
                    if (updatedState != null) {
                        move.setPlayers(updatedState.getSpielerNamen());
                        move.setAnsweredCount(0);
                        move.setTotalPlayers(updatedState.getSpielerNamen().size());
                    }
                } else {
                    List<String> currentLobbyPlayers = gameService.getLobbyPlayerNames(lobbyCode);
                    move.setType("GAME_FINISHED");
                    if (updatedState != null) {
                        move.setPlayers(currentLobbyPlayers.isEmpty() ? updatedState.getSpielerNamen() : currentLobbyPlayers);
                        move.setTotalPlayers(move.getPlayers().size());
                        move.setPayload(formatScoresJson(updatedState.getPunktestand()));
                    } else {
                        move.setPlayers(currentLobbyPlayers);
                        move.setTotalPlayers(currentLobbyPlayers.size());
                        move.setPayload("{}");
                    }
                    gameService.cleanupFinishedGame(lobbyCode);
                }
            }
            default -> {
                // Reine Info-/Chat-Events direkt durchreichen
            }
        }

        return move;
    }

    private String formatScoresJson(Map<String, Integer> scores) {
        if (scores == null || scores.isEmpty()) {
            return "{}";
        }
        return scores.entrySet().stream()
                .map(e -> "\"" + escapeJson(e.getKey()) + "\":" + e.getValue())
                .collect(Collectors.joining(",", "{", "}"));
    }

    private String escapeJson(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
