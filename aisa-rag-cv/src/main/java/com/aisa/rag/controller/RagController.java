package com.aisa.rag.controller;

import com.aisa.rag.model.RagQueryRequest;
import com.aisa.rag.model.RagQueryResponse;
import com.aisa.rag.service.VectorStoreService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/rag")
@RequiredArgsConstructor
public class RagController {

    private final VectorStoreService vectorStoreService;

    @GetMapping("/health")
    public ResponseEntity<?> healthCheck() {
        return ResponseEntity.ok(Map.of("status", "UP", "service", "aisa-rag-cv"));
    }

    @PostMapping("/query")
    public ResponseEntity<RagQueryResponse> query(@RequestBody RagQueryRequest request) {
        if (request.getQuery() == null || request.getQuery().trim().isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        try {
            RagQueryResponse response = vectorStoreService.query(
                    request.getQuery(),
                    request.getTopK(),
                    request.getThreshold()
            );
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("[RAG] Query execution failed: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }
}
