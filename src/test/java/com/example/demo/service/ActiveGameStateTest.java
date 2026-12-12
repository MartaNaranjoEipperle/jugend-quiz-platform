package com.example.demo.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import com.example.demo.model.Antwortoption;
import com.example.demo.model.Frage;
import com.example.demo.model.GegebeneAntwort;

/**
 * Unit-Tests für den Spielzustand ohne Spring-Kontext und ohne Datenbank –
 * einschließlich eines Nebenläufigkeitstests (Race Condition bei doppelter Antwort).
 */
class ActiveGameStateTest {

    private static Frage frage(long id) {
        Frage f = new Frage();
        f.setId(id);
        f.setFragetext("Frage " + id);
        f.setZeitlimit(20);
        Antwortoption richtig = new Antwortoption();
        richtig.setId(id * 10 + 1);
        richtig.setRichtig(true);
        Antwortoption falsch = new Antwortoption();
        falsch.setId(id * 10 + 2);
        falsch.setRichtig(false);
        f.setOptionen(List.of(richtig, falsch));
        return f;
    }

    private static ActiveGameState spiel(String... spieler) {
        ActiveGameState state = new ActiveGameState("ABC123", spieler[0], "Profi",
                List.of(frage(1), frage(2)), List.of(spieler));
        state.naechsteRunde();
        return state;
    }

    private static GegebeneAntwort antwort(String name, boolean richtig, int punkte) {
        GegebeneAntwort a = new GegebeneAntwort();
        a.setUsername(name);
        a.setRichtig(richtig);
        a.setPunkte(punkte);
        return a;
    }

    @Test
    void zweiteAntwortDesselbenSpielersWirdAbgelehnt() {
        ActiveGameState state = spiel("anna", "ben");
        assertTrue(state.registerAnswer(antwort("anna", true, 90)));
        assertFalse(state.registerAnswer(antwort("ANNA", true, 90)), "Groß-/Kleinschreibung darf keine zweite Antwort erlauben");
        assertEquals(90, state.getPunktestand().get("anna"));
    }

    @Test
    void nichtTeilnehmerKannNichtAntworten() {
        ActiveGameState state = spiel("anna", "ben");
        assertFalse(state.registerAnswer(antwort("mallory", true, 100)));
        assertEquals(0, state.getAnzahlAntwortenInAktuellerRunde());
    }

    @Test
    void rundeEndetErstWennAlleGeantwortetHaben() {
        ActiveGameState state = spiel("anna", "ben");
        assertFalse(state.habenAlleGeantwortet());
        state.registerAnswer(antwort("anna", true, 80));
        assertFalse(state.habenAlleGeantwortet());
        state.registerAnswer(antwort("ben", false, 0));
        assertTrue(state.habenAlleGeantwortet());
    }

    @Test
    void zeitablaufTraegtAntwortenFuerSaeumigeSpielerEin() {
        ActiveGameState state = spiel("anna", "ben", "clara");
        state.registerAnswer(antwort("anna", true, 70));

        List<String> betroffene = state.registerTimeouts(20_000);

        assertEquals(List.of("ben", "clara"), betroffene);
        assertTrue(state.habenAlleGeantwortet());
        assertEquals(0, state.getPunktestand().get("ben"));
    }

    @Test
    void ausgeschiedenerSpielerBlockiertDieRundeNicht() {
        ActiveGameState state = spiel("anna", "ben");
        state.registerAnswer(antwort("anna", true, 60));
        assertFalse(state.habenAlleGeantwortet());

        assertTrue(state.removePlayer("ben"));

        assertTrue(state.habenAlleGeantwortet());
        assertEquals(1, state.getAnzahlSpieler());
        assertTrue(state.getPunktestand().containsKey("ben"), "Punkte bleiben im Endstand erhalten");
    }

    @Test
    void richtigeAntwortenWerdenProSpielerGezaehlt() {
        ActiveGameState state = spiel("anna", "ben");
        state.registerAnswer(antwort("anna", true, 90));
        state.registerAnswer(antwort("ben", false, 0));
        state.naechsteRunde();
        state.registerAnswer(antwort("anna", true, 80));
        state.registerAnswer(antwort("ben", true, 70));

        assertEquals(2, state.richtigeAntworten("anna"));
        assertEquals(1, state.richtigeAntworten("ben"));
    }

    @Test
    void nachDerLetztenFrageEndetDasSpiel() {
        ActiveGameState state = spiel("anna", "ben");
        assertNotNull(state.naechsteRunde());
        assertNull(state.naechsteRunde());
        assertTrue(state.habenAlleGeantwortet());
    }

    /** Race Condition: 16 Threads senden gleichzeitig dieselbe Antwort – genau eine darf gewertet werden. */
    @Test
    void gleichzeitigeDoppelAntwortenWerdenNurEinmalGewertet() throws Exception {
        ActiveGameState state = spiel("anna", "ben");
        int threads = 16;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger akzeptiert = new AtomicInteger();
        List<java.util.concurrent.Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                try {
                    start.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                if (state.registerAnswer(antwort("anna", true, 100))) {
                    akzeptiert.incrementAndGet();
                }
            }));
        }
        start.countDown();
        for (java.util.concurrent.Future<?> f : futures) {
            f.get(5, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertEquals(1, akzeptiert.get());
        assertEquals(100, state.getPunktestand().get("anna"));
        assertEquals(1, state.getAnzahlAntwortenInAktuellerRunde());
    }

    @Test
    void punkteHaengenVonDerAntwortzeitAb() {
        assertEquals(0, GameService.berechnePunkte(false, 1000));
        assertEquals(99, GameService.berechnePunkte(true, 1000));
        assertEquals(90, GameService.berechnePunkte(true, 10_000));
        assertEquals(10, GameService.berechnePunkte(true, 120_000), "Mindestens 10 Punkte für richtige Antworten");
    }

    @Test
    void scoresWerdenAlsJsonFormatiert() {
        ActiveGameState state = spiel("anna", "ben");
        state.registerAnswer(antwort("anna", true, 50));
        assertEquals("{\"anna\":50,\"ben\":0}", GameService.formatScoresJson(state.getPunktestand()));
        assertEquals("{}", GameService.formatScoresJson(java.util.Map.of()));
    }
}
