package ma.marocsphere.modules.orders.models;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.common.Address;
import ma.marocsphere.core.common.CustomsData;
import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * One artisan's part of a checkout (3.13, ADR-002 D-4, D-22): what was bought at what price,
 * where it goes, and where it stands. Amounts in minor units of {@code currency} (MAD). The items
 * and the address are copies made at checkout: a later change to the product or the client's
 * address book changes nothing here.
 *
 * <p>{@code checkoutId} groups the orders paid together: the payment's {@code purposeId}.
 */
@Document(Collections.ORDERS)
public class Order {

	/**
	 * A product as bought. Its weight and box size are kept so the parcel can be booked as
	 * priced. {@code imageKey}: the stored file of its cover, when it had one. {@code customs}: what the
	 * commercial invoice says of it (D-97), when the product had it.
	 */
	public record Item(@Field(targetType = FieldType.OBJECT_ID) String productId, String name, long unitPrice,
			int quantity, String imageKey, int weightGrams, int lengthCm, int widthCm, int heightCm,
			CustomsData customs) {

		public long lineTotal() {
			return unitPrice * quantity;
		}
	}

	/**
	 * How it is sent, as quoted. {@code international}: the client pays duties and taxes on
	 * arrival (DAP).
	 */
	public record Shipping(String carrier, String service, int estimatedDays, boolean international) {
	}

	public record StatusChange(OrderStatus from, OrderStatus to, Instant at,
			@Field(targetType = FieldType.OBJECT_ID) String byUserId, String byRole, String reason) {
	}

	public record Refund(long amount, String reason, Instant at,
			@Field(targetType = FieldType.OBJECT_ID) String byUserId, boolean atProvider) {
	}

	@Id
	private String id;

	@Version
	private Long version;

	/** {@code MS-O-XXXXXX}: what the client, the artisan and support quote. */
	private String reference;

	@Field(targetType = FieldType.OBJECT_ID)
	private String checkoutId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String clientId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String clientUserId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String artisanId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String artisanUserId;

	private List<Item> items = new ArrayList<>();

	private long itemsSubtotal;

	private long shippingFee;

	private long total;

	private String currency;

	/** Taken on the items only (not on shipping), at the rate of the day of the checkout (D-31). */
	private BigDecimal commissionPercent;

	private Address shippingAddress;

	private Shipping shipping;

	private OrderStatus status = OrderStatus.AWAITING_PAYMENT;

	private OrderPaymentStatus paymentStatus = OrderPaymentStatus.PENDING;

	private List<StatusChange> statusHistory = new ArrayList<>();

	@Field(targetType = FieldType.OBJECT_ID)
	private String paymentId;

	private Instant paymentDueBy;

	private Instant paidAt;

	/** Paid: the artisan must ship by then, or the order is cancelled and refunded. */
	private Instant shipBy;

	private Instant shippedAt;

	private Instant deliveredAt;

	@Field(targetType = FieldType.OBJECT_ID)
	private String shipmentId;

	private String trackingNumber;

	private long refundedAmount;

	private List<Refund> refunds = new ArrayList<>();

	private String cancellationReason;

	/** {@code CLIENT}, {@code ARTISAN}, a staff role, or {@code SYSTEM} (a job). */
	private String cancelledBy;

	/** The client closed their account: the address's name, phone and street were removed. */
	private boolean addressRemoved;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	public Order() {
	}

	/** What is left to refund. */
	public long refundable() {
		return paymentStatus == OrderPaymentStatus.PAID || paymentStatus == OrderPaymentStatus.PARTIALLY_REFUNDED
				? Math.max(0, total - refundedAmount) : 0;
	}

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public Long getVersion() {
		return version;
	}

	public String getReference() {
		return reference;
	}

	public void setReference(String reference) {
		this.reference = reference;
	}

	public String getCheckoutId() {
		return checkoutId;
	}

	public void setCheckoutId(String checkoutId) {
		this.checkoutId = checkoutId;
	}

	public String getClientId() {
		return clientId;
	}

	public void setClientId(String clientId) {
		this.clientId = clientId;
	}

	public String getClientUserId() {
		return clientUserId;
	}

	public void setClientUserId(String clientUserId) {
		this.clientUserId = clientUserId;
	}

