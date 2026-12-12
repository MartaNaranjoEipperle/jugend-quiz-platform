package com.example.demo.service;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.example.demo.model.Frage;
import com.example.demo.model.GegebeneAntwort;
import com.example.demo.model.Runde;

/**
 * Hält den Zustand einer laufenden Quiz-Partie im Arbeitsspeicher (RAM).
 *
 * <p><b>Thread-Sicherheit:</b> Auf eine Partie greifen mehrere Threads gleichzeitig zu
 * (STOMP-Nachrichten der Spieler, Server-Timer, Verbindungsabbrüche). Deshalb sind alle Methoden
 * {@code synchronized} (Monitor = dieses Objekt). Zusammengesetzte Abläufe wie "prüfen und dann
 * eintragen" sind als eine einzige Methode ausgeführt (z. B. {@link #registerAnswer}), damit
 * zwischen Prüfung und Änderung kein anderer Thread dazwischenfunken kann. Aufrufer, die mehrere
 * Methoden zu einem atomaren Ablauf verbinden müssen, synchronisieren zusätzlich auf diesem Objekt.
 */
public class ActiveGameState {

    private final String lobbyCode;
    private final String hostUsername;
    private final String kategorie;
    private final List<Frage> fragen;
    private final List<String> spielerNamen;
    private final Map<String, Integer> punktestand = new LinkedHashMap<>();
    private final List<Runde> gespielteRunden = new ArrayList<>();
    private int aktuelleRundenIndex = -1;
    private Runde aktuelleRunde;
    private boolean finished;

    public ActiveGameState(String lobbyCode, String hostUsername, String kategorie,
                           List<Frage> fragen, List<String> usernames) {
        this.lobbyCode = lobbyCode;
        this.hostUsername = hostUsername;
        this.kategorie = kategorie;
        this.fragen = new ArrayList<>(fragen);
        this.spielerNamen = new ArrayList<>(usernames);
        for (String user : usernames) {
            this.punktestand.put(user, 0);
        }
    }

    private static String norm(String name) {
        return name == null ? "" : name.trim().toLowerCase();
    }

    /** Anzahl der Antworten der noch aktiven Spieler in der aktuellen Runde (ohne Ausgeschiedene). */
    private int zaehleAntwortenAktiverSpieler() {
        if (aktuelleRunde == null) {
            return 0;
        }
        return (int) aktuelleRunde.getAntworten().stream()
                .map(a -> norm(a.getUsername()))
                .filter(n -> !n.isEmpty())
                .filter(n -> spielerNamen.stream().anyMatch(s -> norm(s).equals(n)))
                .distinct()
                .count();
    }

