package com.example.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.demo.model.Antwortoption;
import com.example.demo.model.Frage;
import com.example.demo.model.GegebeneAntwort;

/**
 * Weitere Unit-Tests für Serienbonus, Joker, Zeitablauf und Spielerverwaltung im Spielzustand
 * (ohne Spring-Kontext und ohne Datenbank).
 */
class SerieUndJokerTest {

    private static Frage frage(long id) {
        Frage f = new Frage();
        f.setId(id);
        f.setZeitlimit(20);
        List<Antwortoption> optionen = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Antwortoption o = new Antwortoption();
            o.setId(id * 10 + i);
            o.setRichtig(i == 0);
            optionen.add(o);
        }
        f.setOptionen(optionen);
        return f;
    }

    /** Spielzustand mit der angegebenen Anzahl Fragen; die erste Runde läuft bereits. */
    private static ActiveGameState spiel(int fragen, String... spieler) {
        List<Frage> liste = new ArrayList<>();
        for (int i = 1; i <= fragen; i++) {
            liste.add(frage(i));
        }
        ActiveGameState state = new ActiveGameState("ABC123", spieler[0], "Profi", liste, List.of(spieler));
        state.naechsteRunde();
        return state;
    }

    private static GegebeneAntwort antwort(String name, boolean richtig, int punkte) {
        GegebeneAntwort a = new GegebeneAntwort();
        a.setUsername(name);
        a.setRichtig(richtig);
        a.setPunkte(richtig ? punkte : 0);
        return a;
    }

    /** Gibt die Antwort ab und liefert sie zurück, damit Bonus und Serie geprüft werden können. */
    private static GegebeneAntwort gib(ActiveGameState state, String name, boolean richtig) {
        GegebeneAntwort a = antwort(name, richtig, 90);
        assertTrue(state.registerAnswer(a));
        return a;
    }

    @Test
    void serienbonusTabelle() {
        assertEquals(0, ActiveGameState.berechneSerienBonus(0));
        assertEquals(0, ActiveGameState.berechneSerienBonus(1));
        assertEquals(10, ActiveGameState.berechneSerienBonus(2));
        assertEquals(20, ActiveGameState.berechneSerienBonus(3));
        assertEquals(50, ActiveGameState.berechneSerienBonus(6));
        assertEquals(50, ActiveGameState.berechneSerienBonus(20), "der Bonus ist auf 50 begrenzt");
    }

    @Test
    void serienbonusStiegBisZumMaximumUndBleibtDann() {
        ActiveGameState state = spiel(7, "anna", "ben");
        int[] erwartet = {0, 10, 20, 30, 40, 50, 50};
        for (int i = 0; i < erwartet.length; i++) {
            GegebeneAntwort a = gib(state, "anna", true);
            assertEquals(erwartet[i], a.getStreakBonus(), "Bonus in Runde " + (i + 1));
            assertEquals(90 + erwartet[i], a.getPunkte());
            gib(state, "ben", false);
            state.naechsteRunde();
        }
    }

    @Test
    void zeitablaufSetztDieSerieZurueck() {
        ActiveGameState state = spiel(3, "anna", "ben");
        gib(state, "anna", true);
        gib(state, "ben", true);

        state.naechsteRunde();
        state.registerTimeouts(20_000); // niemand antwortet

        state.naechsteRunde();
        GegebeneAntwort a = gib(state, "anna", true);
        assertEquals(0, a.getStreakBonus(), "nach einem Zeitablauf beginnt die Serie neu");
        assertEquals(1, a.getSerie());
        assertEquals(1, state.getBesteSerie("anna"), "die frühere Serie von 1 war nicht länger");
    }

    @Test
    void serienDerSpielerSindUnabhaengig() {
        ActiveGameState state = spiel(3, "anna", "ben");
        gib(state, "anna", true);
        gib(state, "ben", true);

        state.naechsteRunde();
        gib(state, "anna", true);
        gib(state, "ben", false);

        state.naechsteRunde();
        GegebeneAntwort anna = gib(state, "anna", true);
        GegebeneAntwort ben = gib(state, "ben", true);
        assertEquals(20, anna.getStreakBonus());
        assertEquals(0, ben.getStreakBonus(), "Bens Serie wurde durch die falsche Antwort unterbrochen");
    }

    @Test
    void besteSerieMerktSichDenHoechstenWert() {
        ActiveGameState state = spiel(5, "anna", "ben");
        boolean[] verlauf = {true, true, false, true, false};
        for (boolean richtig : verlauf) {
            gib(state, "anna", richtig);
            gib(state, "ben", false);
            state.naechsteRunde();
        }
        assertEquals(2, state.getBesteSerie("anna"));
        assertEquals(0, state.getBesteSerie("ben"));
    }

    @Test
    void doppeltePunkteZaehlenInklusiveSerienbonus() {
        ActiveGameState state = spiel(2, "anna", "ben");
        gib(state, "anna", true);
        gib(state, "ben", false);

        state.naechsteRunde();
        state.useDouble("anna");
        GegebeneAntwort a = gib(state, "anna", true);
        assertEquals(10, a.getStreakBonus());
        assertEquals(200, a.getPunkte(), "(90 + 10 Bonus) x 2");
        assertTrue(a.isVerdoppelt());
        assertEquals(290, state.getPunktestand().get("anna"));
    }

    @Test
    void doppeltePunkteBeiFalscherAntwortSindVerbraucht() {
        ActiveGameState state = spiel(3, "anna", "ben");
        state.useDouble("anna");
        GegebeneAntwort a = gib(state, "anna", false);
        assertEquals(0, a.getPunkte());
        assertFalse(a.isVerdoppelt());
        assertEquals(1, state.getJokerGenutzt("anna"));

        gib(state, "ben", false);
        state.naechsteRunde();
        assertThrows(IllegalStateException.class, () -> state.useDouble("anna"));
    }

    @Test
    void jokerWirkenNurInDerRundeInDerSieEingesetztWurden() {
        ActiveGameState state = spiel(3, "anna", "ben");
        state.useDouble("anna");
        gib(state, "anna", true);
        gib(state, "ben", true);

        state.naechsteRunde();
        GegebeneAntwort a = gib(state, "anna", true);
        assertFalse(a.isVerdoppelt(), "in der nächsten Runde ist der Joker nicht mehr aktiv");
    }

    @Test
    void jokerOhneLaufendeRundeWerdenAbgelehnt() {
        ActiveGameState state = new ActiveGameState("ABC123", "anna", "Profi", List.of(frage(1)), List.of("anna", "ben"));
        assertThrows(IllegalStateException.class, () -> state.useDouble("anna"));
        assertThrows(IllegalStateException.class, () -> state.useFiftyFifty("anna"));
    }

    @Test
    void beideJokerKoennenInDerselbenRundeKombiniertWerden() {
        ActiveGameState state = spiel(2, "anna", "ben");
        state.useFiftyFifty("anna");
        state.useDouble("anna");
        assertEquals(2, state.getJokerGenutzt("anna"));
        assertEquals(0, state.getJokerGenutzt("ben"));
    }

    @Test
    void spielernamenWerdenOhneBeachtungDerGrossschreibungErkannt() {
        ActiveGameState state = spiel(1, "Anna", "ben");
        assertTrue(state.hatSpieler("anna"));
        assertTrue(state.hatSpieler("  BEN "));
        assertFalse(state.hatSpieler("mallory"));
        assertEquals("Anna", state.kanonischerName("ANNA"));
        assertNull(state.kanonischerName("mallory"));
        assertNull(state.kanonischerName(null));
    }

    @Test
    void ausgeschiedenerSpielerKannNichtMehrAntworten() {
        ActiveGameState state = spiel(2, "anna", "ben");
        assertTrue(state.removePlayer("ben"));
        assertFalse(state.registerAnswer(antwort("ben", true, 90)));
        assertFalse(state.removePlayer("ben"), "zweites Entfernen findet niemanden mehr");
    }

    @Test
    void nachSpielendeWirdKeineAntwortMehrGewertet() {
        ActiveGameState state = spiel(1, "anna", "ben");
        assertNull(state.naechsteRunde());
        assertFalse(state.registerAnswer(antwort("anna", true, 90)));
        assertTrue(state.registerTimeouts(20_000).isEmpty());
    }
}
