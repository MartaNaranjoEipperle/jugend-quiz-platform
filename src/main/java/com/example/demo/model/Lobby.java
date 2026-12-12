package com.example.demo.model;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "lobbies")
/**
 * Spielraum, in dem sich 2–{@code maxPlayers} Spieler treffen (Spieler-Matching über Lobby-Code).
 * Status: WAITING → IN_GAME → zurück auf WAITING nach Spielende. {@code @Version} sichert
 * gleichzeitige Änderungen per optimistischem Locking ab.
 */
public class Lobby {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String lobbyCode;

    private int maxPlayers = 4;

    @Enumerated(EnumType.STRING)
    private LobbyStatus status = LobbyStatus.WAITING;

    @Version
    private Long version;

    // WICHTIG: kein orphanRemoval/cascade REMOVE - sonst wird der Spieler-Account
    // geloescht, sobald er aus der Lobby entfernt wird (Abmelden, Lobby verlassen, Inaktivitaet).
    @OneToMany(mappedBy = "lobby")
    private List<Player> players = new ArrayList<>();

    public enum LobbyStatus {
        WAITING, IN_GAME, FINISHED
    }

    public Lobby() {}

    public Lobby(String lobbyCode) {
        this.lobbyCode = lobbyCode;
    }

    public void addPlayer(Player player) {
        players.add(player);
        player.setLobby(this);
    }

    public void removePlayer(Player player) {
        players.remove(player);
        player.setLobby(null);
    }

    // Getter und Setter
    public Long getId() { return id; }
    public String getLobbyCode() { return lobbyCode; }
    
    public int getMaxPlayers() { return maxPlayers; }
    public void setMaxPlayers(int maxPlayers) { this.maxPlayers = maxPlayers; } // <-- HIER ERGÄNZEN

    public LobbyStatus getStatus() { return status; }
    public void setStatus(LobbyStatus status) { this.status = status; }

    public List<Player> getPlayers() { return players; }
    public Long getVersion() { return version; }
}

