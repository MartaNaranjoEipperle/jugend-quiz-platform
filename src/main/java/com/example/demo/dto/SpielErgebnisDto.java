package com.example.demo.dto;

/** Ein Eintrag der Spielhistorie für die Anzeige im Client. */
public record SpielErgebnisDto(String datum, String kategorie, int punkte, int rang,
                               int anzahlSpieler, boolean gewonnen, int richtig, int runden,
                               int besteSerie, int joker) {
}
