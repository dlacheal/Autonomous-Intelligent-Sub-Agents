package com.aisa.rag.controller;

import com.aisa.rag.service.DocumentIngestionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.FileInputStream;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/rag/ingest")
@RequiredArgsConstructor
public class DocumentIngestionController {

    private final DocumentIngestionService ingestionService;

    @PostMapping("/upload")
    public ResponseEntity<?> uploadPdf(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty() || file.getOriginalFilename() == null || !file.getOriginalFilename().toLowerCase().endsWith(".pdf")) {
            return ResponseEntity.badRequest().body(Map.of("error", "Please upload a valid PDF file."));
        }

        try {
            int chunks = ingestionService.ingestPdf(file.getInputStream(), file.getOriginalFilename());
            return ResponseEntity.ok(Map.of(
                    "message", "PDF ingested successfully",
                    "filename", file.getOriginalFilename(),
                    "chunks", chunks
            ));
        } catch (Exception e) {
            log.error("[Ingestion] Error uploading PDF: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Ingestion failed: " + e.getMessage()));
        }
    }

    @PostMapping("/local")
    public ResponseEntity<?> ingestLocal(@RequestBody Map<String, String> payload) {
        String path = payload.get("path");
        if (path == null || path.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Path property is required."));
        }

        File file = new File(path);
        if (!file.exists() || !file.isFile() || !path.toLowerCase().endsWith(".pdf")) {
            return ResponseEntity.badRequest().body(Map.of("error", "File does not exist or is not a valid PDF file."));
        }

        try (FileInputStream fis = new FileInputStream(file)) {
            int chunks = ingestionService.ingestPdf(fis, file.getName());
            return ResponseEntity.ok(Map.of(
                    "message", "Local PDF ingested successfully",
                    "filename", file.getName(),
                    "chunks", chunks
            ));
        } catch (Exception e) {
            log.error("[Ingestion] Error ingesting local PDF: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "Ingestion failed: " + e.getMessage()));
        }
    }
}
