package com.example.demo.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.demo.model.SpielErgebnis;

/** Datenzugriff auf die Spielhistorie. */
public interface SpielErgebnisRepository extends JpaRepository<SpielErgebnis, Long> {

    /** Alle Ergebnisse eines Spielers, neueste zuerst. */
    List<SpielErgebnis> findByPlayerIdOrderByGespieltAmDesc(Long playerId);

    /** Löscht die komplette Historie eines Spielers (beim Löschen des Kontos). */
    void deleteByPlayerId(Long playerId);
}
