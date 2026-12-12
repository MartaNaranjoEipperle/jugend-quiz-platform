package com.example.demo.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

/**
 * Profilbild eines Spielers. Bewusst eine eigene Tabelle (Primärschlüssel = Spieler-ID),
 * damit die Bilddaten nicht bei jeder Spieler-/Lobby-Abfrage mitgeladen werden.
 */
@Entity
@Table(name = "player_avatars")
public class PlayerAvatar {

    @Id
    private Long playerId;

    @Column(nullable = false)
    private String contentType;

    @Lob
    @Column(nullable = false)
    private byte[] data;

    public PlayerAvatar() {}

    public PlayerAvatar(Long playerId, String contentType, byte[] data) {
        this.playerId = playerId;
        this.contentType = contentType;
        this.data = data;
    }

    public Long getPlayerId() { return playerId; }
    public String getContentType() { return contentType; }
    public byte[] getData() { return data; }
}
