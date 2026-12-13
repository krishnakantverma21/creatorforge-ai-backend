package com.creatorforge.image;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.util.Base64;
import java.util.Map;

@Component
public class CloudflareImageClient {

    private static final String MODEL =
            "@cf/black-forest-labs/flux-1-schnell";

    private final RestClient client;
    private final ObjectMapper objectMapper;

    public CloudflareImageClient(
            @Value("${app.cloudflare.account-id}") String accountId,
            @Value("${app.cloudflare.api-token}") String apiToken,
            ObjectMapper objectMapper) {

        if (accountId == null || accountId.isBlank()
                || apiToken == null || apiToken.isBlank()) {
            throw new IllegalStateException(
                    "Cloudflare Account ID and API token must be configured."
            );
        }

        this.objectMapper = objectMapper;

        this.client = RestClient.builder()
                .baseUrl(
                        "https://api.cloudflare.com/client/v4/accounts/"
                                + accountId
                                + "/ai/run/"
                                + MODEL
                )
                .defaultHeader(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer " + apiToken
                )
                .defaultHeader(
                        HttpHeaders.CONTENT_TYPE,
                        MediaType.APPLICATION_JSON_VALUE
                )
                .build();
    }

    public byte[] generateImage(String prompt) {

        try {

            Map<String, Object> request = Map.of(
                    "prompt", prompt,
                    "steps", 4
            );

            String response = client.post()
                    .body(request)
                    .retrieve()
                    .body(String.class);

            if (response == null || response.isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Cloudflare returned an empty response."
                );
            }

            JsonNode root = objectMapper.readTree(response);

            if (!root.path("success").asBoolean(false)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Cloudflare image generation failed."
                );
            }

            String imageBase64 = root
                    .path("result")
                    .path("image")
                    .asText("");

            if (imageBase64.isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Cloudflare did not return a generated image."
                );
            }

            byte[] imageBytes = Base64.getDecoder()
                    .decode(imageBase64);

            if (imageBytes.length == 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Generated image is empty."
                );
            }

            // Basic PNG/JPEG signature validation.
            boolean png = imageBytes.length >= 8
                    && imageBytes[0] == (byte) 0x89
                    && imageBytes[1] == 0x50
                    && imageBytes[2] == 0x4E
                    && imageBytes[3] == 0x47;

            boolean jpeg = imageBytes.length >= 3
                    && imageBytes[0] == (byte) 0xFF
                    && imageBytes[1] == (byte) 0xD8
                    && imageBytes[2] == (byte) 0xFF;

            if (!png && !jpeg) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Cloudflare returned an unsupported image format."
                );
            }

            return imageBytes;

        } catch (RestClientResponseException ex) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Cloudflare API request failed with HTTP "
                            + ex.getStatusCode().value() + "."
            );

        } catch (RestClientException ex) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Could not connect to Cloudflare image generation."
            );

        } catch (ResponseStatusException ex) {

            throw ex;

        } catch (Exception ex) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Could not process the generated image."
            );
        }
    }
}