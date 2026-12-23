package ma.marocsphere.modules.payouts.models;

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
 * The bank account an artisan or a guide is paid on (3.12, D-67), collection
 * {@code payout_accounts}, one per artisan or guide. A Moroccan RIB: 24 digits. Shown masked
 * except to staff who can make payouts. Deleted when the account is closed (the payouts keep
 * their own copy).
 */
@Document(Collections.PAYOUT_ACCOUNTS)
public class PayoutAccount {

	@Id
	private String id;

	@Version
	private Long version;

	private ProviderType beneficiaryType;

	@Field(targetType = FieldType.OBJECT_ID)
	private String beneficiaryId;

	@Field(targetType = FieldType.OBJECT_ID)
	private String userId;

	private String holderName;

	private String bankName;

	private String rib;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	public PayoutAccount() {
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

	public String getUserId() {
		return userId;
	}

	public void setUserId(String userId) {
		this.userId = userId;
	}

	public String getHolderName() {
		return holderName;
	}

	public void setHolderName(String holderName) {
		this.holderName = holderName;
	}

	public String getBankName() {
		return bankName;
	}

	public void setBankName(String bankName) {
		this.bankName = bankName;
	}

	public String getRib() {
		return rib;
	}

	public void setRib(String rib) {
		this.rib = rib;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public Payout.Account snapshot() {
		return new Payout.Account(holderName, bankName, rib);
	}
}
