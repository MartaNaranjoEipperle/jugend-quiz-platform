package com.example.demo.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Ergebnis eines Spielers in einer beendeten Partie (Spielhistorie).
 * Pro Spieler und Partie wird genau ein Datensatz gespeichert; daraus entstehen die
 * Statistiken (gespielt, gewonnen, verloren, beste Punktzahl).
 */
@Entity
@Table(name = "spiel_ergebnisse")
public class SpielErgebnis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id")
    private Player player;

    @Column(length = 16)
    private String lobbyCode;

    private String kategorie;
    private LocalDateTime gespieltAm;
    private int punkte;

    /** Platzierung in der Partie (1 = beste Punktzahl; bei Punktgleichheit gleicher Rang). */
    private int rang;
    private int anzahlSpieler;

    /** Gewonnen = höchste Punktzahl der Partie (und mindestens 1 Punkt). */
    private boolean gewonnen;
    private int richtigeAntworten;
    private int anzahlRunden;

    /** Längste Serie richtiger Antworten in dieser Partie. */
    private int besteSerie;

    /** Anzahl eingesetzter Joker (0 bis 2). */
    private int jokerGenutzt;

    public SpielErgebnis() {}

    public SpielErgebnis(Player player, String lobbyCode, String kategorie, LocalDateTime gespieltAm,
                         int punkte, int rang, int anzahlSpieler, boolean gewonnen,
                         int richtigeAntworten, int anzahlRunden, int besteSerie, int jokerGenutzt) {
        this.player = player;
        this.lobbyCode = lobbyCode;
        this.kategorie = kategorie;
        this.gespieltAm = gespieltAm;
        this.punkte = punkte;
        this.rang = rang;
        this.anzahlSpieler = anzahlSpieler;
        this.gewonnen = gewonnen;
        this.richtigeAntworten = richtigeAntworten;
        this.anzahlRunden = anzahlRunden;
        this.besteSerie = besteSerie;
        this.jokerGenutzt = jokerGenutzt;
    }

    public Long getId() { return id; }
    public Player getPlayer() { return player; }
    public String getLobbyCode() { return lobbyCode; }
    public String getKategorie() { return kategorie; }
    public LocalDateTime getGespieltAm() { return gespieltAm; }
    public int getPunkte() { return punkte; }
    public int getRang() { return rang; }
    public int getAnzahlSpieler() { return anzahlSpieler; }
    public boolean isGewonnen() { return gewonnen; }
    public int getRichtigeAntworten() { return richtigeAntworten; }
    public int getAnzahlRunden() { return anzahlRunden; }
    public int getBesteSerie() { return besteSerie; }
    public int getJokerGenutzt() { return jokerGenutzt; }
}
