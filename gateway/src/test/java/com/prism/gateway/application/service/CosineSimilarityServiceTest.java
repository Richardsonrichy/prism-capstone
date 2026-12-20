
package com.prism.gateway.application.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CosineSimilarityServiceTest {

    private final CosineSimilarityService service =
            new CosineSimilarityService();

    @Test
    void shouldReturnOneForIdenticalDirection() {

        List<Double> vectorA = List.of(1.0, 2.0);
        List<Double> vectorB = List.of(2.0, 4.0);

        double similarity =
                service.calculateSimilarity(vectorA, vectorB);

        assertEquals(1.0, similarity, 0.000001);
    }

    @Test
    void shouldReturnZeroForPerpendicularVectors() {

        List<Double> vectorA = List.of(1.0, 0.0);
        List<Double> vectorB = List.of(0.0, 1.0);

        double similarity =
                service.calculateSimilarity(vectorA, vectorB);

        assertEquals(0.0, similarity, 0.000001);
    }

    @Test
    void shouldRejectDifferentVectorDimensions() {

        List<Double> vectorA = List.of(1.0, 2.0);
        List<Double> vectorB = List.of(1.0, 2.0, 3.0);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.calculateSimilarity(vectorA, vectorB)
        );
    }

    @Test
    void shouldRejectZeroMagnitudeVector() {

        List<Double> vectorA = List.of(0.0, 0.0);
        List<Double> vectorB = List.of(1.0, 2.0);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.calculateSimilarity(vectorA, vectorB)
        );
    }
}
