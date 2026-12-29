package ma.marocsphere.modules.cart.dto;

import java.time.Instant;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.marocsphere.core.images.ImageView;
import ma.marocsphere.modules.catalog.dto.ProductViews.ArtisanRef;

/** What {@code /api/client/cart} takes and answers (3.11, ADR-002 D-4, D-66). */
public final class CartDtos {

	public static final int MAX_QUANTITY = 99;

	private CartDtos() {
	}

	/** {@code PUT /api/client/cart/items/{productId}}: the quantity wanted, not an increment. */
	public record SetQuantity(
			@NotNull(message = "quantity is required")
			@Min(value = 1, message = "quantity is at least 1: remove the item instead")
			@Max(value = MAX_QUANTITY, message = "quantity is at most " + MAX_QUANTITY) Integer quantity) {
	}

	/** {@code POST /api/client/cart/merge}: the cart a visitor filled before signing in. */
	public record MergeRequest(
			@NotNull(message = "items is required")
			@Size(max = 50, message = "At most 50 items") List<@Valid @NotNull(message = "An item is required") MergeItem> items) {
	}

	public record MergeItem(
			@NotBlank(message = "productId is required") String productId,
			@NotNull(message = "quantity is required")
			@Min(value = 1, message = "quantity is at least 1")
			@Max(value = MAX_QUANTITY, message = "quantity is at most " + MAX_QUANTITY) Integer quantity) {
	}

	/**
	 * Whether a line can be bought as it is. {@code UNAVAILABLE}: off the marketplace or no longer
	 * sold online. {@code OUT_OF_STOCK}: none left. {@code NOT_ENOUGH_STOCK}: fewer than asked.
	 */
	public enum LineStatus {
		AVAILABLE, NOT_ENOUGH_STOCK, OUT_OF_STOCK, UNAVAILABLE
	}

	/**
	 * One product. {@code unitPrice} is today's price, {@code null} when unavailable;
	 * {@code lineTotal} only when {@code AVAILABLE}. {@code stock}: how many can be bought now.
	 */
	public record Line(String productId, String name, String coverUrl, ImageView.Sizes coverSizes, Long unitPrice, String currency, int quantity,
			Long lineTotal, Integer stock, LineStatus status, Instant addedAt) {
	}

	/** One artisan's products: at checkout, one order and one parcel (D-22). */
	public record Group(ArtisanRef artisan, List<Line> lines, long subtotal) {
	}

	/**
	 * The cart. Amounts are in centimes of {@code currency} and count only the {@code AVAILABLE}
	 * lines. {@code shippingFee} is {@code null}: it is quoted per artisan at checkout (3.13).
	 * {@code readyForCheckout}: there is at least one line and every line is {@code AVAILABLE}.
	 */
	public record CartView(List<Group> groups, int lineCount, int itemCount, long itemsSubtotal, String currency,
			Long shippingFee, boolean readyForCheckout, Instant updatedAt) {
	}

	/**
	 * Why a merged item was not added as sent. {@code QUANTITY_REDUCED}: added, but only
	 * {@code quantity} (the stock, or {@value #MAX_QUANTITY}). The others were not added.
	 */
	public enum AdjustmentReason {
		PRODUCT_UNAVAILABLE, OUT_OF_STOCK, LINE_LIMIT_REACHED, QUANTITY_REDUCED
	}

	public record Adjustment(String productId, AdjustmentReason reason, Integer quantity) {
	}

	public record MergeResult(CartView cart, List<Adjustment> adjustments) {
	}
}
