package ma.marocsphere.modules.favorites.dto;

import java.time.Instant;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import ma.marocsphere.modules.favorites.models.FavoriteType;

/** What the favorites endpoints read and answer (3.6). */
public final class FavoriteDtos {

	private FavoriteDtos() {
	}

	public record AddRequest(
			@NotNull(message = "itemType is required (PRODUCT, EXPERIENCE, ARTISAN or GUIDE)") FavoriteType itemType,
			@NotBlank(message = "itemId is required") String itemId) {
	}

	/**
	 * A favorite and the item's card as the marketplace shows it: a product or experience card,
	 * or a public artisan or guide profile. {@code available} false (and {@code item} null) once
	 * the item left the marketplace.
	 */
	public record FavoriteView(String id, FavoriteType itemType, String itemId, boolean available, Object item,
			Instant createdAt) {
	}

	public record Ids(FavoriteType itemType, List<String> itemIds) {
	}
}
