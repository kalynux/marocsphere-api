package ma.marocsphere.modules.catalog.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ma.marocsphere.core.common.AddressRequest;
import ma.marocsphere.modules.catalog.models.ProductCategory;

/**
 * {@code POST} and {@code PUT /api/artisan/products[/{id}]}. A {@code PUT} replaces the whole
 * product (images and sustainability excepted: they have their own routes). An option sent with
 * {@code enabled: true} must be complete; a disabled one may be half filled in.
 */
public record ProductRequest(
		@NotBlank(message = "Name is required") @Size(max = 120, message = "Name is at most 120 characters") String name,
		@Size(max = 5000, message = "Description is at most 5000 characters") String description,
		@NotNull(message = "Category is required") ProductCategory category,
		@Size(max = 10, message = "At most 10 materials")
		List<@NotBlank(message = "A material cannot be empty") @Size(max = 60, message = "A material is at most 60 characters") String> materials,
		@Size(max = 2000, message = "Manufacturing process is at most 2000 characters") String manufacturingProcess,
		@Valid Sale sale,
		@Valid Workshop workshop) {

	public record Sale(
			@NotNull(message = "enabled is required") Boolean enabled,
			@Min(value = 100, message = "Price is at least 100 (1.00 MAD)")
			@Max(value = 100_000_000, message = "Price is too high") Long price,
			@Min(value = 0, message = "Stock cannot be negative") @Max(value = 100_000, message = "Stock is at most 100000") Integer stock,
			@Min(value = 1, message = "Weight is at least 1 g") @Max(value = 70_000, message = "Weight is at most 70 kg") Integer weightGrams,
			@Min(value = 1, message = "Length is 1 to 300 cm") @Max(value = 300, message = "Length is 1 to 300 cm") Integer lengthCm,
			@Min(value = 1, message = "Width is 1 to 300 cm") @Max(value = 300, message = "Width is 1 to 300 cm") Integer widthCm,
			@Min(value = 1, message = "Height is 1 to 300 cm") @Max(value = 300, message = "Height is 1 to 300 cm") Integer heightCm,
			@Valid Customs customs) {
	}

	/**
	 * What customs ask of a product sent abroad (D-97): may be half filled in, publishing says what is
	 * missing. Empty texts count as not filled in. Dots and spaces in the code are removed.
	 */
	public record Customs(
			@Size(max = 20, message = "The HS code is 6 to 10 digits")
			@Pattern(regexp = "^\\s*$|^(?:[ .]*[0-9]){6,10}[ .]*$", message = "The HS code is 6 to 10 digits") String hsCode,
			@Size(max = 150, message = "The customs description is at most 150 characters")
			@Pattern(regexp = LATIN, message = "The customs description is written in English") String description,
			@Size(max = 60, message = "The main material is at most 60 characters")
			@Pattern(regexp = LATIN, message = "The main material is written in English") String material,
			@Pattern(regexp = "^$|^[A-Z]{2}$", message = "Country must be a 2-letter ISO code, like MA or FR") String countryOfOrigin) {

		/** Latin letters, digits and signs: a customs office abroad cannot read Arabic letters. */
		private static final String LATIN = "^[\\p{IsLatin}\\p{IsCommon}\\p{IsInherited}]*$";
	}

	public record Workshop(
			@NotNull(message = "enabled is required") Boolean enabled,
			@Min(value = 100, message = "Price per person is at least 100 (1.00 MAD)")
			@Max(value = 10_000_000, message = "Price per person is too high") Long pricePerPerson,
			@Min(value = 15, message = "Duration is 15 to 720 minutes") @Max(value = 720, message = "Duration is 15 to 720 minutes") Integer durationMinutes,
			@Min(value = 1, message = "maxParticipants is 1 to 50") @Max(value = 50, message = "maxParticipants is 1 to 50") Integer maxParticipants,
			@Min(value = 0, message = "minNoticeHours is 0 to 168") @Max(value = 168, message = "minNoticeHours is 0 to 168") Integer minNoticeHours,
			@Size(max = 2000, message = "Description is at most 2000 characters") String description,
			@Valid AddressRequest meetingAddress) {
	}
}
