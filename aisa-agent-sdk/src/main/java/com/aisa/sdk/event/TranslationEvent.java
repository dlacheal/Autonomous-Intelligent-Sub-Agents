package com.aisa.sdk.event;

import java.time.Instant;

public class TranslationEvent extends AgentEvent {

    private String preguntaOriginal;
    private String traduccionES;

    public TranslationEvent() {
        super();
    }

    public TranslationEvent(String eventId, String correlationId, String sessionId, String sourceAgent, Instant timestamp, String preguntaOriginal, String traduccionES) {
        super(eventId, correlationId, sessionId, sourceAgent, timestamp);
        this.preguntaOriginal = preguntaOriginal;
        this.traduccionES = traduccionES;
    }

    public String getPreguntaOriginal() {
        return preguntaOriginal;
    }

    public void setPreguntaOriginal(String preguntaOriginal) {
        this.preguntaOriginal = preguntaOriginal;
    }

    public String getTraduccionES() {
        return traduccionES;
    }

    public void setTraduccionES(String traduccionES) {
        this.traduccionES = traduccionES;
    }

    @Override
    public String toString() {
        return "TranslationEvent{" +
                "preguntaOriginal='" + preguntaOriginal + '\'' +
                ", traduccionES='" + traduccionES + '\'' +
                "} " + super.toString();
    }
}