    /** Wechselt zur nächsten Runde; {@code null}, wenn alle Fragen gespielt sind. */
    public synchronized Runde naechsteRunde() {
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

    public synchronized void addPunkte(String username, int punkte) {
        punktestand.put(username, punktestand.getOrDefault(username, 0) + punkte);
    }

    /**
     * Trägt die Antwort eines Spielers atomar ein: Prüfung "Spieler nimmt teil und hat noch nicht
     * geantwortet", Eintrag in die Runde und Punktegutschrift passieren in einem Schritt.
     *
     * @return {@code false}, wenn keine Runde läuft, der Spieler nicht teilnimmt oder schon geantwortet hat
     */
    public synchronized boolean registerAnswer(GegebeneAntwort antwort) {
        if (finished || aktuelleRunde == null || antwort == null) {
            return false;
        }
        String kanonisch = kanonischerName(antwort.getUsername());
        if (kanonisch == null) {
            return false;
        }
        boolean schonGeantwortet = aktuelleRunde.getAntworten().stream()
                .anyMatch(a -> norm(a.getUsername()).equals(norm(kanonisch)));
        if (schonGeantwortet) {
            return false;
        }
        antwort.setUsername(kanonisch);
        aktuelleRunde.addAntwort(antwort);
        addPunkte(kanonisch, antwort.getPunkte());
        return true;
    }

    /**
     * Zeitablauf: Alle Spieler, die in der aktuellen Runde noch nicht geantwortet haben,
     * erhalten eine "Zeitüberschreitung" (falsch, 0 Punkte).
     *
     * @return Namen der Spieler, für die eine Zeitüberschreitung eingetragen wurde
     */
    public synchronized List<String> registerTimeouts(long zeitlimitMs) {
        List<String> betroffene = new ArrayList<>();
        if (finished || aktuelleRunde == null) {
            return betroffene;
        }
        for (String name : spielerNamen) {
            boolean hatGeantwortet = aktuelleRunde.getAntworten().stream()
                    .anyMatch(a -> norm(a.getUsername()).equals(norm(name)));
            if (!hatGeantwortet) {
                GegebeneAntwort timeout = new GegebeneAntwort();
                timeout.setUsername(name);
                timeout.setAnswerOptionId(null);
                timeout.setAntwortzeitMs(zeitlimitMs);
                timeout.setRichtig(false);
                timeout.setPunkte(0);
                aktuelleRunde.addAntwort(timeout);
                betroffene.add(name);
            }
        }
        return betroffene;
    }

    /** Entfernt einen Spieler aus der laufenden Partie (Punkte bleiben im Endstand erhalten). */
    public synchronized boolean removePlayer(String username) {
        String key = norm(username);
        return spielerNamen.removeIf(s -> norm(s).equals(key));
    }

    /** Schreibweise des Spielers, wie sie beim Spielstart gespeichert wurde; {@code null}, wenn kein Teilnehmer. */
    public synchronized String kanonischerName(String username) {
        String key = norm(username);
        return spielerNamen.stream().filter(s -> norm(s).equals(key)).findFirst().orElse(null);
    }

    public synchronized boolean hatSpieler(String username) {
        return kanonischerName(username) != null;
    }

    public synchronized int getAnzahlAntwortenInAktuellerRunde() {
        return zaehleAntwortenAktiverSpieler();
    }

    public synchronized boolean habenAlleGeantwortet() {
        if (aktuelleRunde == null) {
            return true;
        }
        if (spielerNamen.isEmpty()) {
            return true;
        }
        return zaehleAntwortenAktiverSpieler() >= spielerNamen.size();
    }

    /** Anzahl der richtigen Antworten eines Spielers über alle gespielten Runden. */
    public synchronized int richtigeAntworten(String username) {
        String key = norm(username);
        return (int) gespielteRunden.stream()
                .flatMap(r -> r.getAntworten().stream())
                .filter(a -> norm(a.getUsername()).equals(key) && a.isRichtig())
                .count();
    }

    public synchronized int getAnzahlSpieler() {
        return spielerNamen.size();
    }

    public synchronized boolean isFinished() {
        return finished;
    }

    public synchronized void markFinished() {
        this.finished = true;
    }

    public String getLobbyCode() {
        return lobbyCode;
    }

    public String getHostUsername() {
        return hostUsername;
    }

    public String getKategorie() {
        return kategorie;
    }

    /** Kopie der Namen der aktuell teilnehmenden Spieler. */
    public synchronized List<String> getSpielerNamen() {
        return new ArrayList<>(spielerNamen);
    }

    public synchronized int getAktuelleRundenIndex() {
        return aktuelleRundenIndex;
    }

    public int getGesamtRunden() {
        return fragen.size();
    }

    public synchronized Runde getAktuelleRunde() {
        return aktuelleRunde;
    }

    /** Kopie des Punktestands (Benutzername → Punkte), auch von bereits ausgeschiedenen Spielern. */
    public synchronized Map<String, Integer> getPunktestand() {
        return new LinkedHashMap<>(punktestand);
    }

    public synchronized List<Runde> getGespielteRunden() {
        return new ArrayList<>(gespielteRunden);
    }
}
