package com.example.demo.config;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.example.demo.model.Player;
import com.example.demo.model.SpielErgebnis;
import com.example.demo.repository.FrageRepository;
import com.example.demo.repository.PlayerRepository;
import com.example.demo.repository.SpielErgebnisRepository;

/**
 * Befüllt die Datenbank beim ersten Start mit Beispieldaten: den Quizfragen aus dem
 * {@link FragenKatalog}, vier Demo-Spielern (Passwort für alle: {@value #DEMO_PASSWORD}) und
 * vier bereits gespielten Partien. So sind Login, Matching, Highscore-Liste und
 * Statistik/Historie sofort ausprobierbar.
 */
@Configuration
public class DataSeeder {

    /** Gemeinsames Passwort der Demo-Spieler (nur für Test-/Demozwecke). */
    static final String DEMO_PASSWORD = "quiz1234";

    @Bean
    CommandLineRunner seedQuizData(FrageRepository frageRepository,
                                   PlayerRepository playerRepository,
                                   SpielErgebnisRepository ergebnisRepository,
                                   PasswordEncoder passwordEncoder) {
        return args -> {
            if (frageRepository.count() == 0) {
                frageRepository.saveAll(FragenKatalog.alleFragen());
            }
            if (playerRepository.count() == 0) {
                String hash = passwordEncoder.encode(DEMO_PASSWORD);
                Player anna = playerRepository.save(new Player("anna", "anna@quiz.com", hash));
                Player ben = playerRepository.save(new Player("ben", "ben@quiz.com", hash));
                Player clara = playerRepository.save(new Player("clara", "clara@quiz.com", hash));
                Player david = playerRepository.save(new Player("david", "david@quiz.com", hash));

                LocalDateTime jetzt = LocalDateTime.now();
                // Partie 1: Profi, 4 Spieler
                ergebnis(ergebnisRepository, anna, "DEMO01", "Profi", jetzt.minusDays(6), 220, 1, 4, 14, 20);
                ergebnis(ergebnisRepository, ben, "DEMO01", "Profi", jetzt.minusDays(6), 180, 2, 4, 12, 20);
                ergebnis(ergebnisRepository, clara, "DEMO01", "Profi", jetzt.minusDays(6), 120, 3, 4, 9, 20);
                ergebnis(ergebnisRepository, david, "DEMO01", "Profi", jetzt.minusDays(6), 60, 4, 4, 5, 20);
                // Partie 2: 3 Spieler
                ergebnis(ergebnisRepository, ben, "DEMO02", "Miete & Wohnung", jetzt.minusDays(4), 260, 1, 3, 8, 10);
                ergebnis(ergebnisRepository, anna, "DEMO02", "Miete & Wohnung", jetzt.minusDays(4), 240, 2, 3, 8, 10);
                ergebnis(ergebnisRepository, clara, "DEMO02", "Miete & Wohnung", jetzt.minusDays(4), 150, 3, 3, 6, 10);
                // Partie 3: 2 Spieler
                ergebnis(ergebnisRepository, anna, "DEMO03", "Recht & Pflichten", jetzt.minusDays(2), 280, 1, 2, 9, 10);
                ergebnis(ergebnisRepository, ben, "DEMO03", "Recht & Pflichten", jetzt.minusDays(2), 100, 2, 2, 4, 10);
                // Partie 4: 3 Spieler
                ergebnis(ergebnisRepository, clara, "DEMO04", "Haushalt & Finanzen", jetzt.minusDays(1), 200, 1, 3, 7, 10);
                ergebnis(ergebnisRepository, ben, "DEMO04", "Haushalt & Finanzen", jetzt.minusDays(1), 160, 2, 3, 6, 10);
                ergebnis(ergebnisRepository, david, "DEMO04", "Haushalt & Finanzen", jetzt.minusDays(1), 90, 3, 3, 4, 10);

                // Gesamtscore = Summe der Partien
                anna.setScore(220 + 240 + 280);
                ben.setScore(180 + 260 + 100 + 160);
                clara.setScore(120 + 150 + 200);
                david.setScore(60 + 90);
                playerRepository.saveAll(List.of(anna, ben, clara, david));
            }
        };
    }

    private static void ergebnis(SpielErgebnisRepository repo, Player player, String lobbyCode, String kategorie,
                                 LocalDateTime zeit, int punkte, int rang, int anzahlSpieler,
                                 int richtig, int runden) {
        int serie = Math.max(1, richtig / 3);   // Demo-Werte für Serie und Joker
        int joker = rang == 1 ? 2 : 1;
        repo.save(new SpielErgebnis(player, lobbyCode, kategorie, zeit, punkte, rang, anzahlSpieler,
                rang == 1, richtig, runden, serie, joker));
    }
}
