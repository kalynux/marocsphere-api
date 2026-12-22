package ma.marocsphere.modules.payments.models;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * One payment of a client (ADR-002 D-7): for a booking now, for an order from 3.12. Amounts are
 * in minor units of {@code currency} (MAD, ADR-001 D-4).
 *
 * <p>{@code providerIntentId} is the provider's own id ({@code fake_pi_…} for the fake, a Stripe
 * PaymentIntent id later), unique. {@code clientSecret} is what the client's browser needs to pay;
 * the views show it only to that client, and only while the payment waits. It stays stored, so a
 * second "pay" is answered "not payable" rather than "not found".
 */
@Document(Collections.PAYMENTS)
public class Payment {

	/** What the payment is for. {@code ORDER} arrives with 3.12. */
	public enum Purpose {
		BOOKING
	}

	/** One refund; {@code id} is the provider's. */
	public record Refund(String id, long amount, String reason, Instant at) {
	}

	@Id
	private String id;

	@Version
	private Long version;

	private Purpose purpose;

	/** The reservation (or, from 3.12, the order) this pays for. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String purposeId;

	/** The client profile that pays. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String clientId;

	/** {@code fake} until Stripe (3.12). */
	private String provider;

	private String providerIntentId;

	private String clientSecret;

	private long amount;

	private String currency;

	/** Always {@code MANUAL} for bookings: the card is held until the provider accepts. */
	private String captureMethod = "MANUAL";

	private PaymentStatus status = PaymentStatus.REQUIRES_PAYMENT;

	/** The hold ends then: the booking must be confirmed (captured) before. */
	private Instant captureBefore;

	private long amountCaptured;

	private long amountRefunded;

	private List<Refund> refunds = new ArrayList<>();

	private String failureReason;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	protected Payment() {
	}

	public Payment(Purpose purpose, String purposeId, String clientId, String provider, long amount, String currency) {
		this.purpose = purpose;
		this.purposeId = purposeId;
		this.clientId = clientId;
		this.provider = provider;
		this.amount = amount;
		this.currency = currency;
	}

	/** Captured and not yet given back. */
	public long refundable() {
		return amountCaptured - amountRefunded;
	}

	public String getId() {
		return id;
	}

	public Long getVersion() {
		return version;
	}

	public Purpose getPurpose() {
		return purpose;
	}

	public String getPurposeId() {
		return purposeId;
	}

	public String getClientId() {
		return clientId;
	}

	public String getProvider() {
		return provider;
	}

	public String getProviderIntentId() {
		return providerIntentId;
	}

	public void setProviderIntentId(String providerIntentId) {
		this.providerIntentId = providerIntentId;
	}

	public String getClientSecret() {
		return clientSecret;
	}

	public void setClientSecret(String clientSecret) {
		this.clientSecret = clientSecret;
	}

	public long getAmount() {
		return amount;
	}

	public String getCurrency() {
		return currency;
	}

	public String getCaptureMethod() {
		return captureMethod;
	}

	public PaymentStatus getStatus() {
		return status;
	}

	public void setStatus(PaymentStatus status) {
		this.status = status;
	}

	public Instant getCaptureBefore() {
		return captureBefore;
	}

	public void setCaptureBefore(Instant captureBefore) {
		this.captureBefore = captureBefore;
	}

	public long getAmountCaptured() {
		return amountCaptured;
	}

	public void setAmountCaptured(long amountCaptured) {
		this.amountCaptured = amountCaptured;
	}

	public long getAmountRefunded() {
		return amountRefunded;
	}

	public void setAmountRefunded(long amountRefunded) {
		this.amountRefunded = amountRefunded;
	}

	public List<Refund> getRefunds() {
		return refunds;
	}

	public void setRefunds(List<Refund> refunds) {
		this.refunds = refunds;
	}

	public String getFailureReason() {
		return failureReason;
	}

	public void setFailureReason(String failureReason) {
		this.failureReason = failureReason;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
