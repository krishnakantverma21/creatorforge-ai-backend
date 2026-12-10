
package com.creatorforge.user;

import com.creatorforge.auth.AuthDtos;
import com.creatorforge.credits.CreditWalletRepository;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1")
public class UserController {

    private final UserRepository users;
    private final CreditWalletRepository wallets;
    private final PasswordEncoder passwordEncoder;

    public UserController(
            UserRepository users,
            CreditWalletRepository wallets,
            PasswordEncoder passwordEncoder
    ) {
        this.users = users;
        this.wallets = wallets;
        this.passwordEncoder = passwordEncoder;
    }

    // Get logged-in user's profile
    @GetMapping("/users/me")
    public AuthDtos.UserResponse me(Authentication auth) {
        User user = getCurrentUser(auth);

        return toUserResponse(user);
    }

    // Update profile display name
    @PutMapping("/users/me")
    @Transactional
    public AuthDtos.UserResponse updateProfile(
            Authentication auth,
            @Valid @RequestBody UserSettingsDtos.UpdateProfileRequest request
    ) {
        User user = getCurrentUser(auth);

        String displayName = request.displayName().trim();

        if (displayName.length() < 2) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Display name must contain at least 2 characters"
            );
        }

        user.updateDisplayName(displayName);

        return toUserResponse(user);
    }

    // Change password
    @PostMapping("/users/me/password")
    @Transactional
    public UserSettingsDtos.MessageResponse changePassword(
            Authentication auth,
            @Valid @RequestBody UserSettingsDtos.ChangePasswordRequest request
    ) {
        User user = getCurrentUser(auth);

        if (!passwordEncoder.matches(
                request.currentPassword(),
                user.getPasswordHash()
        )) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Current password is incorrect"
            );
        }

        if (request.newPassword().equals(request.currentPassword())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "New password must be different from current password"
            );
        }

        user.updatePasswordHash(
                passwordEncoder.encode(request.newPassword())
        );

        return new UserSettingsDtos.MessageResponse(
                "Password changed successfully"
        );
    }

    // Existing credit balance API - preserved
    @GetMapping("/credits/balance")
    public CreditBalance balance(Authentication auth) {
        User user = getCurrentUser(auth);

        long amount = wallets.findByUserId(user.getId())
                .map(w -> w.getBalance())
                .orElse(0L);

        return new CreditBalance(amount, "credits");
    }

    private User getCurrentUser(Authentication auth) {
        return users.findByEmail(auth.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));
    }

   
private AuthDtos.UserResponse toUserResponse(User user) {

    String pictureUrl = user.getProfilePictureUrl() == null
            ? null
            : "/api/v1/users/me/profile-picture";

    return new AuthDtos.UserResponse(
            user.getId(),
            user.getEmail(),
            user.getDisplayName(),
            user.getRole(),
            user.getCreatedAt(),
            pictureUrl
    );
}


    public record CreditBalance(long balance, String unit) {}
}
