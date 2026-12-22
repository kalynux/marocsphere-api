package ma.marocsphere.core.common;

import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * A postal address (ADR-002 D-5): client delivery addresses ({@code id} + {@code isDefault} set)
 * and an artisan's pick-up address ({@code id} null). {@code countryCode} is ISO 3166-1 alpha-2.
 */
public record Address(
		// Named explicitly: Spring Data would otherwise map a nested `id` to `_id`.
		@Field(name = "id", targetType = FieldType.OBJECT_ID) String id,
		String fullName,
		String phone,
		String line1,
		String line2,
		String city,
		String postalCode,
		String countryCode,
		Boolean isDefault) {
}
