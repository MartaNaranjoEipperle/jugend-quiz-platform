package com.example.demo.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.example.demo.model.Frage;
import com.example.demo.model.Runde;

/**
 * Hält den aktuellen Zustand einer laufenden Quiz-Partie im Arbeitsspeicher (RAM).
 */
public class ActiveGameState {

    private final String lobbyCode;
    private final List<Frage> fragen;
    private int aktuelleRundenIndex = -1;
    private Runde aktuelleRunde;
    private final Map<String, Integer> punktestand = new HashMap<>();
    private final List<Runde> gespielteRunden = new ArrayList<>();

    public ActiveGameState(String lobbyCode, List<Frage> fragen, List<String> usernames) {
        this.lobbyCode = lobbyCode;
        this.fragen = fragen;
        for (String user : usernames) {
            this.punktestand.put(user, 0);
        }
    }

    public Runde naechsteRunde() {
        aktuelleRundenIndex++;
        if (aktuelleRundenIndex >= fragen.size()) {
            aktuelleRunde = null;
            return null;
        }
        Runde runde = new Runde();
        runde.setId((long) (aktuelleRundenIndex + 1));
        runde.setPosition(aktuelleRundenIndex + 1);
        runde.setGestartetAm(new java.util.Date());
        runde.setFrage(fragen.get(aktuelleRundenIndex));

        this.aktuelleRunde = runde;
        this.gespielteRunden.add(runde);
        return runde;
    }

    public void addPunkte(String username, int punkte) {
        punktestand.put(username, punktestand.getOrDefault(username, 0) + punkte);
    }

    public String getLobbyCode() { return lobbyCode; }
    public int getAktuelleRundenIndex() { return aktuelleRundenIndex; }
    public int getGesamtRunden() { return fragen.size(); }
    public Runde getAktuelleRunde() { return aktuelleRunde; }
    public Map<String, Integer> getPunktestand() { return punktestand; }
    public List<Runde> getGespielteRunden() { return gespielteRunden; }
}