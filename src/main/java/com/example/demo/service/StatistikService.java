package com.example.demo.service;

import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.demo.dto.SpielErgebnisDto;
import com.example.demo.dto.StatistikDto;
import com.example.demo.model.Player;
import com.example.demo.model.SpielErgebnis;
import com.example.demo.repository.PlayerRepository;
import com.example.demo.repository.SpielErgebnisRepository;

/**
 * Einfache Auswertungen der Spielhistorie: gespielte, gewonnene und verlorene Spiele,
 * Siegquote, Gesamtpunkte und beste Punktzahl.
 */
@Service
public class StatistikService {

    private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private final SpielErgebnisRepository ergebnisRepository;
    private final PlayerRepository playerRepository;

    public StatistikService(SpielErgebnisRepository ergebnisRepository, PlayerRepository playerRepository) {
        this.ergebnisRepository = ergebnisRepository;
        this.playerRepository = playerRepository;
    }

    /** Statistik des Spielers mit den letzten {@code limit} Partien (neueste zuerst). */
    @Transactional(readOnly = true)
    public StatistikDto getStatistik(Long playerId, int limit) {
        List<SpielErgebnis> alle = ergebnisRepository.findByPlayerIdOrderByGespieltAmDesc(playerId);
        int gespielt = alle.size();
        int gewonnen = (int) alle.stream().filter(SpielErgebnis::isGewonnen).count();
        int bester = alle.stream().mapToInt(SpielErgebnis::getPunkte).max().orElse(0);
        int serie = alle.stream().mapToInt(SpielErgebnis::getBesteSerie).max().orElse(0);
        int quote = gespielt == 0 ? 0 : Math.round(gewonnen * 100f / gespielt);
        int gesamt = playerRepository.findById(playerId).map(Player::getScore).orElse(0);

        List<SpielErgebnisDto> letzte = alle.stream()
                .limit(Math.max(1, limit))
                .map(e -> new SpielErgebnisDto(
                        e.getGespieltAm() != null ? e.getGespieltAm().format(DATUM) : "",
                        e.getKategorie(), e.getPunkte(), e.getRang(), e.getAnzahlSpieler(),
                        e.isGewonnen(), e.getRichtigeAntworten(), e.getAnzahlRunden(),
                        e.getBesteSerie(), e.getJokerGenutzt()))
                .toList();

        return new StatistikDto(gespielt, gewonnen, gespielt - gewonnen, quote, gesamt, bester, serie, letzte);
    }
}
