package com.aisa.sdk.event;

import java.time.Instant;

public class MemoryEvent extends AgentEvent {

    private String key;
    private String value;
    private String action; // e.g. READ, WRITE, DELETE

    public MemoryEvent() {
        super();
    }

    public MemoryEvent(String eventId, String correlationId, String sessionId, String sourceAgent, Instant timestamp, String key, String value, String action) {
        super(eventId, correlationId, sessionId, sourceAgent, timestamp);
        this.key = key;
        this.value = value;
        this.action = action;
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String getValue() {
        return value;
    }

    public void setValue(String value) {
        this.value = value;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    @Override
    public String toString() {
        return "MemoryEvent{" +
                "key='" + key + '\'' +
                ", value='" + value + '\'' +
                ", action='" + action + '\'' +
                "} " + super.toString();
    }
}
