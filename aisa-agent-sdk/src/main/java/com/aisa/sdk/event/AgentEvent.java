package com.aisa.sdk.event;

import java.time.Instant;

public abstract class AgentEvent {

    private String eventId;
    private String correlationId;
    private String sessionId;
    private String sourceAgent;
    private Instant timestamp;

    public AgentEvent() {
    }

    public AgentEvent(String eventId, String correlationId, String sessionId, String sourceAgent, Instant timestamp) {
        this.eventId = eventId;
        this.correlationId = correlationId;
        this.sessionId = sessionId;
        this.sourceAgent = sourceAgent;
        this.timestamp = timestamp;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public void setCorrelationId(String correlationId) {
        this.correlationId = correlationId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getSourceAgent() {
        return sourceAgent;
    }

    public void setSourceAgent(String sourceAgent) {
        this.sourceAgent = sourceAgent;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    @Override
    public String toString() {
        return "AgentEvent{" +
                "eventId='" + eventId + '\'' +
                ", correlationId='" + correlationId + '\'' +
                ", sessionId='" + sessionId + '\'' +
                ", sourceAgent='" + sourceAgent + '\'' +
                ", timestamp=" + timestamp +
                '}';
    }
}
