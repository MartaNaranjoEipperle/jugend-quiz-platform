package com.example.demo.dto;

import java.util.List;

/** Persönliche Statistik eines Spielers: Gesamtwerte plus die letzten Partien. */
public record StatistikDto(int gespielt, int gewonnen, int verloren, int siegquoteProzent,
                           int gesamtPunkte, int besterScore, int laengsteSerie,
                           List<SpielErgebnisDto> letzteSpiele) {
}
