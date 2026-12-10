
package com.creatorforge.notification;

import com.creatorforge.user.User;
import com.creatorforge.user.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

import static com.creatorforge.notification.NotificationDtos.*;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationService(
            NotificationRepository notificationRepository,
            UserRepository userRepository
    ) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    // =====================================
    // CREATE NOTIFICATION
    // =====================================

    @Transactional
    public NotificationResponse createNotification(
            String email,
            String title,
            String message,
            String type
    ) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "User not found"
                        )
                );

        Notification notification = new Notification(
                user,
                title,
                message,
                type
        );

        return NotificationResponse.from(
                notificationRepository.save(notification)
        );
    }

    // =====================================
    // GET ALL NOTIFICATIONS
    // =====================================

    public List<NotificationResponse> getNotifications(
            String email
    ) {

        return notificationRepository
                .findAllByUser_EmailOrderByCreatedAtDesc(email)
                .stream()
                .map(NotificationResponse::from)
                .toList();
    }

    // =====================================
    // GET UNREAD COUNT
    // =====================================

    public UnreadCountResponse getUnreadCount(
            String email
    ) {

        long count =
                notificationRepository
                        .countByUser_EmailAndReadFalse(email);

        return new UnreadCountResponse(count);
    }

    // =====================================
    // MARK ONE NOTIFICATION AS READ
    // =====================================

    @Transactional
    public MessageResponse markAsRead(
            UUID notificationId,
            String email
    ) {

        Notification notification =
                notificationRepository
                        .findByIdAndUser_Email(
                                notificationId,
                                email
                        )
                        .orElseThrow(() ->
                                new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Notification not found"
                                )
                        );

        notification.markAsRead();

        notificationRepository.save(notification);

        return new MessageResponse(
                "Notification marked as read"
        );
    }

    // =====================================
    // MARK ALL NOTIFICATIONS AS READ
    // =====================================

    @Transactional
    public MessageResponse markAllAsRead(
            String email
    ) {

        List<Notification> notifications =
                notificationRepository
                        .findAllByUser_EmailAndReadFalse(email);

        notifications.forEach(Notification::markAsRead);

        notificationRepository.saveAll(notifications);

        return new MessageResponse(
                "All notifications marked as read"
        );
    }

    // =====================================
    // DELETE NOTIFICATION
    // =====================================

    @Transactional
    public MessageResponse deleteNotification(
            UUID notificationId,
            String email
    ) {

        Notification notification =
                notificationRepository
                        .findByIdAndUser_Email(
                                notificationId,
                                email
                        )
                        .orElseThrow(() ->
                                new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Notification not found"
                                )
                        );

        notificationRepository.delete(notification);

        return new MessageResponse(
                "Notification deleted successfully"
        );
    }
}
