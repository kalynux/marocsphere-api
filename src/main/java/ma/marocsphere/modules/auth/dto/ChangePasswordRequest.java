package ma.marocsphere.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code PUT /api/account/password}. */
public record ChangePasswordRequest(
		@NotBlank(message = "Current password is required") @Size(max = 200, message = "Current password is too long") String currentPassword,
		@NotBlank(message = "New password is required")
		@Size(min = 8, max = 72, message = "Password must be 8 to 72 characters") String newPassword) {
}
