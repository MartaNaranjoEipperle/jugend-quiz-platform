package com.example.demo.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.demo.model.Lobby;

import jakarta.persistence.LockModeType;

/**
 * Datenzugriff auf {@link com.example.demo.model.Lobby}.
 */
public interface LobbyRepository extends JpaRepository<Lobby, Long> {

    Optional<Lobby> findByLobbyCode(String lobbyCode);

    /**
     * Wie {@link #findByLobbyCode}, sperrt die Lobby-Zeile aber bis zum Ende der Transaktion
     * ({@code SELECT ... FOR UPDATE}). So werden gleichzeitige Beitritte, Austritte und Spielstarts
     * nacheinander abgearbeitet (Schutz vor Race Conditions, z. B. bei der Platzprüfung).
     * Muss innerhalb einer Transaktion aufgerufen werden.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Lobby l where l.lobbyCode = :code")
    Optional<Lobby> findByLobbyCodeForUpdate(@Param("code") String code);
}
