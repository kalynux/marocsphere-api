package ma.marocsphere.modules.artisans.models;

import java.time.Instant;

import ma.marocsphere.core.common.Address;
import ma.marocsphere.core.common.VisitPoint;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.text.NameKey;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * An ARTISAN's profile (ADR-001 § 3). {@code independent} is true exactly when
 * {@code cooperativeId} is null. {@code pickupAddress} is where the carrier collects parcels
 * (ADR-002 D-5).
 */
@Document(Collections.ARTISANS)
public class Artisan {

	@Id
	private String id;

	/** Since 3.6: profile edits and rating updates must not undo each other. */
	@Version
	private Long version;

	@Field(targetType = FieldType.OBJECT_ID)
	private String userId;

	/**
	 * A copy of "the account is ENABLED", kept in step by {@code UserService} (suspend,
	 * reactivate, close), so the public lists can filter and page on the profile alone.
	 */
	private boolean accountEnabled = true;

	private String craftCategory;

	/** {@code NameKey.of(craftCategory)}, kept by {@link #setCraftCategory}, as {@code cityKey}. */
	private String craftKey;

	private String bio;

	private String city;

	/** {@code NameKey.of(city)}, kept by {@link #setCity}: the public filter ignores case and accents. */
	private String cityKey;

	@Field(targetType = FieldType.OBJECT_ID)
	private String cooperativeId;

	private boolean independent = true;

	private boolean exportEligible;

	@Field(targetType = FieldType.OBJECT_ID)
	private String dmcId;

	private Address pickupAddress;

	/** Shown to everyone only when the partner agreed to it. */
	private VisitPoint visitPoint;

	private double ratingAverage;

	private int ratingCount;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	public Artisan() {
	}

	public Artisan(String userId, String craftCategory, String city, String cooperativeId, boolean exportEligible) {
		this.userId = userId;
		setCraftCategory(craftCategory);
		setCity(city);
		setCooperativeId(cooperativeId);
		this.exportEligible = exportEligible;
	}

	public String getId() {
		return id;
	}

	public Long getVersion() {
		return version;
	}

	public String getUserId() {
		return userId;
	}

	public boolean isAccountEnabled() {
		return accountEnabled;
	}

	public void setAccountEnabled(boolean accountEnabled) {
		this.accountEnabled = accountEnabled;
	}

	public String getCraftCategory() {
		return craftCategory;
	}

	public void setCraftCategory(String craftCategory) {
		this.craftCategory = craftCategory;
		this.craftKey = NameKey.ofNullable(craftCategory);
	}

	public String getBio() {
		return bio;
	}

	public void setBio(String bio) {
		this.bio = bio;
	}

	public String getCity() {
		return city;
	}

	public void setCity(String city) {
		this.city = city;
		this.cityKey = NameKey.ofNullable(city);
	}

	public String getCooperativeId() {
		return cooperativeId;
	}

	/** Also sets {@code independent}: the two never disagree. */
	public void setCooperativeId(String cooperativeId) {
		this.cooperativeId = cooperativeId;
		this.independent = cooperativeId == null;
	}

	public boolean isIndependent() {
		return independent;
	}

	public boolean isExportEligible() {
		return exportEligible;
	}

	public void setExportEligible(boolean exportEligible) {
		this.exportEligible = exportEligible;
	}

	public String getDmcId() {
		return dmcId;
	}

	public void setDmcId(String dmcId) {
		this.dmcId = dmcId;
	}

	public Address getPickupAddress() {
		return pickupAddress;
	}

	public void setPickupAddress(Address pickupAddress) {
		this.pickupAddress = pickupAddress;
	}

	public VisitPoint getVisitPoint() {
		return visitPoint;
	}

	public void setVisitPoint(VisitPoint visitPoint) {
		this.visitPoint = visitPoint;
	}

	public double getRatingAverage() {
		return ratingAverage;
	}

	public int getRatingCount() {
		return ratingCount;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
