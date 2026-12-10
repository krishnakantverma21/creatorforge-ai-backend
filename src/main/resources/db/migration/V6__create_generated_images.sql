
CREATE TABLE generated_images (
    id BINARY(16) NOT NULL,
    user_id BINARY(16) NOT NULL,

    prompt_id VARCHAR(100) NOT NULL,
    positive_prompt TEXT NOT NULL,
    negative_prompt TEXT,

    width INT NOT NULL DEFAULT 512,
    height INT NOT NULL DEFAULT 512,

    status VARCHAR(24) NOT NULL DEFAULT 'QUEUED',
    image_filename VARCHAR(255),
    error_message TEXT,

    created_at TIMESTAMP(6) NOT NULL,
    completed_at TIMESTAMP(6),

    PRIMARY KEY (id),

    UNIQUE KEY uk_generated_images_prompt_id (prompt_id),
    KEY idx_generated_images_user_created (user_id, created_at),

    CONSTRAINT fk_generated_images_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE
);
