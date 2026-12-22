package ma.marocsphere.modules.users.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * The {@code account} part of an admin "create" ({@code POST /api/admin/clients}, …). The admin
 * chooses the first password and passes it on (D-51); the user changes it with
 * {@code PUT /api/account/password}. A DMC account takes no password: it cannot sign in (D-36).
 */
public record NewAccountFields(
		@NotBlank(message = "Email is required") @Email(message = "Email is not valid")
		@Size(max = 254, message = "Email is too long") String email,
		@Size(min = 8, max = 72, message = "Password must be 8 to 72 characters") String password,
		@NotBlank(message = "First name is required") @Size(max = 80, message = "First name is too long") String firstName,
		@NotBlank(message = "Last name is required") @Size(max = 80, message = "Last name is too long") String lastName,
		@Size(max = 30, message = "Phone is too long") String phone,
		@Size(max = 80, message = "Nationality is too long") String nationality,
		@Pattern(regexp = AccountFields.LANGUAGE, message = "Language must be a tag like fr, en or ar") String preferredLanguage) {

	public AccountFields identity() {
		return new AccountFields(firstName, lastName, phone, nationality, preferredLanguage);
	}
}
