package ma.marocsphere.modules.guides.models;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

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
 * A GUIDE's profile (ADR-001 § 4) with their private-tour offering (ADR-002 D-1).
 *
 * <p>Shown to the public only when all three hold: {@code accountEnabled} (kept in step by
 * {@code UserService}), {@code certificationStatus = CERTIFIED} (an admin checked the licence)
 * and {@code available} (the guide's own switch, which can only be on once certified).
 */
@Document(Collections.GUIDES)
public class Guide {

	@Id
	private String id;

	/** Since 3.6: profile edits and rating updates must not undo each other. */
	@Version
	private Long version;

	@Field(targetType = FieldType.OBJECT_ID)
	private String userId;

	private boolean accountEnabled = true;

	private String bio;

	private String city;

	/** {@code NameKey.of(city)}, kept by {@link #setCity}: the public filter ignores case and accents. */
	private String cityKey;

	/** BCP-47 tags. */
	private List<String> languages = new ArrayList<>();

	private List<String> specialties = new ArrayList<>();

	private Integer yearsOfExperience;

	private String licenseNumber;

	private CertificationStatus certificationStatus = CertificationStatus.PENDING;

	private Double certificationScore;

	private boolean available;

	@Field(targetType = FieldType.OBJECT_ID)
	private String dmcId;

	private PrivateTour privateTour = PrivateTour.disabled();

	/** Shown to everyone only when the partner agreed to it. */
	private VisitPoint visitPoint;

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
		setCity(city);
		setLanguages(languages);
	}

	/** Certified, and both the account and the guide's own switch are on. */
	public boolean isListed() {
		return accountEnabled && available && certificationStatus == CertificationStatus.CERTIFIED;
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

	public List<String> getLanguages() {
		return languages;
	}

	public void setLanguages(List<String> languages) {
		this.languages = languages == null ? new ArrayList<>() : new ArrayList<>(languages);
	}

	public List<String> getSpecialties() {
		return specialties;
	}

	public void setSpecialties(List<String> specialties) {
		this.specialties = specialties == null ? new ArrayList<>() : new ArrayList<>(specialties);
	}

	public Integer getYearsOfExperience() {
		return yearsOfExperience;
	}

	public void setYearsOfExperience(Integer yearsOfExperience) {
		this.yearsOfExperience = yearsOfExperience;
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

	public void setCertificationStatus(CertificationStatus certificationStatus) {
		this.certificationStatus = certificationStatus;
	}

	public Double getCertificationScore() {
		return certificationScore;
	}

	public void setCertificationScore(Double certificationScore) {
		this.certificationScore = certificationScore;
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

	public void setDmcId(String dmcId) {
		this.dmcId = dmcId;
	}

	public PrivateTour getPrivateTour() {
		return privateTour;
	}

	public void setPrivateTour(PrivateTour privateTour) {
		this.privateTour = privateTour;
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
