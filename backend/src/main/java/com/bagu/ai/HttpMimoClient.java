package com.bagu.ai;

import com.bagu.common.ApiException;
import com.bagu.config.AppProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@Component
public class HttpMimoClient implements MimoClient {
    private final AppProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public HttpMimoClient(AppProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .build();
    }

    @Override
    public String chatCompletion(List<ChatMessage> messages, int maxTokens) {
        ensureApiKey();
        try {
            String body = buildPayload(messages, maxTokens, false);
            HttpRequest request = buildRequest(body);
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() >= 400) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, 502, "AI 服务暂不可用(" + response.statusCode() + ")，您可继续直接看解析刷题");
            }
            JsonNode root = objectMapper.readTree(response.body());
            return root.path("choices").path(0).path("message").path("content").asText("");
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, 502, "AI 服务请求失败，您可继续直接看解析刷题: " + e.getMessage());
        }
    }

    @Override
    public void streamChatCompletion(List<ChatMessage> messages, int maxTokens, Consumer<String> onDelta) {
        ensureApiKey();
        try {
            String body = buildPayload(messages, maxTokens, true);
            HttpRequest request = buildRequest(body);
            HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() >= 400) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, 502, "AI 流式服务暂不可用(" + response.statusCode() + ")");
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (!line.startsWith("data:")) {
                        continue;
                    }
                    String data = line.substring(5).trim();
                    if (data.isEmpty() || "[DONE]".equals(data)) {
                        continue;
                    }
                    JsonNode chunk = objectMapper.readTree(data);
                    String delta = chunk.path("choices").path(0).path("delta").path("content").asText("");
                    if (!delta.isEmpty()) {
                        onDelta.accept(delta);
                    }
                }
            }
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, 502, "AI 流式对话中断: " + e.getMessage());
        }
    }

    private void ensureApiKey() {
        String key = properties.getAi().getApiKey();
        if (key == null || key.isBlank()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, 503, "服务端尚未配置 MiMo API Key，正常刷题看解析不受影响");
        }
    }

    private String buildPayload(List<ChatMessage> messages, int maxTokens, boolean stream) throws Exception {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", properties.getAi().getModel());
        payload.put("messages", messages.stream().map(m -> Map.of("role", m.role(), "content", m.content())).toList());
        payload.put("max_tokens", maxTokens);
        payload.put("temperature", 0.4);
        payload.put("stream", stream);
        return objectMapper.writeValueAsString(payload);
    }

    private HttpRequest buildRequest(String body) {
        String base = properties.getAi().getBaseUrl();
        String url = (base.endsWith("/") ? base.substring(0, base.length() - 1) : base) + "/chat/completions";
        return HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(90))
                .header("Authorization", "Bearer " + properties.getAi().getApiKey())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
    }
}
