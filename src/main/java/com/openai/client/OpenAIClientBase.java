package com.openai.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.Call;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Base client that encapsulates shared authentication, configuration, and HTTP helpers
 * for calling the OpenAI REST API.
 */
public class OpenAIClientBase implements AutoCloseable {

    public static final Path DEFAULT_KEY_PATH = Paths.get(System.getProperty("user.home"), "openai.key");
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private final String apiKey;
    private final String baseUrl;
    private final Duration timeout;
    private final OkHttpClient httpClient;
    protected final ObjectMapper objectMapper;

    protected OpenAIClientBase() {
        this(null, null, null, null);
    }

    protected OpenAIClientBase(String apiKey, Path apiKeyPath, String baseUrl, Duration timeout) {
        this.objectMapper = new ObjectMapper();
        this.baseUrl = Optional.ofNullable(baseUrl).orElse("https://api.openai.com").replaceAll("/$", "");
        this.timeout = Optional.ofNullable(timeout).orElse(Duration.ofSeconds(200));
        this.apiKey = resolveApiKey(apiKey, apiKeyPath);
        this.httpClient = buildClient(this.timeout);
    }

    private OkHttpClient buildClient(Duration timeout) {
        return new OkHttpClient.Builder()
            .connectTimeout(timeout)
            .writeTimeout(timeout)
            .readTimeout(timeout)
            .callTimeout(timeout)
            .build();
    }

    private String resolveApiKey(String apiKey, Path apiKeyPath) {
        if (apiKey != null && !apiKey.isBlank()) {
            return apiKey.trim();
        }
        String envKey = System.getenv("OPENAI_API_KEY");
        if (envKey != null && !envKey.isBlank()) {
            return envKey.trim();
        }
        Path keyPath = determineKeyPath(apiKeyPath);
        try {
            String fileKey = Files.readString(keyPath, StandardCharsets.UTF_8).trim();
            if (fileKey.isEmpty()) {
                throw new IllegalStateException("OpenAI API key file is empty: " + keyPath);
            }
            return fileKey;
        } catch (IOException e) {
            throw new IllegalStateException("Unable to read OpenAI API key from: " + keyPath, e);
        }
    }

    private Path determineKeyPath(Path apiKeyPath) {
        if (apiKeyPath != null) {
            return apiKeyPath;
        }
        String envPath = System.getenv("OPENAI_API_KEY_PATH");
        if (envPath != null && !envPath.isBlank()) {
            return Paths.get(envPath);
        }
        return DEFAULT_KEY_PATH;
    }

    protected JsonNode postJson(String endpoint, Object payload, Duration requestTimeout) throws IOException {
        RequestBody body = RequestBody.create(serialize(payload), JSON);
        Request request = baseRequest(endpoint).post(body).build();
        try (Response response = execute(request, requestTimeout)) {
            return parseJson(response);
        }
    }

    protected byte[] postJsonForBytes(String endpoint, Object payload, Duration requestTimeout) throws IOException {
        RequestBody body = RequestBody.create(serialize(payload), JSON);
        Request request = baseRequest(endpoint).post(body).build();
        try (Response response = execute(request, requestTimeout)) {
            return requireBodyBytes(response);
        }
    }

    protected JsonNode postMultipart(String endpoint,
                                     Map<String, String> formFields,
                                     List<FilePart> files,
                                     Duration requestTimeout) throws IOException {
        MultipartBody.Builder builder = new MultipartBody.Builder().setType(MultipartBody.FORM);
        if (formFields != null) {
            formFields.forEach((key, value) -> {
                if (value != null) {
                    builder.addFormDataPart(key, value);
                }
            });
        }
        if (files != null) {
            for (FilePart part : files) {
                builder.addFormDataPart(part.fieldName, part.fileName,
                    RequestBody.create(part.content, part.mediaType));
            }
        }
        Request request = baseRequest(endpoint).post(builder.build()).build();
        try (Response response = execute(request, requestTimeout)) {
            return parseJson(response);
        }
    }

    private Request.Builder baseRequest(String endpoint) {
        String url = endpoint.startsWith("http") ? endpoint : this.baseUrl + endpoint;
        return new Request.Builder()
            .url(url)
            .header("Authorization", "Bearer " + apiKey);
    }

    private Response execute(Request request, Duration requestTimeout) throws IOException {
        OkHttpClient clientToUse = this.httpClient;
        if (requestTimeout != null && !Objects.equals(requestTimeout, this.timeout)) {
            clientToUse = this.httpClient.newBuilder()
                .connectTimeout(requestTimeout)
                .writeTimeout(requestTimeout)
                .readTimeout(requestTimeout)
                .callTimeout(requestTimeout)
                .build();
        }
        Call call = clientToUse.newCall(request);
        Response response = call.execute();
        if (!response.isSuccessful()) {
            String errorBody = response.body() != null ? response.body().string() : "";
            response.close();
            throw new IOException("OpenAI API request failed (" + response.code() + "): " + errorBody);
        }
        return response;
    }

    private JsonNode parseJson(Response response) throws IOException {
        String body = requireBodyString(response);
        try {
            return objectMapper.readTree(body);
        } catch (JsonProcessingException ex) {
            throw new IOException("Failed to parse JSON response: " + body, ex);
        }
    }

    private String requireBodyString(Response response) throws IOException {
        if (response.body() == null) {
            throw new IOException("Response body is empty");
        }
        return response.body().string();
    }

    private byte[] requireBodyBytes(Response response) throws IOException {
        if (response.body() == null) {
            throw new IOException("Response body is empty");
        }
        return response.body().bytes();
    }

    private byte[] serialize(Object payload) throws JsonProcessingException {
        if (payload instanceof byte[] bytes) {
            return bytes;
        }
        return objectMapper.writeValueAsBytes(payload);
    }

    @Override
    public void close() {
        httpClient.connectionPool().evictAll();
        if (httpClient.cache() != null) {
            try {
                httpClient.cache().close();
            } catch (IOException ignored) {
                // no-op
            }
        }
    }

    public record FilePart(String fieldName, String fileName, MediaType mediaType, byte[] content) {
        public FilePart {
            Objects.requireNonNull(fieldName, "fieldName");
            Objects.requireNonNull(fileName, "fileName");
            Objects.requireNonNull(mediaType, "mediaType");
            Objects.requireNonNull(content, "content");
        }

        public static FilePart fromPath(String fieldName, Path path, MediaType mediaType) throws IOException {
            byte[] bytes = Files.readAllBytes(path);
            return new FilePart(fieldName, path.getFileName().toString(), mediaType, bytes);
        }
    }
}
