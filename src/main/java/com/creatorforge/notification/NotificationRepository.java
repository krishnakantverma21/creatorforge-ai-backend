
package com.creatorforge.notification;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository
        extends JpaRepository<Notification, UUID> {

    List<Notification> findAllByUser_EmailOrderByCreatedAtDesc(
            String email
    );

    Optional<Notification> findByIdAndUser_Email(
            UUID id,
            String email
    );

    long countByUser_EmailAndReadFalse(String email);

    List<Notification> findAllByUser_EmailAndReadFalse(
            String email
    );
}
