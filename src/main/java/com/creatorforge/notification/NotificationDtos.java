
package com.creatorforge.notification;

import java.time.Instant;
import java.util.UUID;

public class NotificationDtos {

    public record NotificationResponse(
            UUID id,
            String title,
            String message,
            String type,
            boolean read,
            Instant createdAt
    ) {
        public static NotificationResponse from(
                Notification notification
        ) {
            return new NotificationResponse(
                    notification.getId(),
                    notification.getTitle(),
                    notification.getMessage(),
                    notification.getType(),
                    notification.isRead(),
                    notification.getCreatedAt()
            );
        }
    }

    public record UnreadCountResponse(
            long unreadCount
    ) {
    }

    public record MessageResponse(
            String message
    ) {
    }
}
