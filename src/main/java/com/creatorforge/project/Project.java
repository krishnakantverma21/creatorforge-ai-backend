
package com.creatorforge.project;

import com.creatorforge.user.User;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "projects")
public class Project {

    @Id
    @Column(columnDefinition = "BINARY(16)")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(name = "project_type", nullable = false, length = 32)
    private String projectType;

    @Column(columnDefinition = "TEXT")
    private String prompt;

    @Column(name = "generated_content", columnDefinition = "LONGTEXT")
    private String generatedContent;

    @Column(nullable = false, length = 24)
    private String status = "DRAFT";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Project() {
    }

    public Project(User user, String title, String projectType, String prompt) {
        this(user, title, projectType, prompt, null);
    }

    public Project(User user, String title, String projectType,
                   String prompt, String generatedContent) {

        this.id = UUID.randomUUID();
        this.user = user;
        this.title = title;
        this.projectType = projectType;
        this.prompt = prompt;
        this.generatedContent = generatedContent;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public void updateDetails(String title, String prompt,
                              String generatedContent) {
        this.title = title;
        this.prompt = prompt;
        this.generatedContent = generatedContent;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getProjectType() {
        return projectType;
    }

    public String getPrompt() {
        return prompt;
    }

    public String getGeneratedContent() {
        return generatedContent;
    }

    public String getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
