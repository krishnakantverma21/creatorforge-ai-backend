
package com.creatorforge.image;

import com.creatorforge.user.User;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "generated_images")
public class GeneratedImage {

    @Id
    @Column(columnDefinition = "BINARY(16)")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "prompt_id", nullable = false, unique = true, length = 100)
    private String promptId;

    @Column(name = "positive_prompt", nullable = false, columnDefinition = "TEXT")
    private String positivePrompt;

    @Column(name = "negative_prompt", columnDefinition = "TEXT")
    private String negativePrompt;

    @Column(nullable = false)
    private int width = 512;

    @Column(nullable = false)
    private int height = 512;

    @Column(nullable = false, length = 24)
    private String status = "QUEUED";

    @Column(nullable = false)
    private int progress = 0;

    @Column(name = "image_filename", length = 255)
    private String imageFilename;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected GeneratedImage() {}

    public GeneratedImage(
            User user,
            String promptId,
            String positivePrompt,
            String negativePrompt,
            int width,
            int height) {

        this.id = UUID.randomUUID();
        this.user = user;
        this.promptId = promptId;
        this.positivePrompt = positivePrompt;
        this.negativePrompt = negativePrompt;
        this.width = width;
        this.height = height;
        this.status = "QUEUED";
        this.progress = 0;
        this.createdAt = Instant.now();
    }

    public void markProcessing() {
        this.status = "PROCESSING";
    }

    public void markQueued() {
        this.status = "QUEUED";
    }

    public void updateProgress(int progress) {
        this.progress = Math.max(0, Math.min(100, progress));

        if (this.progress > 0
                && !"COMPLETED".equals(this.status)
                && !"CANCELLED".equals(this.status)
                && !"FAILED".equals(this.status)) {
            this.status = "PROCESSING";
        }
    }

    public void markCompleted(String filename) {
        this.status = "COMPLETED";
        this.imageFilename = filename;
        this.progress = 100;
        this.completedAt = Instant.now();
    }

    public void markFailed(String message) {
        this.status = "FAILED";
        this.errorMessage = message;
        this.completedAt = Instant.now();
    }

    public void markCancelled() {
        this.status = "CANCELLED";
        this.errorMessage = "Image generation was cancelled.";
        this.completedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public String getPromptId() {
        return promptId;
    }

    public String getPositivePrompt() {
        return positivePrompt;
    }

    public String getNegativePrompt() {
        return negativePrompt;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public String getStatus() {
        return status;
    }

    public int getProgress() {
        return progress;
    }

    public String getImageFilename() {
        return imageFilename;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }
}
