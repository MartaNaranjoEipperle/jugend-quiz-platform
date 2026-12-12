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
    private final String nameColor;

    public PlayerDto(Long id, String username, int score, String nameColor) {
        this.id = id;
        this.username = username;
        this.score = score;
        this.nameColor = nameColor;
    }

    public static PlayerDto from(Player player) {
        return new PlayerDto(player.getId(), player.getUsername(), player.getScore(), player.getNameColor());
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public int getScore() { return score; }
    public String getNameColor() { return nameColor; }
}
