
package com.creatorforge.ai;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@Component
public class OllamaScriptClient {

    private final RestClient client;
    private final String model;

    public OllamaScriptClient(
            @Value("${app.ollama.base-url}") String baseUrl,
            @Value("${app.ollama.model}") String model) {

        this.client = RestClient.builder()
                .baseUrl(baseUrl)
                .build();

        this.model = model;
    }

    public String generate(String instructions, String prompt) {

        String completePrompt = instructions
                + "\n\n"
                + prompt
                + "\n\nReturn the complete script in a clear, readable format.";

        Map<String, Object> payload = Map.of(
                "model", model,
                "prompt", completePrompt,
                "stream", false,
                "keep_alive", "10m",
                "options", Map.of(
                        "temperature", 0.7,
                        "num_predict", 1800
                )
        );

        try {
            Map<?, ?> response = client.post()
                    .uri("/api/generate")
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(Map.class);

            String result = null;

            if (response != null && response.get("response") instanceof String text) {
                result = text;
            }

            if (result == null || result.isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "The local AI model returned an empty response. Please try again."
                );
            }

            return result.trim();

        } catch (RestClientResponseException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "The local AI service returned HTTP "
                            + ex.getStatusCode().value() + "."
            );

        } catch (RestClientException ex) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Could not connect to Ollama. Please ensure Ollama is running."
            );
        }
    }
}
