package com.aisa.sdk.event;

import java.time.Instant;

public class SecurityEvent extends AgentEvent {

    private String action; // e.g. BLOCK, ALLOW, WARN
    private String ruleMatched;
    private String details;

    public SecurityEvent() {
        super();
    }

    public SecurityEvent(String eventId, String correlationId, String sessionId, String sourceAgent, Instant timestamp, String action, String ruleMatched, String details) {
        super(eventId, correlationId, sessionId, sourceAgent, timestamp);
        this.action = action;
        this.ruleMatched = ruleMatched;
        this.details = details;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getRuleMatched() {
        return ruleMatched;
    }

    public void setRuleMatched(String ruleMatched) {
        this.ruleMatched = ruleMatched;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }

    @Override
    public String toString() {
        return "SecurityEvent{" +
                "action='" + action + '\'' +
                ", ruleMatched='" + ruleMatched + '\'' +
                ", details='" + details + '\'' +
                "} " + super.toString();
    }
}
