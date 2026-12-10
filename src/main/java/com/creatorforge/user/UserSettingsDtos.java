
package com.creatorforge.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class UserSettingsDtos {

    private UserSettingsDtos() {}

    public record UpdateProfileRequest(
            @NotBlank
            @Size(min = 2, max = 80)
            String displayName
    ) {}

    public record ChangePasswordRequest(
            @NotBlank
            String currentPassword,

            @NotBlank
            @Size(min = 8, max = 72)
            String newPassword
    ) {}

    public record MessageResponse(String message) {}
}
