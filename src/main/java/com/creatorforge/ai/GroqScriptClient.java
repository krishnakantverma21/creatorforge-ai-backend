
package com.creatorforge.ai;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@Component
public class GroqScriptClient {

    private final RestClient client;
    private final String model;

    public GroqScriptClient(
            @Value("${app.groq.api-key}") String apiKey,
            @Value("${app.groq.base-url}") String baseUrl,
            @Value("${app.groq.model}") String model) {

        this.client = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer " + apiKey
                )
                .build();

        this.model = model;
    }

    public String generate(String instructions, String prompt) {

        Map<String, Object> payload = Map.of(
                "model", model,
                "messages", List.of(
                        Map.of(
                                "role", "system",
                                "content", instructions
                        ),
                        Map.of(
                                "role", "user",
                                "content", prompt
                                        + "\n\nReturn the complete script "
                                        + "in a clear, readable format."
                        )
                ),
                "temperature", 0.7,
                "max_completion_tokens", 2500,
                "stream", false
        );

        try {
            Map<?, ?> response = client.post()
                    .uri("/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(Map.class);

            if (response != null
                    && response.get("choices") instanceof List<?> choices
                    && !choices.isEmpty()
                    && choices.get(0) instanceof Map<?, ?> choice
                    && choice.get("message") instanceof Map<?, ?> message
                    && message.get("content") instanceof String content
                    && !content.isBlank()) {

                return content.trim();
            }

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Groq returned an empty response. Please try again."
            );

        } catch (RestClientResponseException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "The Groq AI service returned HTTP "
                            + ex.getStatusCode().value() + "."
            );

        } catch (RestClientException ex) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Could not connect to the Groq AI service."
            );
        }
    }
}
