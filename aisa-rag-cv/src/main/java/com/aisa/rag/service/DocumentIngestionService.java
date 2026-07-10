package com.aisa.rag.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentIngestionService {

    private final VectorStore vectorStore;

    /**
     * Ingests a PDF document from an InputStream.
     *
     * @param inputStream The input stream containing the PDF file bytes
     * @param filename    The name of the source file for metadata tracking
     * @return Number of chunks ingested
     */
    public int ingestPdf(InputStream inputStream, String filename) throws IOException {
        log.info("[Ingestion] Loading PDF document: {}", filename);

        byte[] bytes = inputStream.readAllBytes();
        String fullText;

        try (PDDocument document = Loader.loadPDF(bytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            fullText = stripper.getText(document);
            log.info("[Ingestion] Successfully extracted {} characters of text from {}", fullText.length(), filename);
        } catch (Exception e) {
            log.error("[Ingestion] Failed to parse PDF text via PDFBox: {}", e.getMessage(), e);
            throw new IOException("Error reading PDF content: " + e.getMessage(), e);
        }

        if (fullText.trim().isEmpty()) {
            throw new IllegalArgumentException("Parsed PDF is empty or has no readable text.");
        }

        // Create main document
        Document mainDoc = new Document(fullText, Map.of("source", filename));

        // Use TokenTextSplitter to split the document into clean chunks
        TokenTextSplitter splitter = new TokenTextSplitter(150, 100, 10, 10000, true,
                List.of('.', ',', '!', '?', ' ', '\n', '\r', '\t'));
        List<Document> chunks = splitter.apply(List.of(mainDoc));

        log.info("[Ingestion] Split document into {} chunks.", chunks.size());

        // Save chunks to vector store (handles embedding generation and storage)
        log.info("[Ingestion] Generating embeddings and saving to PGVector database...");
        vectorStore.accept(chunks);
        log.info("[Ingestion] Ingestion finished successfully for {}.", filename);

        return chunks.size();
    }
}
