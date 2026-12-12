package com.example.demo.model;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "antwortoptionen")
/**
 * Eine Antwortmöglichkeit zu einer {@link Frage}; genau eine Option je Frage ist richtig.
 */
public class Antwortoption {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String text;

    private boolean richtig;

   @ManyToOne(optional = false, cascade = {CascadeType.PERSIST})
    @JoinColumn(name = "frage_id", nullable = false)
    @JsonIgnore
    private Frage frage;

    public Antwortoption() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getText() { return text; }
    public void setText(String text) { this.text = text; }

    public boolean isRichtig() { return richtig; }
    public void setRichtig(boolean richtig) { this.richtig = richtig; }

    public Frage getFrage() { return frage; }
    public void setFrage(Frage frage) { this.frage = frage; }
}