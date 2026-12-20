package com.prism.gateway.api.dto;

import java.math.BigDecimal;
import java.util.List;

public class ChatCompletionResponse {

    private String requestId;
    private String model;
    private String content;
    private String provider;
    private boolean cached;
    private boolean fallback;
    private BigDecimal costUsd;

    // OpenAI-compatible response fields
    private String id;
    private String object;
    private long created;
    private List<Choice> choices;
    private Usage usage;

    public ChatCompletionResponse(
            String requestId,
            String model,
            String content,
            String provider,
            boolean cached,
            boolean fallback
    ) {
        this(requestId, model, content, provider, cached, fallback,
                BigDecimal.ZERO);
    }

    public ChatCompletionResponse(
            String requestId,
            String model,
            String content,
            String provider,
            boolean cached,
            boolean fallback,
            BigDecimal costUsd
    ) {
        this(requestId, model, content, provider, cached, fallback,
                costUsd, 0, 0);
    }

    public ChatCompletionResponse(
            String requestId,
            String model,
            String content,
            String provider,
            boolean cached,
            boolean fallback,
            BigDecimal costUsd,
            long inputTokens,
            long outputTokens
    ) {
        this.requestId = requestId;
        this.model = model;
        this.content = content;
        this.provider = provider;
        this.cached = cached;
        this.fallback = fallback;
        this.costUsd = costUsd;

        this.id = "chatcmpl-" + requestId;
        this.object = "chat.completion";
        this.created = System.currentTimeMillis() / 1000;

        this.choices = List.of(
                new Choice(
                        0,
                        new Message("assistant", content),
                        "stop"
                )
        );

        this.usage = new Usage(
                inputTokens,
                outputTokens,
                inputTokens + outputTokens
        );
    }

    public String getRequestId() { return requestId; }
    public String getModel() { return model; }
    public String getContent() { return content; }
    public String getProvider() { return provider; }
    public boolean isCached() { return cached; }
    public boolean isFallback() { return fallback; }
    public BigDecimal getCostUsd() { return costUsd; }

    public String getId() { return id; }
    public String getObject() { return object; }
    public long getCreated() { return created; }
    public List<Choice> getChoices() { return choices; }
    public Usage getUsage() { return usage; }

    public static class Choice {
        private int index;
        private Message message;
        private String finish_reason;

        public Choice(int index, Message message, String finishReason) {
            this.index = index;
            this.message = message;
            this.finish_reason = finishReason;
        }

        public int getIndex() { return index; }
        public Message getMessage() { return message; }
        public String getFinish_reason() { return finish_reason; }
    }

    public static class Message {
        private String role;
        private String content;

        public Message(String role, String content) {
            this.role = role;
            this.content = content;
        }

        public String getRole() { return role; }
        public String getContent() { return content; }
    }

    public static class Usage {
        private long prompt_tokens;
        private long completion_tokens;
        private long total_tokens;

        public Usage(long promptTokens, long completionTokens, long totalTokens) {
            this.prompt_tokens = promptTokens;
            this.completion_tokens = completionTokens;
            this.total_tokens = totalTokens;
        }

        public long getPrompt_tokens() { return prompt_tokens; }
        public long getCompletion_tokens() { return completion_tokens; }
        public long getTotal_tokens() { return total_tokens; }
    }
}
