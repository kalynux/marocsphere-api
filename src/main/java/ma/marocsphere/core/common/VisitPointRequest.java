package ma.marocsphere.core.common;

import java.time.Instant;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * {@code PUT /api/artisan/visit-point} and {@code /api/guide/visit-point}: replaces the whole point. The limits are a
 * box around the country: they catch swapped or mistyped coordinates, not a border.
 */
public record VisitPointRequest(
		@NotNull(message = "latitude is required") @DecimalMin(value = "20.5", message = "The point must be in Morocco")
		@DecimalMax(value = "36.1", message = "The point must be in Morocco") Double latitude,
		@NotNull(message = "longitude is required") @DecimalMin(value = "-17.3", message = "The point must be in Morocco")
		@DecimalMax(value = "-0.9", message = "The point must be in Morocco") Double longitude,
		@Size(max = 200, message = "directions is at most 200 characters") String directions,
		@Size(max = 120, message = "hours is at most 120 characters") String hours,
		@NotNull(message = "shown is required") Boolean shown) {

	/** {@code before}: the point it replaces, or null. The moment of the agreement is kept while it lasts. */
	public VisitPoint toPoint(VisitPoint before, Instant now) {
		Instant agreed = before != null && before.shownAt() != null ? before.shownAt() : now;
		return new VisitPoint(latitude, longitude, blankToNull(directions), blankToNull(hours), shown ? agreed : null);
	}

	private static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}
}
