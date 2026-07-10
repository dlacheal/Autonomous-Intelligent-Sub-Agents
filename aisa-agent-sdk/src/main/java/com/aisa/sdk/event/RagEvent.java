package com.aisa.sdk.event;

import java.time.Instant;
import java.util.List;

public class RagEvent extends AgentEvent {

    private String query;
    private List<String> retrievedContext;

    public RagEvent() {
        super();
    }

    public RagEvent(String eventId, String correlationId, String sessionId, String sourceAgent, Instant timestamp, String query, List<String> retrievedContext) {
        super(eventId, correlationId, sessionId, sourceAgent, timestamp);
        this.query = query;
        this.retrievedContext = retrievedContext;
    }

    public String getQuery() {
        return query;
    }

    public void setQuery(String query) {
        this.query = query;
    }

    public List<String> getRetrievedContext() {
        return retrievedContext;
    }

    public void setRetrievedContext(List<String> retrievedContext) {
        this.retrievedContext = retrievedContext;
    }

    @Override
    public String toString() {
        return "RagEvent{" +
                "query='" + query + '\'' +
                ", retrievedContext=" + retrievedContext +
                "} " + super.toString();
    }
}
