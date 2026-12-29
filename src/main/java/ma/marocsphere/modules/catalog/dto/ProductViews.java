package ma.marocsphere.modules.catalog.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import ma.marocsphere.core.common.Address;
import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.core.images.ImageView;
import ma.marocsphere.modules.catalog.models.ProductCategory;
import ma.marocsphere.modules.catalog.models.SaleOption;
import ma.marocsphere.modules.catalog.models.WorkshopOption;
import ma.marocsphere.modules.catalog.sustainability.Sustainability;
import ma.marocsphere.modules.catalog.sustainability.Sustainability.Badge;
import ma.marocsphere.modules.catalog.sustainability.SustainabilitySummary;

/** What the catalog endpoints answer. Built by {@code ProductViewer}. */
public final class ProductViews {

	private ProductViews() {
	}

	/**
	 * The artisan's own product, drafts included. {@code publishProblems} is empty when it can be
	 * published; {@code hiddenAt} and {@code hiddenReason} are set while MarocSphere hides it (D-80).
	 */
	public record OwnProduct(
			String id,
			String name,
			String description,
			ProductCategory category,
			List<String> materials,
			String manufacturingProcess,
			PublicationStatus status,
			Instant publishedAt,
			SaleOption sale,
			WorkshopOption workshop,
			List<ImageView> images,
			String coverUrl,
			ImageView.Sizes coverSizes,
			Sustainability sustainability,
			List<String> publishProblems,
			Instant hiddenAt,
			String hiddenReason,
			Instant createdAt,
			Instant updatedAt) {
	}

	/** A row of the staff list (P1.9). {@code hiddenBy}: the staff member's account. */
	public record StaffProductRow(
			String id,
			String name,
			ProductCategory category,
			PublicationStatus status,
			Instant publishedAt,
			boolean onMarketplace,
			boolean artisanEnabled,
			Instant hiddenAt,
			String hiddenReason,
			String hiddenBy,
			SaleOption sale,
			WorkshopOption workshop,
			String coverUrl,
			ImageView.Sizes coverSizes,
			ArtisanRef artisan,
			Instant createdAt,
			Instant updatedAt) {
	}

	/** Everything staff see of a product, deleted ones too (P1.9). */
	public record StaffProduct(
			String id,
			String name,
			String description,
			ProductCategory category,
			List<String> materials,
			String manufacturingProcess,
			PublicationStatus status,
			Instant publishedAt,
			boolean onMarketplace,
			boolean artisanEnabled,
			Instant hiddenAt,
			String hiddenReason,
			String hiddenBy,
			SaleOption sale,
			WorkshopOption workshop,
			List<ImageView> images,
			String coverUrl,
			ImageView.Sizes coverSizes,
			Sustainability sustainability,
			List<String> publishProblems,
			ArtisanRef artisan,
			Instant createdAt,
			Instant updatedAt,
			Instant deletedAt) {
	}

	public record ArtisanRef(String id, String firstName, String lastName, String city, String cooperativeName) {
	}

	/** The artisan as the marketplace shows them on a product, with their own rating: a product has none (D-56, D-88). */
	public record RatedArtisanRef(String id, String firstName, String lastName, String city, String cooperativeName,
			double ratingAverage, int ratingCount) {
	}

	public record PublicSale(long price, String currency, int stock, boolean inStock) {
	}

	/** The meeting place's city only: the full address is for the people who booked (3.5). */
	public record PublicWorkshop(long pricePerPerson, String currency, int durationMinutes, int maxParticipants,
			int minNoticeHours, String description, String city) {
	}

	/** A card in a marketplace list. */
	public record ProductCard(
			String id,
			String name,
			ProductCategory category,
			String coverUrl,
			ImageView.Sizes coverSizes,
			PublicSale sale,
			PublicWorkshop workshop,
			Badge sustainabilityBadge,
			RatedArtisanRef artisan,
			Instant publishedAt) {
	}

	/** A product's public page. */
	public record PublicProduct(
			String id,
			String name,
			String description,
			ProductCategory category,
			List<String> materials,
			String manufacturingProcess,
			PublicSale sale,
			PublicWorkshop workshop,
			List<ImageView> images,
			String coverUrl,
			ImageView.Sizes coverSizes,
			Sustainability sustainability,
			RatedArtisanRef artisan,
			Instant publishedAt) {
	}

	/** {@code GET /api/artisan/sustainability/dashboard}. */
	public record SustainabilityDashboard(
			int totalProducts,
			SustainabilitySummary summary,
			Map<Badge, Integer> badgeCounts) {
	}

	public static PublicWorkshop publicWorkshop(WorkshopOption w) {
		Address place = w.meetingAddress();
		return new PublicWorkshop(w.pricePerPerson(), w.currency(), w.durationMinutes(), w.maxParticipants(),
				w.minNoticeHours(), w.description(), place == null ? null : place.city());
	}
}
