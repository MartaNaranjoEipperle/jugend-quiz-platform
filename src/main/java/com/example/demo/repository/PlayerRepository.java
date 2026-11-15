package com.example.demo.repository;

import com.example.demo.model.Player;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface PlayerRepository extends JpaRepository<Player, Long> {
    
    // Suchen nach Benutzername
    Optional<Player> findByUsername(String username);

    // Suchen nach E-Mail
    Optional<Player> findByEmail(String email);
}