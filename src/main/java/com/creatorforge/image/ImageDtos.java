
package com.creatorforge.image;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class ImageDtos {

    private ImageDtos() {}

    public record GenerateRequest(
            @NotBlank
            @Size(max = 2000)
            String prompt,

            @Size(max = 2000)
            String negativePrompt,

            @Min(256)
            @Max(512)
            Integer width,

            @Min(256)
            @Max(512)
            Integer height
    ) {}

    public record GenerateResponse(
            String promptId,
            String status,
            String message,
            Instant createdAt
    ) {}

    public record StatusResponse(
            String promptId,
            String status,
            int progress,
            String imageUrl,
            String message
    ) {}

    public record HistoryItem(
            String promptId,
            String prompt,
            String status,
            int progress,
            Integer width,
            Integer height,
            String imageUrl,
            String message,
            Instant createdAt,
            Instant completedAt
    ) {}
}
