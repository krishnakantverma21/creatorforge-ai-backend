
package com.creatorforge.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {}

    public record RegisterRequest(

            @NotBlank(message = "Email address is required")
            @Email(message = "Enter a valid email address")
            @Size(max = 255)
            @Pattern(
                    regexp = "(?i)^(?!.*\\.\\.)[a-z0-9](?:[a-z0-9.]{0,28}[a-z0-9])?@gmail\\.com$",
                    message = "Only valid Gmail addresses ending in @gmail.com are allowed"
            )
            String email,

            @NotBlank
            @Size(min = 8, max = 72)
            String password,

            @NotBlank
            @Size(min = 2, max = 80)
            String displayName
    ) {}

    public record LoginRequest(
            @NotBlank
            @Email
            String email,

            @NotBlank
            String password
    ) {}

    public record ForgotPasswordRequest(
            @NotBlank
            @Email
            @Size(max = 255)
            String email
    ) {}

    public record ResetPasswordRequest(
            @NotBlank
            @Email
            @Size(max = 255)
            String email,

            @NotBlank
            @Pattern(
                    regexp = "\\d{6}",
                    message = "Verification code must contain exactly 6 digits"
            )
            String otp,

            @NotBlank
            @Size(min = 8, max = 72)
            String newPassword
    ) {}

    public record MessageResponse(String message) {}

    public record UserResponse(
            UUID id,
            String email,
            String displayName,
            String role,
            Instant createdAt,
            String profilePictureUrl
    ) {}

    public record AuthResponse(
            String accessToken,
            String tokenType,
            long expiresInSeconds,
            UserResponse user
    ) {}
}
