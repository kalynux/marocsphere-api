package ma.marocsphere.modules.catalog.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import ma.marocsphere.core.common.Address;
import ma.marocsphere.core.common.PublicationStatus;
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

	public record Image(String id, String url, boolean cover) {
	}

	/** The artisan's own product, drafts included. {@code publishProblems} is empty when it can be published. */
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
			List<Image> images,
			String coverUrl,
			Sustainability sustainability,
			List<String> publishProblems,
			double ratingAverage,
			int ratingCount,
			Instant createdAt,
			Instant updatedAt) {
	}

	public record ArtisanRef(String id, String firstName, String lastName, String city, String cooperativeName) {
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
			PublicSale sale,
			PublicWorkshop workshop,
			Badge sustainabilityBadge,
			ArtisanRef artisan,
			double ratingAverage,
			int ratingCount,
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
			List<Image> images,
			String coverUrl,
			Sustainability sustainability,
			ArtisanRef artisan,
			double ratingAverage,
			int ratingCount,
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
