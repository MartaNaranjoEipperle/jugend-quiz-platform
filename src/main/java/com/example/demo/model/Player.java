package com.example.demo.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

@Entity
@Table(name = "players")
/**
 * Registrierter Spieler. Das Passwort wird nur als BCrypt-Hash gespeichert; {@code score} ist
 * der über alle Partien aufsummierte Gesamtscore (Grundlage der Highscore-Liste).
 */
public class Player {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    @JsonIgnore // Verhindert, dass das Passwort im JSON mitgeschickt wird
    private String password;

    /** Wunschfarbe des Benutzernamens als Hex-Wert (z. B. "#22d3ee"); {@code null} = Standardfarbe. */
    @Column(length = 7)
    private String nameColor;

    private int score = 0;

    private boolean ready = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lobby_id")
    @JsonIgnore
    private Lobby lobby;

    public Player() {}

    public Player(String username, String email, String password) {
        this.username = username;
        this.email = email;
        this.password = password;
    }

    // Getter und Setter
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getNameColor() { return nameColor; }
    public void setNameColor(String nameColor) { this.nameColor = nameColor; }

    public int getScore() { return score; }
    public void setScore(int score) { this.score = score; }

    public boolean isReady() { return ready; }
    public void setReady(boolean ready) { this.ready = ready; }

    public Lobby getLobby() { return lobby; }
    public void setLobby(Lobby lobby) { this.lobby = lobby; }
}