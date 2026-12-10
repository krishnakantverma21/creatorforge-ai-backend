package com.creatorforge.ai;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class ScriptDtos {
    private ScriptDtos() {}

    public record GenerateRequest(
            @NotBlank @Size(min = 3, max = 500) String topic,
            @NotBlank @Pattern(regexp = "YOUTUBE_SHORTS|YOUTUBE_LONG|INSTAGRAM_REEL", message = "platform must be YOUTUBE_SHORTS, YOUTUBE_LONG or INSTAGRAM_REEL") String platform,
            @Min(15) @Max(600) int durationSeconds,
            @NotBlank @Size(max = 40) String language,
            @NotBlank @Size(max = 40) String tone,
            @Size(max = 160) String targetAudience,
            @Size(max = 500) String keyPoints
    ) {}

    public record GenerateResponse(
            UUID projectId,
            String title,
            String platform,
            String script,
            long creditsCharged,
            long creditsRemaining,
            Instant createdAt
    ) {}
}
