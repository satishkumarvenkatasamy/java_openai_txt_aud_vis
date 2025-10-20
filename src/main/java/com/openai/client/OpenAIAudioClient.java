package com.openai.client;

import com.fasterxml.jackson.databind.JsonNode;
import okhttp3.MediaType;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Client that handles speech generation and audio transcription.
 */
public class OpenAIAudioClient extends OpenAIClientBase {

    private static final MediaType OCTET_STREAM = MediaType.get("application/octet-stream");

    public OpenAIAudioClient() {
        super();
    }

    public OpenAIAudioClient(String apiKey, Path apiKeyPath, String baseUrl, Duration timeout) {
        super(apiKey, apiKeyPath, baseUrl, timeout);
    }

    public JsonNode transcribe(Path audioPath) throws IOException {
        return transcribe(audioPath, "gpt-4o-transcribe", null, null);
    }

    public JsonNode transcribe(Path audioPath,
                               String model,
                               Duration timeout,
                               Map<String, Object> extraParams) throws IOException {
        Objects.requireNonNull(audioPath, "audioPath must not be null");
        if (!Files.exists(audioPath)) {
            throw new IOException("Audio file not found: " + audioPath);
        }
        String modelToUse = model != null ? model : "gpt-4o-transcribe";

        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("model", modelToUse);
        if (extraParams != null) {
            extraParams.forEach((key, value) -> {
                if (value != null) {
                    fields.put(key, value.toString());
                }
            });
        }

        List<FilePart> files = List.of(FilePart.fromPath("file", audioPath, OCTET_STREAM));
        return postMultipart("/v1/audio/transcriptions", fields, files, timeout);
    }

    public byte[] generateSpeech(String text) throws IOException {
        return generateSpeech(text, "gpt-4o-mini-tts", "alloy", "mp3", null, null, null);
    }

    public byte[] generateSpeech(String text,
                                 String model,
                                 String voice,
                                 String format,
                                 Path outputPath,
                                 Duration timeout,
                                 Map<String, Object> extraParams) throws IOException {
        Objects.requireNonNull(text, "text must not be null");
        String modelToUse = model != null ? model : "gpt-4o-mini-tts";
        String voiceToUse = voice != null ? voice : "alloy";
        String formatToUse = format != null ? format : "mp3";

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", modelToUse);
        payload.put("input", text);
        payload.put("voice", voiceToUse);
        payload.put("format", formatToUse);
        if (extraParams != null) {
            payload.putAll(extraParams);
        }

        byte[] audioBytes = postJsonForBytes("/v1/audio/speech", payload, timeout);
        if (outputPath != null) {
            Files.write(outputPath, audioBytes);
        }
        return audioBytes;
    }
}
