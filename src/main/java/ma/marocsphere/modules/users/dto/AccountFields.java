package ma.marocsphere.modules.users.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * The identity every account has, as it is edited: by the user ({@code PUT /api/account/me}) or by
 * an admin (the {@code account} part of the admin {@code PUT}s). Email and password are changed
 * elsewhere. A PUT replaces all of them: an absent optional field is cleared.
 */
public record AccountFields(
		@NotBlank(message = "First name is required") @Size(max = 80, message = "First name is too long") String firstName,
		@NotBlank(message = "Last name is required") @Size(max = 80, message = "Last name is too long") String lastName,
		@Size(max = 30, message = "Phone is too long") String phone,
		@Size(max = 80, message = "Nationality is too long") String nationality,
		@Pattern(regexp = LANGUAGE, message = "Language must be a tag like fr, en or ar") String preferredLanguage) {

	public static final String LANGUAGE = "^[a-z]{2}(-[A-Z]{2})?$";
}
