package com.bagu.ai;

import java.util.List;
import java.util.function.Consumer;

public interface MimoClient {
    record ChatMessage(String role, String content) {}

    String chatCompletion(List<ChatMessage> messages, int maxTokens);

    void streamChatCompletion(List<ChatMessage> messages, int maxTokens, Consumer<String> onDelta);
}
