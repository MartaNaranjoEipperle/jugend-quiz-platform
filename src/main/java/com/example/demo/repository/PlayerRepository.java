package com.example.demo.repository;

import com.example.demo.model.Player;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

/**
 * Datenzugriff auf {@link com.example.demo.model.Player} inkl. Highscore-Abfrage.
 */
public interface PlayerRepository extends JpaRepository<Player, Long> {
    
    // Suchen nach Benutzername
    Optional<Player> findByUsername(String username);

    // Suchen nach Benutzername ohne Beachtung der Gross-/Kleinschreibung (Login, Registrierung)
    Optional<Player> findByUsernameIgnoreCase(String username);

    // Suchen nach E-Mail
    Optional<Player> findByEmail(String email);

    // Alle Spieler mit gewählter Namensfarbe
    List<Player> findByNameColorIsNotNull();

    // Highscores: Top 10 nach Gesamtscore
    List<Player> findTop10ByOrderByScoreDesc();
}