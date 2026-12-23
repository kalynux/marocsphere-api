package ma.marocsphere.modules.payouts.models;

import java.math.BigDecimal;
import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.modules.bookings.models.ProviderType;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * What MarocSphere owes an artisan or a guide for one charged booking (ADR-002 D-8, 3.12, D-67),
 * collection {@code earnings}. Amounts in the smallest unit (centimes), like payments.
 *
 * <p>{@code gross}: what the client paid and kept paid (charged minus refunded). {@code commission}:
 * MarocSphere's share, at the booking's {@code commissionPercent}, rounded half up. {@code net}:
 * what the provider gets. An {@code ADJUSTMENT} is negative: a refund made after its booking's
 * earning was paid out (or taken by a payout), deducted from the next payout.
 *
 * <p>{@code refunded}: how much of the payment's refunds this earning (with its adjustments)
 * already accounts for, so a refund event seen twice changes nothing.
 */
@Document(Collections.EARNINGS)
public class Earning {

	/** A charged booking, a delivered order (3.13), or a refund made after it was paid out. */
	public enum SourceType {
		BOOKING, ORDER, ADJUSTMENT
	}

	/** Unique: one earning per booking or order, one adjustment per refund total. */
	public record Source(SourceType type, String id) {
	}

	@Id
	private String id;

	@Version
	private Long version;

	private ProviderType beneficiaryType;

	@Field(targetType = FieldType.OBJECT_ID)
	private String beneficiaryId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String beneficiaryUserId;

	private Source source;

	/** The booking (both kinds), when it is one. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String reservationId;

	/** The order (and its adjustments), when it is one (3.13). */
	@Field(targetType = FieldType.OBJECT_ID)
	private String orderId;

	/** The booking's {@code MS-B-} or the order's {@code MS-O-} reference, to show. */
	private String reference;

	@Field(targetType = FieldType.OBJECT_ID)
	private String paymentId;

	/** An adjustment: the earning it corrects. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String adjusts;

	private String currency;

	private long gross;

	private BigDecimal commissionPercent;

	private long commission;

	private long net;

	private long refunded;

	private EarningStatus status = EarningStatus.HELD;

	private Instant holdUntil;

	@Field(targetType = FieldType.OBJECT_ID)
	private String payoutId;

	private Instant releasedAt;

	private Instant paidAt;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	public Earning() {
	}

	public String getId() {
		return id;
	}

	public Long getVersion() {
		return version;
	}

	public ProviderType getBeneficiaryType() {
		return beneficiaryType;
	}

	public void setBeneficiaryType(ProviderType beneficiaryType) {
		this.beneficiaryType = beneficiaryType;
	}

	public String getBeneficiaryId() {
		return beneficiaryId;
	}

	public void setBeneficiaryId(String beneficiaryId) {
		this.beneficiaryId = beneficiaryId;
	}

	public String getBeneficiaryUserId() {
		return beneficiaryUserId;
	}

	public void setBeneficiaryUserId(String beneficiaryUserId) {
		this.beneficiaryUserId = beneficiaryUserId;
	}

	public Source getSource() {
		return source;
	}

	public void setSource(Source source) {
		this.source = source;
	}

	public String getOrderId() {
		return orderId;
	}

	public void setOrderId(String orderId) {
		this.orderId = orderId;
	}

	public String getReservationId() {
		return reservationId;
	}

	public void setReservationId(String reservationId) {
		this.reservationId = reservationId;
	}

	public String getReference() {
		return reference;
	}

	public void setReference(String reference) {
		this.reference = reference;
	}

	public String getPaymentId() {
		return paymentId;
	}

	public void setPaymentId(String paymentId) {
		this.paymentId = paymentId;
	}

	public String getAdjusts() {
		return adjusts;
	}

	public void setAdjusts(String adjusts) {
		this.adjusts = adjusts;
	}

	public String getCurrency() {
		return currency;
	}

	public void setCurrency(String currency) {
		this.currency = currency;
	}

	public long getGross() {
		return gross;
	}

	public void setGross(long gross) {
		this.gross = gross;
	}

	public BigDecimal getCommissionPercent() {
		return commissionPercent;
	}

	public void setCommissionPercent(BigDecimal commissionPercent) {
		this.commissionPercent = commissionPercent;
	}

	public long getCommission() {
		return commission;
	}

	public void setCommission(long commission) {
		this.commission = commission;
	}

	public long getNet() {
		return net;
	}

	public void setNet(long net) {
		this.net = net;
	}

	public long getRefunded() {
		return refunded;
	}

	public void setRefunded(long refunded) {
		this.refunded = refunded;
	}

	public EarningStatus getStatus() {
		return status;
	}

	public void setStatus(EarningStatus status) {
		this.status = status;
	}

	public Instant getHoldUntil() {
		return holdUntil;
	}

	public void setHoldUntil(Instant holdUntil) {
		this.holdUntil = holdUntil;
	}

	public String getPayoutId() {
		return payoutId;
	}

	public void setPayoutId(String payoutId) {
		this.payoutId = payoutId;
	}

	public Instant getReleasedAt() {
		return releasedAt;
	}

	public void setReleasedAt(Instant releasedAt) {
		this.releasedAt = releasedAt;
	}

	public Instant getPaidAt() {
		return paidAt;
	}

	public void setPaidAt(Instant paidAt) {
		this.paidAt = paidAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
