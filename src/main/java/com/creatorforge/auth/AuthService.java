
package com.creatorforge.auth;

import com.creatorforge.credits.*;
import com.creatorforge.security.JwtService;
import com.creatorforge.user.*;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class AuthService {

    private final UserRepository users;
    private final CreditWalletRepository wallets;
    private final CreditTransactionRepository transactions;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    private final long signupBonus;
    private final long expiry;

    private static final Pattern GMAIL_PATTERN = Pattern.compile(
            "(?i)^(?!.*\\.\\.)[a-z0-9](?:[a-z0-9.]{0,28}[a-z0-9])?@gmail\\.com$"
    );

    public AuthService(
            UserRepository users,
            CreditWalletRepository wallets,
            CreditTransactionRepository transactions,
            PasswordEncoder encoder,
            JwtService jwt,
            @Value("${app.credits.signup-bonus}") long signupBonus,
            @Value("${app.jwt.expiration-ms}") long expiry
    ) {
        this.users = users;
        this.wallets = wallets;
        this.transactions = transactions;
        this.encoder = encoder;
        this.jwt = jwt;
        this.signupBonus = signupBonus;
        this.expiry = expiry;
    }

    @Transactional
    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest req) {

        String email = req.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        // Gmail-only registration validation
        if (!GMAIL_PATTERN.matcher(email).matches()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only valid Gmail addresses ending in @gmail.com are allowed"
            );
        }

        // Prevent duplicate accounts
        if (users.existsByEmail(email)) {
            throw new IllegalArgumentException(
                    "An account with this email already exists"
            );
        }

        User user = users.save(
                new User(
                        email,
                        encoder.encode(req.password()),
                        req.displayName().trim()
                )
        );

        // Create signup credit wallet
        CreditWallet wallet = wallets.save(
                new CreditWallet(user, signupBonus)
        );

        // Add welcome bonus transaction
        if (signupBonus > 0) {
            transactions.save(
                    new CreditTransaction(
                            wallet,
                            signupBonus,
                            "CREDIT",
                            "Welcome bonus"
                    )
            );
        }

        return response(user);
    }

    @Transactional(readOnly = true)
    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest req) {

        User user = users.findByEmail(
                req.email().trim().toLowerCase(Locale.ROOT)
        ).orElseThrow(() ->
                new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Invalid email or password"
                )
        );

        if (!encoder.matches(
                req.password(),
                user.getPasswordHash()
        )) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid email or password"
            );
        }

        if (!"ACTIVE".equals(user.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Account is not active"
            );
        }

        return response(user);
    }

    private AuthDtos.AuthResponse response(User user) {

        String pictureUrl = user.getProfilePictureUrl() == null
                ? null
                : "/api/v1/users/me/profile-picture";

        return new AuthDtos.AuthResponse(
                jwt.generate(user.getEmail()),
                "Bearer",
                expiry / 1000,
                new AuthDtos.UserResponse(
                        user.getId(),
                        user.getEmail(),
                        user.getDisplayName(),
                        user.getRole(),
                        user.getCreatedAt(),
                        pictureUrl
                )
        );
    }
}
