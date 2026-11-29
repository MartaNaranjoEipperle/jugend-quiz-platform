package com.example.demo.dto;

/**
 * Nachrichtenobjekt für die STOMP-Kommunikation während Lobby-Phase und Spielrunden.
 */
public class GameEventMessage {

    private String type; // z. B. "PLAYER_JOINED", "GAME_STARTED", "ANSWER_SUBMITTED", "GAME_FINISHED"
    private String sender;
    private Long questionId;
    private Long answerOptionId;
    private long responseTimeMs;
    private String payload;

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
}