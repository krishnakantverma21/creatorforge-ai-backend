
package com.creatorforge.notification;

import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.UUID;

import static com.creatorforge.notification.NotificationDtos.*;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(
            NotificationService notificationService
    ) {
        this.notificationService = notificationService;
    }

    // GET ALL NOTIFICATIONS
    @GetMapping
    public List<NotificationResponse> getNotifications(
            Authentication authentication
    ) {
        return notificationService.getNotifications(
                authentication.getName()
        );
    }

    // GET UNREAD COUNT
    @GetMapping("/unread-count")
    public UnreadCountResponse getUnreadCount(
            Authentication authentication
    ) {
        return notificationService.getUnreadCount(
                authentication.getName()
        );
    }

    // MARK ONE AS READ
    @PatchMapping("/{id}/read")
    public MessageResponse markAsRead(
            @PathVariable UUID id,
            Authentication authentication
    ) {
        return notificationService.markAsRead(
                id,
                authentication.getName()
        );
    }

    // MARK ALL AS READ
    @PatchMapping("/read-all")
    public MessageResponse markAllAsRead(
            Authentication authentication
    ) {
        return notificationService.markAllAsRead(
                authentication.getName()
        );
    }

    // DELETE NOTIFICATION
    @DeleteMapping("/{id}")
    public MessageResponse deleteNotification(
            @PathVariable UUID id,
            Authentication authentication
    ) {
        return notificationService.deleteNotification(
                id,
                authentication.getName()
        );
    }
}
