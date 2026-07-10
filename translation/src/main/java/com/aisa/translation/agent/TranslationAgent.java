package com.aisa.translation.agent;

import com.aisa.sdk.base.BaseAisaAgent;
import com.aisa.sdk.event.AgentEvent;
import com.aisa.sdk.memory.MemoryEntry;
import com.aisa.sdk.tracing.CorrelationContext;
import com.aisa.translation.model.ConsultaEvent;
import com.aisa.translation.service.CacheService;
import com.aisa.translation.service.PromptBuilderService;
import com.aisa.translation.service.SemanticNormalizationService;
import com.aisa.translation.service.TranslationService;
import io.smallrye.mutiny.Uni;
import io.smallrye.mutiny.infrastructure.Infrastructure;
import jakarta.enterprise.context.ApplicationScoped;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@ApplicationScoped
@RequiredArgsConstructor
public class TranslationAgent extends BaseAisaAgent {

    private final LanguageDetector languageDetector;
    private final TranslationReasoner translationReasoner;
    private final TranslationPolicy translationPolicy;
    private final CacheService cacheService;
    private final PromptBuilderService promptBuilderService;
    private final TranslationService translationService;
    private final SemanticNormalizationService semanticNormalizationService;

    @Override
    public Uni<Void> process(AgentEvent event) {
        log.info("[AGENT] BaseAisaAgent process callback received event: {}", event);
        return Uni.createFrom().voidItem();
    }

    public Uni<com.aisa.sdk.event.TranslationEvent> process(ConsultaEvent event) {
        long startTime = System.currentTimeMillis();
        String originalText = event.getMensaje();

        // 1. SDK Security Policy Input Validation (OWASP Top 10 Guardrails)
        security.validateInput(originalText, event.getSessionId());

        String sanitizedText = translationPolicy.sanitizeInput(originalText);

        log.info("[AGENT] Processing translation request for sessionId: {}", event.getSessionId());
        
        // Track requests
        metrics.incrementRequests();

        return cacheService.get(sanitizedText)
                .onItem().ifNotNull().transform(cachedTranslation -> {
                    long latency = System.currentTimeMillis() - startTime;
                    metrics.incrementCacheHits();
                    metrics.recordLatency(latency);
                    log.info("[AGENT] Cache hit for sessionId: {} in {}ms", event.getSessionId(), latency);
                    
                    return new com.aisa.sdk.event.TranslationEvent(
                            UUID.randomUUID().toString(),
                            CorrelationContext.get() != null ? CorrelationContext.get().getCorrelationId() : UUID.randomUUID().toString(),
                            event.getSessionId(),
                            identity != null ? identity.agentId() : "translation-agent",
                            Instant.now(),
                            originalText,
                            cachedTranslation
                    );
                })
                .onItem().ifNull().switchTo(() -> {
                    log.info("[AGENT] Cache miss for sessionId: {}", event.getSessionId());
                    
                    return Uni.createFrom().item(() -> {
                        // 2. Retrieve session memory history using SDK Memory Service
                        List<MemoryEntry> memoryList = memory.retrieve(event.getSessionId());
                        
                        String detectedLang = languageDetector.detectLanguage(sanitizedText);
                        TranslationReasoner.ReasonedFlow flow = translationReasoner.reason(sanitizedText, detectedLang);
                        
                        String prompt = promptBuilderService.buildTranslationPrompt(
                                sanitizedText, flow.sourceLang(), flow.targetLang(), flow.domain(), memoryList
                        );
                        
                        String rawTranslation = translationService.callModel(prompt);
                        String normalized = semanticNormalizationService.normalize(rawTranslation);
                        String finalTranslation = translationPolicy.enforceFallback(sanitizedText, normalized);

                        long latency = System.currentTimeMillis() - startTime;
                        metrics.recordLatency(latency);

                        log.info("[AGENT] Translation complete for sessionId: {} in {}ms", event.getSessionId(), latency);
                        
                        return new com.aisa.sdk.event.TranslationEvent(
                                UUID.randomUUID().toString(),
                                CorrelationContext.get() != null ? CorrelationContext.get().getCorrelationId() : UUID.randomUUID().toString(),
                                event.getSessionId(),
                                identity != null ? identity.agentId() : "translation-agent",
                                Instant.now(),
                                originalText,
                                finalTranslation
                        );
                    })
                    .runSubscriptionOn(Infrastructure.getDefaultWorkerPool())
                    .flatMap(res -> {
                        // 3. Save to SDK Memory Service (user turn & assistant response)
                        memory.save(event.getSessionId(), new MemoryEntry(
                                "user", sanitizedText, Instant.now()
                        ));
                        memory.save(event.getSessionId(), new MemoryEntry(
                                "assistant", res.getTraduccionES(), Instant.now()
                        ));
                        // Truncate to preserve context bounds (5 turns = 10 entries)
                        memory.truncate(event.getSessionId(), 10);
                        
                        return cacheService.put(sanitizedText, res.getTraduccionES())
                                .replaceWith(res);
                    });
                })
                .onFailure().invoke(err -> {
                    log.error("[AGENT] Error in translation agent flow: {}", err.getMessage());
                    metrics.incrementErrors();
                });
    }
}
