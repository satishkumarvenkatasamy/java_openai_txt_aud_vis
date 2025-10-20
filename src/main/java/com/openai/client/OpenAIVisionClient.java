package com.openai.client;

import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Client that covers image generation and related endpoints.
 */
public class OpenAIVisionClient extends OpenAIClientBase {

    public OpenAIVisionClient() {
        super();
    }

    public OpenAIVisionClient(String apiKey, Path apiKeyPath, String baseUrl, Duration timeout) {
        super(apiKey, apiKeyPath, baseUrl, timeout);
    }

    public ImageGenerationResult generateImage(String prompt) throws IOException {
        return generateImage(prompt, "gpt-image-1", "1024x1024", "b64_json", null, null, null);
    }

    public ImageGenerationResult generateImage(String prompt,
                                               String model,
                                               String size,
                                               String responseFormat,
                                               Path outputPath,
                                               Duration timeout,
                                               Map<String, Object> extraParams) throws IOException {
        Objects.requireNonNull(prompt, "prompt must not be null");

        String modelToUse = model != null ? model : "gpt-image-1";
        String sizeToUse = size != null ? size : "1024x1024";
        String formatToUse = responseFormat != null ? responseFormat : "b64_json";

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", modelToUse);
        payload.put("prompt", prompt);
        payload.put("size", sizeToUse);

        if ("b64_json".equals(formatToUse) || "url".equals(formatToUse)) {
            payload.put("response_format", formatToUse);
        } else if ("png".equals(formatToUse) || "jpeg".equals(formatToUse) || "webp".equals(formatToUse)) {
            payload.put("output_format", formatToUse);
        } else {
            throw new IllegalArgumentException("Unsupported response format: " + formatToUse);
        }

        if (extraParams != null) {
            payload.putAll(extraParams);
        }

        JsonNode response = postJson("/v1/images/generations", payload, timeout);
        List<byte[]> images = decodeImages(response, formatToUse);
        if (outputPath != null && !images.isEmpty()) {
            Files.write(outputPath, images.get(0));
        }
        return new ImageGenerationResult(images, response);
    }

    private List<byte[]> decodeImages(JsonNode response, String responseFormat) {
        List<byte[]> images = new ArrayList<>();
        JsonNode dataNode = response.get("data");
        if (dataNode == null || !dataNode.isArray()) {
            return images;
        }
        for (JsonNode record : dataNode) {
            if ("b64_json".equals(responseFormat)) {
                String b64 = record.path("b64_json").asText(null);
                if (b64 != null) {
                    images.add(Base64.getDecoder().decode(b64));
                }
            } else if ("url".equals(responseFormat)) {
                String url = record.path("url").asText(null);
                if (url != null) {
                    images.add(url.getBytes());
                }
            } else {
                String b64 = record.path("b64_json").asText(null);
                if (b64 != null) {
                    images.add(Base64.getDecoder().decode(b64));
                }
            }
        }
        return images;
    }

    public record ImageGenerationResult(List<byte[]> images, JsonNode rawResponse) {
    }
}
