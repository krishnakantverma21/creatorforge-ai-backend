
package com.creatorforge.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface PasswordResetOtpRepository
        extends JpaRepository<PasswordResetOtp, UUID> {
}
