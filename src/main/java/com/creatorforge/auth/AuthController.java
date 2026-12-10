
package com.creatorforge.auth;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService service;
    private final PasswordResetService passwordResetService;

    public AuthController(
            AuthService service,
            PasswordResetService passwordResetService
    ) {
        this.service = service;
        this.passwordResetService = passwordResetService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthDtos.AuthResponse register(
            @Valid @RequestBody AuthDtos.RegisterRequest req
    ) {
        return service.register(req);
    }

    @PostMapping("/login")
    public AuthDtos.AuthResponse login(
            @Valid @RequestBody AuthDtos.LoginRequest req
    ) {
        return service.login(req);
    }

    @PostMapping("/forgot-password")
    public AuthDtos.MessageResponse forgotPassword(
            @Valid @RequestBody AuthDtos.ForgotPasswordRequest req
    ) {
        String message =
                passwordResetService.requestPasswordReset(req.email());

        return new AuthDtos.MessageResponse(message);
    }

    @PostMapping("/reset-password")
    public AuthDtos.MessageResponse resetPassword(
            @Valid @RequestBody AuthDtos.ResetPasswordRequest req
    ) {
        String message = passwordResetService.resetPassword(
                req.email(),
                req.otp(),
                req.newPassword()
        );

        return new AuthDtos.MessageResponse(message);
    }
}
