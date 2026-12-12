package com.example.demo.model;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity
@Table(name = "fragen")
/**
 * Quizfrage mit Kategorie, Antwortoptionen, Erklärung und Zeitlimit (Sekunden).
 */
public class Frage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String fragetext;

    private String bilddatei;

    private String erklaerung;

    private int zeitlimit = 20; // in Sekunden

    @ManyToOne(optional = false, cascade = {CascadeType.PERSIST}, fetch = FetchType.EAGER)
    @JoinColumn(name = "kategorie_id", nullable = false)
    private Kategorie kategorie;

    @OneToMany(mappedBy = "frage", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<Antwortoption> optionen = new ArrayList<>();

    public Frage() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getFragetext() { return fragetext; }
    public void setFragetext(String fragetext) { this.fragetext = fragetext; }

    public String getBilddatei() { return bilddatei; }
    public void setBilddatei(String bilddatei) { this.bilddatei = bilddatei; }

    public String getErklaerung() { return erklaerung; }
    public void setErklaerung(String erklaerung) { this.erklaerung = erklaerung; }

    public int getZeitlimit() { return zeitlimit; }
    public void setZeitlimit(int zeitlimit) { this.zeitlimit = zeitlimit; }

    public Kategorie getKategorie() { return kategorie; }
    public void setKategorie(Kategorie kategorie) { this.kategorie = kategorie; }

    public List<Antwortoption> getOptionen() { return optionen; }
    public void setOptionen(List<Antwortoption> optionen) { this.optionen = optionen; }
}