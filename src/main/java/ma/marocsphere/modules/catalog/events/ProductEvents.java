package ma.marocsphere.modules.catalog.events;

import ma.marocsphere.modules.catalog.models.Product;

/** What happened to a product, for the modules that care (notifications). */
public final class ProductEvents {

	private ProductEvents() {
	}

	/** Staff hid it, changed the reason, or show it again ({@code product.isHidden()}), P1.9. */
	public record Moderated(Product product) {
	}
}
