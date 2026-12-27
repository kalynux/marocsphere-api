package ma.marocsphere.modules.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The bodies of the forgotten password (launch plan P1.3). */
public final class PasswordResetDtos {

	private PasswordResetDtos() {
	}

	/** {@code POST /api/auth/password-reset}. */
	public record Ask(
			@NotBlank(message = "Email is required") @Email(message = "Email is not valid")
			@Size(max = 254, message = "Email is too long") String email) {
	}

	/** {@code POST /api/auth/password-reset/confirm}. Staff need 12 characters: the service checks it. */
	public record Confirm(
			@NotBlank(message = "Token is required") @Size(max = 200, message = "Token is too long") String token,
			@NotBlank(message = "New password is required")
			@Size(min = 8, max = 72, message = "Password must be 8 to 72 characters") String newPassword) {
	}
}
