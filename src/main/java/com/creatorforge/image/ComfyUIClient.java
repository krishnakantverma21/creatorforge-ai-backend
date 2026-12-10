
package com.creatorforge.image;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class ComfyUIClient {

    private final RestClient client;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    private final String baseUrl;
    private final String clientId = UUID.randomUUID().toString();

    private final ConcurrentMap<String, Integer> progressMap =
            new ConcurrentHashMap<>();

    private final AtomicReference<String> activePromptId =
            new AtomicReference<>();

    private volatile WebSocket webSocket;

    public ComfyUIClient(
            @Value("${app.comfyui.base-url}") String baseUrl,
            ObjectMapper objectMapper) {

        this.baseUrl = baseUrl;
        this.objectMapper = objectMapper;

        this.client = RestClient.builder()
                .baseUrl(baseUrl)
                .build();

        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    // =========================================
    // CONNECT TO COMFYUI WEBSOCKET
    // =========================================

    private synchronized void ensureWebSocketConnected() {

        if (webSocket != null
                && !webSocket.isInputClosed()
                && !webSocket.isOutputClosed()) {
            return;
        }

        try {

            URI baseUri = URI.create(baseUrl);

            String scheme = "https".equalsIgnoreCase(baseUri.getScheme())
                    ? "wss"
                    : "ws";

            String websocketUrl = scheme
                    + "://"
                    + baseUri.getRawAuthority()
                    + "/ws?clientId="
                    + clientId;

            webSocket = httpClient.newWebSocketBuilder()
                    .connectTimeout(Duration.ofSeconds(10))
                    .buildAsync(
                            URI.create(websocketUrl),
                            new ProgressWebSocketListener()
                    )
                    .join();

        } catch (Exception ex) {

            webSocket = null;

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Could not connect to the ComfyUI progress service.",
                    ex
            );
        }
    }

    // =========================================
    // WEBSOCKET PROGRESS LISTENER
    // =========================================

    private class ProgressWebSocketListener
            implements WebSocket.Listener {

        private final StringBuilder messageBuffer =
                new StringBuilder();

        @Override
        public void onOpen(WebSocket socket) {
            socket.request(1);
        }

        @Override
        public CompletionStage<?> onText(
                WebSocket socket,
                CharSequence data,
                boolean last) {

            synchronized (messageBuffer) {

                messageBuffer.append(data);

                if (last) {

                    String message = messageBuffer.toString();

                    messageBuffer.setLength(0);

                    processWebSocketMessage(message);
                }
            }

            socket.request(1);

            return CompletableFuture.completedFuture(null);
        }

        @Override
        public void onError(
                WebSocket socket,
                Throwable error) {

            webSocket = null;
        }

        @Override
        public CompletionStage<?> onClose(
                WebSocket socket,
                int statusCode,
                String reason) {

            webSocket = null;

            return CompletableFuture.completedFuture(null);
        }
    }

    // =========================================
    // PROCESS COMFYUI WEBSOCKET EVENTS
    // =========================================

    private void processWebSocketMessage(String message) {

        try {

            JsonNode root = objectMapper.readTree(message);

            String eventType = root.path("type").asText("");

            JsonNode data = root.path("data");

            String promptId = data.path("prompt_id").asText("");

            if (promptId.isBlank()) {
                return;
            }

            switch (eventType) {

                case "execution_start" -> {

                    activePromptId.set(promptId);

                    progressMap.putIfAbsent(promptId, 0);
                }

                case "executing" -> {

                    activePromptId.set(promptId);

                    JsonNode node = data.get("node");

                    if (node == null || node.isNull()) {

                        activePromptId.compareAndSet(
                                promptId,
                                null
                        );
                    }
                }

                case "progress" -> {

                    int value = data.path("value").asInt(0);

                    int max = data.path("max").asInt(0);

                    if (max > 0) {

                        int percentage = (int) Math.floor(
                                (value * 100.0) / max
                        );

                        percentage = Math.max(
                                0,
                                Math.min(99, percentage)
                        );

                        progressMap.put(
                                promptId,
                                percentage
                        );
                    }
                }

                case "execution_error",
                     "execution_interrupted" -> {

                    activePromptId.compareAndSet(
                            promptId,
                            null
                    );
                }

                default -> {
                    // Ignore unrelated ComfyUI events.
                }
            }

        } catch (Exception ignored) {
            // Ignore malformed or unrelated WebSocket messages.
        }
    }

    // =========================================
    // GET REAL GENERATION PROGRESS
    // =========================================

    public int getProgress(String promptId) {

        return progressMap.getOrDefault(promptId, 0);
    }

    // =========================================
    // REMOVE COMPLETED OR CANCELLED PROGRESS
    // =========================================

    public void removeProgress(String promptId) {

        progressMap.remove(promptId);
    }

    // =========================================
    // SUBMIT IMAGE GENERATION WORKFLOW
    // =========================================

    public String submitWorkflow(Map<String, Object> workflow) {

        ensureWebSocketConnected();

        Map<String, Object> payload = Map.of(
                "prompt", workflow,
                "client_id", clientId
        );

        try {

            Map<?, ?> response = client.post()
                    .uri("/prompt")
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(Map.class);

            if (response == null
                    || !(response.get("prompt_id") instanceof String promptId)
                    || promptId.isBlank()) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "ComfyUI did not return a valid prompt ID."
                );
            }

            progressMap.put(promptId, 0);

            return promptId;

        } catch (RestClientException ex) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Could not submit the image-generation request to ComfyUI."
            );
        }
    }

    // =========================================
    // GET COMFYUI GENERATION HISTORY
    // =========================================

    public Map<?, ?> getHistory(String promptId) {

        try {

            Map<?, ?> response = client.get()
                    .uri("/history/{promptId}", promptId)
                    .retrieve()
                    .body(Map.class);

            return response == null ? Map.of() : response;

        } catch (RestClientException ex) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Could not retrieve image-generation history."
            );
        }
    }

    // =========================================
    // GET COMFYUI QUEUE
    // =========================================

    public Map<?, ?> getQueue() {

        try {

            Map<?, ?> response = client.get()
                    .uri("/queue")
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(Map.class);

            if (response == null) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "ComfyUI returned an empty queue response."
                );
            }

            return response;

        } catch (RestClientException ex) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Could not retrieve the ComfyUI generation queue."
            );
        }
    }

    // =========================================
    // CANCEL IMAGE GENERATION
    // =========================================

    public boolean cancelPrompt(String promptId) {

        Map<?, ?> queue = getQueue();

        // Remove a queued job individually.
        if (isPromptInQueue(
                queue,
                "queue_pending",
                promptId)) {

            try {

                client.post()
                        .uri("/queue")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(Map.of(
                                "delete",
                                List.of(promptId)
                        ))
                        .retrieve()
                        .toBodilessEntity();

                progressMap.remove(promptId);

                return true;

            } catch (RestClientException ex) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Could not remove the image from the ComfyUI queue."
                );
            }
        }

        // Interrupt only the exact job identified as running.
        if (promptId.equals(activePromptId.get())) {

            try {

                client.post()
                        .uri("/interrupt")
                        .retrieve()
                        .toBodilessEntity();

                activePromptId.compareAndSet(
                        promptId,
                        null
                );

                progressMap.remove(promptId);

                return true;

            } catch (RestClientException ex) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Could not interrupt the running image generation."
                );
            }
        }

        // Do not interrupt an unidentified running job.
        return false;
    }

    // =========================================
    // CHECK WHETHER PROMPT EXISTS IN QUEUE
    // =========================================

    private boolean isPromptInQueue(
            Map<?, ?> queue,
            String queueName,
            String promptId) {

        Object queueObject = queue.get(queueName);

        if (!(queueObject instanceof List<?> entries)) {
            return false;
        }

        for (Object entry : entries) {

            if (entry instanceof List<?> values
                    && values.size() > 1
                    && promptId.equals(String.valueOf(values.get(1)))) {

                return true;
            }
        }

        return false;
    }

    // =========================================
    // DOWNLOAD GENERATED IMAGE
    // =========================================

    public byte[] downloadImage(
            String filename,
            String subfolder,
            String type) {

        try {

            byte[] image = client.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/view")
                            .queryParam("filename", filename)
                            .queryParam("subfolder", subfolder)
                            .queryParam("type", type)
                            .build())
                    .accept(MediaType.IMAGE_PNG)
                    .retrieve()
                    .body(byte[].class);

            if (image == null || image.length == 0) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "ComfyUI returned an empty image."
                );
            }

            return image;

        } catch (RestClientException ex) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Could not download the generated image from ComfyUI."
            );
        }
    }
}
