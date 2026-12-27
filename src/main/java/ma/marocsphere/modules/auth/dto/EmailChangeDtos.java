package ma.marocsphere.modules.auth.dto;

import java.time.Instant;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The bodies of the change of an address (launch plan P1.5). */
public final class EmailChangeDtos {

	private EmailChangeDtos() {
	}

	/** {@code POST /api/account/email}. */
	public record Ask(
			@NotBlank(message = "Email is required") @Email(message = "Email is not valid")
			@Size(max = 254, message = "Email is too long") String newEmail,
			@NotBlank(message = "Current password is required")
			@Size(max = 200, message = "Current password is too long") String currentPassword) {
	}

	/** {@code POST /api/account/email/confirm}. */
	public record Confirm(
			@NotBlank(message = "Token is required") @Size(max = 200, message = "Token is too long") String token) {
	}

	/** The change that waits for its link; every field is null when none does. */
	public record Waiting(String newEmail, Instant askedAt, Instant expiresAt) {

		public static final Waiting NONE = new Waiting(null, null, null);
	}
}
