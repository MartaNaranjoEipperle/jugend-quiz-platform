package com.example.demo.model;

/**
 * Repräsentiert die Antwort eines Spielers in einer Runde (nur im RAM, nicht in der DB).
 */
public class GegebeneAntwort {

    private Long id;
    private String username;
    private Long answerOptionId;
    private long antwortzeitMs;
    private boolean richtig;
    private int punkte;

    public GegebeneAntwort() {
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public Long getAnswerOptionId() { return answerOptionId; }
    public void setAnswerOptionId(Long answerOptionId) { this.answerOptionId = answerOptionId; }

    public long getAntwortzeitMs() { return antwortzeitMs; }
    public void setAntwortzeitMs(long antwortzeitMs) { this.antwortzeitMs = antwortzeitMs; }

    public boolean isRichtig() { return richtig; }
    public void setRichtig(boolean richtig) { this.richtig = richtig; }

    public int getPunkte() { return punkte; }
    public void setPunkte(int punkte) { this.punkte = punkte; }
}