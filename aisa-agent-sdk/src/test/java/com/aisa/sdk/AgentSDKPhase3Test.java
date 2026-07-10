package com.aisa.sdk;

import com.aisa.sdk.config.AgentConfig;
import com.aisa.sdk.config.KafkaConfig;
import com.aisa.sdk.config.RedisConfig;
import com.aisa.sdk.tracing.CorrelationContext;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.apache.kafka.common.header.internals.RecordHeaders;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.CoreMatchers.notNullValue;
import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class AgentSDKPhase3Test {

    @Inject
    AgentConfig agentConfig;

    @Inject
    KafkaConfig kafkaConfig;

    @Inject
    RedisConfig redisConfig;

    @Test
    void testConfigMappings() {
        assertNotNull(agentConfig);
        assertEquals("translation-agent", agentConfig.name());
        assertEquals("2.0.0", agentConfig.version());

        assertNotNull(kafkaConfig);
        assertEquals("127.0.0.1:9092", kafkaConfig.bootstrapServers());

        assertNotNull(redisConfig);
        assertEquals("redis://127.0.0.1:6379", redisConfig.hosts());
    }

    @Test
    void testCorrelationContextKafkaHeaders() {
        CorrelationContext context = new CorrelationContext();
        context.setCorrelationId("c-111");
        context.setSessionId("s-222");
        context.setTraceId("t-333");
        CorrelationContext.set(context);

        RecordHeaders headers = new RecordHeaders();
        CorrelationContext.writeToKafkaHeaders(headers);

        assertNotNull(headers.lastHeader("x-correlation-id"));
        assertEquals("c-111", new String(headers.lastHeader("x-correlation-id").value()));
        assertNotNull(headers.lastHeader("x-session-id"));
        assertEquals("s-222", new String(headers.lastHeader("x-session-id").value()));
        assertNotNull(headers.lastHeader("x-trace-id"));
        assertEquals("t-333", new String(headers.lastHeader("x-trace-id").value()));

        CorrelationContext.clear();

        CorrelationContext.populateFromKafkaHeaders(headers);
        CorrelationContext loaded = CorrelationContext.get();
        assertNotNull(loaded);
        assertEquals("c-111", loaded.getCorrelationId());
        assertEquals("s-222", loaded.getSessionId());
        assertEquals("t-333", loaded.getTraceId());

        CorrelationContext.clear();
    }

    @Test
    void testTracingFilterPropagation() {
        given()
                .header("X-Correlation-ID", "http-corr-id")
                .header("X-Session-ID", "http-sess-id")
                .header("X-Trace-ID", "http-trace-id")
                .when().get("/agent/capabilities")
                .then()
                .statusCode(200)
                .header("X-Correlation-ID", equalTo("http-corr-id"))
                .header("X-Session-ID", equalTo("http-sess-id"))
                .header("X-Trace-ID", equalTo("http-trace-id"));
    }
}
