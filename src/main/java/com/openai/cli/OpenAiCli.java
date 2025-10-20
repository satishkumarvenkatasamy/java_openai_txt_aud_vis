package com.openai.cli;

import com.fasterxml.jackson.databind.JsonNode;
import com.openai.client.OpenAIAudioClient;
import com.openai.client.OpenAITextClient;
import com.openai.client.OpenAIVisionClient;
import com.openai.client.OpenAIVisionClient.ImageGenerationResult;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParameterException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.Callable;

@Command(name = "openai-cli",
    description = "CLI for interacting with OpenAI text, audio, and vision endpoints using OkHttp",
    mixinStandardHelpOptions = true)
public class OpenAiCli implements Callable<Integer> {

    @Option(names = "--mode", required = true, description = "Mode to run: text, vision, or audio")
    private String mode;

    @Option(names = "--model", description = "Model identifier for the selected mode")
    private String model;

    @Option(names = "--prompt", description = "Prompt for text and vision requests")
    private String prompt;

    @Option(names = "--size", description = "Image size when using vision mode", defaultValue = "1024x1024")
    private String size;

    @Option(names = "--response-format", description = "Vision response format (b64_json, url, png, jpeg, webp)", defaultValue = "b64_json")
    private String responseFormat;

    @Option(names = "--output-path", description = "Optional file path to save generated assets")
    private Path outputPath;

    @Option(names = "--text", description = "Text input for audio speech synthesis")
    private String text;

    @Option(names = "--audio-path", description = "Audio path for transcription requests")
    private Path audioPath;

    @Option(names = "--voice", description = "Voice preset for text-to-speech", defaultValue = "alloy")
    private String voice;

    @Option(names = "--audio-format", description = "Audio format for text-to-speech", defaultValue = "mp3")
    private String audioFormat;

    @Override
    public Integer call() throws Exception {
        String normalizedMode = mode.toLowerCase();
        try {
            return switch (normalizedMode) {
                case "text" -> handleText();
                case "vision" -> handleVision();
                case "audio" -> handleAudio();
                default -> throw new ParameterException(new CommandLine(this), "Unsupported mode: " + mode);
            };
        } catch (IOException ex) {
            System.err.println("Request failed: " + ex.getMessage());
            return CommandLine.ExitCode.SOFTWARE;
        }
    }

    private int handleText() throws IOException {
        if (prompt == null || prompt.isBlank()) {
            throw new ParameterException(new CommandLine(this), "--prompt is required for text mode");
        }
        String modelToUse = Optional.ofNullable(model).orElse("gpt-4o");
        try (OpenAITextClient client = new OpenAITextClient()) {
            String answer = client.generateText(modelToUse, prompt);
            System.out.println("Answer is:");
            System.out.println(answer);
        }
        return CommandLine.ExitCode.OK;
    }

    private int handleVision() throws IOException {
        if (prompt == null || prompt.isBlank()) {
            throw new ParameterException(new CommandLine(this), "--prompt is required for vision mode");
        }
        String modelToUse = Optional.ofNullable(model).orElse("gpt-image-1");
        try (OpenAIVisionClient client = new OpenAIVisionClient()) {
            ImageGenerationResult result = client.generateImage(
                prompt,
                modelToUse,
                size,
                responseFormat,
                outputPath,
                null,
                null);
            if (!result.images().isEmpty()) {
                if (outputPath != null && Files.exists(outputPath)) {
                    System.out.println("Saved generated image to " + outputPath);
                } else {
                    System.out.println("Received " + result.images().size() + " image payload(s) in-memory");
                }
            } else {
                JsonNode raw = result.rawResponse();
                System.out.println("Received response dictionary:");
                System.out.println(raw.toPrettyString());
            }
        }
        return CommandLine.ExitCode.OK;
    }

    private int handleAudio() throws IOException {
        try (OpenAIAudioClient client = new OpenAIAudioClient()) {
            if (audioPath != null) {
                if (!Files.exists(audioPath)) {
                    throw new ParameterException(new CommandLine(this), "Audio file not found: " + audioPath);
                }
                String modelToUse = Optional.ofNullable(model).orElse("gpt-4o-transcribe");
                JsonNode response = client.transcribe(audioPath, modelToUse, null, null);
                String transcript = response.path("text").asText(null);
                System.out.println("Transcription result:");
                System.out.println(transcript != null ? transcript : response.toPrettyString());
                return CommandLine.ExitCode.OK;
            }
            if (text != null && !text.isBlank()) {
                String modelToUse = Optional.ofNullable(model).orElse("gpt-4o-mini-tts");
                Path targetPath = outputPath;
                if (targetPath == null) {
                    targetPath = Path.of("speech_output." + audioFormat);
                }
                client.generateSpeech(text, modelToUse, voice, audioFormat, targetPath, null, null);
                System.out.println("Saved generated speech to " + targetPath);
                return CommandLine.ExitCode.OK;
            }
        }
        throw new ParameterException(new CommandLine(this),
            "Provide either --audio-path (for transcription) or --text (for speech synthesis) in audio mode");
    }

    public static void main(String[] args) {
        int exitCode = new CommandLine(new OpenAiCli()).execute(args);
        System.exit(exitCode);
    }
}