	public String getArtisanId() {
		return artisanId;
	}

	public void setArtisanId(String artisanId) {
		this.artisanId = artisanId;
	}

	public String getArtisanUserId() {
		return artisanUserId;
	}

	public void setArtisanUserId(String artisanUserId) {
		this.artisanUserId = artisanUserId;
	}

	public List<Item> getItems() {
		return items;
	}

	public void setItems(List<Item> items) {
		this.items = items;
	}

	public long getItemsSubtotal() {
		return itemsSubtotal;
	}

	public void setItemsSubtotal(long itemsSubtotal) {
		this.itemsSubtotal = itemsSubtotal;
	}

	public long getShippingFee() {
		return shippingFee;
	}

	public void setShippingFee(long shippingFee) {
		this.shippingFee = shippingFee;
	}

	public long getTotal() {
		return total;
	}

	public void setTotal(long total) {
		this.total = total;
	}

	public String getCurrency() {
		return currency;
	}

	public void setCurrency(String currency) {
		this.currency = currency;
	}

	public BigDecimal getCommissionPercent() {
		return commissionPercent;
	}

	public void setCommissionPercent(BigDecimal commissionPercent) {
		this.commissionPercent = commissionPercent;
	}

	public Address getShippingAddress() {
		return shippingAddress;
	}

	public void setShippingAddress(Address shippingAddress) {
		this.shippingAddress = shippingAddress;
	}

	public Shipping getShipping() {
		return shipping;
	}

	public void setShipping(Shipping shipping) {
		this.shipping = shipping;
	}

	public OrderStatus getStatus() {
		return status;
	}

	public void setStatus(OrderStatus status) {
		this.status = status;
	}

	public OrderPaymentStatus getPaymentStatus() {
		return paymentStatus;
	}

	public void setPaymentStatus(OrderPaymentStatus paymentStatus) {
		this.paymentStatus = paymentStatus;
	}

	public List<StatusChange> getStatusHistory() {
		return statusHistory;
	}

	public void setStatusHistory(List<StatusChange> statusHistory) {
		this.statusHistory = statusHistory;
	}

	public String getPaymentId() {
		return paymentId;
	}

	public void setPaymentId(String paymentId) {
		this.paymentId = paymentId;
	}

	public Instant getPaymentDueBy() {
		return paymentDueBy;
	}

	public void setPaymentDueBy(Instant paymentDueBy) {
		this.paymentDueBy = paymentDueBy;
	}

	public Instant getPaidAt() {
		return paidAt;
	}

	public void setPaidAt(Instant paidAt) {
		this.paidAt = paidAt;
	}

	public Instant getShipBy() {
		return shipBy;
	}

	public void setShipBy(Instant shipBy) {
		this.shipBy = shipBy;
	}

	public Instant getShippedAt() {
		return shippedAt;
	}

	public void setShippedAt(Instant shippedAt) {
		this.shippedAt = shippedAt;
	}

	public Instant getDeliveredAt() {
		return deliveredAt;
	}

	public void setDeliveredAt(Instant deliveredAt) {
		this.deliveredAt = deliveredAt;
	}

	public String getShipmentId() {
		return shipmentId;
	}

	public void setShipmentId(String shipmentId) {
		this.shipmentId = shipmentId;
	}

	public String getTrackingNumber() {
		return trackingNumber;
	}

	public void setTrackingNumber(String trackingNumber) {
		this.trackingNumber = trackingNumber;
	}

	public long getRefundedAmount() {
		return refundedAmount;
	}

	public void setRefundedAmount(long refundedAmount) {
		this.refundedAmount = refundedAmount;
	}

	public List<Refund> getRefunds() {
		return refunds;
	}

	public void setRefunds(List<Refund> refunds) {
		this.refunds = refunds;
	}

	public String getCancellationReason() {
		return cancellationReason;
	}

	public void setCancellationReason(String cancellationReason) {
		this.cancellationReason = cancellationReason;
	}

	public String getCancelledBy() {
		return cancelledBy;
	}

	public void setCancelledBy(String cancelledBy) {
		this.cancelledBy = cancelledBy;
	}

	public boolean isAddressRemoved() {
		return addressRemoved;
	}

	public void setAddressRemoved(boolean addressRemoved) {
		this.addressRemoved = addressRemoved;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
