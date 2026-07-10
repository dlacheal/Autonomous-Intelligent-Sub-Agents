package com.aisa.rag.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RagQueryRequest {
    private String query;
    private int topK = 4;
    private double threshold = 0.3; // Default similarity threshold (cosine)
}
