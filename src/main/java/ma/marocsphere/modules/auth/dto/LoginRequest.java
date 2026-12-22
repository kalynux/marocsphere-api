package ma.marocsphere.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code POST /api/auth/login}. No format rules beyond "present": a wrong value is just a failed login. */
public record LoginRequest(
		@NotBlank(message = "Email is required") @Size(max = 254, message = "Email is too long") String email,
		@NotBlank(message = "Password is required") @Size(max = 200, message = "Password is too long") String password) {
}
