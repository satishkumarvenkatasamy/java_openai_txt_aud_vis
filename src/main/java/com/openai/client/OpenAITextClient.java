package com.openai.client;

import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Client focused on text-centric endpoints such as /v1/responses.
 */
public class OpenAITextClient extends OpenAIClientBase {

    public OpenAITextClient() {
        super();
    }

    public OpenAITextClient(String apiKey, java.nio.file.Path apiKeyPath, String baseUrl, Duration timeout) {
        super(apiKey, apiKeyPath, baseUrl, timeout);
    }

    public String generateText(String model, String prompt) throws IOException {
        return generateText(model, prompt, null, null);
    }

    public String generateText(String model,
                               String prompt,
                               Duration timeout,
                               Map<String, Object> extraParams) throws IOException {
        Objects.requireNonNull(model, "model must not be null");
        Objects.requireNonNull(prompt, "prompt must not be null");

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", model);
        payload.put("input", prompt);
        if (extraParams != null) {
            payload.putAll(extraParams);
        }

        JsonNode response = postJson("/v1/responses", payload, timeout);
        String text = extractText(response);
        return text.isBlank() ? response.toPrettyString() : text;
    }

    private String extractText(JsonNode response) {
        List<String> collected = new ArrayList<>();
        JsonNode output = response.get("output");
        if (output != null && output.isArray()) {
            for (JsonNode item : output) {
                JsonNode content = item.get("content");
                if (content != null && content.isArray()) {
                    for (JsonNode segment : content) {
                        String type = segment.path("type").asText("");
                        if ("output_text".equals(type) || "text".equals(type)) {
                            String text = segment.path("text").asText("");
                            if (!text.isBlank()) {
                                collected.add(text);
                            }
                        }
                    }
                }
            }
        }
        if (!collected.isEmpty()) {
            return String.join("\n", collected);
        }

        JsonNode choices = response.get("choices");
        if (choices != null && choices.isArray()) {
            for (JsonNode choice : choices) {
                String content = choice.path("message").path("content").asText("");
                if (!content.isBlank()) {
                    collected.add(content);
                }
            }
        }
        return String.join("\n", collected);
    }
}
