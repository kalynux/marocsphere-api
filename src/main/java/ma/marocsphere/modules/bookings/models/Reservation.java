package ma.marocsphere.modules.bookings.models;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.common.Address;
import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * A booking of a workshop, an experience or a private tour (ADR-002 D-3), collection
 * {@code reservations}. {@code startAt} / {@code endAt} are instants; {@code timezone} is where
 * they are shown. {@code snapshot} keeps what was booked as it was then: a later price or title
 * change never rewrites a booking. Amounts in minor units of {@code currency}.
 *
 * <p>{@code clientUserId} and {@code providerUserId} copy the accounts behind the profiles, so a
 * list can show names without a lookup per booking.
 */
@Document(Collections.RESERVATIONS)
public class Reservation {

	/** {@code PERSON} for workshops and experiences, {@code HOUR} for private tours. */
	public enum PriceUnit {
		PERSON,
		HOUR
	}

	/** What was booked, frozen at booking time. */
	public record Snapshot(String title, long unitPrice, PriceUnit unit, Integer durationMinutes, String meetingPoint,
			Address meetingAddress, String city) {
	}

	/** One move of {@code status}. {@code byRole} is the actor's role, or {@code SYSTEM} for a job. */
	public record StatusChange(ReservationStatus from, ReservationStatus to, Instant at,
			@Field(targetType = FieldType.OBJECT_ID) String byUserId, String byRole, String reason) {
	}

	@Id
	private String id;

	@Version
	private Long version;

	/** {@code MS-B-XXXXXX}: what the client and the provider read out on the phone. Unique. */
	private String reference;

	private OfferingType offeringType;

	@Field(targetType = FieldType.OBJECT_ID)
	private String offeringId;

	private ProviderType providerType;

	@Field(targetType = FieldType.OBJECT_ID)
	private String providerId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String providerUserId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String clientId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String clientUserId;

	private Instant startAt;

	private Instant endAt;

	private String timezone;

	private int participants;

	/** Private tours only. */
	private Integer hours;

	private Snapshot snapshot;

	private long amount;

	private String currency;

	/** The platform's share at booking time (D-31): a later change of the variable never applies. */
	@Field(targetType = FieldType.DECIMAL128)
	private BigDecimal commissionPercent;

	private ReservationStatus status = ReservationStatus.PENDING_PAYMENT;

	private List<StatusChange> statusHistory = new ArrayList<>();

	@Field(targetType = FieldType.OBJECT_ID)
	private String paymentId;

	/** Not paid by then: expired, its seats free again. */
	private Instant paymentDueBy;

	/** Not accepted by then: expired, the hold released. */
	private Instant confirmBy;

	/** The card hold ends then. */
	private Instant captureBefore;

	private String clientMessage;

	private String rejectionReason;

	private String cancellationReason;

	/** Who cancelled: {@code CLIENT}, {@code ARTISAN}, {@code GUIDE} or {@code ADMIN}. */
	private String cancelledBy;

	/** What went back to the client when a charged booking was cancelled. */
	private Long refundAmount;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	protected Reservation() {
	}

	public Reservation(String id, String reference, OfferingType offeringType, String offeringId,
			ProviderType providerType, String providerId, String providerUserId, String clientId, String clientUserId) {
		this.id = id;
		this.reference = reference;
		this.offeringType = offeringType;
		this.offeringId = offeringId;
		this.providerType = providerType;
		this.providerId = providerId;
		this.providerUserId = providerUserId;
		this.clientId = clientId;
		this.clientUserId = clientUserId;
	}

	public String getId() {
		return id;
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

	public OfferingType getOfferingType() {
		return offeringType;
	}

	public String getOfferingId() {
		return offeringId;
	}

	public ProviderType getProviderType() {
		return providerType;
	}

	public String getProviderId() {
		return providerId;
	}

	public String getProviderUserId() {
		return providerUserId;
	}

	public String getClientId() {
		return clientId;
	}

	public String getClientUserId() {
		return clientUserId;
	}

	public Instant getStartAt() {
		return startAt;
	}

	public void setStartAt(Instant startAt) {
		this.startAt = startAt;
	}

	public Instant getEndAt() {
		return endAt;
	}

	public void setEndAt(Instant endAt) {
		this.endAt = endAt;
	}

	public String getTimezone() {
		return timezone;
	}

	public void setTimezone(String timezone) {
		this.timezone = timezone;
	}

	public int getParticipants() {
		return participants;
	}

	public void setParticipants(int participants) {
		this.participants = participants;
	}

	public Integer getHours() {
		return hours;
	}

	public void setHours(Integer hours) {
		this.hours = hours;
	}

	public Snapshot getSnapshot() {
		return snapshot;
	}

	public void setSnapshot(Snapshot snapshot) {
		this.snapshot = snapshot;
	}

	public long getAmount() {
		return amount;
	}

	public void setAmount(long amount) {
		this.amount = amount;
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

	public ReservationStatus getStatus() {
		return status;
	}

	public void setStatus(ReservationStatus status) {
		this.status = status;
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

	public Instant getConfirmBy() {
		return confirmBy;
	}

	public void setConfirmBy(Instant confirmBy) {
		this.confirmBy = confirmBy;
	}

	public Instant getCaptureBefore() {
		return captureBefore;
	}

	public void setCaptureBefore(Instant captureBefore) {
		this.captureBefore = captureBefore;
	}

	public String getClientMessage() {
		return clientMessage;
	}

	public void setClientMessage(String clientMessage) {
		this.clientMessage = clientMessage;
	}

	public String getRejectionReason() {
		return rejectionReason;
	}

	public void setRejectionReason(String rejectionReason) {
		this.rejectionReason = rejectionReason;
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

	public Long getRefundAmount() {
		return refundAmount;
	}

	public void setRefundAmount(Long refundAmount) {
		this.refundAmount = refundAmount;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
