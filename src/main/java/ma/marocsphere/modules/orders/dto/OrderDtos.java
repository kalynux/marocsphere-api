package ma.marocsphere.modules.orders.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import ma.marocsphere.core.common.Address;
import ma.marocsphere.modules.catalog.dto.ProductViews.ArtisanRef;
import ma.marocsphere.modules.orders.models.Order;
import ma.marocsphere.modules.orders.models.OrderPaymentStatus;
import ma.marocsphere.modules.orders.models.OrderStatus;
import ma.marocsphere.modules.payments.models.PaymentStatus;
import ma.marocsphere.modules.shipping.carriers.ShippingCarrier;
import ma.marocsphere.modules.shipping.models.ShipmentStatus;

/** Checkout, orders and shipments (3.13). Amounts in minor units of {@code currency} (MAD). */
public final class OrderDtos {

	private OrderDtos() {
	}

	// ── Requests ─────────────────────────────────────────────────────────────

	public record QuoteRequest(@NotBlank(message = "addressId is required") String addressId) {
	}

	public record CheckoutRequest(@NotBlank(message = "quoteId is required") String quoteId) {
	}

	/** {@code reason} is optional for the client; the artisan must say why. */
	public record CancelRequest(@Size(max = 500, message = "reason is at most 500 characters") String reason) {
	}

	/** {@code refundAmount} left out: everything left on the order. */
	public record AdminCancelRequest(
			@NotBlank(message = "reason is required") @Size(max = 500, message = "reason is at most 500 characters") String reason,
			@PositiveOrZero(message = "refundAmount cannot be negative") Long refundAmount) {
	}

	public record RefundRequest(@NotNull(message = "amount is required") @Positive(message = "amount must be positive") Long amount,
			@NotBlank(message = "reason is required") @Size(max = 500, message = "reason is at most 500 characters") String reason) {
	}

	/** Left out: the parcel as computed from the products (weights summed, boxes stacked). */
	public record ShipRequest(@Valid ParcelRequest parcel) {
	}

	public record ParcelRequest(
			@NotNull(message = "weightGrams is required") @Min(value = 1, message = "weightGrams is at least 1") @Max(value = 70_000, message = "weightGrams is at most 70000") Integer weightGrams,
			@NotNull(message = "lengthCm is required") @Min(value = 1, message = "lengthCm is at least 1") @Max(value = 300, message = "lengthCm is at most 300") Integer lengthCm,
			@NotNull(message = "widthCm is required") @Min(value = 1, message = "widthCm is at least 1") @Max(value = 300, message = "widthCm is at most 300") Integer widthCm,
			@NotNull(message = "heightCm is required") @Min(value = 1, message = "heightCm is at least 1") @Max(value = 300, message = "heightCm is at most 300") Integer heightCm) {
	}

	// ── Quote ────────────────────────────────────────────────────────────────

	/** Why an artisan's part cannot be sent to this address. */
	public enum QuoteProblem {
		/** The artisan has not set where the carrier collects parcels. */
		NO_PICKUP_ADDRESS,
		/** The address is abroad and the artisan does not ship abroad. */
		NO_EXPORT,
		/** The address is abroad and a product has no customs data yet: its items say which (D-97). */
		NO_CUSTOMS_DATA
	}

	/** {@code problem}: this product is why the group cannot be sent there ({@code NO_CUSTOMS_DATA}); null otherwise. */
	public record QuoteItem(String productId, String name, String imageUrl, long unitPrice, int quantity,
			long lineTotal, QuoteProblem problem) {
	}

	/**
	 * One artisan's part: one order and one parcel. {@code problem} set: it cannot be sent there,
	 * and the fee fields are null. {@code dutiesPaidByRecipient}: abroad, the client pays duties
	 * and taxes on delivery.
	 */
	public record QuoteGroup(ArtisanRef artisan, List<QuoteItem> items, long itemsSubtotal, Long shippingFee,
			String service, Integer estimatedDays, boolean international, boolean dutiesPaidByRecipient,
			QuoteProblem problem) {
	}

	/** {@code quoteId} is null when a group has a problem: nothing can be checked out as is. */
	public record QuoteView(String quoteId, Instant expiresAt, Address address, List<QuoteGroup> groups,
			long itemsTotal, Long shippingTotal, Long total, String currency, boolean shippable) {
	}

	// ── Checkout ─────────────────────────────────────────────────────────────

	/**
	 * What the client's browser pays with ({@code clientSecret} only while it waits to be paid);
	 * {@code provider} is {@code stripe} or {@code fake}, as on a booking's payment.
	 */
	public record PaymentRef(String paymentId, String provider, PaymentStatus status, String clientSecret) {
	}

	public record CheckoutView(String checkoutId, List<OrderView> orders, long total, String currency,
			Instant paymentDueBy, PaymentRef payment) {
	}

	// ── Orders ───────────────────────────────────────────────────────────────

	public record ItemView(String productId, String name, String imageUrl, long unitPrice, int quantity,
			long lineTotal) {
	}

	/**
	 * The client, for the artisan and staff. {@code id} is the client's profile id, as in a booking's
	 * {@code client.id}: the artisan sends it to {@code POST /api/artisan/conversations}.
	 */
	public record PersonRef(String id, String userId, String firstName, String lastName) {
	}

	public record TrackingView(String carrier, String service, String trackingNumber, ShipmentStatus status,
			List<ShippingCarrier.TrackingEvent> events, LocalDate pickupDate) {
	}

	/**
	 * One order. {@code client} is shown to the artisan and staff; {@code clientSecret} to the
	 * client while the order waits for payment; {@code commissionPercent} to the artisan and
	 * staff; {@code statusHistory} and {@code refunds} to staff.
	 */
	public record OrderView(String id, String reference, String checkoutId, ArtisanRef artisan, PersonRef client,
			List<ItemView> items, long itemsSubtotal, long shippingFee, long total, String currency,
			BigDecimal commissionPercent, Address shippingAddress, Order.Shipping shipping, OrderStatus status,
			OrderPaymentStatus paymentStatus, Instant paymentDueBy, Instant paidAt, Instant shipBy, Instant shippedAt,
			Instant deliveredAt, TrackingView tracking, long refundedAmount, String cancellationReason,
			String cancelledBy, String clientSecret, List<Order.StatusChange> statusHistory,
			List<Order.Refund> refunds, String paymentId, Instant createdAt, Instant updatedAt) {
	}

	// ── Shipments (staff) ────────────────────────────────────────────────────

	public record ShipmentView(String id, String orderId, String orderReference, String carrier, String service,
			String trackingNumber, ShipmentStatus status, List<ShippingCarrier.TrackingEvent> events,
			boolean international, ShippingCarrier.Parcel parcel, ShippingCarrier.Place from,
			ShippingCarrier.Place to, String pickupReference, LocalDate pickupDate, Instant lastPolledAt,
			Instant deliveredAt, Instant createdAt) {
	}
}
