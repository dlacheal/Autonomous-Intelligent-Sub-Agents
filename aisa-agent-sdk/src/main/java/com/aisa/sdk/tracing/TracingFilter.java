package com.aisa.sdk.tracing;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.ext.Provider;
import java.io.IOException;
import java.util.UUID;

@Provider
public class TracingFilter implements ContainerRequestFilter, ContainerResponseFilter {

    private static final String HEADER_CORRELATION_ID = "X-Correlation-ID";
    private static final String HEADER_SESSION_ID = "X-Session-ID";
    private static final String HEADER_TRACE_ID = "X-Trace-ID";

    @Override
    public void filter(ContainerRequestContext requestContext) throws IOException {
        CorrelationContext context = new CorrelationContext();

        String correlationId = requestContext.getHeaderString(HEADER_CORRELATION_ID);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }
        context.setCorrelationId(correlationId);

        String sessionId = requestContext.getHeaderString(HEADER_SESSION_ID);
        context.setSessionId(sessionId);

        String traceId = requestContext.getHeaderString(HEADER_TRACE_ID);
        if (traceId != null && !traceId.isBlank()) {
            context.setTraceId(traceId);
        }

        CorrelationContext.set(context);
    }

    @Override
    public void filter(ContainerRequestContext requestContext, ContainerResponseContext responseContext) throws IOException {
        CorrelationContext context = CorrelationContext.get();
        if (context != null) {
            responseContext.getHeaders().add(HEADER_CORRELATION_ID, context.getCorrelationId());
            if (context.getSessionId() != null) {
                responseContext.getHeaders().add(HEADER_SESSION_ID, context.getSessionId());
            }
            responseContext.getHeaders().add(HEADER_TRACE_ID, context.getTraceId());
        }
        CorrelationContext.clear();
    }
}
