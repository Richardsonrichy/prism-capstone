
package com.prism.gateway.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public class ChatCompletionRequest {

    @NotBlank
    @Size(max = 100)
    private String model;

    @NotEmpty
    @Size(max = 100)
    private List<@Valid ChatMessageRequest> messages;

    private boolean stream = false;

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public List<ChatMessageRequest> getMessages() {
        return messages;
    }

    public void setMessages(List<ChatMessageRequest> messages) {
        this.messages = messages;
    }

    public boolean isStream() {
        return stream;
    }

    public void setStream(boolean stream) {
        this.stream = stream;
    }
}

