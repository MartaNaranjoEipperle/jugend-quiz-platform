package com.example.demo.dto;

import java.util.List;

/**
 * Zusammenfassung einer Lobby für die Lobby-Liste (Code, Status, Spieler, Restzeit bis zum Ablauf).
 */
public class LobbySummaryDto {

    private String lobbyCode;
    private String status;
    private int maxPlayers;
    private List<String> players;
    private Long secondsUntilExpiry;

    public LobbySummaryDto(String lobbyCode, String status, int maxPlayers, List<String> players) {
        this(lobbyCode, status, maxPlayers, players, null);
    }

    public LobbySummaryDto(String lobbyCode,
                           String status,
                           int maxPlayers,
                           List<String> players,
                           Long secondsUntilExpiry) {
        this.lobbyCode = lobbyCode;
        this.status = status;
        this.maxPlayers = maxPlayers;
        this.players = players;
        this.secondsUntilExpiry = secondsUntilExpiry;
    }

    public String getLobbyCode() {
        return lobbyCode;
    }

    public String getStatus() {
        return status;
    }

    public int getMaxPlayers() {
        return maxPlayers;
    }

    public List<String> getPlayers() {
        return players;
    }

    public Long getSecondsUntilExpiry() {
        return secondsUntilExpiry;
    }
}
