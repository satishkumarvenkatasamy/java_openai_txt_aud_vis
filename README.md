# OpenAI CLI

This repository supports the AI Recruiter 2.0 M.Tech project by providing a Java command-line interface for exercising OpenAI's text, audio, and vision APIs. It is designed to validate if the AI Recruiter 2.0 is able to correctly understand the repository and create knowledge graph. This java command line tool helps you prototype prompts, validate model behaviour, and gather artefacts that may feed into downstream recruiter tooling.

## Features
- Single binary CLI built with Picocli that switches between `text`, `audio`, and `vision` modes.
- OkHttp-based clients for `/v1/responses`, `/v1/audio/speech`, `/v1/audio/transcriptions`, and `/v1/images/generations` endpoints.
- Shared authentication helper that pulls the API key from `OPENAI_API_KEY`, `OPENAI_API_KEY_PATH`, or `~/openai.key`.
- Simple hooks for saving generated images or audio locally for further analysis.

## Prerequisites
- Java 17 (JDK). Maven will enforce source/target 17.
- Maven 3.9+ for building and packaging.
- An OpenAI API key with access to GPT-4o and related audio/vision capabilities.
- Internet access from the machine running the CLI so it can reach `https://api.openai.com`.

## Setup
1. Store your OpenAI key in one of the supported locations:
   - Export `OPENAI_API_KEY="sk-..."`, or
   - Set `OPENAI_API_KEY_PATH` to point at a text file containing the key, or
   - Save the key in `~/openai.key` (default fallback).
2. Clone this repository and `cd` into it.
3. (Optional) Review `build.sh` for a ready-made build-and-run sequence.

## Build
```bash
mvn clean package
```
This creates `target/openai-cli-1.0.0-SNAPSHOT.jar`. The `maven-shade-plugin` embeds dependencies so you can run the jar directly.

## Run
You can invoke the CLI via Maven or the shaded jar.

### Run with Maven Exec
```bash
mvn exec:java -Dexec.args="--mode text --model gpt-4o --prompt 'Summarise the AI Recruiter 2.0 project goals'"
```

### Run the Jar
```bash
java -jar target/openai-cli-1.0.0-SNAPSHOT.jar --mode text --prompt "Explain knowledge graphs"
```
Add `--model` if you need to override the defaults listed below.

## Usage Modes

### Text mode
- Default model: `gpt-4o`
- Required flag: `--prompt`
```bash
java -jar target/openai-cli-1.0.0-SNAPSHOT.jar \
    --mode text \
    --prompt "Draft a candidate summary for a senior Java developer"
```

### Vision mode (image generation)
- Default model: `gpt-image-1`
- Required flag: `--prompt`
- Optional flags: `--size 512x512`, `--response-format png|jpeg|webp|b64_json|url`, `--output-path path/to/image.png`
```bash
java -jar target/openai-cli-1.0.0-SNAPSHOT.jar \
    --mode vision \
    --prompt "Isometric illustration of a recruitment dashboard" \
    --response-format png \
    --output-path outputs/dashboard.png
```
When `--output-path` is provided the first image payload is written to disk.

### Audio mode
Supports both transcription and text-to-speech.

**Transcription** (default model `gpt-4o-transcribe`):
```bash
java -jar target/openai-cli-1.0.0-SNAPSHOT.jar \
    --mode audio \
    --audio-path recordings/candidate_intro.mp3
```

**Speech synthesis** (default model `gpt-4o-mini-tts`):
```bash
java -jar target/openai-cli-1.0.0-SNAPSHOT.jar \
    --mode audio \
    --text "Welcome to the AI Recruiter 2.0 demo" \
    --voice alloy \
    --audio-format mp3 \
    --output-path outputs/welcome.mp3
```
If no `--output-path` is supplied a file named `speech_output.<format>` is created in the working directory.

## Project Structure
- `src/main/java/com/openai/cli/OpenAiCli.java` – Picocli entry point that routes between modes and prints results.
- `src/main/java/com/openai/client/OpenAIClientBase.java` – shared HTTP helper using OkHttp and Jackson.
- `src/main/java/com/openai/client/OpenAITextClient.java` – wraps `/v1/responses` for prompt-based completions.
- `src/main/java/com/openai/client/OpenAIAudioClient.java` – covers speech synthesis and transcription flows.
- `src/main/java/com/openai/client/OpenAIVisionClient.java` – handles image generation requests and decoding.
- `build.sh` – example script that builds and performs a sample text run.

## Troubleshooting
- `OpenAI API request failed (401)`: verify the API key and that your account has model access.
- `Unable to read OpenAI API key`: ensure the key file exists and is not empty.
- Long-running requests: use flags like `--model` or adjust code to tune the `Duration timeout` parameters if needed.

## Next Steps
Consider capturing CLI outputs into your AI Recruiter 2.0 experimentation logs so the generated content can be compared across prompts, models, and modalities.
