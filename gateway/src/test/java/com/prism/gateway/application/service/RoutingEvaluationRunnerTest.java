
package com.prism.gateway.application.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.prism.gateway.api.dto.ChatCompletionRequest;
import com.prism.gateway.api.dto.ChatMessageRequest;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class RoutingEvaluationRunnerTest {

    private final PromptComplexityClassifier classifier =
            new PromptComplexityClassifier();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void evaluateSmartRoutingAgainstLengthBaseline() throws Exception {

        InputStream inputStream = getClass()
                .getResourceAsStream("/routing/routing_eval.jsonl");

        assertTrue(inputStream != null,
                "routing_eval.jsonl was not found in test resources");

        List<RoutingCase> cases = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {

            String line;

            while ((line = reader.readLine()) != null) {

                if (line.isBlank()) {
                    continue;
                }

                JsonNode node = objectMapper.readTree(line);

                RoutingCase testCase = new RoutingCase();
                testCase.id = node.get("id").asText();
                testCase.prompt = node.get("prompt").asText();
                testCase.expectedTier =
                        node.get("expected_tier").asText();
                testCase.note = node.has("note")
                        ? node.get("note").asText()
                        : "";

                cases.add(testCase);
            }
        }

        int classifierCorrect = 0;
        int baselineCorrect = 0;

        int shortHardTotal = 0;
        int shortHardCorrect = 0;

        int longTrivialTotal = 0;
        int longTrivialCorrect = 0;

        System.out.println("\n========== PRISM SMART ROUTING EVALUATION ==========");

        for (RoutingCase testCase : cases) {

            // Only the prompt is passed to the classifier.
            String actualRoute = classifier.classify(
                    createRequest(testCase.prompt)
            );

            String baselineRoute = lengthBaseline(testCase.prompt);

            boolean classifierPassed =
                    actualRoute.equals(testCase.expectedTier);

            boolean baselinePassed =
                    baselineRoute.equals(testCase.expectedTier);

            if (classifierPassed) classifierCorrect++;
            if (baselinePassed) baselineCorrect++;

            if (isShortHard(testCase.id)) {
                shortHardTotal++;
                if (classifierPassed) shortHardCorrect++;
            }

            if (isLongTrivial(testCase.id)) {
                longTrivialTotal++;
                if (classifierPassed) longTrivialCorrect++;
            }

            System.out.printf(
                    "%s | Expected: %-5s | Classifier: %-5s | Baseline: %-5s | %s%n",
                    testCase.id,
                    testCase.expectedTier,
                    actualRoute,
                    baselineRoute,
                    classifierPassed ? "PASS" : "FAIL"
            );

            System.out.println("  Note: " + testCase.note);
        }

        System.out.println("\n--------------- RESULTS ----------------");

        System.out.printf(
                "Classifier accuracy: %.2f%% (%d/%d)%n",
                percentage(classifierCorrect, cases.size()),
                classifierCorrect,
                cases.size()
        );

        System.out.printf(
                "Length baseline accuracy: %.2f%% (%d/%d)%n",
                percentage(baselineCorrect, cases.size()),
                baselineCorrect,
                cases.size()
        );

        System.out.printf(
                "Short-hard accuracy: %.2f%% (%d/%d)%n",
                percentage(shortHardCorrect, shortHardTotal),
                shortHardCorrect,
                shortHardTotal
        );

        System.out.printf(
                "Long-trivial accuracy: %.2f%% (%d/%d)%n",
                percentage(longTrivialCorrect, longTrivialTotal),
                longTrivialCorrect,
                longTrivialTotal
        );

        System.out.println("=========================================\n");

        assertTrue(cases.size() == 20,
                "Expected exactly 20 official routing evaluation cases");

        assertTrue(shortHardTotal > 0,
                "Missing short-hard prompts");

        assertTrue(longTrivialTotal > 0,
                "Missing long-trivial prompts");

                assertTrue(
        classifierCorrect >= Math.ceil(cases.size() * 0.80),
        "Classifier accuracy must be at least 80%"
);

assertTrue(
        classifierCorrect > baselineCorrect,
        "Classifier must outperform the length-based baseline"
);
    }

    private boolean isShortHard(String id) {
        return List.of(
                "route_011",
                "route_012",
                "route_013",
                "route_019",
                "route_020"
        ).contains(id);
    }

    private boolean isLongTrivial(String id) {
        return List.of(
                "route_006",
                "route_007",
                "route_010"
        ).contains(id);
    }

    private ChatCompletionRequest createRequest(String prompt) {

        ChatMessageRequest message = new ChatMessageRequest();
        message.setRole("user");
        message.setContent(prompt);

        ChatCompletionRequest request = new ChatCompletionRequest();
        request.setModel("auto");
        request.setMessages(List.of(message));

        return request;
    }

    private String lengthBaseline(String prompt) {
        return prompt.length() > 120 ? "smart" : "fast";
    }

    private double percentage(int correct, int total) {
        return total == 0 ? 0.0 : correct * 100.0 / total;
    }

    private static class RoutingCase {
        String id;
        String prompt;
        String expectedTier;
        String note;
    }
}