
package com.prism.gateway.application.service;

import com.prism.gateway.api.dto.ChatCompletionRequest;
import com.prism.gateway.api.dto.ChatMessageRequest;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PromptComplexityClassifierTest {

    private final PromptComplexityClassifier classifier =
            new PromptComplexityClassifier();

    private ChatCompletionRequest request(String prompt) {
        ChatCompletionRequest request = new ChatCompletionRequest();
        ChatMessageRequest message = new ChatMessageRequest();
        message.setRole("user");
        message.setContent(prompt);
        request.setMessages(List.of(message));
        return request;
    }

    @Test
    void shouldRouteSimpleQuestionToFast() {
        assertEquals("fast",
                classifier.classify(request("What is Kubernetes?")));
    }

    @Test
    void shouldRouteArchitectureQuestionToSmart() {
        assertEquals("smart",
                classifier.classify(request(
                        "Design a scalable microservices architecture " +
                        "with database schema, API design and trade-offs."
                )));
    }

    @Test
    void shouldRouteShortButDifficultQuestionToSmart() {
        assertEquals("smart",
                classifier.classify(request(
                        "Debug this race condition and identify its root cause."
                )));
    }

    @Test
    void shouldRouteLongButSimpleQuestionToFast() {
        String prompt = """
                What is Kubernetes? Explain its basic meaning in simple words.
                I am a beginner and want to understand what Kubernetes is.
                Please give a simple definition without architecture,
                implementation details, comparisons or advanced reasoning.
                """;

        assertEquals("fast", classifier.classify(request(prompt)));
    }
}
