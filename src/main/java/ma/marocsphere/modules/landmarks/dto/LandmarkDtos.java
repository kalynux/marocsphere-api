package ma.marocsphere.modules.landmarks.dto;

import java.time.Instant;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import ma.marocsphere.modules.landmarks.models.Landmark;
import ma.marocsphere.modules.landmarks.models.LandmarkCategory;
import ma.marocsphere.modules.landmarks.models.PriceCategory;

/** What the landmark endpoints read and answer (3.8, inventory #95–#101). */
public final class LandmarkDtos {

	private LandmarkDtos() {
	}

	/** Create and replace (admin form and each CSV row). {@code entryFee} in MAD minor units. */
	public record Request(
			@NotBlank(message = "name is required") @Size(max = 150, message = "name is at most 150 characters") String name,
			@Size(max = 4000, message = "description is at most 4000 characters") String description,
			@NotNull(message = "category is required") LandmarkCategory category,
			@NotBlank(message = "zone is required") @Size(max = 80, message = "zone is at most 80 characters") String zone,
			@NotNull(message = "latitude is required") @DecimalMin(value = "-90", message = "latitude is -90 to 90")
			@DecimalMax(value = "90", message = "latitude is -90 to 90") Double latitude,
			@NotNull(message = "longitude is required") @DecimalMin(value = "-180", message = "longitude is -180 to 180")
			@DecimalMax(value = "180", message = "longitude is -180 to 180") Double longitude,
			@PositiveOrZero(message = "entryFee cannot be negative")
			@Max(value = 10_000_000, message = "entryFee is at most 100000 MAD") Long entryFee,
			Boolean unesco,
			@Size(max = 120, message = "historicalPeriod is at most 120 characters") String historicalPeriod,
			@Size(max = 2000, message = "architecturalNotes is at most 2000 characters") String architecturalNotes,
			@Size(max = 2000, message = "intangibleHeritage is at most 2000 characters") String intangibleHeritage) {
	}

	public record LandmarkView(String id, String name, String description, LandmarkCategory category, String zone,
			double latitude, double longitude, long entryFee, String currency, PriceCategory priceCategory,
			boolean unesco, String historicalPeriod, String architecturalNotes, String intangibleHeritage,
			Instant createdAt, Instant updatedAt) {

		public static LandmarkView of(Landmark l) {
			return new LandmarkView(l.getId(), l.getName(), l.getDescription(), l.getCategory(), l.getZone(),
					l.getLatitude(), l.getLongitude(), l.getEntryFee(), l.getCurrency(), l.getPriceCategory(),
					l.isUnesco(), l.getHistoricalPeriod(), l.getArchitecturalNotes(), l.getIntangibleHeritage(),
					l.getCreatedAt(), l.getUpdatedAt());
		}
	}

	/** A marker on the map: enough to draw it and list it; the rest comes from {@code GET /{id}}. */
	public record Pin(String id, String name, LandmarkCategory category, String zone, double latitude,
			double longitude, PriceCategory priceCategory, boolean unesco) {

		public static Pin of(Landmark l) {
			return new Pin(l.getId(), l.getName(), l.getCategory(), l.getZone(), l.getLatitude(), l.getLongitude(),
					l.getPriceCategory(), l.isUnesco());
		}
	}

	/** A zone of the filter, as first spelled, with its number of landmarks. */
	public record ZoneCount(String zone, long count) {
	}

	/** {@code unchanged}: rows identical to the landmark already there. */
	public record ImportResult(int rows, int created, int updated, int unchanged) {
	}
}
