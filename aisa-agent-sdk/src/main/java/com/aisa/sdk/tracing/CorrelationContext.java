package com.aisa.sdk.tracing;

import java.util.UUID;

public class CorrelationContext {

    private static final ThreadLocal<CorrelationContext> HOLDER = ThreadLocal.withInitial(CorrelationContext::new);

    private String correlationId;
    private String sessionId;
    private String traceId;

    public CorrelationContext() {
        this.traceId = UUID.randomUUID().toString();
    }

    public static CorrelationContext get() {
        return HOLDER.get();
    }

    public static void set(CorrelationContext context) {
        if (context == null) {
            HOLDER.remove();
        } else {
            HOLDER.set(context);
        }
    }

    public static void clear() {
        HOLDER.remove();
    }

    public static void populateFromKafkaHeaders(org.apache.kafka.common.header.Headers headers) {
        CorrelationContext context = new CorrelationContext();
        if (headers != null) {
            var corrHeader = headers.lastHeader("x-correlation-id");
            if (corrHeader != null) {
                context.setCorrelationId(new String(corrHeader.value()));
            } else {
                context.setCorrelationId(UUID.randomUUID().toString());
            }

            var sessHeader = headers.lastHeader("x-session-id");
            if (sessHeader != null) {
                context.setSessionId(new String(sessHeader.value()));
            }

            var traceHeader = headers.lastHeader("x-trace-id");
            if (traceHeader != null) {
                context.setTraceId(new String(traceHeader.value()));
            }
        }
        set(context);
    }

    public static void writeToKafkaHeaders(org.apache.kafka.common.header.Headers headers) {
        CorrelationContext context = get();
        if (context != null && headers != null) {
            if (context.getCorrelationId() != null) {
                headers.remove("x-correlation-id");
                headers.add("x-correlation-id", context.getCorrelationId().getBytes());
            }
            if (context.getSessionId() != null) {
                headers.remove("x-session-id");
                headers.add("x-session-id", context.getSessionId().getBytes());
            }
            if (context.getTraceId() != null) {
                headers.remove("x-trace-id");
                headers.add("x-trace-id", context.getTraceId().getBytes());
            }
        }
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

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = traceId;
    }
}
