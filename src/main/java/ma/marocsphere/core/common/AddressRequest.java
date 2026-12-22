package ma.marocsphere.core.common;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** An address as a client or an artisan types it (ADR-002 D-5). The server adds the id. */
public record AddressRequest(
		@NotBlank(message = "Full name is required") @Size(max = 100, message = "Full name is too long") String fullName,
		@NotBlank(message = "Phone is required") @Size(max = 30, message = "Phone is too long") String phone,
		@NotBlank(message = "Address line 1 is required") @Size(max = 200, message = "Address line 1 is too long") String line1,
		@Size(max = 200, message = "Address line 2 is too long") String line2,
		@NotBlank(message = "City is required") @Size(max = 100, message = "City is too long") String city,
		@Size(max = 20, message = "Postal code is too long") String postalCode,
		@NotBlank(message = "Country is required")
		@Pattern(regexp = "^[A-Z]{2}$", message = "Country must be a 2-letter ISO code, like MA or FR") String countryCode,
		Boolean isDefault) {

	public Address toAddress(String id, Boolean isDefault) {
		return new Address(id, fullName.trim(), phone.trim(), line1.trim(), blankToNull(line2), city.trim(),
				blankToNull(postalCode), countryCode, isDefault);
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}
}
