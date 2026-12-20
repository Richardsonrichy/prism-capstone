
package com.prism.gateway.application.service;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CosineSimilarityService {

    public double calculateSimilarity(
            List<Double> vectorA,
            List<Double> vectorB
    ) {

        if (vectorA == null || vectorB == null
                || vectorA.isEmpty() || vectorB.isEmpty()) {
            throw new IllegalArgumentException(
                    "Embedding vectors cannot be null or empty"
            );
        }

        if (vectorA.size() != vectorB.size()) {
            throw new IllegalArgumentException(
                    "Embedding vectors must have the same dimensions"
            );
        }

        double dotProduct = 0.0;
        double magnitudeA = 0.0;
        double magnitudeB = 0.0;

        for (int i = 0; i < vectorA.size(); i++) {

            double a = vectorA.get(i);
            double b = vectorB.get(i);

            dotProduct += a * b;
            magnitudeA += a * a;
            magnitudeB += b * b;
        }

        if (magnitudeA == 0.0 || magnitudeB == 0.0) {
            throw new IllegalArgumentException(
                    "Embedding vectors cannot have zero magnitude"
            );
        }

        return dotProduct /
                (Math.sqrt(magnitudeA) * Math.sqrt(magnitudeB));
    }
}
