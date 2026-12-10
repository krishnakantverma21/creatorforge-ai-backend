
package com.creatorforge.image;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GeneratedImageRepository
        extends JpaRepository<GeneratedImage, UUID> {

    // Find a generation job using its ComfyUI prompt ID
    Optional<GeneratedImage> findByPromptId(String promptId);

    // Find a user's image-generation history
    List<GeneratedImage> findAllByUser_IdOrderByCreatedAtDesc(UUID userId);

    // Find a generation job belonging to a specific user
    Optional<GeneratedImage> findByPromptIdAndUser_Id(
            String promptId,
            UUID userId
    );

    // Find a generated image using its filename and owner's email
    Optional<GeneratedImage> findByImageFilenameAndUser_Email(
            String imageFilename,
            String email
    );
}
