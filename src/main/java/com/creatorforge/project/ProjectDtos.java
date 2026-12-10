
package com.creatorforge.project;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class ProjectDtos {

    private ProjectDtos() {
    }

    public record CreateRequest(
            @NotBlank
            @Size(max = 120)
            String title,

            @NotBlank
            String projectType,

            @Size(max = 10000)
            String prompt
    ) {
    }

    public record UpdateRequest(
            @NotBlank
            @Size(max = 120)
            String title,

            @Size(max = 10000)
            String prompt,

            @NotBlank
            String generatedContent
    ) {
    }

    public record ProjectResponse(
            UUID id,
            String title,
            String projectType,
            String prompt,
            String generatedContent,
            String status,
            Instant createdAt,
            Instant updatedAt
    ) {

        static ProjectResponse from(Project p) {
            return new ProjectResponse(
                    p.getId(),
                    p.getTitle(),
                    p.getProjectType(),
                    p.getPrompt(),
                    p.getGeneratedContent(),
                    p.getStatus(),
                    p.getCreatedAt(),
                    p.getUpdatedAt()
            );
        }
    }
}
