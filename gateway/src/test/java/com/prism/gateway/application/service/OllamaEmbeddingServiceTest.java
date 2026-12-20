
package com.prism.gateway.application.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;

import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OllamaEmbeddingServiceTest {

    private OllamaEmbeddingService embeddingService;

    private MockRestServiceServer mockServer;

    @BeforeEach
    void setUp() {

        RestClient.Builder builder = RestClient.builder()
                .baseUrl("http://localhost:11434");

        mockServer = MockRestServiceServer
                .bindTo(builder)
                .build();

        embeddingService = new OllamaEmbeddingService(
                builder,
                "http://localhost:11434",
                "nomic-embed-text"
        );
    }

    @Test
    void generateEmbedding_shouldReturnEmbeddingFromOllamaResponse() {

        String responseBody = """
                {
                    "model": "nomic-embed-text",
                    "embeddings": [[0.1, 0.2, 0.3]]
                }
                """;

        mockServer.expect(
                requestTo("http://localhost:11434/api/embed")
        )
        .andExpect(method(HttpMethod.POST))
        .andRespond(
                withSuccess(
                        responseBody,
                        MediaType.APPLICATION_JSON
                )
        );

        List<Double> embedding =
                embeddingService.generateEmbedding(
                        "What is Kubernetes?"
                );

        assertEquals(
                List.of(0.1, 0.2, 0.3),
                embedding
        );

        mockServer.verify();
    }

    @Test
    void generateEmbedding_shouldRejectEmptyText() {

        assertThrows(
                IllegalArgumentException.class,
                () -> embeddingService.generateEmbedding(" ")
        );
    }

    @Test
    void generateEmbedding_shouldRejectEmptyEmbeddingResponse() {

        String responseBody = """
                {
                    "model": "nomic-embed-text",
                    "embeddings": []
                }
                """;

        mockServer.expect(
                requestTo("http://localhost:11434/api/embed")
        )
        .andExpect(method(HttpMethod.POST))
        .andRespond(
                withSuccess(
                        responseBody,
                        MediaType.APPLICATION_JSON
                )
        );

        assertThrows(
                IllegalStateException.class,
                () -> embeddingService.generateEmbedding(
                        "What is Kubernetes?"
                )
        );

        mockServer.verify();
    }
}

