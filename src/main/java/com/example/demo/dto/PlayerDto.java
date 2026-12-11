package com.example.demo.dto;

import com.example.demo.model.Player;

/**
 * Öffentliche Sicht auf einen Spieler. Enthält bewusst KEINE vertraulichen
 * Daten (kein Passwort, keine E-Mail) und wird in allen REST-Antworten
 * anstelle der Entity {@link Player} zurückgegeben.
 */
public class PlayerDto {

    private final Long id;
    private final String username;
    private final int score;

    public PlayerDto(Long id, String username, int score) {
        this.id = id;
        this.username = username;
        this.score = score;
    }

    public static PlayerDto from(Player player) {
        return new PlayerDto(player.getId(), player.getUsername(), player.getScore());
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public int getScore() { return score; }
}
