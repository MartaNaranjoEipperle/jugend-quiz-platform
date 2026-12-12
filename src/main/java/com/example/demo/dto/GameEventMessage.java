package com.example.demo.dto;

import java.util.List;

/**
 * Nachrichtenobjekt für die STOMP-Kommunikation während Lobby-Phase und Spielrunden.
 */
public class GameEventMessage {

    private String type; // z. B. "PLAYER_JOINED", "CHAT", "CATEGORY_SELECTED", "GAME_STARTED", "ANSWER_SUBMITTED", "WAITING_FOR_ANSWERS", "GAME_FINISHED"
    private String sender;
    private String host;
    private List<String> players;
    private int answeredCount;
    private int totalPlayers;
    private Long questionId;
    private Long answerOptionId;
    private long responseTimeMs;
    private String payload;
    /** Vom Host gewünschte Rundenzahl beim Spielstart (0 = Standard der Kategorie). */
    private int rounds;

    public GameEventMessage() {
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getSender() {
        return sender;
    }

    public void setSender(String sender) {
        this.sender = sender;
    }

    public String getHost() {
        return host;
    }

    public void setHost(String host) {
        this.host = host;
    }

    public List<String> getPlayers() {
        return players;
    }

    public void setPlayers(List<String> players) {
        this.players = players;
    }

    public int getAnsweredCount() {
        return answeredCount;
    }

    public void setAnsweredCount(int answeredCount) {
        this.answeredCount = answeredCount;
    }

    public int getTotalPlayers() {
        return totalPlayers;
    }

    public void setTotalPlayers(int totalPlayers) {
        this.totalPlayers = totalPlayers;
    }

    public Long getQuestionId() {
        return questionId;
    }

    public void setQuestionId(Long questionId) {
        this.questionId = questionId;
    }

    public Long getAnswerOptionId() {
        return answerOptionId;
    }

    public void setAnswerOptionId(Long answerOptionId) {
        this.answerOptionId = answerOptionId;
    }

    public long getResponseTimeMs() {
        return responseTimeMs;
    }

    public void setResponseTimeMs(long responseTimeMs) {
        this.responseTimeMs = responseTimeMs;
    }

    public String getPayload() {
        return payload;
    }

    public void setPayload(String payload) {
        this.payload = payload;
    }

    public int getRounds() { return rounds; }
    public void setRounds(int rounds) { this.rounds = rounds; }
}
