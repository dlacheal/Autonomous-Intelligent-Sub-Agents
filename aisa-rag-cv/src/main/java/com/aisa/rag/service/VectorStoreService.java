package com.aisa.rag.service;

import com.aisa.rag.model.RagQueryResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class VectorStoreService {

    private final VectorStore vectorStore;

    /**
     * Searches for relevant documents matching the query.
     *
     * @param query     The search query text
     * @param topK      The maximum number of results to return
     * @param threshold The similarity threshold (cosine similarity score)
     * @return RagQueryResponse containing context snippets
     */
    public RagQueryResponse query(String query, int topK, double threshold) {
        log.info("[RAG] Performing similarity search for query: '{}', topK: {}, threshold: {}", query, topK, threshold);
        
        try {
            SearchRequest searchRequest = SearchRequest.builder()
                    .query(query)
                    .topK(topK)
                    .similarityThreshold(threshold)
                    .build();

            List<Document> documents = vectorStore.similaritySearch(searchRequest);
            log.info("[RAG] Found {} matching documents.", documents.size());

            List<String> snippets = documents.stream()
                    .map(Document::getText)
                    .collect(Collectors.toList());

            String combinedContext = String.join("\n\n", snippets);

            return RagQueryResponse.builder()
                    .query(query)
                    .contextSnippets(snippets)
                    .combinedContext(combinedContext)
                    .build();

        } catch (Exception e) {
            log.error("[RAG] Error performing similarity search: {}", e.getMessage(), e);
            throw new RuntimeException("Error executing RAG search: " + e.getMessage(), e);
        }
    }
}
