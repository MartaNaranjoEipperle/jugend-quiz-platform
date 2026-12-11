package com.example.demo.dto;

/**
 * Eingabedaten für Lobby beitreten/verlassen, Logout und Heartbeat.
 */
public class PlayerJoinDto {
    private String username;
    private String lobbyCode;

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getLobbyCode() { return lobbyCode; }
    public void setLobbyCode(String lobbyCode) { this.lobbyCode = lobbyCode; }
}