package com.example.demo.repository;

import com.example.demo.model.Lobby;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

/**
 * Datenzugriff auf {@link com.example.demo.model.Lobby}.
 */
public interface LobbyRepository extends JpaRepository<Lobby, Long> {
    Optional<Lobby> findByLobbyCode(String lobbyCode);
}