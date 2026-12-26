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
 * {@code payout_accounts}, one per artisan or guide. Its {@link Rib} is stored encrypted, with the last 4
 * digits beside it (P1.11, D-81): read it with {@code PayoutRibs}. Shown masked except to staff who can make payouts. Deleted when the account is closed (the payouts keep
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

	private String ribEncrypted;

	private String ribLast4;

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

	public String getRibEncrypted() {
		return ribEncrypted;
	}

	public void setRibEncrypted(String ribEncrypted) {
		this.ribEncrypted = ribEncrypted;
	}

	public String getRibLast4() {
		return ribLast4;
	}

	public void setRibLast4(String ribLast4) {
		this.ribLast4 = ribLast4;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public Payout.Account snapshot() {
		return new Payout.Account(holderName, bankName, ribEncrypted, ribLast4);
	}
}
