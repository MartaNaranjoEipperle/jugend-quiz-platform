package com.example.demo.controller;

import java.security.Principal;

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
public class GameSocketController {

    private final GameService gameService;

    public GameSocketController(GameService gameService) {
        this.gameService = gameService;
    }

    @MessageMapping("/lobby/{lobbyCode}")
    @SendTo("/topic/lobby/{lobbyCode}")
    public GameEventMessage handleLobbyJoin(
            @DestinationVariable("lobbyCode") String lobbyCode,
            @Payload GameEventMessage message,
            Principal principal) {
        if (principal != null && (message.getSender() == null || message.getSender().isBlank())) {
            message.setSender(principal.getName());
        }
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

        String type = move.getType() != null ? move.getType() : "";

        switch (type) {
            case "START_GAME" -> {
                String requestedCategory = move.getPayload() != null && !move.getPayload().isBlank()
                        ? move.getPayload().trim()
                        : "PROFI";

                boolean isProfi = "PROFI".equalsIgnoreCase(requestedCategory)
                        || "MASTER".equalsIgnoreCase(requestedCategory);
                int rundenAnzahl = isProfi ? 20 : 10;

                Runde ersteRunde = gameService.startGame(lobbyCode, requestedCategory, rundenAnzahl);
                move.setType("GAME_STARTED");
                move.setQuestionId(ersteRunde.getFrage().getId());
                move.setPayload(ersteRunde.getFrage().getFragetext());
            }
            case "SUBMIT_ANSWER" -> {
                GegebeneAntwort bewertet = gameService.submitAnswer(
                        lobbyCode,
                        sender,
                        move.getAnswerOptionId(),
                        move.getResponseTimeMs()
                );
                move.setType("ANSWER_SUBMITTED");
                move.setPayload("richtig=" + bewertet.isRichtig() + ", punkte=" + bewertet.getPunkte());
            }
            case "NEXT_ROUND" -> {
                Runde naechste = gameService.nextRoundOrFinish(lobbyCode);
                if (naechste != null) {
                    move.setType("NEXT_ROUND");
                    move.setQuestionId(naechste.getFrage().getId());
                    move.setPayload(naechste.getFrage().getFragetext());
                } else {
                    ActiveGameState state = gameService.getActiveGameState(lobbyCode);
                    move.setType("GAME_FINISHED");
                    move.setPayload(state != null ? state.getPunktestand().toString() : "Spiel beendet");
                }
            }
            default -> {
                // Unbekannte oder reine Info-Events direkt durchreichen
            }
        }

        return move;
    }
}