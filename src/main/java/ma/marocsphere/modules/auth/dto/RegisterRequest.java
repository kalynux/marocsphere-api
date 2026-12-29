package ma.marocsphere.modules.auth.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ma.marocsphere.core.auth.Role;
import ma.marocsphere.modules.artisans.models.Craft;

/**
 * {@code POST /api/auth/register}. Only CLIENT, ARTISAN and GUIDE can sign up (legacy rule,
 * kept). {@code artisan} is required for an ARTISAN; {@code guide} is optional.
 */
public record RegisterRequest(
		@NotBlank(message = "Email is required") @Email(message = "Email is not valid")
		@Size(max = 254, message = "Email is too long") String email,
		@NotBlank(message = "Password is required")
		@Size(min = 8, max = 72, message = "Password must be 8 to 72 characters") String password,
		@NotBlank(message = "First name is required") @Size(max = 80, message = "First name is too long") String firstName,
		@NotBlank(message = "Last name is required") @Size(max = 80, message = "Last name is too long") String lastName,
		@Size(max = 30, message = "Phone is too long") String phone,
		@Size(max = 80, message = "Nationality is too long") String nationality,
		@Pattern(regexp = LANGUAGE, message = "Language must be a tag like fr, en or ar") String preferredLanguage,
		@NotNull(message = "Role is required") Role role,
		@Valid ArtisanDetails artisan,
		@Valid GuideDetails guide) {

	public static final String LANGUAGE = "^[a-z]{2}(-[A-Z]{2})?$";

	/**
	 * D-37: give the id of a cooperative found by search, or type its name (created if new), or
	 * neither for an independent artisan. Not both.
	 */
	public record ArtisanDetails(
			@NotNull(message = "Craft is required") Craft craftCategory,
			@Size(max = 80, message = "City is too long") String city,
			String cooperativeId,
			@Size(max = 120, message = "Cooperative name is too long") String cooperativeName,
			Boolean exportEligible) {

		/** Absent means no (a boxed type: Jackson 3 refuses a missing primitive). */
		public boolean exportsAbroad() {
			return Boolean.TRUE.equals(exportEligible);
		}
	}

	public record GuideDetails(
			@Size(max = 80, message = "City is too long") String city,
			@Size(max = 10, message = "At most 10 languages")
			List<@Pattern(regexp = LANGUAGE, message = "Language must be a tag like fr, en or ar") String> languages) {
	}
}
