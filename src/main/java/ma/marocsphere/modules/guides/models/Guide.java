package ma.marocsphere.modules.guides.models;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/** A GUIDE's profile (ADR-001 § 4) with their private-tour offering. Endpoints come in 3.2. */
@Document(Collections.GUIDES)
public class Guide {

	@Id
	private String id;

	@Field(targetType = FieldType.OBJECT_ID)
	private String userId;

	private String bio;

	private String city;

	/** BCP-47 tags. */
	private List<String> languages = new ArrayList<>();

	private List<String> specialties = new ArrayList<>();

	private Integer yearsOfExperience;

	private String licenseNumber;

	private CertificationStatus certificationStatus = CertificationStatus.PENDING;

	private Double certificationScore;

	/** Shown in the public list and bookable. A new guide starts hidden until certified. */
	private boolean available;

	@Field(targetType = FieldType.OBJECT_ID)
	private String dmcId;

	private PrivateTour privateTour = PrivateTour.disabled();

	private double ratingAverage;

	private int ratingCount;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	public Guide() {
	}

	public Guide(String userId, String city, List<String> languages) {
		this.userId = userId;
		this.city = city;
		this.languages = languages == null ? new ArrayList<>() : new ArrayList<>(languages);
	}

	public String getId() {
		return id;
	}

	public String getUserId() {
		return userId;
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

	public List<String> getLanguages() {
		return languages;
	}

	public List<String> getSpecialties() {
		return specialties;
	}

	public Integer getYearsOfExperience() {
		return yearsOfExperience;
	}

	public String getLicenseNumber() {
		return licenseNumber;
	}

	public void setLicenseNumber(String licenseNumber) {
		this.licenseNumber = licenseNumber;
	}

	public CertificationStatus getCertificationStatus() {
		return certificationStatus;
	}

	public Double getCertificationScore() {
		return certificationScore;
	}

	public boolean isAvailable() {
		return available;
	}

	public void setAvailable(boolean available) {
		this.available = available;
	}

	public String getDmcId() {
		return dmcId;
	}

	public PrivateTour getPrivateTour() {
		return privateTour;
	}

	public void setPrivateTour(PrivateTour privateTour) {
		this.privateTour = privateTour;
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
