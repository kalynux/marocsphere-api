package ma.marocsphere.modules.artisans.models;

import java.time.Instant;

import ma.marocsphere.core.common.Address;
import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * An ARTISAN's profile (ADR-001 § 3). {@code independent} is true exactly when
 * {@code cooperativeId} is null. {@code pickupAddress} is where the carrier collects parcels
 * (ADR-002 D-5). Endpoints come in 3.2.
 */
@Document(Collections.ARTISANS)
public class Artisan {

	@Id
	private String id;

	@Field(targetType = FieldType.OBJECT_ID)
	private String userId;

	private String craftCategory;

	private String bio;

	private String city;

	@Field(targetType = FieldType.OBJECT_ID)
	private String cooperativeId;

	private boolean independent;

	private boolean exportEligible;

	@Field(targetType = FieldType.OBJECT_ID)
	private String dmcId;

	private Address pickupAddress;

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
		this.craftCategory = craftCategory;
		this.city = city;
		this.cooperativeId = cooperativeId;
		this.independent = cooperativeId == null;
		this.exportEligible = exportEligible;
	}

	public String getId() {
		return id;
	}

	public String getUserId() {
		return userId;
	}

	public String getCraftCategory() {
		return craftCategory;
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

	public String getCooperativeId() {
		return cooperativeId;
	}

	public boolean isIndependent() {
		return independent;
	}

	public boolean isExportEligible() {
		return exportEligible;
	}

	public String getDmcId() {
		return dmcId;
	}

	public Address getPickupAddress() {
		return pickupAddress;
	}

	public void setPickupAddress(Address pickupAddress) {
		this.pickupAddress = pickupAddress;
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
