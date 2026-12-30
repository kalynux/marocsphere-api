package ma.marocsphere.modules.network.models;

import java.time.Instant;
import java.time.LocalDate;

import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.text.NameKey;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * Someone who works around the departures without an account (D-216): staff write them and give them a private link, whose
 * secret is stored as its hash. The code is public: it says who sent a traveller.
 */
@Document(Collections.NETWORK_PARTNERS)
public class Partner {

	@Id
	private String id;

	@Version
	private Long version;

	private PartnerKind kind;

	private String code;

	/** What travellers read: the riad, the agency, or the first name of a person. */
	private String name;

	private String city;

	private String cityKey;

	/** How staff reach them; never shown to anybody else. */
	private String contact;

	/** An agency's. */
	private String licenceNumber;

	private LocalDate licenceVerifiedOn;

	@Field(targetType = FieldType.OBJECT_ID)
	private String licenceVerifiedBy;

	/** A cooperative's: its page on the site. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String cooperativeId;

	/** An animator's: the day they finished the training. */
	private LocalDate trainedOn;

	private String keyHash;

	/** When the link was made; null before the first. */
	private Instant keyAt;

	private Instant suspendedAt;

	private String suspendedReason;

	/** How many receipts an agency has given: their numbers follow each other. */
	private int receiptCount;

	@CreatedDate
	private Instant createdAt;

	public Partner() {
	}

	public Partner(PartnerKind kind, String code) {
		this.kind = kind;
		this.code = code;
	}

	public boolean isActive() {
		return suspendedAt == null;
	}

	public void write(String name, String city, String contact) {
		this.name = name;
		this.city = city;
		this.cityKey = NameKey.of(city);
		this.contact = contact;
	}

	public void setLicence(String number, LocalDate verifiedOn, String verifiedBy) {
		this.licenceNumber = number;
		this.licenceVerifiedOn = verifiedOn;
		this.licenceVerifiedBy = verifiedBy;
	}

	public void setCooperativeId(String cooperativeId) {
		this.cooperativeId = cooperativeId;
	}

	public void setTrainedOn(LocalDate trainedOn) {
		this.trainedOn = trainedOn;
	}

	public void setKey(String hash, Instant at) {
		this.keyHash = hash;
		this.keyAt = at;
	}

	public void suspend(Instant at, String reason) {
		this.suspendedAt = at;
		this.suspendedReason = reason;
	}

	public String getId() {
		return id;
	}

	public PartnerKind getKind() {
		return kind;
	}

	public String getCode() {
		return code;
	}

	public String getName() {
		return name;
	}

	public String getCity() {
		return city;
	}

	public String getCityKey() {
		return cityKey;
	}

	public String getContact() {
		return contact;
	}

	public String getLicenceNumber() {
		return licenceNumber;
	}

	public LocalDate getLicenceVerifiedOn() {
		return licenceVerifiedOn;
	}

	public String getLicenceVerifiedBy() {
		return licenceVerifiedBy;
	}

	public String getCooperativeId() {
		return cooperativeId;
	}

	public LocalDate getTrainedOn() {
		return trainedOn;
	}

	public Instant getKeyAt() {
		return keyAt;
	}

	public Instant getSuspendedAt() {
		return suspendedAt;
	}

	public String getSuspendedReason() {
		return suspendedReason;
	}

	public int getReceiptCount() {
		return receiptCount;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
