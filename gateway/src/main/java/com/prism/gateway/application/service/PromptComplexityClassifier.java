
package com.prism.gateway.application.service;

import com.prism.gateway.api.dto.ChatCompletionRequest;
import com.prism.gateway.api.dto.ChatMessageRequest;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Set;

@Service
public class PromptComplexityClassifier {

    private static final Set<String> COMPLEXITY_SIGNALS = Set.of(
            "architecture", "architect",
            "system design", "distributed system",
            "microservices", "debug", "debugging",
            "troubleshoot", "root cause",
            "performance optimization", "optimize",
            "algorithm", "data structure",
            "concurrency", "parallelism",
            "race condition", "deadlock",
            "security vulnerability",
            "trade-off", "tradeoff", "compare",
            "comparison", "evaluate", "critique",
            "design pattern", "scalability", "scalable",
            "production-ready", "production grade",
            "step by step", "multi-step",
            "implementation plan", "migration strategy",
            "database schema", "api design",
            "code review", "refactor", "reasoning",

            // Mathematical reasoning
            "prove", "proof",

            // Distributed systems
            "quorum", "leaderless", "network partition",

            // Complex migration
            "migration plan", "zero-downtime", "rollback",

            // Performance troubleshooting
            "latency", "after a deploy"
    );

    private static final Set<String> SIMPLE_SIGNALS = Set.of(
            "what is", "define", "meaning of",
            "translate", "summarize this",
            "correct this sentence", "fix grammar",
            "convert", "how many", "when was"
    );

    public String classify(ChatCompletionRequest request) {

        if (request == null || request.getMessages() == null
                || request.getMessages().isEmpty()) {
            return "fast";
        }

        StringBuilder builder = new StringBuilder();

        for (ChatMessageRequest message : request.getMessages()) {
            if (message != null && message.getContent() != null) {
                builder.append(message.getContent()).append(' ');
            }
        }

        String prompt = builder.toString()
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .trim();

        if (prompt.isEmpty()) {
            return "fast";
        }

        int complexityScore = 0;

        for (String signal : COMPLEXITY_SIGNALS) {

            int index = prompt.indexOf(signal);

            while (index >= 0) {

                if (!isNegated(prompt, index)) {
                    complexityScore += 2;
                    break;
                }

                index = prompt.indexOf(signal, index + signal.length());
            }
        }

        if (prompt.contains(" and ") && prompt.contains(" then ")) {
            complexityScore += 2;
        }

        if (prompt.contains("step 1")
                || (prompt.contains("first")
                && prompt.contains("finally"))) {
            complexityScore += 2;
        }

        long questionMarks = prompt.chars()
                .filter(c -> c == '?')
                .count();

        if (questionMarks >= 3) {
            complexityScore++;
        }

        if (complexityScore < 2) {
            for (String signal : SIMPLE_SIGNALS) {
                if (prompt.startsWith(signal)) {
                    complexityScore--;
                    break;
                }
            }
        }

        return complexityScore >= 2 ? "smart" : "fast";
    }

    private boolean isNegated(String prompt, int signalIndex) {

        int clauseStart = Math.max(
                prompt.lastIndexOf('.', signalIndex),
                Math.max(
                        prompt.lastIndexOf(';', signalIndex),
                        Math.max(
                                prompt.lastIndexOf('!', signalIndex),
                                prompt.lastIndexOf('?', signalIndex)
                        )
                )
        ) + 1;

        String precedingText = prompt.substring(
                clauseStart,
                signalIndex
        ).trim();

        return precedingText.matches(
                "(?s).*\\b(without|avoid|exclude|skip|not required|"
                        + "don't need|do not need|no need for)\\b.*"
        );
    }
}

