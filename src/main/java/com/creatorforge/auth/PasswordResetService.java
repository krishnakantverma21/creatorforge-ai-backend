
package com.creatorforge.auth;

import com.creatorforge.user.User;
import com.creatorforge.user.UserRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

@Service
public class PasswordResetService {

    private static final String GENERIC_MESSAGE =
            "If an account exists with that email, a password reset code has been sent.";

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final PasswordResetOtpRepository otpRepository;
    private final PasswordEncoder encoder;
    private final PasswordResetEmailService emailService;

    private final int expiryMinutes;
    private final int cooldownSeconds;
    private final int maxAttempts;

    public PasswordResetService(
            UserRepository users,
            PasswordResetOtpRepository otpRepository,
            PasswordEncoder encoder,
            PasswordResetEmailService emailService,
            @Value("${app.password-reset.otp-expiry-minutes:10}") int expiryMinutes,
            @Value("${app.password-reset.resend-cooldown-seconds:60}") int cooldownSeconds,
            @Value("${app.password-reset.max-attempts:5}") int maxAttempts
    ) {
        this.users = users;
        this.otpRepository = otpRepository;
        this.encoder = encoder;
        this.emailService = emailService;
        this.expiryMinutes = expiryMinutes;
        this.cooldownSeconds = cooldownSeconds;
        this.maxAttempts = maxAttempts;
    }

    public String requestPasswordReset(String requestedEmail) {

        String email = requestedEmail.trim().toLowerCase(Locale.ROOT);

        User user = users.findByEmail(email).orElse(null);

        // Always return the same response for unknown or inactive accounts.
        if (user == null || !"ACTIVE".equals(user.getStatus())) {
            return GENERIC_MESSAGE;
        }

        Instant now = Instant.now();

        PasswordResetOtp existing =
                otpRepository.findById(user.getId()).orElse(null);

        if (existing != null) {

            long secondsSinceLastSent =
                    Duration.between(existing.getLastSentAt(), now).getSeconds();

            if (secondsSinceLastSent < cooldownSeconds) {
                return GENERIC_MESSAGE;
            }
        }

        String otp = String.format(
                "%06d",
                RANDOM.nextInt(1_000_000)
        );

        PasswordResetOtp resetOtp = new PasswordResetOtp(
                user.getId(),
                encoder.encode(otp),
                now.plusSeconds(expiryMinutes * 60L),
                now
        );

        // Send first. If Gmail fails, do not save an unusable new code.
        emailService.sendOtp(email, otp);

        otpRepository.save(resetOtp);

        return GENERIC_MESSAGE;
    }

    public String resetPassword(
            String requestedEmail,
            String otp,
            String newPassword
    ) {

        String email = requestedEmail.trim().toLowerCase(Locale.ROOT);

        User user = users.findByEmail(email).orElse(null);

        if (user == null || !"ACTIVE".equals(user.getStatus())) {
            throw invalidCode();
        }

        PasswordResetOtp resetOtp =
                otpRepository.findById(user.getId()).orElse(null);

        if (resetOtp == null) {
            throw invalidCode();
        }

        Instant now = Instant.now();

        if (!resetOtp.getExpiresAt().isAfter(now)) {
            otpRepository.delete(resetOtp);
            throw invalidCode();
        }

        if (resetOtp.getAttempts() >= maxAttempts) {
            otpRepository.delete(resetOtp);
            throw invalidCode();
        }

        if (!encoder.matches(otp, resetOtp.getOtpHash())) {

            resetOtp.incrementAttempts();

            if (resetOtp.getAttempts() >= maxAttempts) {
                otpRepository.delete(resetOtp);
            } else {
                otpRepository.save(resetOtp);
            }

            throw invalidCode();
        }

        user.updatePasswordHash(encoder.encode(newPassword));
        users.save(user);

        otpRepository.delete(resetOtp);

        return "Your password has been reset successfully. Please log in with your new password.";
    }

    private ResponseStatusException invalidCode() {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Invalid or expired verification code. Please request a new code."
        );
    }
}
