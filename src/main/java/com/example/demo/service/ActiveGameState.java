package com.example.demo.service;

import java.util.ArrayList;
import java.util.Date;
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
    private final String hostUsername;
    private final List<Frage> fragen;
    private final List<String> spielerNamen;
    private int aktuelleRundenIndex = -1;
    private Runde aktuelleRunde;
    private final Map<String, Integer> punktestand = new HashMap<>();
    private final List<Runde> gespielteRunden = new ArrayList<>();

    public ActiveGameState(String lobbyCode, String hostUsername, List<Frage> fragen, List<String> usernames) {
        this.lobbyCode = lobbyCode;
        this.hostUsername = hostUsername;
        this.fragen = fragen;
        this.spielerNamen = new ArrayList<>(usernames);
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
        runde.setGestartetAm(new Date());
        runde.setFrage(fragen.get(aktuelleRundenIndex));

        this.aktuelleRunde = runde;
        this.gespielteRunden.add(runde);
        return runde;
    }

    public void addPunkte(String username, int punkte) {
        punktestand.put(username, punktestand.getOrDefault(username, 0) + punkte);
    }

    public int getAnzahlAntwortenInAktuellerRunde() {
        if (aktuelleRunde == null) {
            return 0;
        }
        return (int) aktuelleRunde.getAntworten().stream()
                .map(a -> a.getUsername() != null ? a.getUsername().trim().toLowerCase() : "")
                .filter(name -> !name.isBlank())
                .distinct()
                .count();
    }

    public boolean habenAlleGeantwortet() {
        if (aktuelleRunde == null) {
            return true;
        }
        int gesamt = spielerNamen.size() > 0 ? spielerNamen.size() : punktestand.size();
        if (gesamt <= 0) {
            gesamt = 1;
        }
        return getAnzahlAntwortenInAktuellerRunde() >= gesamt;
    }

    public String getLobbyCode() {
        return lobbyCode;
    }

    public String getHostUsername() {
        return hostUsername;
    }

    public List<String> getSpielerNamen() {
        return spielerNamen;
    }

    public int getAktuelleRundenIndex() {
        return aktuelleRundenIndex;
    }

    public int getGesamtRunden() {
        return fragen.size();
    }

    public Runde getAktuelleRunde() {
        return aktuelleRunde;
    }

    public Map<String, Integer> getPunktestand() {
        return punktestand;
    }

    public List<Runde> getGespielteRunden() {
        return gespielteRunden;
    }
}