package ma.marocsphere.modules.experiences.models;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.common.PublicationStatus;
import ma.marocsphere.core.database.Collections;
import ma.marocsphere.core.images.GalleryImage;
import ma.marocsphere.core.images.HasGallery;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * An experience a guide offers (ADR-001 § 9): a tour, a class, a walk. Booked per person for a
 * fixed duration, with seats shared in a slot (ADR-002 D-1, booking in 3.5).
 *
 * <p>On the marketplace when published, not deleted, not hidden by staff (D-80), and its guide listed ({@code guideListed},
 * a copy of the guide's "certified, available, account enabled", kept in step by the
 * {@code GuideListingChanged} event). Money in MAD minor units (ADR-001 D-1).
 */
@Document(Collections.EXPERIENCES)
public class Experience implements HasGallery {

	public static final String MAD = "MAD";

	@Id
	private String id;

	@Version
	private Long version;

	@Field(targetType = FieldType.OBJECT_ID)
	private String guideId;

	private boolean guideListed;

	private String title;

	private String description;

	private ExperienceCategory category;

	private String city;

	/** {@code NameKey.of(city)}: the marketplace's city filter ignores case and accents. */
	private String cityKey;

	private String meetingPoint;

	private Integer durationMinutes;

	/** BCP-47 tags, as on the guide's profile. */
	private List<String> languages = new ArrayList<>();

	private List<String> included = new ArrayList<>();

	private List<String> notIncluded = new ArrayList<>();

	/** The steps, one per line (the legacy marketplace splits it on new lines). */
	private String program;

	private Integer maxParticipants;

	private Long pricePerPerson;

	private String currency = MAD;

	private int minNoticeHours = 24;

	private PublicationStatus status = PublicationStatus.DRAFT;

	private Instant publishedAt;

	private List<GalleryImage> images = new ArrayList<>();

	private double ratingAverage;

	private int ratingCount;

	/** Maintained by bookings (3.5); legacy {@code nombre_reservations}. */
	private int bookingsCount;

	private Instant deletedAt;

	/** Since when MarocSphere hides it (D-80); null when it does not. */
	private Instant hiddenAt;

	private String hiddenReason;

	/** The staff member who hid it, or changed the reason last. */
	@Field(targetType = FieldType.OBJECT_ID)
	private String hiddenBy;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	protected Experience() {
	}

	public Experience(String guideId, boolean guideListed) {
		this.guideId = guideId;
		this.guideListed = guideListed;
	}

	public boolean isPublished() {
		return status == PublicationStatus.PUBLISHED;
	}

	/** On the marketplace: published, not deleted, not hidden by staff, the guide listed. */
	public boolean isPublic() {
		return isPublished() && deletedAt == null && hiddenAt == null && guideListed;
	}

	public boolean isHidden() {
		return hiddenAt != null;
	}

	/** Hides it, or replaces the reason; {@code hiddenAt} stays the moment it left the marketplace. */
	public void hide(Instant at, String reason, String staffUserId) {
		if (hiddenAt == null) {
			hiddenAt = at;
		}
		hiddenReason = reason;
		hiddenBy = staffUserId;
	}

	public void unhide() {
		hiddenAt = null;
		hiddenReason = null;
		hiddenBy = null;
	}

	public Instant getHiddenAt() {
		return hiddenAt;
	}

	public String getHiddenReason() {
		return hiddenReason;
	}

	public String getHiddenBy() {
		return hiddenBy;
	}

	@Override
	public String getId() {
		return id;
	}

	public Long getVersion() {
		return version;
	}

	public String getGuideId() {
		return guideId;
	}

	public boolean isGuideListed() {
		return guideListed;
	}

	public void setGuideListed(boolean guideListed) {
		this.guideListed = guideListed;
	}

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public ExperienceCategory getCategory() {
		return category;
	}

	public void setCategory(ExperienceCategory category) {
		this.category = category;
	}

	public String getCity() {
		return city;
	}

	public void setCity(String city) {
		this.city = city;
	}

	public String getCityKey() {
		return cityKey;
	}

	public void setCityKey(String cityKey) {
		this.cityKey = cityKey;
	}

	public String getMeetingPoint() {
		return meetingPoint;
	}

	public void setMeetingPoint(String meetingPoint) {
		this.meetingPoint = meetingPoint;
	}

	public Integer getDurationMinutes() {
		return durationMinutes;
	}

	public void setDurationMinutes(Integer durationMinutes) {
		this.durationMinutes = durationMinutes;
	}

	public List<String> getLanguages() {
		return languages;
	}

	public void setLanguages(List<String> languages) {
		this.languages = languages == null ? new ArrayList<>() : new ArrayList<>(languages);
	}

	public List<String> getIncluded() {
		return included;
	}

	public void setIncluded(List<String> included) {
		this.included = included == null ? new ArrayList<>() : new ArrayList<>(included);
	}

	public List<String> getNotIncluded() {
		return notIncluded;
	}

	public void setNotIncluded(List<String> notIncluded) {
		this.notIncluded = notIncluded == null ? new ArrayList<>() : new ArrayList<>(notIncluded);
	}

	public String getProgram() {
		return program;
	}

	public void setProgram(String program) {
		this.program = program;
	}

	public Integer getMaxParticipants() {
		return maxParticipants;
	}

	public void setMaxParticipants(Integer maxParticipants) {
		this.maxParticipants = maxParticipants;
	}

	public Long getPricePerPerson() {
		return pricePerPerson;
	}

	public void setPricePerPerson(Long pricePerPerson) {
		this.pricePerPerson = pricePerPerson;
	}

	public String getCurrency() {
		return currency;
	}

	public int getMinNoticeHours() {
		return minNoticeHours;
	}

	public void setMinNoticeHours(int minNoticeHours) {
		this.minNoticeHours = minNoticeHours;
	}

	public PublicationStatus getStatus() {
		return status;
	}

	public void setStatus(PublicationStatus status) {
		this.status = status;
	}

	public Instant getPublishedAt() {
		return publishedAt;
	}

	public void setPublishedAt(Instant publishedAt) {
		this.publishedAt = publishedAt;
	}

	@Override
	public List<GalleryImage> getImages() {
		return images;
	}

	@Override
	public void setImages(List<GalleryImage> images) {
		this.images = images == null ? new ArrayList<>() : new ArrayList<>(images);
	}

	public double getRatingAverage() {
		return ratingAverage;
	}

	public int getRatingCount() {
		return ratingCount;
	}

	public int getBookingsCount() {
		return bookingsCount;
	}

	public Instant getDeletedAt() {
		return deletedAt;
	}

	public void setDeletedAt(Instant deletedAt) {
		this.deletedAt = deletedAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}
}
