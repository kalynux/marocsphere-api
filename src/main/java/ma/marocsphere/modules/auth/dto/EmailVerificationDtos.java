package ma.marocsphere.modules.auth.dto;

import java.time.Instant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The bodies of the confirmation of an address (launch plan P1.4). */
public final class EmailVerificationDtos {

	private EmailVerificationDtos() {
	}

	/** {@code POST /api/auth/email-verification/confirm}. */
	public record Confirm(
			@NotBlank(message = "Token is required") @Size(max = 200, message = "Token is too long") String token) {
	}

	/** @param emailVerifiedAt null: a new link was written; else the address is confirmed and no mail leaves */
	public record State(Instant emailVerifiedAt) {
	}
}
