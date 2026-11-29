package com.example.demo.model;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Repräsentiert eine laufende Quizrunde im RAM (nicht persistent).
 */
public class Runde {

    private Long id;
    private int position;
    private Date gestartetAm;
    private Frage frage;
    private List<GegebeneAntwort> antworten = new ArrayList<>();

    public Runde() {
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public int getPosition() { return position; }
    public void setPosition(int position) { this.position = position; }

    public Date getGestartetAm() { return gestartetAm; }
    public void setGestartetAm(Date gestartetAm) { this.gestartetAm = gestartetAm; }

    public Frage getFrage() { return frage; }
    public void setFrage(Frage frage) { this.frage = frage; }

    public List<GegebeneAntwort> getAntworten() { return antworten; }
    public void setAntworten(List<GegebeneAntwort> antworten) { this.antworten = antworten; }

    public void addAntwort(GegebeneAntwort antwort) {
        this.antworten.add(antwort);
    }
}