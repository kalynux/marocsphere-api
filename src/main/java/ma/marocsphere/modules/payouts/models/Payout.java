package ma.marocsphere.modules.payouts.models;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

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
 * One bank transfer to an artisan or a guide (3.12, D-67), collection {@code payouts}. It takes
 * every released earning not yet paid; the money itself is sent by the team from the bank (no
 * payout provider yet), then marked paid with the bank's reference.
 *
 * <p>{@code account}: the bank account as it was when the payout was made, so a later change does
 * not rewrite where the money went. Its RIB is encrypted (P1.11, D-81): read it with {@code PayoutRibs}.
 */
@Document(Collections.PAYOUTS)
public class Payout {

	public record Account(String holderName, String bankName, String ribEncrypted, String ribLast4) {
	}

	@Id
	private String id;

	@Version
	private Long version;

	/** {@code MS-P-} and 6 characters, for the transfer's label. */
	private String reference;

	private ProviderType beneficiaryType;

	@Field(targetType = FieldType.OBJECT_ID)
	private String beneficiaryId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String beneficiaryUserId;

	private List<String> earningIds = new ArrayList<>();

	private long amount;

	private String currency;

	private Account account;

	private PayoutStatus status = PayoutStatus.PENDING;

	private String bankReference;

	private String failureReason;

	/** The staff member who made it; null when the 1st / 15th job prepared it (D-46). */
	@Field(targetType = FieldType.OBJECT_ID)
	private String createdBy;

	@Field(targetType = FieldType.OBJECT_ID)
	private String closedBy;

	private Instant paidAt;

	private Instant failedAt;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	public Payout() {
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

	public List<String> getEarningIds() {
		return earningIds;
	}

	public void setEarningIds(List<String> earningIds) {
		this.earningIds = earningIds;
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

	public Account getAccount() {
		return account;
	}

	public void setAccount(Account account) {
		this.account = account;
	}

	public PayoutStatus getStatus() {
		return status;
	}

	public void setStatus(PayoutStatus status) {
		this.status = status;
	}

	public String getBankReference() {
		return bankReference;
	}

	public void setBankReference(String bankReference) {
		this.bankReference = bankReference;
	}

	public String getFailureReason() {
		return failureReason;
	}

	public void setFailureReason(String failureReason) {
		this.failureReason = failureReason;
	}

	public String getCreatedBy() {
		return createdBy;
	}

	public void setCreatedBy(String createdBy) {
		this.createdBy = createdBy;
	}

	public String getClosedBy() {
		return closedBy;
	}

	public void setClosedBy(String closedBy) {
		this.closedBy = closedBy;
	}

	public Instant getPaidAt() {
		return paidAt;
	}

	public void setPaidAt(Instant paidAt) {
		this.paidAt = paidAt;
	}

	public Instant getFailedAt() {
		return failedAt;
	}

	public void setFailedAt(Instant failedAt) {
		this.failedAt = failedAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
