
package com.creatorforge.activity;

import java.time.Instant;
import java.util.UUID;

public class ActivityDtos {

    private ActivityDtos() {
    }

    public record ActivityResponse(
            String type,
            String title,
            String description,
            Long amount,
            UUID projectId,
            Instant createdAt
    ) {
    }
}
