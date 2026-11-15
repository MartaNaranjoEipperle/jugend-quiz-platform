package com.example.demo.controller;

import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.stereotype.Controller;

/**
 * STOMP-Controller für die Echtzeit-WebSocket-Kommunikation während des Spiels und in der Lobby.
 * Setzt den in der Architektur geforderten WebSocket-Spielablauf um.
 */
@Controller
public class GameSocketController {

    /**
     * Verarbeitet den Beitritt von Spielern zur Lobby in Echtzeit.
     * 
     * @param lobbyCode Der eindeutige Code der Lobby.
     * @param message   Die Nachricht bzw. der Spieler, der der Lobby beigetreten ist.
     * @return Ein Broadcast an alle im gleichen Lobby-Topic angemeldeten Clients.
     */
    @MessageMapping("/lobby/{lobbyCode}")
    @SendTo("/topic/lobby/{lobbyCode}")
    public String handleLobbyJoin(@DestinationVariable String lobbyCode, String message) {
        // Gibt die Aktualisierung an alle Spieler in der Lobby weiter
        return message;
    }

    /**
     * Verarbeitet eingehende Spielzüge und gegebene Antworten während einer Quiz-Runde.
     * 
     * @param lobbyCode Der Code der laufenden Lobby.
     * @param move      Das Objekt mit den Daten zum Spielzug (z.B. ausgewählte Antwort).
     * @return Der aktualisierte Spielstatus, der an alle Teilnehmer im Spiel-Topic gesendet wird.
     */
    @MessageMapping("/game/{lobbyCode}/move")
    @SendTo("/topic/game/{lobbyCode}")
    public String handleGameMove(@DestinationVariable String lobbyCode, String move) {
        // Verarbeitet den Spielzug und sendet das Ergebnis an alle Clients
        return move;
    }
}