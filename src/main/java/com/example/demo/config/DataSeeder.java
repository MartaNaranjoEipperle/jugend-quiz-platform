package com.example.demo.config;

import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.example.demo.model.Player;
import com.example.demo.repository.FrageRepository;
import com.example.demo.repository.PlayerRepository;

/**
 * Befüllt die Datenbank beim ersten Start mit Beispieldaten:
 * den Quizfragen aus dem {@link FragenKatalog} und vier Demo-Spielern
 * (Passwort für alle: {@value #DEMO_PASSWORD}), damit Login, Matching und
 * Highscore-Liste sofort ausprobiert werden können.
 */
@Configuration
public class DataSeeder {

    /** Gemeinsames Passwort der Demo-Spieler (nur für Test-/Demozwecke). */
    static final String DEMO_PASSWORD = "quiz1234";

    @Bean
    CommandLineRunner seedQuizData(FrageRepository frageRepository,
                                   PlayerRepository playerRepository,
                                   PasswordEncoder passwordEncoder) {
        return args -> {
            if (frageRepository.count() == 0) {
                frageRepository.saveAll(FragenKatalog.alleFragen());
            }
            if (playerRepository.count() == 0) {
                String hash = passwordEncoder.encode(DEMO_PASSWORD);
                List<Player> demo = List.of(
                        demoPlayer("anna", hash, 740),
                        demoPlayer("ben", hash, 520),
                        demoPlayer("clara", hash, 310),
                        demoPlayer("david", hash, 150));
                playerRepository.saveAll(demo);
            }
        };
    }

    private static Player demoPlayer(String name, String passwordHash, int score) {
        Player p = new Player(name, name + "@quiz.com", passwordHash);
        p.setScore(score);
        return p;
    }
}
